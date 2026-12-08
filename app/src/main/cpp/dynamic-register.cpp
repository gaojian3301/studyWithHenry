// =============================================================================
// dynamic-register.cpp —— JNI「动态注册」示例
//
// 动态注册：C++ 函数名可以随便起，在 JNI_OnLoad 里用 RegisterNatives 把
// "Java 方法名 + 方法签名 + C++ 函数指针" 三者登记到 JVM 上。
//
// 对比静态注册：
//   静态注册  Java_com_test_app_democode_ndk_NativeBridge_foo  ← 名字写死
//   动态注册  int fooImpl(JNIEnv*, jobject) + RegisterNatives  ← 名字自由
//
// 动态注册的好处：
//   1. 函数名短，可读性好
//   2. 支持重载（静态注册做不到多签名映射）
//   3. 可以在 JNI_OnLoad 里做初始化/版本检查
//   4. 编译期改名字不会出现"UnsatisfiedLinkError"这种运行时才炸的问题
// =============================================================================

#include "native-common.h"

#include <pthread.h>
#include <unistd.h>
#include <sys/syscall.h>

#include <chrono>
#include <cstdio>
#include <string>
#include <thread>

// 定义在 native-common.h 里声明的全局变量。
// JavaVM 是进程级单例，保存下来后，native 子线程也能借此拿到 JNIEnv。
JavaVM *g_java_vm = nullptr;

// =============================================================================
// 一、动态注册的实现函数
// 注意：这里的函数名（如 dynamicEcho）和 Java 方法名完全无关，
//       映射关系完全由下面 gMethods 表决定。
// =============================================================================

// 对应 Java: NativeBridge.dynamicEcho(String): String
static jstring dynamicEcho(JNIEnv *env, jobject /*thiz*/, jstring input) {
    if (input == nullptr) {
        return env->NewStringUTF("(null)");
    }

    const char *chars = env->GetStringUTFChars(input, nullptr);
    std::string text = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(input, chars);

    LOGI("dynamicEcho received: %s", text.c_str());

    std::string reply = "[dynamically registered] " + text;
    return env->NewStringUTF(reply.c_str());
}

// 对应 Java: NativeBridge.currentThreadInfo(): String
// 说明当前 native 代码跑在哪个线程上——这能直观看出 JNI 调用默认在调用方线程执行，
// 并没有"切线程"的魔法（所有耗时操作都会卡住调用方线程）。
static jstring currentThreadInfo(JNIEnv *env, jobject /*thiz*/) {
    // gettid() 返回内核线程 id；pthread_self() 是 pthread 层 id，两者不同
    pid_t tid = static_cast<pid_t>(syscall(SYS_gettid));

    char name[64] = {0};
    pthread_getname_np(pthread_self(), name, sizeof(name));

    char buffer[256];
    snprintf(buffer, sizeof(buffer),
             "native tid=%d, thread name=%s", tid, name[0] ? name : "(unnamed)");
    return env->NewStringUTF(buffer);
}

