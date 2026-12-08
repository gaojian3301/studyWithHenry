# =============================================================================
# CMakeLists.txt —— NDK 原生库构建脚本
#
# Android Studio 通过 CMake 把 .cpp 源码编译成 lib<名字>.so，
# 再打包进 APK 的 lib/<abi>/ 目录里；Kotlin 侧用 System.loadLibrary("ndkdemo")
# 就能加载。所以这里的 target 名字必须和 System.loadLibrary 的参数一致：
#
#   add_library(ndkdemo SHARED ...)  ->  libndkdemo.so
#   System.loadLibrary("ndkdemo")    ->  加载 libndkdemo.so
# =============================================================================

# CMake 最低版本。Android SDK 自带的 CMake 目前主流是 3.22.1
cmake_minimum_required(VERSION 3.22.1)

# 工程名，下面用 ${CMAKE_PROJECT_NAME} 当作库名，省得重复写
project("ndkdemo")

# C++ 标准：JNI 里常用 std::string / std::thread / std::sort，C++17 足够
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# -----------------------------------------------------------------------------
# 编译一个 SHARED（动态链接库，即 .so）目标
#   native-lib.cpp       : 静态注册方式的 JNI 示例（Java_包名_类名_方法名）
#   dynamic-register.cpp : 动态注册方式的示例（JNI_OnLoad + RegisterNatives）
# 两个 .cpp 编译进同一个 .so，因此它们共享同一个 JNI_OnLoad。
# -----------------------------------------------------------------------------
add_library(
        ${CMAKE_PROJECT_NAME}
        SHARED
        native-lib.cpp
        dynamic-register.cpp
)

# -----------------------------------------------------------------------------
# 链接 NDK 提供的系统库（都是 NDK sysroot 里的「stub 桩库」，不是真实实现）
#
#   log     : 提供 __android_log_print 等日志函数。
#             ★ 少了它必定报错：ld.lld: error: undefined symbol: __android_log_print
#             （实测验证过，不是可选项）
#
#   android : 提供 NDK 的「Java 无关」原生 API，主要是 AssetManager / ANativeWindow /
#             AConfiguration / ALooper 等。符号前缀是 AAsset_ / ANativeWindow_ / ALooper_。
#             本项目其实没用到这些 API，因此这一行可以删掉，仅作演示保留。
#
# 为什么叫 stub（桩库）：
#   NDK 里的 liblog.so 只有 13KB，里面每个函数都没有真正实现（函数体为空），
#   只负责让链接器"知道符号存在"，好让编译能通过。
#   真实实现 75KB，在设备的 /system/lib64/liblog.so 上，由系统在运行时加载。
#
# 一句话总结：所有 NDK 系统库（liblog/libandroid/libjnigraphics/EGL/GLESv3…）
#   都来自 NDK 自带的 sysroot，源码不用你提供，也不需要打包进 APK，
#   只要在 target_link_libraries 里写上名字即可。
#
# 常用可链接的库名字速查：
#   log        __android_log_print
#   android    AAsset_* / ANativeWindow_*
#   jnigraphics NdkBitmap 相关（AndroidBitmap_lockPixels）
#   EGL eglCreateContext 等          GLESv2 / GLESv3  OpenGL ES
#   OpenSLES   音频                  z  zlib 压缩
#   vulkan     Vulkan
# -----------------------------------------------------------------------------
target_link_libraries(
        ${CMAKE_PROJECT_NAME}
        android
        log
)
