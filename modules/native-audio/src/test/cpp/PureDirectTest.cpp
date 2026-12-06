#include "PcmStream.h"

#include <algorithm>
#include <atomic>
#include <cerrno>
#include <cstdlib>
#include <deque>
#include <iostream>
#include <random>
#include <utility>

using namespace puredirect;
using namespace std::chrono_literals;

namespace {

void check(bool condition, const char* message) {
    if (!condition) {
        std::cerr << message << '\n';
        std::abort();
    }
}

using Bytes = std::vector<uint8_t>;

void append(Bytes& descriptors, std::initializer_list<uint8_t> descriptor) {
    descriptors.insert(descriptors.end(), descriptor);
}

Bytes descriptors(bool uac2, bool async, uint8_t bits = 24, uint8_t subslot = 4) {
    const auto protocol = static_cast<uint8_t>(uac2 ? 0x20 : 0);
    Bytes bytes{9, 2, 0, 0, 2, 1, 0, 0xc0, 50};
    if (uac2) append(bytes, {8, 11, 0, 2, 1, 0, protocol, 0});
    append(bytes, {9, 4, 0, 0, 0, 1, 1, protocol, 0});
    if (uac2) {
        append(bytes, {9, 0x24, 1, 0, 2, 0, 60, 0, 0});
        append(bytes, {8, 0x24, 0x0a, 4, 3, 7, 0, 0});
        append(bytes, {17, 0x24, 2, 1, 1, 1, 0, 4, 2, 3, 0, 0, 0, 0, 0, 0, 0});
        append(bytes, {10, 0x24, 6, 2, 1, 12, 0, 0, 0, 0});
        append(bytes, {12, 0x24, 3, 3, 1, 3, 0, 2, 4, 0, 0, 0});
    } else {
        append(bytes, {9, 0x24, 1, 0, 1, 38, 0, 1, 1});
        append(bytes, {12, 0x24, 2, 1, 1, 1, 0, 2, 3, 0, 0, 0});
        append(bytes, {8, 0x24, 6, 2, 1, 1, 2, 0});
        append(bytes, {9, 0x24, 3, 3, 1, 3, 0, 2, 0});
    }
    append(bytes, {9, 4, 1, 0, 0, 1, 2, protocol, 0});
    const auto endpoints = static_cast<uint8_t>(async ? 2 : 1);
    append(bytes, {9, 4, 1, 1, endpoints, 1, 2, protocol, 0});
    if (uac2) {
        append(bytes, {16, 0x24, 1, 1, 0, 1, 1, 0, 0, 0, 2, 3, 0, 0, 0, 0});
        append(bytes, {6, 0x24, 2, 1, subslot, bits});
        append(bytes, {7, 5, 1, static_cast<uint8_t>(async ? 5 : 13), 0x00, 0x02, 1});
    } else {
        append(bytes, {7, 0x24, 1, 1, 0, 1, 0});
        append(bytes, {14, 0x24, 2, 1, 2, subslot, bits, 2, 0x44, 0xac, 0, 0x80, 0xbb, 0});
        append(bytes, {9, 5, 1, static_cast<uint8_t>(async ? 5 : 13),
                       0x00, 0x02, 1, 0, static_cast<uint8_t>(async ? 0x81 : 0)});
        append(bytes, {7, 0x25, 1, 1, 0, 0, 0});
    }
    if (async) append(bytes, {7, 5, 0x81, 0x11, static_cast<uint8_t>(uac2 ? 4 : 3), 0, 1});
    bytes[2] = bytes.size() & 0xff;
    bytes[3] = bytes.size() >> 8;
    return bytes;
}

StreamProfile profile(bool uac2, bool async, uint8_t bits = 24, uint8_t subslot = 4) {
    const auto raw = descriptors(uac2, async, bits, subslot);
    auto profiles = parseDescriptors(raw.data(), raw.size(), 1);
    check(profiles.size() == 1, "expected one eligible streaming interface");
    auto result = profiles.front();
    if (uac2) result.rates = {{44100, 44100, 0}, {48000, 48000, 0}, {384000, 384000, 0}};
    return result;
}

class VirtualDac final : public IsoTransport {
public:
    bool stalled = false;
    bool starveFeedback = false;
    int configurationError = 0;
    int transferError = 0;
    uint32_t rate = 0;
    uint32_t timebase = 0;
    uint64_t observedSamples = 0;
    uint32_t expectedSample = 256;
    unsigned requiredWidth = 0;
    int feedbackFormatShift = -1;
    std::atomic<bool> disconnected{false};
    unsigned configureCount = 0;
    unsigned cancelCount = 0;

