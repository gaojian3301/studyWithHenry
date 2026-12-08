package com.test.app.democode.ndk

/**
 * NativeCallback —— 供 native 子线程回调的接口。
 *
 * 为什么要单独定义接口？
 * native 侧需要通过 FindClass / GetMethodID 找到这个类和方法，
 * 因此它必须是 public 的顶层类型，且方法签名固定：
 *
 *     onProgress(int, String)  ->  JNI 签名 "(ILjava/lang/String;)V"
 *
 * 如果改成 Kotlin 的 lambda / object 表达式，类名会变成
 * `NativeBridgeKt$startNativeThread$callback$1` 这种，native 侧根本无法稳定引用。
 */
interface NativeCallback {

    /**
     * native 线程的回调入口。
     *
     * @param progress 进度，从 1 开始
     * @param message   native 侧拼好的描述文本
     *
     * ⚠️ 回调发生在 native 子线程，**不是**主线程；
     *    更新 UI 前请自行切到主线程（Handler / runOnUiThread / Dispatchers.Main）。
     */
    fun onProgress(progress: Int, message: String)
}
