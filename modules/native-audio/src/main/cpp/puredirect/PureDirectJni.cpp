#include "UsbFsDevice.h"

#include <algorithm>
#include <cerrno>
#include <jni.h>
#include <limits>
#include <tuple>

namespace {

using namespace puredirect;

struct Session {
    UsbFsDevice device;
    std::atomic<const StreamProfile*> selected{nullptr};
    std::unique_ptr<PcmStream> stream;

    explicit Session(int descriptor) : device(descriptor) {}

    const StreamProfile* select(int rate, int channels, int bits) const {
        if (rate <= 0 || channels <= 0 || channels > 8 || bits <= 0 || bits > 32) return nullptr;
        const StreamProfile* best = nullptr;
        for (const auto& profile : device.profiles()) {
            if (!profile.supports(rate, channels, bits, device.highSpeed())) continue;
            if (best == nullptr ||
                std::tie(profile.significantBits, profile.subslotBytes, profile.data.packetSize) <
                std::tie(best->significantBits, best->subslotBytes, best->data.packetSize)) {
                best = &profile;
            }
        }
        return best;
    }
};

Session* session(jlong value) {
    return reinterpret_cast<Session*>(static_cast<intptr_t>(value));
}

}

extern "C" JNIEXPORT jlong JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_duplicate(
    JNIEnv*, jobject, jint descriptor) {
    try {
        return reinterpret_cast<intptr_t>(new Session(descriptor));
    } catch (...) {
        return 0;
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_discover(
    JNIEnv* env, jobject, jlong handle, jbyteArray descriptors) {
    try {
        const auto size = env->GetArrayLength(descriptors);
        if (size <= 0 || size > 256 * 1024) return -EINVAL;
        std::vector<uint8_t> bytes(size);
        env->GetByteArrayRegion(descriptors, 0, size, reinterpret_cast<jbyte*>(bytes.data()));
        if (env->ExceptionCheck()) return -EINVAL;
        return session(handle)->device.discover(bytes.data(), bytes.size());
    } catch (...) {
        return -ENOMEM;
    }
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_profiles(
    JNIEnv* env, jobject, jlong handle) {
    try {
        const auto& device = session(handle)->device;
        std::vector<jint> result{device.highSpeed() ? 8000 : 1000};
        for (const auto& profile : device.profiles()) {
            const auto packetCapacity = profile.data.capacity(device.highSpeed());
            const unsigned intervals = 1u << (profile.data.interval - 1);
            const auto maximumRate = (packetCapacity / (profile.channels * profile.subslotBytes)) *
                (device.highSpeed() ? 8000u : 1000u) / intervals;
            result.insert(result.end(), {static_cast<jint>(profile.audioClass), profile.channels,
                                         profile.significantBits, profile.subslotBytes * 8,
                                         static_cast<jint>(maximumRate),
                                         static_cast<jint>(profile.rates.size())});
            for (const auto& range : profile.rates) {
                result.insert(result.end(), {static_cast<jint>(range.minimum),
                                             static_cast<jint>(range.maximum),
                                             static_cast<jint>(range.resolution)});
            }
        }
        auto array = env->NewIntArray(static_cast<jsize>(result.size()));
        if (array != nullptr) {
            env->SetIntArrayRegion(array, 0, static_cast<jsize>(result.size()), result.data());
        }
        return array;
    } catch (...) {
        return nullptr;
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_testRate(
    JNIEnv*, jobject, jlong handle, jint rate, jint channels, jint bits) {
    auto& owner = *session(handle);
    if (owner.stream) return -EBUSY;
    const auto* profile = owner.select(rate, channels, bits);
    if (profile == nullptr) return -ENOTSUP;
    const int result = owner.device.configure(*profile, rate);
    owner.device.cancel();
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_start(
    JNIEnv*, jobject, jlong handle, jint rate, jint channels, jint bits) {
    auto& owner = *session(handle);
    if (owner.stream) {
        if (!owner.stream->finished()) return -EAGAIN;
        owner.stream.reset();
    }
    const auto* profile = owner.select(rate, channels, bits);
    if (profile == nullptr) return -ENOTSUP;
    try {
        auto stream = std::make_unique<PcmStream>(
            owner.device, *profile, rate, bits / 8, owner.device.highSpeed());
        stream->start();
        owner.selected = profile;
        owner.stream = std::move(stream);
        return profile->significantBits;
    } catch (...) {
        return -ENOMEM;
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_write(
    JNIEnv* env, jobject, jlong handle, jobject buffer, jint offset, jint size) {
    auto* bytes = static_cast<const uint8_t*>(env->GetDirectBufferAddress(buffer));
    const auto capacity = env->GetDirectBufferCapacity(buffer);
    if (bytes == nullptr || offset < 0 || size < 0 || capacity < offset || size > capacity - offset) {
        return -EINVAL;
    }
    const auto& stream = session(handle)->stream;
    return stream ? stream->write(bytes + offset, static_cast<size_t>(size)) : -EPIPE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_play(
    JNIEnv*, jobject, jlong handle, jboolean playing) {
    const auto& stream = session(handle)->stream;
    if (stream) stream->play(playing == JNI_TRUE);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_setPadding(
    JNIEnv*, jobject, jlong handle, jint frames) {
    const auto& stream = session(handle)->stream;
    return stream && frames >= 0 && stream->setPadding(static_cast<size_t>(frames));
}

extern "C" JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_drain(
    JNIEnv*, jobject, jlong handle) {
    const auto& stream = session(handle)->stream;
    if (stream) stream->drain();
}

extern "C" JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_stop(
    JNIEnv*, jobject, jlong handle) {
    auto& owner = *session(handle);
    if (owner.stream) owner.stream->requestStop();
    owner.selected.store(nullptr);
}

extern "C" JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_stats(
    JNIEnv* env, jobject, jlong handle, jlongArray output) {
    const auto& owner = *session(handle);
    const auto stats = owner.stream ? owner.stream->stats() : StreamStats{};
    const auto* profile = owner.selected.load();
    const jlong values[]{
        static_cast<jlong>(stats.completedFrames), static_cast<jlong>(stats.completedPackets),
        static_cast<jlong>(stats.underruns), static_cast<jlong>(stats.timeouts),
        static_cast<jlong>(stats.rejectedFeedback), static_cast<jlong>(stats.bufferedFrames),
        static_cast<jlong>(stats.targetFrames), stats.error, stats.configured, stats.feedbackLocked,
        stats.pcmVerified, stats.ended,
        profile != nullptr && profile->synchronization == Synchronization::Asynchronous,
        profile != nullptr && profile->volumeUnit != 0
    };
    env->SetLongArrayRegion(output, 0, sizeof(values) / sizeof(values[0]), values);
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_volume(
    JNIEnv* env, jobject, jlong handle) {
    auto& owner = *session(handle);
    const auto* profile = owner.selected.load();
    if (profile == nullptr) return nullptr;
    const auto range = owner.device.volumeRange(*profile);
    if (!range) return nullptr;
    const auto current = owner.device.readVolume(*profile);
    if (current < range->minimum || current > range->maximum) return nullptr;
    const jint values[]{range->minimum, range->maximum, range->resolution, current};
    auto result = env->NewIntArray(4);
    if (result != nullptr) env->SetIntArrayRegion(result, 0, 4, values);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_setVolume(
    JNIEnv*, jobject, jlong handle, jint volume) {
    auto& owner = *session(handle);
    const auto* profile = owner.selected.load();
    if (profile == nullptr) return -ENOTSUP;
    const auto range = owner.device.volumeRange(*profile);
    if (!range || volume < range->minimum || volume > range->maximum ||
        (volume - range->minimum) % range->resolution != 0) return -EINVAL;
    return owner.device.setVolume(*profile, static_cast<int16_t>(volume));
}

extern "C" JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_player_puredirect_PureDirectNative_close(
    JNIEnv*, jobject, jlong handle) {
    delete session(handle);
}