    int configure(const StreamProfile&, uint32_t configuredRate) override {
        ++configureCount;
        rate = configuredRate;
        return configurationError;
    }

    int submit(size_t slot, IsoTransfer& transfer) override {
        if (disconnected) return -ENODEV;
        check(pending_[slot] == nullptr, "submitted a slot that was still pending");
        pending_[slot] = &transfer;
        order_.push_back(slot);
        return 0;
    }

    int reap(std::chrono::milliseconds timeout) override {
        if (disconnected) return -ENODEV;
        if (stalled || order_.empty()) {
            std::this_thread::sleep_for(timeout);
            return -EAGAIN;
        }
        const auto slot = order_.front();
        order_.pop_front();
        auto& transfer = *pending_[slot];
        pending_[slot] = nullptr;
        transfer.statusCode = 0;
        size_t offset = 0;
        for (size_t packet = 0; packet < transfer.packetCount; ++packet) {
            transfer.status[packet] = slot == kFeedbackTransfer ? 0 : transferError;
            transfer.actual[packet] = transfer.lengths[packet];
            if (slot != kFeedbackTransfer) inspectPacket(transfer.bytes.data() + offset, transfer.lengths[packet]);
            offset += transfer.lengths[packet];
        }
        if (slot == kFeedbackTransfer) fillFeedback(transfer);
        std::this_thread::yield();
        return static_cast<int>(slot);
    }

    void inspectPacket(const uint8_t* bytes, size_t length) {
        if (requiredWidth == 0 || transferError != 0) return;
        for (size_t byte = 0; byte < length; byte += requiredWidth) {
            const auto value = readLittleEndian(bytes + byte, requiredWidth);
            if (value == 0) continue;
            check(value == expectedSample, "USB sample stream lost ordering or bits");
            ++observedSamples;
            expectedSample += 256;
        }
    }

    void fillFeedback(IsoTransfer& transfer) {
        if (starveFeedback) {
            transfer.actual[0] = 0;
            std::this_thread::sleep_for(1ms);
            return;
        }
        const auto shift = feedbackFormatShift >= 0 ? feedbackFormatShift : (timebase == 8000 ? 16 : 14);
        const auto feedback = static_cast<uint32_t>((static_cast<uint64_t>(rate) << shift) / timebase);
        for (size_t byte = 0; byte < transfer.actual[0]; ++byte) {
            transfer.bytes[byte] = static_cast<uint8_t>(feedback >> (8 * byte));
        }
    }

    void cancel() override {
        ++cancelCount;
        pending_.fill(nullptr);
        order_.clear();
    }

