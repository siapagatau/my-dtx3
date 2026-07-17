package com.kendang.realpads

// Jembatan tipis ke native engine (C++/Oboe). Semua playback beneran
// terjadi di audio thread native, bukan di JVM/UI thread.
object AudioEngine {
    init {
        System.loadLibrary("padengine")
    }

    external fun nativeInit()
    external fun nativeLoadSample(preset: Int, pad: Int, pcm: ShortArray, channels: Int)
    external fun nativeTrigger(preset: Int, pad: Int)
    external fun nativeShutdown()
}
