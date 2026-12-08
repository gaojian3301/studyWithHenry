package com.test.app.democode.ndk

/**
 * Counter —— 演示「native 修改 Java 对象字段」的简单数据类。
 *
 * 之所以不用 [data class]：data class 的字段是 Kotlin 的 `val value: Int`，
 * 编译后是 private 字段 + getter，并且不可变。
 * JNI 的 GetFieldID/SetIntField 需要的是 public 字段，
 * 所以这里用普通 class + `@JvmField` 暴露成真正的 Java 字段（签名一律为 "I"）。
 */
class Counter(
    @JvmField var value: Int = 0
)