    bool released() const {
        return order_.empty() && std::all_of(pending_.begin(), pending_.end(), [](auto* pointer) {
            return pointer == nullptr;
        });
    }

private:
    std::deque<size_t> order_;
    std::array<IsoTransfer*, kTransferCount> pending_{};
};

template <typename Predicate>
void await(Predicate predicate, std::chrono::milliseconds timeout = 3000ms) {
    const auto end = std::chrono::steady_clock::now() + timeout;
    while (!predicate()) {
        check(std::chrono::steady_clock::now() < end, "virtual DAC timed out");
        std::this_thread::sleep_for(1ms);
    }
}

void writeAll(PcmStream& stream, const Bytes& pcm) {
    size_t written = 0;
    await([&] {
        const auto bytes = stream.write(pcm.data() + written, pcm.size() - written);
        check(bytes >= 0, "PCM write failed");
        written += bytes;
        return written == pcm.size();
    }, 20s);
}

void testDescriptors() {
    const auto fs = profile(false, true, 16, 2);
    check(fs.endpointRateControl && fs.volumeUnit == 2, "UAC1 controls were not associated");
    check(fs.supports(44100, 2, 16, false), "UAC1 discrete rate missing");
    check(!fs.supports(96000, 2, 16, false), "reported an unsupported UAC1 rate");
    check(!fs.supports(48000, 2, 24, false), "reported a bit depth beyond the descriptor");
    const auto hs = profile(true, true);
    check(hs.clockSource == 4 && hs.volumeUnit == 2, "UAC2 controls were not associated");
    check(hs.supports(384000, 2, 24, true), "UAC2 high rate missing");
    check(!hs.supports(384000, 2, 24, false), "ignored full-speed endpoint capacity");
    auto raw = descriptors(true, true);
    check(parseDescriptors(raw.data(), raw.size(), 2).empty(), "ignored active configuration");
    raw[9] = 0;
    check(parseDescriptors(raw.data(), raw.size(), 1).empty(), "accepted invalid descriptor length");
    raw = descriptors(true, true);
    raw.resize(raw.size() - 7);
    raw[2] = raw.size();
    check(parseDescriptors(raw.data(), raw.size(), 1).empty(), "accepted async profile without explicit feedback");

    const Bytes clock{1, 0, 0x44, 0xac, 0, 0, 0x80, 0xbb, 0, 0, 4, 0, 0, 0};
    const auto ranges = parseClockRanges(clock.data(), clock.size());
    check(ranges.size() == 1 && ranges[0].contains(44100) && !ranges[0].contains(44101),
          "clock range resolution was lost");
    check(parseClockRanges(clock.data(), clock.size() - 1).empty(), "accepted truncated clock range");
}

void fuzzDescriptors() {
    std::mt19937 random(0xbde32471);
    const auto uac1 = descriptors(false, true);
    const auto uac2 = descriptors(true, true);
    for (unsigned index = 0; index < 60000; ++index) {
        auto bytes = (index & 1) == 1 ? uac1 : uac2;
        if (index % 7 == 0) bytes.resize(random() % 256);
        for (unsigned mutation = 0; mutation < 1 + index % 8 && !bytes.empty(); ++mutation) {
            bytes[random() % bytes.size()] = static_cast<uint8_t>(random());
        }
        for (const auto& candidate : parseDescriptors(bytes.data(), bytes.size(), 1)) {
            check(candidate.data.address != 0, "parser emitted a profile without an endpoint");
            check(candidate.channels > 0 && candidate.channels <= 8, "parser emitted invalid channels");
            check(candidate.significantBits <= 8 * candidate.subslotBytes, "parser emitted invalid frame width");
        }
        parseClockRanges(bytes.data(), bytes.size());
    }
}

void testPcmAndRateChanges() {
    VirtualDac dac;
    dac.timebase = 8000;
    dac.requiredWidth = 4;
    for (const unsigned rate : {44100, 48000, 384000}) {
        auto candidate = profile(true, true);
        PcmStream stream(dac, candidate, rate, 3, true);
        const size_t frames = rate / 3;
        const auto initial = dac.observedSamples;
        Bytes pcm(frames * 6);
        for (size_t sample = 0; sample < frames * 2; ++sample) {
            const auto value = (dac.expectedSample >> 8) + sample;
            pcm[sample * 3] = value & 0xff;
            pcm[sample * 3 + 1] = (value >> 8) & 0xff;
            pcm[sample * 3 + 2] = (value >> 16) & 0xff;
        }
        stream.start();
        stream.play(true);
        writeAll(stream, pcm);
        stream.drain();
        await([&] { return stream.stats().ended; });
        stream.close();
        const auto stats = stream.stats();
        check(stats.pcmVerified && stats.completedFrames == frames, "failed PCM verification or drain");
        check(dac.observedSamples - initial == frames * 2, "missed samples during rate change");
        check(dac.released(), "native teardown left transfers pending");
    }
    check(dac.configureCount == 3 && dac.cancelCount == 3, "incorrect lifecycle during rate changes");
}

void testPausedFeedback() {
    VirtualDac dac;
    dac.timebase = 1000;
    PcmStream stream(dac, profile(false, true, 16, 2), 48000, 2, false);
    stream.start();
    Bytes pcm(4800 * 4, 3);
    writeAll(stream, pcm);
    std::this_thread::sleep_for(600ms);
    check(stream.stats().completedPackets == 0 && stream.stats().error == 0,
          "paused async DAC transferred data or timed out awaiting feedback");
    stream.play(true);
    stream.drain();
    await([&] { return stream.stats().ended; });
    check(stream.stats().completedFrames == 4800, "paused async DAC could not resume");
    stream.requestStop();
    await([&] { return stream.finished(); });
    stream.close();
    check(dac.released(), "async shutdown retained transfers");
}

void testPaddingAndPause() {
    VirtualDac dac;
    PcmStream stream(dac, profile(false, false, 16, 2), 48000, 2, false);
    check(stream.setPadding(45), "refused supported encoder padding");
    stream.start();
    Bytes pcm(700 * 4, 3);
    writeAll(stream, pcm);
    std::this_thread::sleep_for(15ms);
    check(stream.stats().completedFrames == 0, "transferred media while paused");
    check(stream.setPadding(30), "could not reconfigure gapless trimming");
    writeAll(stream, pcm);
    stream.play(true);
    stream.drain();
    await([&] { return stream.stats().ended; });
    check(stream.stats().completedFrames == 1400 - 45 - 30, "encoder padding was played");
    check(stream.stats().pcmVerified && stream.stats().error == 0, "trimmed stream failed the integrity audit");
    stream.close();
    check(dac.released(), "paused stream retained pending transfers");
}

void testFailure(int expected, bool startup = false, bool feedback = false, bool detach = false) {
    VirtualDac dac;
    dac.timebase = 1000;
    dac.configurationError = startup ? expected : 0;
    dac.stalled = !startup && !feedback && !detach && expected == -ETIMEDOUT;
    dac.starveFeedback = feedback;
    if (!dac.stalled && !startup && !feedback && !detach) dac.transferError = expected;
    PcmStream stream(dac, profile(false, feedback, 16, 2), 48000, 2, false);
    stream.start();
    if (!startup) {
        Bytes pcm(4800 * 4, 1);
        writeAll(stream, pcm);
        stream.play(true);
        if (detach) {
            await([&] { return stream.stats().completedPackets > 0; });
            dac.disconnected = true;
        }
    }
    await([&] { return stream.stats().error != 0; });
    check(stream.stats().error == expected, "native error was not propagated");
    if (expected == -ETIMEDOUT) check(stream.stats().timeouts == 1, "timeout was not registered");
    if (feedback) check(stream.stats().rejectedFeedback > 0, "invalid feedback was not rejected");
    stream.close();
    check(dac.released() && dac.cancelCount == 1, "native error leaked transfers");
}

void testConcurrentLongPlayback() {
    VirtualDac dac;
    PcmStream stream(dac, profile(false, false, 16, 2), 48000, 2, false);
    stream.start();
    stream.play(true);
    Bytes pcm(4800 * 4, 9);
    std::atomic<bool> finished{false};
    std::thread observer([&] {
        uint64_t last = 0;
        while (!finished) {
            const auto stats = stream.stats();
            check(stats.completedFrames >= last, "position raced backwards");
            check(stats.bufferedFrames <= 8000, "buffer exceeded its bound");
            last = stats.completedFrames;
            std::this_thread::yield();
        }
    });
    for (unsigned block = 0; block < 3000; ++block) writeAll(stream, pcm);
    check(stream.stats().pcmVerified, "continuous playback was never audited");
    stream.drain();
    await([&] { return stream.stats().ended; });
    finished = true;
    observer.join();
    stream.close();
    check(stream.stats().completedFrames == 14400000, "lost frames during five virtual minutes");
    check(dac.released(), "long stream retained pending transfers");
}

void testPcmDigest() {
    const Bytes pcm{1, 2, 3, 4, 5, 6, 7, 8};
    const auto whole = pcmDigest(pcm.data(), pcm.size(), 10);
    check(whole == pcmDigest(pcm.data(), 3, 10) + pcmDigest(pcm.data() + 3, 5, 13),
          "PCM digest is not additive across writes");
    auto swapped = pcm;
    std::swap(swapped[2], swapped[3]);
    check(pcmDigest(swapped.data(), swapped.size(), 10) != whole, "PCM digest ignored sample order");
    auto flipped = pcm;
    flipped[5] ^= 1;
    check(pcmDigest(flipped.data(), flipped.size(), 10) != whole, "PCM digest ignored a bit error");
    check(pcmDigest(pcm.data(), pcm.size(), 11) != whole, "PCM digest ignored stream position");
}

void testFeedbackFormatDetection() {
    VirtualDac dac;
    dac.timebase = 8000;
    dac.feedbackFormatShift = 14;
    PcmStream stream(dac, profile(true, true), 48000, 3, true);
    stream.start();
    stream.play(true);
    writeAll(stream, Bytes(4800 * 6, 5));
    stream.drain();
    await([&] { return stream.stats().ended || stream.stats().error != 0; });
    const auto stats = stream.stats();
    check(stats.error == 0 && stats.completedFrames == 4800, "10.14 feedback on high speed was not detected");
    stream.close();
    check(dac.released(), "feedback detection retained transfers");
}

}

int main() {
    testPcmDigest();
    testFeedbackFormatDetection();
    testDescriptors();
    fuzzDescriptors();
    testPcmAndRateChanges();
    testPausedFeedback();
    testPaddingAndPause();
    testFailure(-EACCES, true);
    testFailure(-EINVAL, true);
    testFailure(-EIO);
    testFailure(-ENODEV, false, false, true);
    testFailure(-ETIMEDOUT);
    testFailure(-ETIMEDOUT, false, true);
    testConcurrentLongPlayback();
    std::cout << "Virtual DAC tests passed\n";
}
