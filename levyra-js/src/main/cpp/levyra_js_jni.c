#include <jni.h>
#include <stdatomic.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include "quickjs.h"

typedef struct {
    JSRuntime *runtime;
    JSContext *context;
    int64_t deadline_ns;
    int64_t active_token;
    atomic_llong cancelled_token;
    atomic_int closing;
    int timed_out;
} LevyraJsEngine;

static int64_t monotonic_ns(void) {
    struct timespec now;
    clock_gettime(CLOCK_MONOTONIC, &now);
    return (int64_t) now.tv_sec * 1000000000LL + now.tv_nsec;
}

static int interrupt_handler(JSContext *context, void *opaque) {
    (void) context;
    LevyraJsEngine *engine = opaque;
    if (atomic_load(&engine->closing) || (engine->active_token != 0 && atomic_load(&engine->cancelled_token) == engine->active_token)) return 1;
    if (engine->deadline_ns > 0 && monotonic_ns() > engine->deadline_ns) {
        engine->timed_out = 1;
        return 1;
    }
    return 0;
}

static const char *interruption_kind(LevyraJsEngine *engine) {
    if (engine->timed_out) return "timeout";
    if (atomic_load(&engine->closing) || (engine->active_token != 0 && atomic_load(&engine->cancelled_token) == engine->active_token)) return "cancelled";
    return "script";
}

static void throw_failure(JNIEnv *env, LevyraJsEngine *engine, const char *fallback_kind, const char *fallback_message);

static void throw_java(JNIEnv *env, const char *kind, const char *message) {
    jclass type = (*env)->FindClass(env, "com/luc4n3x/levyra/js/QuickJsException");
    if (type == NULL) return;
    jmethodID constructor = (*env)->GetMethodID(env, type, "<init>", "(Ljava/lang/String;Ljava/lang/String;)V");
    if (constructor == NULL) return;
    char ascii[512];
    size_t length = 0;
    for (const char *cursor = message; cursor != NULL && *cursor != '\0' && length < sizeof(ascii) - 1; cursor++) {
        unsigned char byte = (unsigned char) *cursor;
        ascii[length++] = byte < 0x80 ? (char) byte : '?';
    }
    ascii[length] = '\0';
    jstring java_kind = (*env)->NewStringUTF(env, kind);
    if (java_kind == NULL) return;
    jstring java_message = (*env)->NewStringUTF(env, ascii);
    if (java_message == NULL) return;
    jobject error = (*env)->NewObject(env, type, constructor, java_kind, java_message);
    if (error != NULL) (*env)->Throw(env, (jthrowable) error);
}

static jbyteArray to_bytes(JNIEnv *env, const char *text, size_t length) {
    jbyteArray result = (*env)->NewByteArray(env, (jsize) length);
    if (result != NULL) (*env)->SetByteArrayRegion(env, result, 0, (jsize) length, (const jbyte *) text);
    return result;
}

JNIEXPORT jlong JNICALL
Java_com_luc4n3x_levyra_js_QuickJsNative_create(JNIEnv *env, jclass type, jlong memory_limit, jlong stack_limit) {
    (void) type;
    LevyraJsEngine *engine = calloc(1, sizeof(LevyraJsEngine));
    if (engine == NULL) {
        throw_java(env, "oom", "engine allocation failed");
        return 0;
    }
    engine->runtime = JS_NewRuntime();
    if (engine->runtime == NULL) {
        free(engine);
        throw_java(env, "oom", "runtime allocation failed");
        return 0;
    }
    JS_SetMemoryLimit(engine->runtime, (size_t) memory_limit);
    JS_SetMaxStackSize(engine->runtime, (size_t) stack_limit);
    JS_SetInterruptHandler(engine->runtime, interrupt_handler, engine);
    engine->context = JS_NewContext(engine->runtime);
    if (engine->context == NULL) {
        JS_FreeRuntime(engine->runtime);
        free(engine);
        throw_java(env, "oom", "context allocation failed");
        return 0;
    }
    return (jlong) (intptr_t) engine;
}

