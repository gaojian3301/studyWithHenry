// =============================================================================
// native-lib.cpp —— JNI「静态注册」示例
//
// 静态注册：C++ 函数名必须按照固定格式书写，JVM 加载 .so 时会自动按名字匹配。
//
//     Java_ + 包名(下划线替换点) + _ + 类名 + _ + 方法名
//
// 本例对应的类是 com.test.app.democode.ndk.NativeBridge，于是：
//     Java_com_test_app_democode_ndk_NativeBridge_stringFromJni
//                                  ^^^^^ ^^^^^^^^^^^^
//                                  包名    类名
//
// 缺点：名字又长又容易写错，且无法"一对多"重载映射；
// 优点：不用额外写注册代码，一看函数名就知道对应哪个 Java 方法。
// 对比请看 dynamic-register.cpp 里的动态注册。
// =============================================================================

#include "native-common.h"

#include <cstring>      // strlen / memcpy
#include <string>
#include <vector>
#include <algorithm>    // std::sort
#include <chrono>       // 高精度计时
#include <thread>       // std::this_thread::sleep_for

// extern "C"：告诉 C++ 编译器"别做名称修饰（name mangling）"，
// 否则符号会变成 _Z36Java_com_test_... 这种，JVM 就找不到了。
extern "C" {

// -----------------------------------------------------------------------------
// 示例 1：最基础的 JNI 调用，返回一个 jstring
//
// JNI 约定：
//   1. 第一个参数 JNIEnv* env  —— 当前线程的 JNI 环境，所有 JNI 函数都靠它调用
//   2. 第二个参数 jobject thiz —— 调用这个 native 方法的 Java 对象（this）
//      如果 native 方法是 static 的，则这里是 jclass 而不是 jobject
// -----------------------------------------------------------------------------
JNIEXPORT jstring JNICALL
Java_com_test_app_democode_ndk_NativeBridge_stringFromJni(JNIEnv *env, jobject /*thiz*/) {
    // 注意：thiz 用不到时可以写成 /*thiz*/ 这种注释形式，避免编译器的未使用警告

    std::string hello = "Hello from C++ (" + std::to_string(sizeof(void *) * 8) + "-bit)";
    // NewStringUTF 会拷贝一份 UTF-8 字符串到 Java 堆，返回的 jstring 由 JVM 管理
    return env->NewStringUTF(hello.c_str());
}

// -----------------------------------------------------------------------------
// 示例 2：Java 传参 -> C++ 计算 -> 回传
//
// jint / jlong / jdouble 等基本类型可以和 C++ 的 int / long long / double 直接转换，
// 不需要像对象那样通过 JNI 函数去读写。
// -----------------------------------------------------------------------------
JNIEXPORT jlong JNICALL
Java_com_test_app_democode_ndk_NativeBridge_factorial(JNIEnv *env, jobject /*thiz*/, jint n) {
    if (n < 0) {
        // 从 native 抛 Java 异常：ThrowNew(异常类, 消息)
        jclass illegalArg = env->FindClass("java/lang/IllegalArgumentException");
        env->ThrowNew(illegalArg, "n must be >= 0");
        return -1;  // 抛出异常后必须 return，Java 侧会立刻收到异常
    }

    // 用 jlong 累乘，避免 jint 溢出（13! 就已经超过 int 上限）
    jlong result = 1;
    for (jint i = 2; i <= n; ++i) {
        result *= i;
    }
    LOGI("factorial(%d) = %lld", n, static_cast<long long>(result));
    return result;
}

// -----------------------------------------------------------------------------
// 示例 3：字符串处理
//
// jstring 不能直接当 char* 用，必须：
//   1. GetStringUTFChars 拿到 UTF-8 指针（ModifyUTF-8 时用 isCopy 判断）
//   2. 用完必须 ReleaseStringUTFChars，否则内存泄漏
// -----------------------------------------------------------------------------
JNIEXPORT jstring JNICALL
Java_com_test_app_democode_ndk_NativeBridge_reverseString(
        JNIEnv *env, jobject /*thiz*/, jstring input) {

    if (input == nullptr) {
        return env->NewStringUTF("");
    }

    // GetStringUTFChars 得到的指针必须成对 Release
    const char *chars = env->GetStringUTFChars(input, nullptr);
    if (chars == nullptr) {
        return nullptr;  // 内存不足时 JVM 会抛 OutOfMemoryError
    }

    std::string text(chars);
    env->ReleaseStringUTFChars(input, chars);   // 及时释放，别忘！

    std::reverse(text.begin(), text.end());
    return env->NewStringUTF(text.c_str());
}

// -----------------------------------------------------------------------------
// 示例 4：int 数组求和（基本类型数组）
//
// 基本类型数组（jintArray / jbyteArray ...）用 GetXxxArrayElements 拿指针；
// 对象数组（jobjectArray）必须逐个 GetObjectArrayElement。
// -----------------------------------------------------------------------------
JNIEXPORT jint JNICALL
Java_com_test_app_democode_ndk_NativeBridge_sumIntArray(
        JNIEnv *env, jobject /*thiz*/, jintArray array) {

    if (array == nullptr) {
        return 0;
    }

    jsize length = env->GetArrayLength(array);
    // isCopy 会告诉我们 JVM 是否拷贝了一份数组：
    //   有拷贝 -> 修改后需要 Release(..., 0) 写回
    //   没拷贝 -> 直接改的是 Java 堆里的原数组
    jboolean isCopy = JNI_FALSE;
    jint *elements = env->GetIntArrayElements(array, &isCopy);
    if (elements == nullptr) {
        return 0;
    }

    jint sum = 0;
    for (jsize i = 0; i < length; ++i) {
        sum += elements[i];
    }

    // mode = JNI_ABORT 表示"我只读不写"，让 JVM 直接丢弃拷贝，省一次回写
    env->ReleaseIntArrayElements(array, elements, JNI_ABORT);

    LOGI("sumIntArray: length=%d isCopy=%d sum=%d", length, isCopy, sum);
    return sum;
}

// -----------------------------------------------------------------------------
// 示例 5：返回对象数组 String[]
//
// 1. 用 FindClass 找 java/lang/String
// 2. NewObjectArray 分配数组
// 3. 逐个 SetObjectArrayElement 填充
// -----------------------------------------------------------------------------
JNIEXPORT jobjectArray JNICALL
Java_com_test_app_democode_ndk_NativeBridge_splitToArray(
        JNIEnv *env, jobject /*thiz*/, jstring input, jchar separator) {

    if (input == nullptr) {
        return env->NewObjectArray(0, env->FindClass("java/lang/String"), nullptr);
    }

    const char *chars = env->GetStringUTFChars(input, nullptr);
    std::string text(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(input, chars);

    // 按分隔符切分
    std::vector<std::string> parts;
    std::string current;
    for (char c : text) {
        if (static_cast<jchar>(static_cast<unsigned char>(c)) == separator) {
            parts.push_back(current);
            current.clear();
        } else {
            current.push_back(c);
        }
    }
    parts.push_back(current);

    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray result = env->NewObjectArray(
            static_cast<jsize>(parts.size()), stringClass, nullptr);

    for (jsize i = 0; i < static_cast<jsize>(parts.size()); ++i) {
        jstring item = env->NewStringUTF(parts[i].c_str());
        env->SetObjectArrayElement(result, i, item);
        env->DeleteLocalRef(item);  // 循环里创建的大量临时引用要及时删，否则可能撑爆局部引用表(默认 512 个)
    }
    // stringClass 是局部引用，函数返回后 JVM 自动释放，无需手动 DeleteLocalRef
    return result;
}

// -----------------------------------------------------------------------------
// 示例 6：回调 Java 方法（native -> Java）
//
// 步骤：
//   1. GetObjectClass 拿到调用者的类
//   2. GetMethodID 拿到方法 ID（类似反射）
//   3. CallVoidMethod / CallIntMethod ... 调用
//
// 注意：这里调用的是"主线程"，可以放心使用传入的 env。
// 如果要在 native 子线程里回调，必须 AttachCurrentThread（见 dynamic-register.cpp）
// -----------------------------------------------------------------------------
JNIEXPORT void JNICALL
Java_com_test_app_democode_ndk_NativeBridge_callJavaCallback(
        JNIEnv *env, jobject thiz, jstring message) {

    const char *msgChars = env->GetStringUTFChars(message, nullptr);
    std::string msg = msgChars ? msgChars : "";
    if (msgChars) env->ReleaseStringUTFChars(message, msgChars);

    jclass clazz = env->GetObjectClass(thiz);
    // 签名 "(Ljava/lang/String;)V"：
    //   ( Ljava/lang/String; ) -> 参数是 String
    //   V                     -> 返回值 void
    // 其它常用签名：I=int  J=long  Z=boolean  D=double  [I=int[]  Ljava/lang/String;=String
    // 对象用 L...; 包裹，数组前面加 [，基本类型用单字母。
    jmethodID methodId = env->GetMethodID(clazz, "onNativeMessage", "(Ljava/lang/String;)V");

    if (methodId == nullptr) {
        LOGE("method onNativeMessage(String) not found!");
        return;
    }

    jstring javaMsg = env->NewStringUTF(msg.c_str());
    env->CallVoidMethod(thiz, methodId, javaMsg);
    env->DeleteLocalRef(javaMsg);

    // CallVoidMethod 之后 Java 侧可能抛了异常，用 ExceptionCheck 检查
    if (env->ExceptionCheck()) {
        env->ExceptionDescribe();   // 把异常信息打到 logcat，调试用
        env->ExceptionClear();      // 清掉，不然后续 JNI 调用都会失败
    }
}

// -----------------------------------------------------------------------------
// 示例 7：性能对比素材 —— 在 native 侧做一段耗时计算
//
// 用 std::chrono::high_resolution_clock 计时并返回微秒数，
// 方便 Java 侧和自己用 Kotlin 写的同样算法做对比。
// -----------------------------------------------------------------------------
JNIEXPORT jlong JNICALL
Java_com_test_app_democode_ndk_NativeBridge_sumOfSquaresNative(
        JNIEnv *env, jobject /*thiz*/, jint count) {

    auto start = std::chrono::high_resolution_clock::now();

    jlong sum = 0;
    for (jint i = 1; i <= count; ++i) {
        sum += static_cast<jlong>(i) * i;
    }

    auto end = std::chrono::high_resolution_clock::now();
    auto micros = std::chrono::duration_cast<std::chrono::microseconds>(end - start).count();
    LOGI("native sumOfSquares(%d)=%lld takes %lld us", count, static_cast<long long>(sum),
         static_cast<long long>(micros));
    return sum;
}

// -----------------------------------------------------------------------------
// 示例 8：从 native 修改 Java 对象的字段
//
// 用一个简单的 Java bean（Counter），演示 Get/Set Field 的流程。
// -----------------------------------------------------------------------------
JNIEXPORT jint JNICALL
Java_com_test_app_democode_ndk_NativeBridge_incrementCounter(
        JNIEnv *env, jobject /*thiz*/, jobject counter) {

    if (counter == nullptr) {
        return 0;
    }

    jclass counterClass = env->GetObjectClass(counter);
    jfieldID valueFieldId = env->GetFieldID(counterClass, "value", "I");  // I = int
    if (valueFieldId == nullptr) {
        LOGE("field 'value' not found in Counter");
        return 0;
    }

    jint oldValue = env->GetIntField(counter, valueFieldId);
    jint newValue = oldValue + 1;
    env->SetIntField(counter, valueFieldId, newValue);

    LOGI("Counter.value: %d -> %d", oldValue, newValue);
    return newValue;
}

}  // extern "C"
