#pragma once

#include "PcmStream.h"

#include <memory>
#include <optional>

namespace puredirect {

struct VolumeRange {
    int16_t minimum;
    int16_t maximum;
    uint16_t resolution;
};

class UsbFsDevice final : public IsoTransport {
public:
    explicit UsbFsDevice(int androidDescriptor);
    ~UsbFsDevice() override;

    UsbFsDevice(const UsbFsDevice&) = delete;
    UsbFsDevice& operator=(const UsbFsDevice&) = delete;

    int discover(const uint8_t* descriptors, size_t size);
    const std::vector<StreamProfile>& profiles() const { return profiles_; }
    bool highSpeed() const { return highSpeed_; }

    int configure(const StreamProfile& profile, uint32_t rate) override;
    int submit(size_t slot, IsoTransfer& transfer) override;
    int reap(std::chrono::milliseconds timeout) override;
    void cancel() override;

    std::optional<VolumeRange> volumeRange(const StreamProfile& profile);
    int readVolume(const StreamProfile& profile);
    int setVolume(const StreamProfile& profile, int16_t decibels256);

private:
    struct Request;

    int control(uint8_t type, uint8_t request, uint16_t value, uint16_t index,
                uint8_t* bytes, uint16_t size) const;
    int claim(uint8_t interface);
    void release(uint8_t interface);
    int alternate(uint8_t interface, uint8_t setting) const;
    int readConfiguration(uint8_t& configuration);
    std::vector<RateRange> readClockRanges(const StreamProfile& profile) const;
    std::vector<RateRange> readClockRates(const StreamProfile& profile);
    void resolveClockRates();
    int awaitValidClock(uint16_t index) const;
    int writeRate(uint8_t type, uint16_t index, uint32_t rate, uint16_t size) const;
    int verifyRate(uint8_t type, uint8_t request, uint16_t index, uint32_t rate, uint16_t size) const;
    int setEndpointRate(const StreamProfile& profile, uint32_t rate) const;
    int setClockRate(const StreamProfile& profile, uint32_t rate) const;
    int setRate(const StreamProfile& profile, uint32_t rate);
    void closeDescriptor();
    int volumeControl(const StreamProfile& profile, bool reading, uint8_t request,
                      uint8_t* bytes, uint16_t size);

    int descriptor_;
    const int openError_;
    bool highSpeed_ = false;
    bool streamClaimed_ = false;
    bool controlClaimed_ = false;
    uint8_t controlInterface_ = 0;
    std::mutex controlMutex_;
    uint8_t streamInterface_ = 0;
    std::array<bool, 256> detached_{};
    std::vector<StreamProfile> profiles_;
    std::array<std::unique_ptr<Request>, kTransferCount> requests_;
};

}  // namespace puredirect
