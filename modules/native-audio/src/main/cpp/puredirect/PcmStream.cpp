#include "PcmStream.h"

#include <algorithm>
#include <cerrno>
#include <cstring>
#include <utility>

namespace puredirect {
namespace {

using namespace std::chrono_literals;
constexpr uint64_t kRateUnit = 1u << 16;
constexpr auto kTransferTimeout = 500ms;
constexpr auto kFeedbackTimeout = 500ms;
constexpr int kMinimumFeedbackShift = -4;
constexpr int kMaximumFeedbackShift = 4;

uint64_t shiftFeedback(uint64_t value, int shift) {
    return shift >= 0 ? value << shift : value >> -shift;
}

}

uint64_t pcmDigest(const uint8_t* bytes, size_t count, uint64_t firstIndex) {
    uint64_t digest = 0;
    for (size_t offset = 0; offset < count; ++offset) {
        uint64_t weight = (firstIndex + offset) * 0x9e3779b97f4a7c15ull;
        weight ^= weight >> 31;
        digest += (static_cast<uint64_t>(bytes[offset]) + 1) * (weight | 1);
    }
    return digest;
}

PcmStream::PcmStream(IsoTransport& transport, StreamProfile profile, uint32_t rate,
                     uint8_t sourceBytes, bool highSpeed)
    : transport_(transport), profile_(std::move(profile)), rate_(rate), highSpeed_(highSpeed),
      sourceBytes_(sourceBytes),
      needsFeedback_(profile_.synchronization == Synchronization::Asynchronous),
      sourceFrameBytes_(profile_.channels * sourceBytes_),
      targetFrameBytes_(profile_.channels * profile_.subslotBytes),
      capacityFrames_(std::max(32u, rate / 6)),
      packetsPerTransfer_(highSpeed && profile_.data.interval <= 2 ? kPacketsPerTransfer : 2),
      intervals_(1u << (profile_.data.interval - 1)),
      timebase_(highSpeed ? 8000 : 1000),
      nominalRate_(static_cast<uint64_t>(rate) * kRateUnit / timebase_),
      feedbackRate_(nominalRate_), feedbackShift_(highSpeed ? 0 : 2),
      auditTransfers_(std::max<size_t>(1, timebase_ / intervals_ / packetsPerTransfer_)),
      auditCountdown_(auditTransfers_), ring_(capacityFrames_ * sourceFrameBytes_) {
    stats_.targetFrames = std::max<size_t>(1, rate / 40);
    for (size_t index = 0; index < kDataTransfers; ++index) {
        transfers_[index].endpoint = profile_.data.address;
        transfers_[index].bytes.resize(packetsPerTransfer_ * profile_.data.capacity(highSpeed_));
    }
    if (needsFeedback_) {
        auto& feedback = transfers_[kFeedbackTransfer];
        feedback.endpoint = profile_.feedback.address;
        feedback.packetCount = 1;
        feedback.lengths[0] = std::min(4u, profile_.feedback.capacity(highSpeed_));
        feedback.bytes.resize(feedback.lengths[0]);
    }
}

PcmStream::~PcmStream() { close(); }

void PcmStream::start() {
    worker_ = std::thread([this] {
        try {
            run();
        } catch (...) {
            fail(-ENOMEM);
            transport_.cancel();
        }
        finished_.store(true);
    });
}

int PcmStream::write(const uint8_t* bytes, size_t count) {
    std::lock_guard lock(mutex_);
    if (stats_.error != 0) return stats_.error;
    if (!running_ || draining_) return -EPIPE;
    if (count % sourceFrameBytes_ != 0 || (count != 0 && bytes == nullptr)) return -EINVAL;
    const auto frames = std::min(count / sourceFrameBytes_, capacityFrames_ - stats_.bufferedFrames);
    if (frames == 0) return 0;
    writeDigest_ += pcmDigest(bytes, frames * sourceFrameBytes_, writtenBytes_);
    writtenBytes_ += frames * sourceFrameBytes_;
    const auto contiguous = std::min(frames, capacityFrames_ - writeFrame_);
    std::memcpy(ring_.data() + writeFrame_ * sourceFrameBytes_, bytes, contiguous * sourceFrameBytes_);
    if (contiguous < frames) {
        std::memcpy(ring_.data(), bytes + contiguous * sourceFrameBytes_,
                    (frames - contiguous) * sourceFrameBytes_);
    }
    writeFrame_ = (writeFrame_ + frames) % capacityFrames_;
    stats_.bufferedFrames += frames;
    work_.notify_one();
    return static_cast<int>(frames * sourceFrameBytes_);
}

void PcmStream::play(bool playing) {
    std::lock_guard lock(mutex_);
    playing_ = playing;
    work_.notify_one();
}

bool PcmStream::setPadding(size_t frames) {
    std::lock_guard lock(mutex_);
    if (frames >= capacityFrames_ / 2 || draining_) return false;
    discardPadding();
    paddingFrames_ = frames;
    return true;
}

size_t PcmStream::availableFrames() const {
    return stats_.bufferedFrames - std::min(paddingFrames_, stats_.bufferedFrames);
}

void PcmStream::discardPadding() {
    const auto discarded = std::min(paddingFrames_, stats_.bufferedFrames);
    const auto discardedBytes = discarded * sourceFrameBytes_;
    writeFrame_ = (writeFrame_ + capacityFrames_ - discarded) % capacityFrames_;
    writeDigest_ -= ringDigest(writeFrame_, discarded, writtenBytes_ - discardedBytes);
    writtenBytes_ -= discardedBytes;
    stats_.bufferedFrames -= discarded;
    paddingFrames_ = 0;
}

uint64_t PcmStream::ringDigest(size_t firstFrame, size_t frames, uint64_t firstIndex) const {
    const auto contiguous = std::min(frames, capacityFrames_ - firstFrame);
    uint64_t digest = pcmDigest(ring_.data() + firstFrame * sourceFrameBytes_,
                                contiguous * sourceFrameBytes_, firstIndex);
    if (contiguous < frames) {
        digest += pcmDigest(ring_.data(), (frames - contiguous) * sourceFrameBytes_,
                            firstIndex + contiguous * sourceFrameBytes_);
    }
    return digest;
}

bool PcmStream::auditIntegrity() {
    auditCountdown_ = auditTransfers_;
    const uint64_t pendingBytes = static_cast<uint64_t>(stats_.bufferedFrames) * sourceFrameBytes_;
    if (writtenBytes_ - readBytes_ != pendingBytes ||
        writeDigest_ - readDigest_ != ringDigest(readFrame_, stats_.bufferedFrames, readBytes_)) {
        return false;
    }
    integrityAudited_ = readBytes_ != 0;
    if (integrityAudited_ && stats_.completedFrames != 0) stats_.pcmVerified = true;
    return true;
}

void PcmStream::drain() {
    std::lock_guard lock(mutex_);
    discardPadding();
    draining_ = true;
    work_.notify_one();
}

StreamStats PcmStream::stats() const {
    std::lock_guard lock(mutex_);
    return stats_;
}

void PcmStream::requestStop() {
    std::lock_guard lock(mutex_);
    running_ = false;
    work_.notify_one();
}

void PcmStream::close() {
    requestStop();
    if (worker_.joinable()) worker_.join();
}

void PcmStream::fail(int error) {
    std::lock_guard lock(mutex_);
    stats_.error = error;
    if (error == -ETIMEDOUT) ++stats_.timeouts;
    stats_.feedbackLocked = false;
    running_ = false;
}

bool PcmStream::isRunning() const {
    std::lock_guard lock(mutex_);
    return running_;
}

bool PcmStream::updateSubmitState(TimePoint now, bool submittedWhilePlaying) {
    std::lock_guard lock(mutex_);
    if (draining_ && stats_.bufferedFrames == 0 && pendingData_ == 0) {
        stats_.ended = true;
    }
    const bool primed = availableFrames() >= stats_.targetFrames || draining_;
    const bool canSubmit = playing_ && !stats_.ended && (started_ || primed);
    if (canSubmit && !submittedWhilePlaying) {
        lastFeedback_ = now;
        stats_.feedbackLocked = false;
    } else if (!canSubmit && pendingData_ == 0) {
        stats_.feedbackLocked = false;
    }
    return canSubmit;
}

bool PcmStream::submitTransfers(TimePoint now, TimePoint& lastData) {
    if (needsFeedback_) {
        if (!pending_[kFeedbackTransfer] && !queueFeedback()) return false;
        if (now - lastFeedback_ > kFeedbackTimeout) {
            fail(-ETIMEDOUT);
            return false;
        }
    }
    const bool wasIdle = pendingData_ == 0;
    for (size_t index = 0; index < kDataTransfers; ++index) {
        if (!pending_[index] && !queueData(index)) break;
    }
    if (wasIdle && pendingData_ > 0) lastData = now;
    return true;
}

bool PcmStream::reapTransfer(TimePoint now, TimePoint& lastData) {
    const int slot = transport_.reap(8ms);
    if (slot >= 0) {
        if (!complete(static_cast<size_t>(slot))) return false;
        if (static_cast<size_t>(slot) != kFeedbackTransfer) {
            lastData = std::chrono::steady_clock::now();
        }
    } else if (slot != -EAGAIN && slot != -EINTR) {
        fail(slot);
        return false;
    }
    if (pendingData_ > 0 && now - lastData > kTransferTimeout) {
        fail(-ETIMEDOUT);
        return false;
    }
    return true;
}

void PcmStream::waitForWork() {
    std::unique_lock lock(mutex_);
    work_.wait(lock, [this] {
        const bool drained = draining_ && stats_.bufferedFrames == 0 && !stats_.ended;
        const bool primed = started_ || availableFrames() >= stats_.targetFrames || draining_;
        return !running_ || drained || (playing_ && !stats_.ended && primed);
    });
}

void PcmStream::run() {
    const auto configured = transport_.configure(profile_, rate_);
    if (configured < 0) {
        fail(configured);
        transport_.cancel();
        return;
    }
    {
        std::lock_guard lock(mutex_);
        stats_.configured = true;
    }
    auto lastData = std::chrono::steady_clock::now();
    bool submittedWhilePlaying = false;
    while (isRunning()) {
        const auto now = std::chrono::steady_clock::now();
        const bool canSubmit = updateSubmitState(now, submittedWhilePlaying);
        submittedWhilePlaying = canSubmit;
        if (canSubmit && !submitTransfers(now, lastData)) break;
        if (pendingData_ > 0 || (canSubmit && pending_[kFeedbackTransfer])) {
            if (!reapTransfer(now, lastData)) break;
        } else {
            waitForWork();
        }
    }
    transport_.cancel();
}

bool PcmStream::fillPacket(uint8_t* target, size_t frames, size_t& copiedFrames) {
    const auto contiguous = std::min(copiedFrames, capacityFrames_ - readFrame_);
    if (!copyFrames(ring_.data() + readFrame_ * sourceFrameBytes_, target, contiguous)) return false;
    if (contiguous < copiedFrames &&
        !copyFrames(ring_.data(), target + contiguous * targetFrameBytes_, copiedFrames - contiguous)) {
        return false;
    }
    if (copiedFrames < frames) {
        std::memset(target + copiedFrames * targetFrameBytes_, 0,
                    (frames - copiedFrames) * targetFrameBytes_);
    }
    readFrame_ = (readFrame_ + copiedFrames) % capacityFrames_;
    stats_.bufferedFrames -= copiedFrames;
    return true;
}

bool PcmStream::copyFrames(const uint8_t* source, uint8_t* target, size_t frames) {
    const size_t samples = frames * profile_.channels;
    const size_t targetBytes = profile_.subslotBytes;
    if (sourceBytes_ == targetBytes) {
        const size_t bytes = samples * sourceBytes_;
        std::memcpy(target, source, bytes);
        readDigest_ += pcmDigest(target, bytes, readBytes_);
        readBytes_ += bytes;
        return true;
    }
    const size_t padding = targetBytes - sourceBytes_;
    for (size_t sample = 0; sample < samples; ++sample) {
        std::memset(target + sample * targetBytes, 0, padding);
        std::memcpy(target + sample * targetBytes + padding, source + sample * sourceBytes_, sourceBytes_);
    }
    for (size_t sample = 0; sample < samples; ++sample) {
        const uint8_t* slot = target + sample * targetBytes;
        for (size_t byte = 0; byte < padding; ++byte) {
            if (slot[byte] != 0) return false;
        }
        readDigest_ += pcmDigest(slot + padding, sourceBytes_, readBytes_);
        readBytes_ += sourceBytes_;
    }
    return true;
}

size_t PcmStream::advancePacketPhase() {
    phase_ += needsFeedback_ ? feedbackRate_ * intervals_
                             : static_cast<uint64_t>(rate_) * intervals_;
    const uint64_t divisor = needsFeedback_ ? kRateUnit : timebase_;
    const auto frames = static_cast<size_t>(phase_ / divisor);
    phase_ %= divisor;
    return frames;
}

size_t PcmStream::framesToCopy(size_t frames) {
    const bool clockReady = !needsFeedback_ || stats_.feedbackLocked;
    if (!clockReady) rebuffering_ = true;
    if (rebuffering_ && clockReady && (availableFrames() >= stats_.targetFrames || draining_)) {
        rebuffering_ = false;
    }
    if (!rebuffering_ && !draining_ && frames > availableFrames()) {
        ++stats_.underruns;
        stats_.targetFrames = std::min(capacityFrames_ / 2, stats_.targetFrames + rate_ / 100);
        rebuffering_ = true;
    }
    return rebuffering_ ? 0 : std::min(frames, availableFrames());
}

bool PcmStream::stopWithError(int error) {
    if (error == -EILSEQ) stats_.pcmVerified = false;
    stats_.error = error;
    running_ = false;
    return false;
}

bool PcmStream::fillTransfer(size_t index) {
    auto& transfer = transfers_[index];
    size_t offset = 0;
    for (size_t packet = 0; packet < packetsPerTransfer_; ++packet) {
        if (draining_ && stats_.bufferedFrames == 0) break;
        const auto frames = advancePacketPhase();
        const size_t bytes = frames * targetFrameBytes_;
        if (bytes > profile_.data.capacity(highSpeed_)) return stopWithError(-EOVERFLOW);
        auto& copied = queuedFrames_[index][packet];
        copied = framesToCopy(frames);
        if (!fillPacket(transfer.bytes.data() + offset, frames, copied)) return stopWithError(-EILSEQ);
        transfer.lengths[packet] = static_cast<unsigned>(bytes);
        offset += bytes;
        ++transfer.packetCount;
    }
    if ((stats_.bufferedFrames == 0 || --auditCountdown_ == 0) && !auditIntegrity()) {
        return stopWithError(-EILSEQ);
    }
    return true;
}

bool PcmStream::queueData(size_t index) {
    auto& transfer = transfers_[index];
    transfer.packetCount = 0;
    {
        std::lock_guard lock(mutex_);
        if (!running_ || !playing_ || (draining_ && stats_.bufferedFrames == 0)) return false;
        if (!fillTransfer(index)) return false;
    }
    const int result = transport_.submit(index, transfer);
    if (result < 0) {
        fail(result);
        return false;
    }
    started_ = true;
    pending_[index] = true;
    ++pendingData_;
    return true;
}

bool PcmStream::queueFeedback() {
    const auto result = transport_.submit(kFeedbackTransfer, transfers_[kFeedbackTransfer]);
    if (result < 0) {
        fail(result);
        return false;
    }
    pending_[kFeedbackTransfer] = true;
    return true;
}

bool PcmStream::complete(size_t index) {
    if (index >= kTransferCount || !pending_[index]) {
        fail(-EPROTO);
        return false;
    }
    pending_[index] = false;
    const auto& transfer = transfers_[index];
    if (transfer.statusCode != 0) {
        fail(transfer.statusCode);
        return false;
    }
    if (index == kFeedbackTransfer) {
        updateFeedback(transfer);
        return true;
    }
    --pendingData_;
    std::lock_guard lock(mutex_);
    for (size_t packet = 0; packet < transfer.packetCount; ++packet) {
        if (transfer.status[packet] != 0 || transfer.lengths[packet] != transfer.actual[packet]) {
            stats_.error = transfer.status[packet] != 0 ? transfer.status[packet] : -EIO;
            if (stats_.error == -ETIMEDOUT) ++stats_.timeouts;
            stats_.feedbackLocked = false;
            running_ = false;
            return false;
        }
        stats_.completedFrames += queuedFrames_[index][packet];
        if (queuedFrames_[index][packet] != 0 && integrityAudited_) stats_.pcmVerified = true;
        ++stats_.completedPackets;
    }
    return true;
}

void PcmStream::updateFeedback(const IsoTransfer& transfer) {
    const size_t actual = transfer.actual[0];
    const bool validWidth = (actual == 3 || actual == 4) && actual <= transfer.bytes.size();
    const uint64_t raw = validWidth ? readLittleEndian(transfer.bytes.data(), actual) : 0;
    uint64_t rate = 0;
    if (transfer.status[0] == 0 && raw != 0) {
        if (acceptFeedback(shiftFeedback(raw, feedbackShift_))) {
            rate = shiftFeedback(raw, feedbackShift_);
        } else {
            for (int shift = kMinimumFeedbackShift; shift <= kMaximumFeedbackShift; ++shift) {
                if (shift == feedbackShift_ || !acceptFeedback(shiftFeedback(raw, shift))) continue;
                feedbackShift_ = shift;
                rate = shiftFeedback(raw, shift);
                break;
            }
        }
    }
    std::lock_guard lock(mutex_);
    if (rate == 0) {
        ++stats_.rejectedFeedback;
        return;
    }
    feedbackRate_ = stats_.feedbackLocked ? (7 * feedbackRate_ + rate + 4) / 8 : rate;
    stats_.feedbackLocked = true;
    lastFeedback_ = std::chrono::steady_clock::now();
}

bool PcmStream::acceptFeedback(uint64_t rate) const {
    const auto tolerance = std::max<uint64_t>(1, nominalRate_ / 32);
    const auto maximumFrames = profile_.data.capacity(highSpeed_) / targetFrameBytes_;
    return rate + tolerance >= nominalRate_ && rate <= nominalRate_ + tolerance &&
           (rate * intervals_ + kRateUnit - 1) / kRateUnit <= maximumFrames;
}

}  // namespace puredirect
