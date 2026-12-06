#include "UsbAudioDescriptors.h"

#include <algorithm>
#include <array>
#include <optional>

namespace puredirect {
namespace {

constexpr uint8_t kConfiguration = 2;
constexpr uint8_t kInterface = 4;
constexpr uint8_t kEndpoint = 5;
constexpr uint8_t kAssociation = 11;
constexpr uint8_t kClassInterface = 0x24;
constexpr uint8_t kClassEndpoint = 0x25;
constexpr uint8_t kAudio = 1;
constexpr uint8_t kControl = 1;
constexpr uint8_t kStreaming = 2;
constexpr uint8_t kUac2 = 0x20;
constexpr size_t kMaxDescriptorBytes = 256 * 1024;

struct Descriptor {
    const uint8_t* bytes;
    size_t size;

    uint8_t operator[](size_t offset) const { return bytes[offset]; }
    uint32_t little(size_t offset, size_t width) const {
        return readLittleEndian(bytes + offset, width);
    }
};

struct Terminal {
    uint8_t clock = 0;
    uint8_t source = 0;
    uint16_t type = 0;
    bool input = false;
};

struct FeatureUnit {
    uint8_t source = 0;
    bool writableVolume = false;
};

struct ControlInterface {
    uint8_t number;
    uint8_t protocol;
    std::vector<uint8_t> streams;
    std::array<Terminal, 256> terminals{};
    std::array<FeatureUnit, 256> units{};
    std::array<uint8_t, 256> clockControls{};
    std::array<bool, 256> entities{};
    bool valid = true;
};

struct StreamingInterface {
    StreamProfile profile;
    uint8_t protocol;
    uint8_t terminal = 0;
    uint8_t synchronizationAddress = 0;
    Endpoint legacyFeedback{};
    bool linearPcm = false;
    bool formatSeen = false;
    bool invalid = false;
    bool lastEndpointWasData = false;
};

struct Association {
    uint8_t first;
    uint8_t count;

