#pragma once

// =============================================================================
// native-common.h —— 多个 .cpp 文件共用的头文件
//
// 放两类东西：
//   1. 日志宏（封装 __android_log_print，省得每次都写一长串）
//   2. JavaVM 全局指针的声明（定义在 dynamic-register.cpp 的 JNI_OnLoad 里）
// =============================================================================

#include <jni.h>
#include <android/log.h>

// logcat 里过滤用的 TAG： adb logcat -s NdkDemo
#define LOG_TAG "NdkDemo"

// __VA_ARGS__ 表示可变参数，例如：LOGI("value = %d", 42)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// -----------------------------------------------------------------------------
// JavaVM 是整个进程唯一的，而 JNIEnv 是"每个线程一个"。
// native 线程（不是由 JVM 创建的线程）默认没有 JNIEnv，
// 必须先通过 JavaVM->AttachCurrentThread 附着到 JVM 上才能调用 JNI 函数。
// 所以我们在 JNI_OnLoad 里把 JavaVM 指针保存到全局变量中。
// -----------------------------------------------------------------------------
extern JavaVM *g_java_vm;
