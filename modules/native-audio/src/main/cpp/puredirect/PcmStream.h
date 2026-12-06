#pragma once

#include "UsbAudioDescriptors.h"

#include <array>
#include <atomic>
#include <chrono>
#include <condition_variable>
#include <mutex>
#include <thread>

namespace puredirect {

constexpr size_t kDataTransfers = 6;
constexpr size_t kPacketsPerTransfer = 8;
constexpr size_t kFeedbackTransfer = kDataTransfers;
constexpr size_t kTransferCount = kDataTransfers + 1;

struct IsoTransfer {
    uint8_t endpoint = 0;
    size_t packetCount = 0;
    std::array<unsigned, kPacketsPerTransfer> lengths{};
    std::array<unsigned, kPacketsPerTransfer> actual{};
    std::array<int, kPacketsPerTransfer> status{};
    std::vector<uint8_t> bytes;
    int statusCode = 0;
};

class IsoTransport {
public:
    virtual ~IsoTransport() = default;
    virtual int configure(const StreamProfile& profile, uint32_t rate) = 0;
    virtual int submit(size_t slot, IsoTransfer& transfer) = 0;
    virtual int reap(std::chrono::milliseconds timeout) = 0;
    virtual void cancel() = 0;
};

uint64_t pcmDigest(const uint8_t* bytes, size_t count, uint64_t firstIndex);

struct StreamStats {
    uint64_t completedFrames = 0;
    uint64_t completedPackets = 0;
    uint64_t underruns = 0;
    uint64_t timeouts = 0;
    uint64_t rejectedFeedback = 0;
    size_t bufferedFrames = 0;
    size_t targetFrames = 0;
    int error = 0;
    bool configured = false;
    bool feedbackLocked = false;
    bool pcmVerified = false;
    bool ended = false;
};

class PcmStream {
public:
    PcmStream(IsoTransport& transport, StreamProfile profile, uint32_t rate, uint8_t sourceBytes,
              bool highSpeed);
    ~PcmStream();

    PcmStream(const PcmStream&) = delete;
    PcmStream& operator=(const PcmStream&) = delete;

    void start();
    int write(const uint8_t* bytes, size_t count);
    void play(bool playing);
    bool setPadding(size_t frames);
    void drain();
    StreamStats stats() const;
    void requestStop();
    bool finished() const { return finished_.load(); }
    void close();

private:
    using TimePoint = std::chrono::steady_clock::time_point;

    void run();
    bool isRunning() const;
    bool updateSubmitState(TimePoint now, bool submittedWhilePlaying);
    bool submitTransfers(TimePoint now, TimePoint& lastData);
    bool reapTransfer(TimePoint now, TimePoint& lastData);
    void waitForWork();
    bool queueData(size_t index);
    bool fillTransfer(size_t index);
    size_t advancePacketPhase();
    size_t framesToCopy(size_t frames);
    bool stopWithError(int error);
    bool queueFeedback();
    bool complete(size_t index);
    void updateFeedback(const IsoTransfer& transfer);
    bool fillPacket(uint8_t* target, size_t frames, size_t& copiedFrames);
    bool copyFrames(const uint8_t* source, uint8_t* target, size_t frames);
    uint64_t ringDigest(size_t firstFrame, size_t frames, uint64_t firstIndex) const;
    bool auditIntegrity();
    bool acceptFeedback(uint64_t rate) const;
    void fail(int error);
    void discardPadding();
    size_t availableFrames() const;

    IsoTransport& transport_;
    const StreamProfile profile_;
    const uint32_t rate_;
    const bool highSpeed_;
    const uint8_t sourceBytes_;
    const bool needsFeedback_;
    const size_t sourceFrameBytes_;
    const size_t targetFrameBytes_;
    const size_t capacityFrames_;
    const size_t packetsPerTransfer_;
    const uint32_t intervals_;
    const uint32_t timebase_;
    const uint64_t nominalRate_;
    uint64_t feedbackRate_;
    int feedbackShift_;
    uint64_t phase_ = 0;
    const size_t auditTransfers_;
    size_t auditCountdown_;
    bool integrityAudited_ = false;
    std::chrono::steady_clock::time_point lastFeedback_{};
    std::array<IsoTransfer, kTransferCount> transfers_;
    std::array<bool, kTransferCount> pending_{};
    std::array<std::array<size_t, kPacketsPerTransfer>, kDataTransfers> queuedFrames_{};
    size_t pendingData_ = 0;
    bool started_ = false;
    bool rebuffering_ = true;

    mutable std::mutex mutex_;
    std::condition_variable work_;
    std::vector<uint8_t> ring_;
    size_t readFrame_ = 0;
    size_t writeFrame_ = 0;
    size_t paddingFrames_ = 0;
    uint64_t writtenBytes_ = 0;
    uint64_t readBytes_ = 0;
    uint64_t writeDigest_ = 0;
    uint64_t readDigest_ = 0;
    StreamStats stats_;
    bool running_ = true;
    bool playing_ = false;
    bool draining_ = false;
    std::atomic<bool> finished_{false};
    std::thread worker_;
};

}  // namespace puredirect
