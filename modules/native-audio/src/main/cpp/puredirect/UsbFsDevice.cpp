#include "UsbFsDevice.h"

#include <algorithm>
#include <cerrno>
#include <cstdlib>
#include <cstring>
#include <fcntl.h>
#include <linux/usbdevice_fs.h>
#include <poll.h>
#include <sys/ioctl.h>
#include <unistd.h>

namespace puredirect {
namespace {

using namespace std::chrono_literals;
constexpr unsigned kControlTimeoutMs = 180;
constexpr uint8_t kCurrent = 1;
constexpr uint8_t kRange = 2;
constexpr uint8_t kUac1GetCurrent = 0x81;
constexpr uint8_t kGetConfiguration = 8;
constexpr uint8_t kReadInterface = 0xa1;
constexpr uint8_t kWriteInterface = 0x21;
constexpr uint8_t kReadEndpoint = 0xa2;
constexpr uint8_t kWriteEndpoint = 0x22;
constexpr uint16_t kFrequencyControl = 0x0100;
constexpr uint16_t kClockValidityControl = 0x0200;
constexpr uint16_t kMasterVolumeControl = 0x0200;

uint16_t clockIndex(const StreamProfile& profile) {
    return static_cast<uint16_t>((profile.clockSource << 8) | profile.controlInterface);
}

void writeLittleEndian(uint32_t value, uint8_t* bytes, size_t size) {
    for (size_t byte = 0; byte < size; ++byte) bytes[byte] = (value >> (byte * 8)) & 0xff;
}

}

struct UsbFsDevice::Request {
    struct Free {
        void operator()(usbdevfs_urb* pointer) const { std::free(pointer); }
    };

