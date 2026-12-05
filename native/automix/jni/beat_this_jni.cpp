#include <jni.h>
#include <onnxruntime_c_api.h>

#include <cstring>
#include <memory>
#include <mutex>
#include <vector>

namespace {

const OrtApi* api() {
    static const OrtApi* instance = OrtGetApiBase()->GetApi(ORT_API_VERSION);
    return instance;
}

bool ok(OrtStatus* status) {
    if (status == nullptr) return true;
    api()->ReleaseStatus(status);
    return false;
}

struct Session {
    OrtEnv* env = nullptr;
    OrtSessionOptions* options = nullptr;
    OrtSession* session = nullptr;
    OrtMemoryInfo* memory = nullptr;
    std::mutex lock;

    ~Session() {
        if (memory != nullptr) api()->ReleaseMemoryInfo(memory);
        if (session != nullptr) api()->ReleaseSession(session);
        if (options != nullptr) api()->ReleaseSessionOptions(options);
        if (env != nullptr) api()->ReleaseEnv(env);
    }
};

constexpr int kMelBins = 128;
const char* kInputNames[] = {"input_spectrogram"};
const char* kOutputNames[] = {"beat", "downbeat"};

bool argumentsValid(JNIEnv* env, jfloatArray logMel, jint frames, jfloatArray beat, jfloatArray downbeat) {
    return env->GetArrayLength(logMel) >= frames * kMelBins && env->GetArrayLength(beat) >= frames &&
           env->GetArrayLength(downbeat) >= frames;
}

size_t elementCount(OrtValue* value) {
    size_t count = 0;
    OrtTensorTypeAndShapeInfo* info = nullptr;
    if (ok(api()->GetTensorTypeAndShape(value, &info))) {
        api()->GetTensorShapeElementCount(info, &count);
        api()->ReleaseTensorTypeAndShapeInfo(info);
    }
    return count;
}

bool copyOutputs(JNIEnv* env, OrtValue* const* outputs, jint frames, jfloatArray beat, jfloatArray downbeat) {
    const auto required = static_cast<size_t>(frames);
    if (elementCount(outputs[0]) < required || elementCount(outputs[1]) < required) return false;
    float* beatData = nullptr;
    float* downbeatData = nullptr;
    if (!ok(api()->GetTensorMutableData(outputs[0], reinterpret_cast<void**>(&beatData)))) return false;
    if (!ok(api()->GetTensorMutableData(outputs[1], reinterpret_cast<void**>(&downbeatData)))) return false;
    env->SetFloatArrayRegion(beat, 0, frames, beatData);
    env->SetFloatArrayRegion(downbeat, 0, frames, downbeatData);
    return true;
}

}

extern "C" JNIEXPORT jlong JNICALL
Java_com_luc4n3x_levyra_player_automix_AutoMixNativeRuntime_nativeOpen(JNIEnv* env, jobject, jstring path, jint threads) {
    if (api() == nullptr) return 0;
    auto session = std::make_unique<Session>();
    if (!ok(api()->CreateEnv(ORT_LOGGING_LEVEL_ERROR, "levyra-automix", &session->env))) return 0;
    if (!ok(api()->CreateSessionOptions(&session->options))) return 0;
    api()->SetIntraOpNumThreads(session->options, threads);
    api()->SetInterOpNumThreads(session->options, 1);
    api()->SetSessionExecutionMode(session->options, ORT_SEQUENTIAL);
    api()->AddSessionConfigEntry(session->options, "session.load_model_format", "ORT");
    api()->AddSessionConfigEntry(session->options, "session.use_ort_model_bytes_directly", "0");
    const char* modelPath = env->GetStringUTFChars(path, nullptr);
    const bool created = ok(api()->CreateSession(session->env, modelPath, session->options, &session->session));
    env->ReleaseStringUTFChars(path, modelPath);
    if (!created) return 0;
    if (!ok(api()->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &session->memory))) return 0;
    return reinterpret_cast<jlong>(session.release());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_luc4n3x_levyra_player_automix_AutoMixNativeRuntime_nativeInfer(
    JNIEnv* env, jobject, jlong handle, jfloatArray logMel, jint frames, jfloatArray beat, jfloatArray downbeat) {
    auto* session = reinterpret_cast<Session*>(handle);
    if (session == nullptr || frames <= 0) return JNI_FALSE;
    if (!argumentsValid(env, logMel, frames, beat, downbeat)) return JNI_FALSE;
    std::vector<float> input(static_cast<size_t>(frames) * kMelBins);
    env->GetFloatArrayRegion(logMel, 0, frames * kMelBins, input.data());
    std::lock_guard<std::mutex> guard(session->lock);
    const int64_t shape[] = {1, frames, kMelBins};
    OrtValue* tensor = nullptr;
    if (!ok(api()->CreateTensorWithDataAsOrtValue(session->memory, input.data(), input.size() * sizeof(float), shape, 3,
                                                   ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &tensor))) {
        return JNI_FALSE;
    }
    OrtValue* outputs[] = {nullptr, nullptr};
    const bool ran = ok(api()->Run(session->session, nullptr, kInputNames, &tensor, 1, kOutputNames, 2, outputs));
    api()->ReleaseValue(tensor);
    const bool copied = ran && copyOutputs(env, outputs, frames, beat, downbeat);
    for (OrtValue* output : outputs) {
        if (output != nullptr) api()->ReleaseValue(output);
    }
    return copied ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_player_automix_AutoMixNativeRuntime_nativeClose(JNIEnv*, jobject, jlong handle) {
    delete reinterpret_cast<Session*>(handle);
}
