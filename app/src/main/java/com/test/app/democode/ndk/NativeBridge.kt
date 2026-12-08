package com.test.app.democode.ndk

import android.util.Log

/**
 * NativeBridge —— JNI 层在 Kotlin 侧的入口。
 *
 * ## 为什么用 `object`？
 * 1. 全局单例，`System.loadLibrary` 只会在类初始化时执行一次；
 * 2. 编译后类名就是 `com.test.app.democode.ndk.NativeBridge`，
 *    native 侧的 `Java_com_test_app_democode_ndk_NativeBridge_xxx` 和
 *    `FindClass("com/test/app/democode/ndk/NativeBridge")` 都能准确命中。
 *
 * 如果写成 `class NativeBridge` + `companion object` 里的 `external fun`，
 * 编译后的类名会变成 `NativeBridge$Companion`，native 侧的注册名就得跟着改，
 * 这是初学者最常踩的坑之一。
 *
 * ## 静态注册 vs 动态注册
 * 本类里前 8 个方法是**静态注册**：C++ 函数名按
 * `Java_包名_类名_方法名` 硬编码在 native-lib.cpp 中。
 * 后 3 个方法（dynamicEcho / currentThreadInfo / startNativeThread）
 * 是**动态注册**：由 dynamic-register.cpp 的 JNI_OnLoad 用 RegisterNatives 绑定，
 * C++ 侧函数名可以随意起。
 *
 * 两种方式在 Kotlin 端的写法完全一样，都是 `external fun`。
 */
object NativeBridge {

    private const val TAG = "NdkDemo"

    /** 库名对应 CMakeLists.txt 里的 target：libndkdemo.so */
    private const val LIB_NAME = "ndkdemo"

    /**
     * 加载 .so 是否成功。
     *
     * System.loadLibrary 失败会抛 UnsatisfiedLinkError（通常因为：
     * ① CMake 没配好没编出 .so；② 设备 ABI 不在 abiFilters 里；
     * ③ 方法名/签名写错 —— 这个错误动态注册时会在 JNI_OnLoad 里显现），
     * 所以用 try-catch 兜住，让页面至少能显示错误信息而不是直接闪退。
     */
    val isLibraryLoaded: Boolean = try {
        System.loadLibrary(LIB_NAME)
        Log.i(TAG, "loadLibrary($LIB_NAME) success")
        true
    } catch (t: Throwable) {
        Log.e(TAG, "loadLibrary($LIB_NAME) failed", t)
        false
    }

    // =========================================================================
    // 一、静态注册示例（C++ 侧函数名 = Java_包名_类名_方法名）
    // =========================================================================

    /**
     * 最基础的调用：从 native 返回一个字符串。
     * 对应 C++: Java_com_test_app_democode_ndk_NativeBridge_stringFromJni
     */
    external fun stringFromJni(): String

    /**
     * 传参 + 返回值：计算阶乘。
     * jint -> Kotlin Int，jlong -> Kotlin Long。
     *
     * @throws IllegalArgumentException 当 [n] 为负数时由 native 侧抛回
     */
    external fun factorial(n: Int): Long

    /** 字符串处理：native 侧把字符串反转。演示 jstring 的 Get/Release 配对。 */
    external fun reverseString(input: String): String

    /** 基本类型数组：native 求和。演示 GetIntArrayElements / ReleaseIntArrayElements。 */
    external fun sumIntArray(array: IntArray): Int

    /**
     * 返回对象数组：按 [separator] 切分字符串。
     * 对应 C++ 的 NewObjectArray + SetObjectArrayElement。
     */
    external fun splitToArray(input: String, separator: Char): Array<String>

    /**
     * native -> Java 回调（同线程）。
     *
     * 调用后 native 会反过来调用本类的 [onNativeMessage]。
     * 这种"在 JNI 方法内部直接回调"是最简单的情况，
     * 因为 JNIEnv 就是当前线程的，可以直接用。
     */
    external fun callJavaCallback(message: String)

    /**
     * 供 native 调用的回调方法。
     *
     * ⚠️ 名字和签名必须与 native-lib.cpp 里
     * `GetMethodID(clazz, "onNativeMessage", "(Ljava/lang/String;)V")` 完全一致，
     * 否则 GetMethodID 返回 null，native 侧会打 "method not found" 日志。
     */
    @Suppress("unused")
    fun onNativeMessage(message: String) {
        Log.i(TAG, "onNativeMessage from C++: $message")
    }

    /** 性能对比素材：native 侧计算 1²+2²+...+count² */
    external fun sumOfSquaresNative(count: Int): Long

    /**
     * 修改 Java 对象的字段。
     * 对应 C++ 的 GetFieldID + GetIntField/SetIntField。
     * [Counter.value] 必须是 `@JvmField`，否则是 private + getter，JNI 拿不到。
     */
    external fun incrementCounter(counter: Counter): Int

    // =========================================================================
    // 二、动态注册示例（JNI_OnLoad + RegisterNatives）
    // =========================================================================

    /**
     * 动态注册的回声方法。
     * 与静态注册不同，C++ 侧函数名是 `dynamicEcho`，映射关系在 gMethods 表里。
     */
    external fun dynamicEcho(input: String): String

    /** 返回当前线程信息，用来验证「JNI 调用就在调用方线程上同步执行」。 */
    external fun currentThreadInfo(): String

    /**
     * 启动一个 native 子线程，并通过 [callback] 回传进度。
     *
     * 这是 JNI 里最容易出问题的场景，注意点：
     * 1. [NativeCallback] 实例传给 native 后必须被 NewGlobalRef，
     *    否则 JNI 方法返回后局部引用失效，子线程回调会崩溃；
     * 2. 子线程必须 AttachCurrentThread 才能拿到 JNIEnv；
     * 3. 回调在 **子线程** 触发，更新 UI 需要自行切主线程。
     *
     * @param callback 进度回调，调用方需自行保证线程安全
     */
    external fun startNativeThread(callback: NativeCallback)
}