    std::unique_ptr<usbdevfs_urb, Free> urb{
        static_cast<usbdevfs_urb*>(std::calloc(
            1, sizeof(usbdevfs_urb) + kPacketsPerTransfer * sizeof(usbdevfs_iso_packet_desc)))};
    IsoTransfer* transfer = nullptr;
};

UsbFsDevice::UsbFsDevice(int androidDescriptor)
    : descriptor_(fcntl(androidDescriptor, F_DUPFD_CLOEXEC, 0)),
      openError_(descriptor_ < 0 ? -errno : 0) {}

UsbFsDevice::~UsbFsDevice() {
    cancel();
    closeDescriptor();
}

void UsbFsDevice::closeDescriptor() {
    if (descriptor_ >= 0) close(descriptor_);
    descriptor_ = -1;
}

int UsbFsDevice::control(uint8_t type, uint8_t request, uint16_t value, uint16_t index,
                         uint8_t* bytes, uint16_t size) const {
    usbdevfs_ctrltransfer transfer{type, request, value, index, size, kControlTimeoutMs, bytes};
    const int result = ioctl(descriptor_, USBDEVFS_CONTROL, &transfer);
    return result < 0 ? -errno : result;
}

int UsbFsDevice::readConfiguration(uint8_t& configuration) {
    if (openError_ != 0) return openError_;
    const int speed = ioctl(descriptor_, USBDEVFS_GET_SPEED);
    if (speed < 0) return -errno;
    constexpr int kUsbSpeedFull = 2;
    constexpr int kUsbSpeedHigh = 3;
    if (speed != kUsbSpeedFull && speed != kUsbSpeedHigh) return -ENOTSUP;
    highSpeed_ = speed == kUsbSpeedHigh;
    const int read = control(0x80, kGetConfiguration, 0, 0, &configuration, 1);
    if (read != 1) return read < 0 ? read : -EPROTO;
    return 0;
}

std::vector<RateRange> UsbFsDevice::readClockRanges(const StreamProfile& profile) const {
    std::array<uint8_t, 2 + 64 * 12> ranges{};
    const int header = control(kReadInterface, kRange, kFrequencyControl, clockIndex(profile),
                               ranges.data(), 2);
    const size_t count = header == 2 ? readLittleEndian(ranges.data(), 2) : 64;
    if (count == 0 || count > 64) return {};
    const auto requested = static_cast<uint16_t>(2 + count * 12);
    const int length = control(kReadInterface, kRange, kFrequencyControl, clockIndex(profile),
                               ranges.data(), requested);
    if (length <= 0) return {};
    return parseClockRanges(ranges.data(), static_cast<size_t>(length));
}

std::vector<RateRange> UsbFsDevice::readClockRates(const StreamProfile& profile) {
    if (claim(profile.controlInterface) < 0) return {};
    auto rates = readClockRanges(profile);
    if (rates.empty() || (profile.clockControls & 3) != 3) {
        rates.clear();
        uint8_t current[4]{};
        const int readCurrent = control(kReadInterface, kCurrent, kFrequencyControl,
                                        clockIndex(profile), current, sizeof(current));
        const auto rate = readLittleEndian(current, sizeof(current));
        if (readCurrent == sizeof(current) && rate > 0 && rate <= 1536000) {
            rates.push_back({rate, rate, 0});
        }
    }
    release(profile.controlInterface);
    return rates;
}

void UsbFsDevice::resolveClockRates() {
    std::vector<std::pair<uint16_t, std::vector<RateRange>>> clocks;
    for (auto& profile : profiles_) {
        if (profile.audioClass != AudioClass::Uac2) continue;
        const auto clock = clockIndex(profile);
        const auto existing = std::find_if(clocks.begin(), clocks.end(), [clock](const auto& entry) {
            return entry.first == clock;
        });
        if (existing != clocks.end()) {
            profile.rates = existing->second;
            continue;
        }
        if (clocks.size() >= 16) continue;
        profile.rates = readClockRates(profile);
        clocks.emplace_back(clock, profile.rates);
    }
}

int UsbFsDevice::discover(const uint8_t* descriptors, size_t size) {
    uint8_t configuration = 0;
    const int configured = readConfiguration(configuration);
    if (configured < 0) return configured;
    profiles_ = parseDescriptors(descriptors, size, configuration);
    resolveClockRates();
    profiles_.erase(std::remove_if(profiles_.begin(), profiles_.end(), [this](const auto& profile) {
        const auto capacity = profile.data.capacity(highSpeed_);
        const bool feedback = profile.synchronization == Synchronization::Asynchronous;
        return profile.rates.empty() || capacity == 0 ||
               (feedback && profile.feedback.capacity(highSpeed_) < 3u);
    }), profiles_.end());
    return profiles_.empty() ? -ENOTSUP : 0;
}

int UsbFsDevice::claim(uint8_t interface) {
    unsigned number = interface;
    if (ioctl(descriptor_, USBDEVFS_CLAIMINTERFACE, &number) == 0) return 0;
    if (errno != EBUSY) return -errno;
    usbdevfs_disconnect_claim claim{};
    claim.interface = interface;
    claim.flags = USBDEVFS_DISCONNECT_CLAIM_IF_DRIVER;
    constexpr char kAudioDriver[] = "snd-usb-audio";
    std::memcpy(claim.driver, kAudioDriver, sizeof(kAudioDriver));
    if (ioctl(descriptor_, USBDEVFS_DISCONNECT_CLAIM, &claim) != 0) return -errno;
    detached_[interface] = true;
    return 0;
}

void UsbFsDevice::release(uint8_t interface) {
    unsigned number = interface;
    ioctl(descriptor_, USBDEVFS_RELEASEINTERFACE, &number);
    if (detached_[interface]) {
        usbdevfs_ioctl request{interface, USBDEVFS_CONNECT, nullptr};
        ioctl(descriptor_, USBDEVFS_IOCTL, &request);
        detached_[interface] = false;
    }
}

int UsbFsDevice::alternate(uint8_t interface, uint8_t setting) const {
    usbdevfs_setinterface alternateSetting{interface, setting};
    return ioctl(descriptor_, USBDEVFS_SETINTERFACE, &alternateSetting) < 0 ? -errno : 0;
}

int UsbFsDevice::awaitValidClock(uint16_t index) const {
    const auto deadline = std::chrono::steady_clock::now() + 200ms;
    while (true) {
        uint8_t valid = 0;
        const int read = control(kReadInterface, kCurrent, kClockValidityControl, index, &valid, 1);
        if (read != 1) return read < 0 ? read : -EPROTO;
        if (valid == 1) return 0;
        if (std::chrono::steady_clock::now() >= deadline) return -ETIMEDOUT;
        std::this_thread::sleep_for(10ms);
    }
}

int UsbFsDevice::writeRate(uint8_t type, uint16_t index, uint32_t rate, uint16_t size) const {
    uint8_t bytes[4]{};
    writeLittleEndian(rate, bytes, size);
    const int written = control(type, kCurrent, kFrequencyControl, index, bytes, size);
    if (written == size) return 0;
    return written < 0 ? written : -EPROTO;
}

int UsbFsDevice::verifyRate(uint8_t type, uint8_t request, uint16_t index, uint32_t rate, uint16_t size) const {
    uint8_t bytes[4]{};
    const int read = control(type, request, kFrequencyControl, index, bytes, size);
    if (read == size && readLittleEndian(bytes, size) == rate) return 0;
    return read < 0 ? read : -EPROTO;
}

int UsbFsDevice::setEndpointRate(const StreamProfile& profile, uint32_t rate) const {
    const uint16_t index = profile.data.address;
    const int written = writeRate(kWriteEndpoint, index, rate, 3);
    if (written < 0) return written;
    return verifyRate(kReadEndpoint, kUac1GetCurrent, index, rate, 3);
}

int UsbFsDevice::setClockRate(const StreamProfile& profile, uint32_t rate) const {
    const uint16_t index = clockIndex(profile);
    if ((profile.clockControls & 3) == 3) {
        const int written = writeRate(kWriteInterface, index, rate, 4);
        if (written < 0) return written;
    }
    const int verified = verifyRate(kReadInterface, kCurrent, index, rate, 4);
    if (verified < 0) return verified;
    return (profile.clockControls & 4) != 0 ? awaitValidClock(index) : 0;
}

int UsbFsDevice::setRate(const StreamProfile& profile, uint32_t rate) {
    if (profile.audioClass == AudioClass::Uac2) return setClockRate(profile, rate);
    return profile.endpointRateControl ? setEndpointRate(profile, rate) : 0;
}

int UsbFsDevice::configure(const StreamProfile& profile, uint32_t rate) {
    if (descriptor_ < 0 || streamClaimed_) return -EBUSY;
    std::lock_guard lock(controlMutex_);
    if (profile.audioClass == AudioClass::Uac2 || profile.volumeUnit != 0) {
        const int control = claim(profile.controlInterface);
        if (control < 0) return control;
        controlClaimed_ = true;
        controlInterface_ = profile.controlInterface;
    }
    int result = claim(profile.streamInterface);
    if (result < 0) return result;
    streamClaimed_ = true;
    streamInterface_ = profile.streamInterface;
    if ((result = alternate(streamInterface_, 0)) < 0) return result;
    if (profile.audioClass == AudioClass::Uac2 && (result = setRate(profile, rate)) < 0) return result;
    if ((result = alternate(streamInterface_, profile.alternate)) < 0) return result;
    if (profile.audioClass == AudioClass::Uac1 && (result = setRate(profile, rate)) < 0) return result;
    return 0;
}

int UsbFsDevice::submit(size_t slot, IsoTransfer& transfer) {
    if (slot >= requests_.size() || transfer.packetCount == 0 ||
        transfer.packetCount > kPacketsPerTransfer) return -EINVAL;
    auto& request = requests_[slot];
    if (!request) request = std::make_unique<Request>();
    auto* urb = request->urb.get();
    if (urb == nullptr) return -ENOMEM;
    if (request->transfer != nullptr) return -EBUSY;
    size_t size = 0;
    for (size_t packet = 0; packet < transfer.packetCount; ++packet) {
        size += transfer.lengths[packet];
        urb->iso_frame_desc[packet] = {transfer.lengths[packet], 0, 0};
    }
    if (size > transfer.bytes.size()) return -EINVAL;
    urb->type = USBDEVFS_URB_TYPE_ISO;
    urb->endpoint = transfer.endpoint;
    urb->flags = USBDEVFS_URB_ISO_ASAP;
    urb->buffer = transfer.bytes.data();
    urb->buffer_length = static_cast<int>(size);
    urb->number_of_packets = static_cast<int>(transfer.packetCount);
    if (ioctl(descriptor_, USBDEVFS_SUBMITURB, urb) < 0) return -errno;
    request->transfer = &transfer;
    return 0;
}

int UsbFsDevice::reap(std::chrono::milliseconds timeout) {
    pollfd event{descriptor_, POLLOUT, 0};
    const int ready = poll(&event, 1, static_cast<int>(timeout.count()));
    if (ready <= 0) return ready == 0 ? -EAGAIN : -errno;
    usbdevfs_urb* completed = nullptr;
    if (ioctl(descriptor_, USBDEVFS_REAPURBNDELAY, &completed) < 0) return -errno;
    for (size_t slot = 0; slot < requests_.size(); ++slot) {
        const auto& request = requests_[slot];
        if (!request || request->urb.get() != completed || request->transfer == nullptr) continue;
        auto& transfer = *request->transfer;
        transfer.statusCode = completed->status;
        for (size_t packet = 0; packet < transfer.packetCount; ++packet) {
            transfer.actual[packet] = completed->iso_frame_desc[packet].actual_length;
            transfer.status[packet] = static_cast<int>(completed->iso_frame_desc[packet].status);
        }
        request->transfer = nullptr;
        return static_cast<int>(slot);
    }
    return -EPROTO;
}

void UsbFsDevice::cancel() {
    std::lock_guard lock(controlMutex_);
    if (descriptor_ < 0) return;
    size_t pending = 0;
    for (const auto& request : requests_) {
        if (!request || request->transfer == nullptr) continue;
        ioctl(descriptor_, USBDEVFS_DISCARDURB, request->urb.get());
        ++pending;
    }
    const auto deadline = std::chrono::steady_clock::now() + 150ms;
    while (pending != 0 && std::chrono::steady_clock::now() < deadline) {
        const int result = reap(8ms);
        if (result >= 0) --pending;
        else if (result != -EAGAIN && result != -EINTR) break;
    }
    if (streamClaimed_) {
        if (pending == 0) alternate(streamInterface_, 0);
        release(streamInterface_);
        streamClaimed_ = false;
    }
    if (controlClaimed_) release(controlInterface_);
    controlClaimed_ = false;
    if (pending != 0) closeDescriptor();
    for (auto& request : requests_) request.reset();
}

int UsbFsDevice::volumeControl(const StreamProfile& profile, bool reading, uint8_t request,
                               uint8_t* bytes, uint16_t size) {
    if (profile.volumeUnit == 0 || !controlClaimed_ || !streamClaimed_) return -ENOTSUP;
    const uint16_t index = (profile.volumeUnit << 8) | profile.controlInterface;
    return control(reading ? kReadInterface : kWriteInterface, request, kMasterVolumeControl,
                   index, bytes, size);
}

std::optional<VolumeRange> UsbFsDevice::volumeRange(const StreamProfile& profile) {
    std::lock_guard lock(controlMutex_);
    if (profile.audioClass == AudioClass::Uac2) {
        uint8_t range[8]{};
        if (volumeControl(profile, true, kRange, range, sizeof(range)) != sizeof(range) ||
            readLittleEndian(range, 2) != 1) return std::nullopt;
        const VolumeRange result{static_cast<int16_t>(readLittleEndian(range + 2, 2)),
                                 static_cast<int16_t>(readLittleEndian(range + 4, 2)),
                                 static_cast<uint16_t>(readLittleEndian(range + 6, 2))};
        return result.minimum < result.maximum && result.resolution > 0
            ? std::optional{result} : std::nullopt;
    }
    uint8_t bytes[2]{};
    std::array<int, 3> values{};
    for (size_t index = 0; index < values.size(); ++index) {
        if (volumeControl(profile, true, 0x82 + index, bytes, sizeof(bytes)) != sizeof(bytes)) {
            return std::nullopt;
        }
        values[index] = static_cast<int>(readLittleEndian(bytes, 2));
    }
    const VolumeRange result{static_cast<int16_t>(values[0]), static_cast<int16_t>(values[1]),
                             static_cast<uint16_t>(values[2])};
    return result.minimum < result.maximum && result.resolution > 0
        ? std::optional{result} : std::nullopt;
}

int UsbFsDevice::readVolume(const StreamProfile& profile) {
    std::lock_guard lock(controlMutex_);
    uint8_t value[2]{};
    const int result = volumeControl(profile, true,
        profile.audioClass == AudioClass::Uac2 ? kCurrent : kUac1GetCurrent, value, sizeof(value));
    return result == sizeof(value) ? static_cast<int16_t>(readLittleEndian(value, 2)) : INT32_MIN;
}

int UsbFsDevice::setVolume(const StreamProfile& profile, int16_t decibels256) {
    std::lock_guard lock(controlMutex_);
    uint8_t value[2]{};
    writeLittleEndian(static_cast<uint16_t>(decibels256), value, sizeof(value));
    const auto result = volumeControl(profile, false, kCurrent, value, sizeof(value));
    return result == sizeof(value) ? 0 : (result < 0 ? result : -EPROTO);
}

}  // namespace puredirect