JNIEXPORT jbyteArray JNICALL
Java_com_luc4n3x_levyra_js_QuickJsNative_eval(
    JNIEnv *env,
    jclass type,
    jlong handle,
    jlong token,
    jbyteArray source,
    jstring file_name,
    jlong timeout_ms
) {
    (void) type;
    LevyraJsEngine *engine = (LevyraJsEngine *) (intptr_t) handle;
    if (engine == NULL) {
        throw_java(env, "closed", "engine closed");
        return NULL;
    }
    jsize length = (*env)->GetArrayLength(env, source);
    char *code = malloc((size_t) length + 1);
    if (code == NULL) {
        throw_java(env, "oom", "source allocation failed");
        return NULL;
    }
    (*env)->GetByteArrayRegion(env, source, 0, length, (jbyte *) code);
    code[length] = '\0';
    const char *name = (*env)->GetStringUTFChars(env, file_name, NULL);
    if (name == NULL) {
        free(code);
        return NULL;
    }

    JS_UpdateStackTop(engine->runtime);
    engine->timed_out = 0;
    engine->active_token = token;
    engine->deadline_ns = timeout_ms > 0 ? monotonic_ns() + (int64_t) timeout_ms * 1000000LL : 0;
    JSValue value = JS_Eval(engine->context, code, (size_t) length, name, JS_EVAL_TYPE_GLOBAL);
    (*env)->ReleaseStringUTFChars(env, file_name, name);
    free(code);

    jbyteArray result = NULL;
    if (JS_IsException(value)) {
        throw_failure(env, engine, interruption_kind(engine), NULL);
    } else if (!JS_IsUndefined(value) && !JS_IsNull(value)) {
        size_t text_length = 0;
        const char *text = JS_ToCStringLen(engine->context, &text_length, value);
        if (text != NULL) {
            result = to_bytes(env, text, text_length);
            JS_FreeCString(engine->context, text);
        } else {
            const char *kind = interruption_kind(engine);
            throw_failure(env, engine, strcmp(kind, "script") == 0 ? "oom" : kind, "result conversion failed");
        }
    }
    JS_FreeValue(engine->context, value);
    engine->deadline_ns = 0;
    engine->active_token = 0;
    return result;
}

static void throw_failure(JNIEnv *env, LevyraJsEngine *engine, const char *fallback_kind, const char *fallback_message) {
    JSValue error = JS_GetException(engine->context);
    const char *message = JS_ToCString(engine->context, error);
    const char *kind = message != NULL ? interruption_kind(engine) : fallback_kind;
    if (!engine->timed_out && message != NULL && strstr(message, "out of memory") != NULL) kind = "oom";
    if (!engine->timed_out && message != NULL && strstr(message, "Maximum call stack size exceeded") != NULL) kind = "stack";
    throw_java(env, kind, message != NULL ? message : fallback_message);
    if (message != NULL) JS_FreeCString(engine->context, message);
    JS_FreeValue(engine->context, error);
}

JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_js_QuickJsNative_cancel(JNIEnv *env, jclass type, jlong handle, jlong token) {
    (void) env;
    (void) type;
    LevyraJsEngine *engine = (LevyraJsEngine *) (intptr_t) handle;
    if (engine == NULL) return;
    if (token <= 0) {
        atomic_store(&engine->closing, 1);
    } else {
        atomic_store(&engine->cancelled_token, token);
    }
}

JNIEXPORT jlong JNICALL
Java_com_luc4n3x_levyra_js_QuickJsNative_memoryUsed(JNIEnv *env, jclass type, jlong handle) {
    (void) env;
    (void) type;
    LevyraJsEngine *engine = (LevyraJsEngine *) (intptr_t) handle;
    if (engine == NULL) return 0;
    JSMemoryUsage usage;
    JS_ComputeMemoryUsage(engine->runtime, &usage);
    return (jlong) usage.malloc_size;
}

JNIEXPORT void JNICALL
Java_com_luc4n3x_levyra_js_QuickJsNative_destroy(JNIEnv *env, jclass type, jlong handle) {
    (void) env;
    (void) type;
    LevyraJsEngine *engine = (LevyraJsEngine *) (intptr_t) handle;
    if (engine == NULL) return;
    JS_FreeContext(engine->context);
    JS_RunGC(engine->runtime);
    JS_FreeRuntime(engine->runtime);
    free(engine);
}
