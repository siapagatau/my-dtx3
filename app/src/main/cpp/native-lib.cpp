#include <jni.h>
#include <memory>
#include "PadEngine.h"

static std::unique_ptr<PadEngine> g_engine;

extern "C" JNIEXPORT void JNICALL
Java_com_kendang_realpads_AudioEngine_nativeInit(JNIEnv*, jobject) {
    g_engine = std::make_unique<PadEngine>();
    g_engine->start();
}

extern "C" JNIEXPORT void JNICALL
Java_com_kendang_realpads_AudioEngine_nativeLoadSample(JNIEnv *env, jobject, jint preset, jint pad, jshortArray pcm, jint channels) {
    if (!g_engine) return;
    jsize len = env->GetArrayLength(pcm);
    jshort* data = env->GetShortArrayElements(pcm, nullptr);
    int numFrames = len / (channels > 0 ? channels : 1);
    g_engine->loadSample(preset, pad, reinterpret_cast<int16_t*>(data), numFrames, channels);
    env->ReleaseShortArrayElements(pcm, data, JNI_ABORT);
}

extern "C" JNIEXPORT void JNICALL
Java_com_kendang_realpads_AudioEngine_nativeTrigger(JNIEnv*, jobject, jint preset, jint pad) {
    if (g_engine) g_engine->trigger(preset, pad);
}

extern "C" JNIEXPORT void JNICALL
Java_com_kendang_realpads_AudioEngine_nativeShutdown(JNIEnv*, jobject) {
    if (g_engine) {
        g_engine->stop();
        g_engine.reset();
    }
}
