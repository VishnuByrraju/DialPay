package com.dialpay.shell

class NativeRustBridge {
    companion object {
        init {
            System.loadLibrary("dialpay_ffi")
        }

        @JvmStatic external fun nativeCreateSession(): Long

        @JvmStatic external fun nativeFreeSession(handle: Long)

        @JvmStatic external fun nativeStartSession(handle: Long): String

        @JvmStatic external fun nativeSubmitInput(handle: Long, input: String): String
    }
}

