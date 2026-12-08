package com.test.app.democode.ndk

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.test.app.democode.BackButton

/**
 * NdkActivity —— JNI / NDK 综合示例页。
 *
 * 页面按「一个知识点一个按钮」组织，点击后把结果追加到下方日志区：
 *
 * | 按钮                | 涉及知识点                                            |
 * |---------------------|------------------------------------------------------|
 * | 基础字符串          | 静态注册、jstring 的创建与释放                         |
 * | 阶乘                | 基本类型传参/返回、native 抛 Java 异常                  |
 * | 字符串反转          | GetStringUTFChars / ReleaseStringUTFChars 配对         |
 * | int 数组求和        | 基本类型数组、isCopy 与 JNI_ABORT                      |
 * | 字符串切分          | 返回对象数组、局部引用 DeleteLocalRef                   |
 * | native 回调 Java    | GetMethodID + CallVoidMethod、ExceptionCheck           |
 * | 修改 Java 对象字段  | GetFieldID + Get/SetIntField、@JvmField                |
 * | 动态注册            | JNI_OnLoad + RegisterNatives                          |
 * | 当前 native 线程    | JNI 调用在调用方线程同步执行                             |
 * | native 子线程回调   | NewGlobalRef、AttachCurrentThread、线程内回调 UI 切换   |
 * | 性能对比            | 纯计算在 native 与 Kotlin 的耗时差异                     |
 * | 清理日志            | —                                                     |
 *
 * 所有 native 侧的 LOGI/LOGE 都能用 `adb logcat -s NdkDemo` 查看。
 */
class NdkActivity : AppCompatActivity() {

    /** 页面日志。mutableStateOf 让它变化时自动触发 Compose 重组刷新 UI。 */
    private var logText by mutableStateOf("")

