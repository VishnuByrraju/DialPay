package com.dialpay.shell

/**
 * Rust bridge contract.
 *
 * JNI-backed calls to `dialpay-ffi` drive all app logic.
 */
interface RustBridge {
    fun start(): String
    fun submit(input: String): String
    fun close()

    companion object {
        fun createDefault(): RustBridge = JniRustBridge()
    }
}

private class JniRustBridge : RustBridge {
    private var handle: Long = NativeRustBridge.nativeCreateSession()

    override fun start(): String {
        return NativeRustBridge.nativeStartSession(handle)
    }

    override fun submit(input: String): String {
        return NativeRustBridge.nativeSubmitInput(handle, input)
    }

    override fun close() {
        if (handle != 0L) {
            NativeRustBridge.nativeFreeSession(handle)
            handle = 0L
        }
    }
}