    bool contains(uint8_t number) const {
        return number >= first && number - first < count;
    }
};

void parseControl(ControlInterface& control, const Descriptor& descriptor) {
    if (descriptor.size < 3) return;
    const bool uac2 = control.protocol == kUac2;
    const auto subtype = descriptor[2];
    if (subtype == 1) {
        if (!uac2 && descriptor.size >= 8 && descriptor[7] <= descriptor.size - 8) {
            control.streams.assign(descriptor.bytes + 8, descriptor.bytes + 8 + descriptor[7]);
        }
        return;
    }
    if (descriptor.size < 4) return;
    const auto id = descriptor[3];
    if (id == 0 || control.entities[id]) {
        control.valid = false;
        return;
    }
    control.entities[id] = true;
    if (subtype == 2 && descriptor.size >= (uac2 ? 17u : 12u)) {
        control.terminals[id] = {
            static_cast<uint8_t>(uac2 ? descriptor[7] : 0), 0,
            static_cast<uint16_t>(descriptor.little(4, 2)), true
        };
    } else if (subtype == 3 && descriptor.size >= (uac2 ? 12u : 9u)) {
        control.terminals[id] = {
            static_cast<uint8_t>(uac2 ? descriptor[8] : 0), descriptor[7],
            static_cast<uint16_t>(descriptor.little(4, 2)), false
        };
    } else if (subtype == 6 && descriptor.size >= 7) {
        const auto controlSize = uac2 ? 4u : static_cast<unsigned>(descriptor[5]);
        const auto offset = uac2 ? 5u : 6u;
        if (controlSize > 0 && controlSize < descriptor.size - offset) {
            control.units[id] = {
                descriptor[4], uac2 ? (descriptor[offset] & 0x0c) == 0x0c
                                    : (descriptor[offset] & 0x02) != 0
            };
        }
    } else if (uac2 && subtype == 0x0a && descriptor.size >= 8) {
        control.clockControls[id] = descriptor[5];
    }
}

void parseStreaming(StreamingInterface& stream, const Descriptor& descriptor) {
    if (descriptor.size < 4) return;
    const bool uac2 = stream.protocol == kUac2;
    auto& profile = stream.profile;
    if (descriptor[2] == 1 && descriptor.size >= (uac2 ? 16u : 7u)) {
        if (stream.terminal != 0) stream.invalid = true;
        stream.terminal = descriptor[3];
        stream.linearPcm = uac2 ? descriptor[5] == 1 && (descriptor.little(6, 4) & 1) != 0
                                : descriptor.little(5, 2) == 1;
        if (uac2) profile.channels = descriptor[10];
    } else if (descriptor[2] == 2 && descriptor[3] == 1) {
        if (stream.formatSeen) stream.invalid = true;
        stream.formatSeen = true;
        if (uac2 && descriptor.size >= 6) {
            profile.subslotBytes = descriptor[4];
            profile.significantBits = descriptor[5];
        } else if (!uac2 && descriptor.size >= 8) {
            profile.channels = descriptor[4];
            profile.subslotBytes = descriptor[5];
            profile.significantBits = descriptor[6];
            const unsigned count = descriptor[7];
            if (count == 0 && descriptor.size >= 14) {
                profile.rates.push_back({descriptor.little(8, 3), descriptor.little(11, 3), 1});
            } else if (count <= (descriptor.size - 8) / 3) {
                for (unsigned index = 0; index < count; ++index) {
                    const auto rate = descriptor.little(8 + 3 * index, 3);
                    profile.rates.push_back({rate, rate, 0});
                }
            }
        }
    }
}

void parseEndpoint(StreamingInterface& stream, const Descriptor& descriptor) {
    stream.lastEndpointWasData = false;
    if (descriptor.size < 7 || (descriptor[3] & 3) != 1) return;
    const auto address = descriptor[2];
    const auto attributes = descriptor[3];
    const auto rawSize = descriptor.little(4, 2);
    const auto interval = descriptor[6];
    const auto usage = (attributes >> 4) & 3;
    if ((address & 0x70) != 0 || (address & 15) == 0 || interval == 0 || interval > 16 ||
        (rawSize & 0xe000) != 0 || (rawSize & 0x7ff) > 1024 || (rawSize & 0x7ff) == 0 ||
        ((rawSize >> 11) & 3) == 3) {
        stream.invalid = true;
        return;
    }
    const Endpoint endpoint{address, interval, static_cast<uint16_t>(rawSize & 0x7ff),
                            static_cast<uint8_t>(1 + ((rawSize >> 11) & 3))};
    if ((address & 0x80) == 0 && usage == 0) {
        if (stream.profile.data.address != 0) stream.invalid = true;
        const auto synchronization = (attributes >> 2) & 3;
        if (synchronization == 0) stream.invalid = true;
        stream.profile.synchronization = static_cast<Synchronization>(synchronization);
        stream.profile.data = endpoint;
        stream.synchronizationAddress = descriptor.size >= 9 ? descriptor[8] : 0;
        stream.lastEndpointWasData = true;
    } else if ((address & 0x80) != 0 && usage == 1) {
        if (stream.profile.feedback.address != 0) stream.invalid = true;
        stream.profile.feedback = endpoint;
    } else if (stream.protocol == 0 && (address & 0x80) != 0 && usage == 0) {
        if (stream.legacyFeedback.address != 0) stream.invalid = true;
        stream.legacyFeedback = endpoint;
    }
}

std::vector<StreamProfile> parseConfiguration(const uint8_t* bytes, size_t size) {
    std::vector<ControlInterface> controls;
    std::vector<StreamingInterface> streams;
    std::vector<Association> associations;
    std::array<bool, 256> zeroBandwidth{};
    ControlInterface* control = nullptr;
    StreamingInterface* stream = nullptr;
    for (size_t offset = 0; offset < size;) {
        const auto length = bytes[offset];
        if (length < 2 || length > size - offset) return {};
        const Descriptor descriptor{bytes + offset, length};
        offset += length;
        switch (descriptor[1]) {
            case kAssociation:
                if (length >= 8 && descriptor[4] == kAudio && descriptor[3] != 0 &&
                    descriptor[2] + descriptor[3] <= 256) {
                    associations.push_back({descriptor[2], descriptor[3]});
                }
                break;
            case kInterface:
                control = nullptr;
                stream = nullptr;
                if (length < 9 || descriptor[5] != kAudio) break;
                if (descriptor[7] != 0 && descriptor[7] != kUac2) break;
                if (descriptor[6] == kControl && descriptor[3] == 0) {
                    if (controls.size() == 16) return {};
                    controls.emplace_back(ControlInterface{descriptor[2], descriptor[7], {}});
                    control = &controls.back();
                } else if (descriptor[6] == kStreaming && descriptor[3] != 0) {
                    StreamProfile profile;
                    profile.audioClass = descriptor[7] == kUac2 ? AudioClass::Uac2 : AudioClass::Uac1;
                    profile.streamInterface = descriptor[2];
                    profile.alternate = descriptor[3];
                    if (streams.size() == 256) return {};
                    streams.emplace_back(StreamingInterface{std::move(profile), descriptor[7]});
                    stream = &streams.back();
                } else if (descriptor[6] == kStreaming && descriptor[4] == 0) {
                    zeroBandwidth[descriptor[2]] = true;
                }
                break;
            case kClassInterface:
                if (control != nullptr) parseControl(*control, descriptor);
                if (stream != nullptr) parseStreaming(*stream, descriptor);
                break;
            case kEndpoint:
                if (stream != nullptr) parseEndpoint(*stream, descriptor);
                break;
            case kClassEndpoint:
                if (stream != nullptr && stream->protocol == 0 && stream->lastEndpointWasData &&
                    length >= 7 && descriptor[2] == 1) {
                    stream->profile.endpointRateControl = (descriptor[3] & 1) != 0;
                }
                break;
            default:
                break;
        }
    }

    std::vector<StreamProfile> result;
    for (auto& candidate : streams) {
        auto& profile = candidate.profile;
        if (candidate.invalid || !candidate.linearPcm || !candidate.formatSeen ||
            profile.data.address == 0 || !zeroBandwidth[profile.streamInterface] ||
            profile.channels == 0 || profile.channels > 8 || profile.subslotBytes < 2 ||
            profile.subslotBytes > 4 || profile.significantBits > profile.subslotBytes * 8 ||
            (profile.significantBits != 16 && profile.significantBits != 24 &&
             profile.significantBits != 32)) continue;
        if (candidate.synchronizationAddress != 0 && profile.feedback.address == 0 &&
            candidate.legacyFeedback.address == candidate.synchronizationAddress) {
            profile.feedback = candidate.legacyFeedback;
        }
        if (profile.synchronization == Synchronization::Asynchronous &&
            (profile.feedback.address == 0 ||
             (candidate.synchronizationAddress != 0 &&
              candidate.synchronizationAddress != profile.feedback.address))) continue;

        const ControlInterface* owner = nullptr;
        for (const auto& entry : controls) {
            if (!entry.valid || entry.protocol != candidate.protocol) continue;
            const auto& terminal = entry.terminals[candidate.terminal];
            if (!terminal.input || terminal.type != 0x0101) continue;
            const bool associated = profile.audioClass == AudioClass::Uac2
                ? std::any_of(associations.begin(), associations.end(), [&](const auto& association) {
                    return association.first == entry.number && association.contains(profile.streamInterface);
                })
                : std::find(entry.streams.begin(), entry.streams.end(), profile.streamInterface) != entry.streams.end();
            if (!associated) continue;
            if (owner != nullptr) {
                owner = nullptr;
                break;
            }
            owner = &entry;
        }
        if (owner == nullptr) continue;
        profile.controlInterface = owner->number;
        const auto& input = owner->terminals[candidate.terminal];
        if (profile.audioClass == AudioClass::Uac2) {
            profile.clockSource = input.clock;
            profile.clockControls = owner->clockControls[input.clock];
            if ((profile.clockControls & 1) == 0) continue;
        } else {
            auto& rates = profile.rates;
            rates.erase(std::remove_if(rates.begin(), rates.end(), [](const auto& range) {
                return range.minimum == 0 || range.minimum > range.maximum || range.maximum > 1536000;
            }), rates.end());
            if (rates.empty() ||
                (!profile.endpointRateControl &&
                 (rates.size() != 1 || rates.front().minimum != rates.front().maximum))) continue;
        }
        for (const auto& terminal : owner->terminals) {
            if (!terminal.input && terminal.type >= 0x0300 && terminal.type < 0x0400) {
                const auto& unit = owner->units[terminal.source];
                if (unit.source == candidate.terminal && unit.writableVolume) {
                    profile.volumeUnit = terminal.source;
                    break;
                }
            }
        }
        result.push_back(std::move(profile));
    }
    return result;
}

}

bool RateRange::contains(uint32_t rate) const {
    return rate >= minimum && rate <= maximum &&
           (resolution == 0 || (rate - minimum) % resolution == 0);
}

uint32_t Endpoint::capacity(bool highSpeed) const {
    if (!highSpeed && (transactions != 1 || packetSize > 1023)) return 0;
    return packetSize * transactions;
}

bool StreamProfile::supports(uint32_t rate, uint8_t channelCount, uint8_t bits, bool highSpeed) const {
    if (rate == 0 || rate > 1536000 || channels != channelCount || bits > significantBits ||
        (bits != 16 && bits != 24 && bits != 32)) return false;
    if (data.interval == 0 || data.interval > 16) return false;
    const uint32_t ticks = 1u << (data.interval - 1);
    const uint32_t timebase = highSpeed ? 8000 : 1000;
    const uint64_t frames = (static_cast<uint64_t>(rate) * ticks + timebase - 1) / timebase;
    if (frames * channels * subslotBytes > data.capacity(highSpeed)) return false;
    return std::any_of(rates.begin(), rates.end(), [rate](const auto& range) {
        return range.contains(rate);
    });
}

uint32_t readLittleEndian(const uint8_t* bytes, size_t count) {
    uint32_t value = 0;
    for (size_t index = 0; index < count; ++index) {
        value |= static_cast<uint32_t>(bytes[index]) << (index * 8);
    }
    return value;
}

std::vector<RateRange> parseClockRanges(const uint8_t* bytes, size_t size) {
    if (bytes == nullptr || size < 2) return {};
    const auto count = readLittleEndian(bytes, 2);
    if (count == 0 || count > 64 || size != 2 + count * 12) return {};
    std::vector<RateRange> ranges;
    ranges.reserve(count);
    for (size_t index = 0; index < count; ++index) {
        const auto* range = bytes + 2 + index * 12;
        const RateRange rate{readLittleEndian(range, 4), readLittleEndian(range + 4, 4),
                             readLittleEndian(range + 8, 4)};
        if (rate.minimum == 0 || rate.minimum > rate.maximum || rate.maximum > 1536000 ||
            rate.resolution > rate.maximum - rate.minimum) return {};
        ranges.push_back(rate);
    }
    return ranges;
}

std::vector<StreamProfile> parseDescriptors(const uint8_t* bytes, size_t size, uint8_t configuration) {
    if (bytes == nullptr || size > kMaxDescriptorBytes || configuration == 0) return {};
    for (size_t offset = 0; offset < size;) {
        const auto length = bytes[offset];
        if (length < 2 || length > size - offset) return {};
        if (bytes[offset + 1] != kConfiguration) {
            offset += length;
            continue;
        }
        if (length < 9) return {};
        const auto configSize = readLittleEndian(bytes + offset + 2, 2);
        if (configSize < length || configSize > size - offset) return {};
        if (bytes[offset + 5] == configuration) {
            return parseConfiguration(bytes + offset + length, configSize - length);
        }
        offset += configSize;
    }
    return {};
}

}  // namespace puredirect