    /** 主线程 Handler，用于把 native 子线程的回调切回 UI 线程 */
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!NativeBridge.isLibraryLoaded) {
            // .so 加载失败时不要继续调用 external 方法，否则直接 UnsatisfiedLinkError
            appendLog("❌ libndkdemo.so 加载失败，请检查 CMake 配置与 abiFilters")
        } else {
            appendLog("✅ libndkdemo.so 加载成功")
        }

        setContentView(
            ComposeView(this).apply {
                setContent {
                    NdkScreen(
                        logText = logText,
                        enabled = NativeBridge.isLibraryLoaded,
                        onAction = ::handleAction
                    )
                }
            }
        )
    }

    /** 统一的分发入口：把按钮枚举映射到具体调用，UI 层只负责发事件 */
    private fun handleAction(action: DemoAction) {
        if (!NativeBridge.isLibraryLoaded) {
            appendLog("库未加载，跳过一次")
            return
        }

        // JNI 调用异常（比如 native 抛出的 IllegalArgumentException）必须捕获，
        // 否则会直接导致 App 崩溃
        try {
            when (action) {
                DemoAction.STRING -> {
                    appendLog("stringFromJni() = ${NativeBridge.stringFromJni()}")
                }

                DemoAction.FACTORIAL -> {
                    val n = 10
                    appendLog("factorial($n) = ${NativeBridge.factorial(n)}")
                    // 负数会让 native 抛 IllegalArgumentException，演示异常传递
                    runCatching { NativeBridge.factorial(-1) }
                        .onFailure { appendLog("factorial(-1) 抛出：${it.javaClass.simpleName}: ${it.message}") }
                }

                DemoAction.REVERSE -> {
                    val text = "Hello NDK 你好"
                    appendLog("reverseString(\"$text\") = ${NativeBridge.reverseString(text)}")
                }

                DemoAction.SUM_ARRAY -> {
                    val array = intArrayOf(1, 2, 3, 4, 5, 100)
                    appendLog("sumIntArray(${array.toList()}) = ${NativeBridge.sumIntArray(array)}")
                }

                DemoAction.SPLIT -> {
                    val array = NativeBridge.splitToArray("a,b,c,hello", ',')
                    appendLog("splitToArray -> ${array.contentToString()}")
                }

                DemoAction.CALLBACK -> {
                    appendLog("callJavaCallback(\"ping\") ... 看 logcat 的 onNativeMessage")
                    NativeBridge.callJavaCallback("ping")
                    appendLog("回调已返回（回调与本次调用在同一线程同步执行）")
                }

                DemoAction.FIELD -> {
                    val counter = Counter(41)
                    val newValue = NativeBridge.incrementCounter(counter)
                    appendLog("incrementCounter: 41 -> $newValue，Kotlin 侧读到 ${counter.value}")
                }

                DemoAction.DYNAMIC -> {
                    appendLog("dynamicEcho(\"hi\") = ${NativeBridge.dynamicEcho("hi")}")
                }

                DemoAction.THREAD_INFO -> {
                    val info = NativeBridge.currentThreadInfo()
                    appendLog("currentThreadInfo() = $info")
                    appendLog("Kotlin 侧线程：${Thread.currentThread().name}")
                    appendLog("→ native 侧 tid 与 Kotlin 侧线程一致，说明 JNI 调用就在调用方线程上同步执行")
                }

                DemoAction.NATIVE_THREAD -> startNativeThreadDemo()

                DemoAction.PERF -> runPerformanceCompare()

                DemoAction.CLEAR -> logText = ""
            }
        } catch (t: Throwable) {
            appendLog("❌ ${action.name} 执行失败：${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /**
     * native 子线程演示。
     *
     * 关键点：回调发生在 **native 子线程**，Compose 的 state 必须在主线程更新，
     * 所以这里用 mainHandler.post 切回主线程。
     * （如果直接在子线程里改 logText，会触发
     *   "Reading a state that was created after the snapshot was taken" 之类的异常）
     */
    private fun startNativeThreadDemo() {
        appendLog("启动 native 子线程（约 1.2s 后陆续回调）...")
        NativeBridge.startNativeThread(object : NativeCallback {
            override fun onProgress(progress: Int, message: String) {
                // 当前回调线程如下，可用 logcat 验证确实是 NdkDemoWorker
                val threadName = Thread.currentThread().name
                mainHandler.post {
                    appendLog("[$progress/3] $message  (callback thread=$threadName)")
                }
            }
        })
    }

    /**
     * 性能对比：同样一段纯计算，分别用 native 和 Kotlin 跑，打印耗时。
     *
     * 注意这只是教学演示：现代 ART 的 JIT/AOT 已经很强，
     * 小循环里 native 未必更快，JNI 本身还有跨语言调用开销。
     * 真正值得用 NDK 的场景是：图像/音视频处理、加解密、已有 C/C++ 库复用等。
     */
    private fun runPerformanceCompare() {
        val count = 10_000_000

        val nativeStart = System.nanoTime()
        val nativeSum = NativeBridge.sumOfSquaresNative(count)
        val nativeCost = (System.nanoTime() - nativeStart) / 1_000_000.0

        val kotlinStart = System.nanoTime()
        var kotlinSum = 0L
        for (i in 1..count) {
            kotlinSum += i.toLong() * i
        }
        val kotlinCost = (System.nanoTime() - kotlinStart) / 1_000_000.0

        appendLog("sum(1²..${count}²)：native=$nativeSum / kotlin=$kotlinSum")
        appendLog("耗时：native=${"%.2f".format(nativeCost)}ms, kotlin=${"%.2f".format(kotlinCost)}ms")
        appendLog("（含 JNI 调用开销，结果仅供参考）")
    }

    private fun appendLog(message: String) {
        runOnUiThread {
            logText = if (logText.isEmpty()) message else "$logText\n$message"
        }
    }
}

/** 页面上每个可点击项对应一个动作，避免在 UI 里写 when + 字符串 */
private enum class DemoAction(val title: String, val desc: String) {
    STRING("基础字符串", "static JNI + jstring"),
    FACTORIAL("阶乘", "int 入参 / long 返回 / native 抛异常"),
    REVERSE("字符串反转", "GetStringUTFChars 配对释放"),
    SUM_ARRAY("int 数组求和", "GetIntArrayElements + JNI_ABORT"),
    SPLIT("字符串切分", "返回对象数组 String[]"),
    CALLBACK("native 回调 Java", "GetMethodID + CallVoidMethod"),
    FIELD("修改 Java 对象字段", "GetFieldID + SetIntField"),
    DYNAMIC("动态注册", "JNI_OnLoad + RegisterNatives"),
    THREAD_INFO("当前 native 线程", "验证调用线程"),
    NATIVE_THREAD("native 子线程回调", "NewGlobalRef + AttachCurrentThread"),
    PERF("性能对比", "native vs Kotlin 纯计算"),
    CLEAR("清理日志", ""),
}

@Composable
private fun NdkScreen(
    logText: String,
    enabled: Boolean,
    onAction: (DemoAction) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp)
    ) {
        BackButton()
        Spacer(modifier = Modifier.height(16.dp))
        BasicText(
            text = "NDK / JNI Demo",
            style = TextStyle(
                color = Color.Black,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        BasicText(
            text = if (enabled) "libndkdemo.so 已加载，点击任意项体验" else "libndkdemo.so 加载失败",
            style = TextStyle(
                color = if (enabled) Color(0xFF2E7D32) else Color(0xFFC62828),
                fontSize = 13.sp
            )
        )
        Spacer(modifier = Modifier.height(16.dp))

        DemoAction.entries.forEach { action ->
            NdkButton(action = action, onClick = { onAction(action) })
        }

        Spacer(modifier = Modifier.height(16.dp))
        BasicText(
            text = "执行日志",
            style = TextStyle(
                color = Color.Black,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = Modifier.height(8.dp))
        BasicText(
            text = logText.ifEmpty { "(暂无日志)" },
            style = TextStyle(
                color = Color(0xFF333333),
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace
            )
        )
        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun NdkButton(
    action: DemoAction,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    ) {
        BasicText(
            text = action.title,
            style = TextStyle(
                color = Color.Black,
                fontSize = 16.sp
            )
        )
        if (action.desc.isNotEmpty()) {
            BasicText(
                text = action.desc,
                style = TextStyle(
                    color = Color(0xFF888888),
                    fontSize = 12.sp
                )
            )
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0xFFE0E0E0))
    )
}
