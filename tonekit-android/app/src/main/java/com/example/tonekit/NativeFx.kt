package com.example.tonekit

/** JNI bridge to tonekit_core.h. setParams/process must be called from one thread. */
object NativeFx {
    init { System.loadLibrary("tonekit_native") }
    @JvmStatic external fun create(sampleRate: Int, channels: Int)
    @JvmStatic external fun destroy()
    @JvmStatic external fun setParams(p: FloatArray)
    @JvmStatic external fun process(buf: FloatArray, frames: Int)
    @JvmStatic external fun reset()
    @JvmStatic external fun selfTest(): String
}