// 对应 Java: NativeBridge.startNativeThread(callback: NativeCallback)
//
// 这是 JNI 里最容易踩坑的场景：
//   1. Java 传进来的 jobject 是"局部引用"，JNI 方法返回后立刻失效，
//      子线程再用它就是野指针 -> 必须 NewGlobalRef 提升为全局引用。
//   2. 子线程默认没有 JNIEnv -> 必须 AttachCurrentThread。
//   3. 用完记得 DetachCurrentThread + DeleteGlobalRef，否则线程资源/引用泄漏。
static void startNativeThread(JNIEnv *env, jobject /*thiz*/, jobject callback) {
    if (callback == nullptr) {
        LOGE("startNativeThread: callback is null");
        return;
    }

    // ① 提升为全局引用，保证子线程访问期间不会被 GC 回收
    jobject globalCallback = env->NewGlobalRef(callback);
    jclass callbackClass = env->GetObjectClass(callback);

    // ② 提前把 MethodID 查好（MethodID 全进程有效，可以跨线程复用）
    //    NativeCallback.onProgress(int, String): Unit
    //    签名: ( I Ljava/lang/String; ) V
    jmethodID onProgressId = env->GetMethodID(
            callbackClass, "onProgress", "(ILjava/lang/String;)V");
    if (onProgressId == nullptr) {
        LOGE("startNativeThread: onProgress(int, String) not found");
        env->DeleteGlobalRef(globalCallback);
        return;
    }

    // ③ 启动 std::thread。注意不要 Join —— 让它自己跑完
    std::thread([globalCallback, onProgressId]() {
        // 子线程里第一步：附着到 JVM，拿到本线程专属的 JNIEnv
        JNIEnv *threadEnv = nullptr;
        JavaVMAttachArgs args{
                JNI_VERSION_1_6,
                const_cast<char *>("NdkDemoWorker"),  // 线程名，方便 systrace/logcat 观察
                nullptr
        };
        if (g_java_vm->AttachCurrentThread(&threadEnv, &args) != JNI_OK) {
            LOGE("AttachCurrentThread failed");
            return;
        }

        for (int step = 1; step <= 3; ++step) {
            std::this_thread::sleep_for(std::chrono::milliseconds(400));

            // 在子线程里构造字符串并回调 Java
            std::string msg = "native thread step " + std::to_string(step);
            jstring javaMsg = threadEnv->NewStringUTF(msg.c_str());
            threadEnv->CallVoidMethod(globalCallback, onProgressId, step, javaMsg);
            threadEnv->DeleteLocalRef(javaMsg);

            // 每轮都检查异常，避免一次异常导致后续调用全部失效
            if (threadEnv->ExceptionCheck()) {
                threadEnv->ExceptionDescribe();
                threadEnv->ExceptionClear();
            }
        }

        LOGI("native thread finished, detaching...");

        // ④ 收尾：释放全局引用 + 从 JVM 脱离当前线程
        threadEnv->DeleteGlobalRef(globalCallback);
        g_java_vm->DetachCurrentThread();   // detach 之后线程再调用 JNI 会崩溃
    }).detach();  // detach 让 std::thread 不阻塞调用者，也不会在析构时 terminate
}

// =============================================================================
// 二、注册表：Java 方法 <-> C++ 函数 的映射
//
// JNINativeMethod 三个字段：
//   name      : Java 侧的方法名
//   signature : JNI 类型签名
//   fnPtr     : C++ 函数指针（要强制转成 void*）
//
// 常用签名速查：
//   ()V        无参返回 void
//   ()Ljava/lang/String;          返回 String
//   (I)J       参数 int，返回 long
//   (I[Ljava/lang/String;)V       参数 int 和 String[]，返回 void
//   (Ljava/lang/Object;)V         参数任意对象
//   (J)Z       long -> boolean
// =============================================================================
static const JNINativeMethod gMethods[] = {
        {"dynamicEcho",       "(Ljava/lang/String;)Ljava/lang/String;",
                                                                          reinterpret_cast<void *>(dynamicEcho)},
        {"currentThreadInfo", "()Ljava/lang/String;",                     reinterpret_cast<void *>(currentThreadInfo)},
        {"startNativeThread", "(Lcom/test/app/democode/ndk/NativeCallback;)V",
                                                                          reinterpret_cast<void *>(startNativeThread)},
};

// =============================================================================
// 三、JNI_OnLoad —— .so 被 System.loadLibrary() 加载后由 JVM 自动调用
//
// 返回值必须是 JVM 支持的 JNI 版本；返回 JNI_ERR 表示加载失败。
// 这里顺便保存 JavaVM，供 native 子线程使用。
// =============================================================================
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void * /*reserved*/) {
    JNIEnv *env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) != JNI_OK) {
        LOGE("JNI_OnLoad: GetEnv failed");
        return JNI_ERR;
    }

    g_java_vm = vm;   // 保存进程级 JavaVM

    jclass bridgeClass = env->FindClass("com/test/app/democode/ndk/NativeBridge");
    if (bridgeClass == nullptr) {
        LOGE("JNI_OnLoad: NativeBridge class not found");
        return JNI_ERR;
    }

    jint methodCount = static_cast<jint>(sizeof(gMethods) / sizeof(gMethods[0]));
    jint result = env->RegisterNatives(bridgeClass, gMethods, methodCount);
    if (result != JNI_OK) {
        LOGE("JNI_OnLoad: RegisterNatives failed, code=%d", result);
        return JNI_ERR;
    }

    env->DeleteLocalRef(bridgeClass);

    LOGI("JNI_OnLoad: %d native methods registered, JNI version 0x%x",
         methodCount, JNI_VERSION_1_6);
    return JNI_VERSION_1_6;
}

// 可选：.so 卸载时回调。真实项目里一般用来清理全局资源。
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM * /*vm*/, void * /*reserved*/) {
    LOGI("JNI_OnUnload: library unloaded");
}
