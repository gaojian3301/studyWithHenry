# C 语言入门详解：从编译链接到多文件工程

> 目标：你可能有其他语言基础（Java/Kotlin/Python），但没系统学过 C，或者只会写单文件小程序。本文帮你建立完整的 C 语言心智地图，重点讲清两件事：**一个 `.c` 文件是怎么变成可执行程序的**，以及**多个 `.c` 文件和 `.h` 文件到底是怎么关联起来的**。
>
> 阅读建议：第一次先按顺序读 **第 2、4、5、7 章**（全局地图 → 第一个程序 → 编译四阶段 → 多文件工程），第 6 章语法当工具书查，第 10 章排错手册收藏备用。
>
> 环境说明：命令以 GCC（Linux/macOS/MinGW-w64）为主，MSVC 的对应写法会单独标出。

---

## 目录

1. [一句话版本](#1-一句话版本)
2. [先建立全局地图](#2-先建立全局地图)
3. [C 语言是什么](#3-c-语言是什么)
4. [第一个 C 程序](#4-第一个-c-程序)
5. [编译四阶段：预处理、编译、汇编、链接](#5-编译四阶段预处理编译汇编链接)
6. [C 语言核心语法速览](#6-c-语言核心语法速览)
7. [多文件工程：.c 与 .h 如何关联（重点）](#7-多文件工程c-与-h-如何关联重点)
8. [头文件的设计规范](#8-头文件的设计规范)
9. [跨文件共享：extern、static 与 inline](#9-跨文件共享externstatic-与-inline)
10. [常见编译与链接错误](#10-常见编译与链接错误)
11. [构建工具：Makefile 与 CMake](#11-构建工具makefile-与-cmake)
12. [调试与内存检查](#12-调试与内存检查)
13. [常见误区 FAQ](#13-常见误区-faq)
14. [学习路线与练习](#14-学习路线与练习)
15. [命令与语法速查表](#15-命令与语法速查表)

---

## 1. 一句话版本

如果只记六句话，记这六句：

| 概念 | 一句话 |
|---|---|
| **C 语言** | 贴近硬件、没有运行时兜底的过程式语言，你申请的内存要自己释放，你越界的数组没人拦你 |
| **编译** | 把人类写的文本翻译成机器码的过程，分为预处理、编译、汇编、链接四个阶段 |
| **编译单元** | 每个 `.c` 文件连同它 `#include` 进来的 `.h` 内容，组成一个独立编译的单元，各自产出一个 `.o` |
| **头文件 `.h`** | 只是被预处理器"复制粘贴"进 `.c` 的声明清单，本身不参与编译和链接 |
| **声明 vs 定义** | 声明说"有这么个东西"，定义说"它就在这里"；编译只检查声明，链接才找定义 |
| **链接** | 把多个 `.o` 的符号表对起来：没找到定义 → `undefined reference`，找到多份定义 → `multiple definition` |

整篇文档其实就在反复回答两个问题：**编译器一次只看一个 `.c` 文件，它怎么知道别的文件里有什么？多个 `.o` 最后怎么拼成一个程序？**

---

## 2. 先建立全局地图

### 2.1 从源码到进程的完整旅程

以多文件项目为例，你在终端敲下 `gcc src/main.c src/math_utils.c -o app && ./app`：

```
                 ┌─────────────────────────────────────────────┐
                 │               源文件（文本）                  │
                 │   main.c          math_utils.c              │
                 │      │ #include "math_utils.h"               │
                 └──────┼───────────────────┬──────────────────┘
                        │                   │
             ┌──────────▼──────────┐  ┌─────▼───────────────┐
             │  预处理 gcc -E       │  │  预处理              │
             │  main.i             │  │  math_utils.i       │
             └──────────┬──────────┘  └─────┬───────────────┘
                        │                   │
             ┌──────────▼──────────┐  ┌─────▼───────────────┐
             │  编译 gcc -S         │  │  编译                │
             │  main.s             │  │  math_utils.s       │
             └──────────┬──────────┘  └─────┬───────────────┘
                        │                   │
             ┌──────────▼──────────┐  ┌─────▼───────────────┐
             │  汇编 gcc -c         │  │  汇编                │
             │  main.o             │  │  math_utils.o       │
             │  符号: U add, T main │  │  符号: T add, T ... │
             └──────────┬──────────┘  └─────┬───────────────┘
                        │                   │
                        └─────────┬─────────┘
                                  │  链接 ld
                                  ▼
                        ┌──────────────────┐
                        │  可执行文件 app    │  符号解析完成、地址重定位完成
                        └────────┬─────────┘
                                 │  运行（OS 加载器）
                                 ▼
                        ┌──────────────────┐
                        │  进程：代码段、    │
                        │  数据段、堆、栈    │
                        └──────────────────┘
```

关键认知：

- **每个 `.c` 独立编译**。`main.c` 编译时完全看不到 `math_utils.c` 的内容，它只知道头文件里写的声明。
- **头文件在预处理阶段就被"复制"进 `.c`**，之后就消失了，不会单独生成 `.o`。
- **`.o` 里有符号表**：它记录"我定义了哪些符号（T）""我引用了但还没找到的符号（U）"。
- **链接器只做符号匹配和地址重定位**，它不关心语法，也不看头文件。

### 2.2 你需要建立的三个层次

| 层次 | 你写的东西 | 谁处理它 | 处理时机 |
|---|---|---|---|
| 文本层 | `.c`、`.h` | 预处理器 | 编译前，纯文本替换 |
| 目标层 | `.o` / `.obj`、`.a` / `.lib`、`.so` / `.dll` | 编译器、汇编器、归档器 | 编译阶段 |
| 程序层 | 可执行文件（ELF / PE / Mach-O） | 链接器 | 链接阶段 |

搞混这三个层次，就会出现"我明明写了啊，为什么报未定义"这种经典困惑。

---

## 3. C 语言是什么

### 3.1 定位

C 语言诞生于 1972 年（贝尔实验室，Dennis Ritchie），最初是为了重写 Unix。它的特点：

- **过程式**：程序由函数和语句组成，没有类和对象。
- **静态类型、弱类型检查**：类型在编译期确定，但隐式转换很多（`int` 和 `double` 随便混用）。
- **贴近硬件**：指针、位运算、手动内存管理，能直接操作内存布局。
- **编译型**：源码先编译成机器码再运行，没有虚拟机。
- **运行时极小**：几乎不依赖运行时库（除了 libc），因此可以写操作系统内核、嵌入式固件。
- **不安全**：数组越界、野指针、缓冲区溢出编译器都不管，这是 C 灵活性的代价。

### 3.2 应用场景

| 领域 | 例子 |
|---|---|
| 操作系统 | Linux 内核、Windows 内核部分、RTOS |
| 嵌入式 | 单片机、车载 ECU、物联网设备 |
| 底层库 | libc、OpenSSL、SQLite、zlib、FFmpeg |
| 语言运行时 | JVM、Python 解释器、Lua 解释器（大量 C 代码） |
| 高性能计算 | 数值计算、音视频编解码 |
| 其他语言的基石 | C++ 兼容 C；Java 的 JNI、Android NDK 底层都是 C/C++ |

### 3.3 标准与编译器

| 标准 | 年份 | 常用编译选项 | 关键变化 |
|---|---|---|---|
| C89 / C90 | 1989/1990 | `-std=c89` | 第一个正式标准 |
| C99 | 1999 | `-std=c99` | `//` 注释、`for` 内声明变量、变长数组、`stdint.h` |
| C11 | 2011 | `-std=c11` | `_Atomic`、线程、`_Generic`、匿名结构体 |
| C17 / C18 | 2017/2018 | `-std=c17` | 修 bug 为主 |
| C23 | 2023 | `-std=c23` | `nullptr`、`bool` 成为关键字、`typeof` 等 |

常见编译器：

- **GCC**：GNU 编译器集合，Linux 默认。
- **Clang**：LLVM 前端，macOS 默认，错误提示更友好。
- **MSVC**：Visual Studio 自带，Windows 原生。
- **MinGW-w64 / MSYS2**：Windows 上的 GCC 移植版。

建议学习时固定 `-std=c11` 或 `-std=c17`，并加上警告选项（见第 12 章）。

### 3.4 C 程序的生命周期

```
编写 .c/.h  →  预处理  →  编译  →  汇编  →  链接  →  可执行文件  →  运行
```

注意：C 没有"包管理器"概念（现代有 vcpkg/conan，但不是语言层面的）。C 也没有模块系统（C++20 的 module 不算 C 的），**头文件 + 链接就是 C 的模块机制**——这正是第 7 章要讲的核心。

---

## 4. 第一个 C 程序

### 4.1 代码

`hello.c`：

```c
#include <stdio.h>

int main(void) {
    printf("Hello, C!\n");
    return 0;
}
```

逐行解释：

- `#include <stdio.h>`：预处理指令，把标准输入输出头文件的内容复制进来，这样编译器才知道 `printf` 的声明。
- `int main(void)`：程序入口函数，返回 `int`，`void` 表示不接受参数。标准写法还有 `int main(int argc, char *argv[])`。
- `printf(...)`：标准库函数，向标准输出打印格式化文本。`\n` 是换行符。
- `return 0;`：返回 0 表示程序正常结束（`EXIT_SUCCESS`）。

### 4.2 编译运行

```bash
# 一步到位：编译 + 链接，默认生成 a.out（Windows 下是 a.exe）
gcc hello.c -o hello
./hello
# 输出：Hello, C!
```

Windows PowerShell：

```powershell
gcc hello.c -o hello.exe
.\hello.exe
```

MSVC（开发者命令提示符）：

```bat
cl hello.c
hello.exe
```

### 4.3 一步到位背后发生了什么

`gcc hello.c -o hello` 看起来是一条命令，实际上 GCC 驱动依次调用了：

1. `cc1`（预处理器 + 编译器）→ 生成汇编
2. `as`（汇编器）→ 生成目标文件
3. `collect2` / `ld`（链接器）→ 链接 libc，生成可执行文件

可以用 `gcc -v hello.c -o hello` 看到完整的子命令调用链。

---

## 5. 编译四阶段：预处理、编译、汇编、链接

这是理解 C 语言构建机制的基石。下面用 `hello.c` 逐阶段拆解。

### 5.1 总览

| 阶段 | GCC 命令 | 输入 | 输出 | 工具 | 主要工作 |
|---|---|---|---|---|---|
| 预处理 | `gcc -E` | `.c` | `.i` | cpp | 展开 `#include`、`#define`、条件编译、删注释 |
| 编译 | `gcc -S` | `.i` | `.s` | cc1 | 词法/语法/语义分析、优化、生成汇编 |
| 汇编 | `gcc -c` | `.s` / `.c` | `.o` / `.obj` | as | 汇编翻译成机器码，生成目标文件 |
| 链接 | `gcc`（不带 `-c`） | `.o` + 库 | 可执行文件 | ld | 符号解析、重定位、合并段 |

> 口语里的"编译"通常指整个构建过程；严格意义上的"编译"只是第二阶段。

### 5.2 阶段一：预处理（Preprocessing）

```bash
gcc -E hello.c -o hello.i
```

预处理器只做文本级别的操作，不检查 C 语法：

1. **展开 `#include`**：把 `stdio.h` 以及它包含的所有头文件内容原样复制进来。一个 `#include <stdio.h>` 展开后可能有上千行。
2. **展开 `#define` 宏**：文本替换。
3. **处理条件编译**：`#if`、`#ifdef`、`#ifndef`、`#else`、`#elif`、`#endif`，根据宏是否定义决定保留或删除代码块。
4. **删除注释**：`/* ... */` 和 `// ...` 被替换成空格。
5. **保留行标记**：输出里会有 `# 1 "hello.c"` 这样的行，告诉编译器后续代码来自哪个文件哪一行，用于报错定位。

查看预处理结果：

```bash
gcc -E hello.c | tail -n 20      # 看展开后的末尾
gcc -E -P hello.c                # -P 去掉行标记
gcc -E -dM hello.c               # 只输出所有宏定义
```

常见预处理指令：

```c
#include <stdio.h>        // 系统头文件，尖括号
#include "my_header.h"    // 项目头文件，双引号

#define PI 3.14159        // 对象宏
#define MAX(a, b) ((a) > (b) ? (a) : (b))   // 函数宏，参数和整体都要加括号

#define DEBUG 1
#if DEBUG
    printf("debug mode\n");
#endif

#ifdef _WIN32
    // Windows 平台代码
#elif defined(__linux__)
    // Linux 平台代码
#endif

#ifndef MY_HEADER_H
#define MY_HEADER_H
// 头文件保护（见 7.7）
#endif
```

预处理常见坑：

- 宏是纯文本替换，没有类型检查，也没有作用域。`#define SQUARE(x) x*x` 在 `SQUARE(1+2)` 时会展开成 `1+2*1+2 = 5`，所以必须写成 `((x)*(x))`。
- 宏参数有副作用：`SQUARE(i++)` 会自增两次。
- 宏名全大写是惯例，用来和变量区分。
- 用 `-D` 可以在命令行定义宏：`gcc -DDEBUG=1 main.c`，等价于源码里 `#define DEBUG 1`。
- 用 `#undef` 取消宏定义。

### 5.3 阶段二：编译（Compilation）

```bash
gcc -S hello.i -o hello.s
# 也可以直接：gcc -S hello.c -o hello.s
```

编译器把预处理后的 C 代码翻译成**汇编代码**（与 CPU 架构相关，x86 和 ARM 的 `.s` 不同）。内部步骤：

1. **词法分析**：把字符流切成 token（关键字、标识符、字面量、运算符）。
2. **语法分析**：根据 C 语法构建抽象语法树（AST）。
3. **语义分析**：类型检查、作用域检查、函数声明匹配、隐式转换插入。缺分号、类型不匹配、未声明的变量等错误在这一步报出。
4. **中间代码生成与优化**：生成 IR，做常量折叠、死代码消除、循环优化等。
5. **目标代码生成**：生成汇编。

`hello.s` 片段（x86-64 Linux，AT&T 语法）：

```asm
        .section        .rodata
.LC0:
        .string "Hello, C!"
        .text
        .globl  main
main:
        pushq   %rbp
        movq    %rsp, %rbp
        leaq    .LC0(%rip), %rdi
        call    puts@PLT
        movl    $0, %eax
        popq    %rbp
        ret
```

注意：`printf("Hello, C!\n")` 被优化成了 `puts("Hello, C!")`，这就是编译器优化的体现。

常用优化选项：

| 选项 | 含义 |
|---|---|
| `-O0` | 不优化（默认，调试用） |
| `-O1` / `-O2` / `-O3` | 逐级增强优化 |
| `-Os` | 优化体积 |
| `-g` | 生成调试信息（DWARF），供 gdb 使用 |
| `-Wall -Wextra` | 打开常用警告 |
| `-Werror` | 把警告当错误 |
| `-std=c11` | 指定语言标准 |

### 5.4 阶段三：汇编（Assembly）

```bash
gcc -c hello.s -o hello.o
# 或者从 C 直接到目标文件：
gcc -c hello.c -o hello.o
```

汇编器把汇编指令翻译成机器指令，生成**可重定位目标文件**（Linux 上是 ELF 格式的 `.o`，Windows 上是 COFF/PE 格式的 `.obj`）。`.o` 不是纯二进制，它包含多个段和元数据：

| 段 / 表 | 内容 |
|---|---|
| `.text` | 机器指令（函数代码） |
| `.data` | 已初始化的全局变量和静态变量 |
| `.bss` | 未初始化（或初始化为 0）的全局/静态变量，不占文件空间，运行时清零 |
| `.rodata` | 只读数据（字符串字面量、常量） |
| `.symtab` | **符号表**：这个文件定义了哪些符号、引用了哪些符号 |
| `.rela.text` | **重定位表**：哪些地址还没填，需要链接器处理 |
| `.debug_*` | 调试信息（加了 `-g` 才有） |

查看 `.o` 的符号：

```bash
nm hello.o
# 输出类似：
#                  U puts
# 0000000000000000 T main
```

- `T`：定义在 `.text` 段的全局符号（有定义）。
- `U`：未定义（Undefined），引用了但本文件没实现，等链接器去找。
- `D` / `B`：已初始化 / 未初始化的全局数据。
- `t` / `d` / `b`（小写）：`static` 的本地符号，仅本文件可见。
- `R`：只读数据。

这正是多文件关联的关键：**每个 `.o` 都带着一张"我提供了什么、我还缺什么"的清单**。

其他常用工具：

```bash
objdump -d hello.o      # 反汇编 .text
readelf -S hello.o      # 查看段表
size hello.o            # 查看各段大小
```

### 5.5 阶段四：链接（Linking）

```bash
gcc hello.o -o hello
```

链接器（`ld`）把多个 `.o` 和库文件合并成最终可执行文件，主要做两件事：

#### 1）符号解析（Symbol Resolution）

每个 `.o` 都有一张符号表。链接器收集所有 `.o` 和库中的定义，为每个 `U`（未定义引用）找到唯一的 `T`（定义）。

- 找到了，皆大欢喜。
- 找不到 → **`undefined reference to 'xxx'`**（MSVC：`unresolved external symbol`）。
- 找到多份 → **`multiple definition of 'xxx'`**（MSVC：`LNK2005`）。

以 `main.c` 和 `math_utils.c` 为例：

```
main.o 符号表：        math_utils.o 符号表：
  U add                  T add
  U multiply             T multiply
  T main
```

链接器把 `main.o` 里的 `U add` 和 `math_utils.o` 里的 `T add` 对上号，把 `main.o` 里 `call add` 的占位地址填成 `add` 的真实地址——这就是重定位。

#### 2）重定位（Relocation）

编译单个 `.c` 时，编译器不知道 `add` 最终会被放在内存的哪个地址，所以先填一个占位值，并在重定位表里记一笔："这里要填 `add` 的地址"。链接器确定了所有段的最终布局后，统一回填这些地址。

#### 3）生成可执行文件

链接器把所有 `.o` 的 `.text` 合并、`.data` 合并、`.bss` 合并，加上启动代码（`_start`、`__libc_start_main`），生成 ELF（Linux）/ PE（Windows）/ Mach-O（macOS）可执行文件。

> 严格说程序的真正入口是 C 运行时启动代码 `_start`，它做完初始化后再调用你的 `main`。`main` 是 C 标准规定的入口函数。

#### 4）静态链接 vs 动态链接

| 方式 | 链接时机 | 产物 | 特点 |
|---|---|---|---|
| 静态链接 | 编译链接时把库代码复制进可执行文件 | `.a`（Linux）/ `.lib`（Windows） | 体积大、部署简单、无运行时依赖 |
| 动态链接 | 链接时只记录依赖，运行时由加载器加载 | `.so`（Linux）/ `.dll`（Windows）/ `.dylib`（macOS） | 体积小、库可共享、需要运行时找得到库 |

GCC 默认动态链接 libc：

```bash
gcc hello.o -o hello
ldd hello                # 查看依赖的动态库，会看到 libc.so.6
gcc hello.o -o hello-static -static   # 强制静态链接
```

常见链接选项：

```bash
gcc main.o math_utils.o -o app        # 普通链接
gcc main.o -L./lib -lmath -o app      # 链接库：-L 指定库目录，-l 指定库名
gcc main.c -lm -o app                 # 链接数学库 libm（用了 sqrt/sin 等需要）
gcc main.c -lpthread -o app           # 链接 pthread
```

> `-lm` 要放在源文件/目标文件**后面**，因为链接器按顺序解析，先看到 `-lm` 时还不知道后面有对 `sqrt` 的引用（GCC 默认 `--as-needed` 和从左到右扫描）。

### 5.6 对比：MSVC 的对应命令

| 阶段 | GCC | MSVC |
|---|---|---|
| 预处理 | `gcc -E hello.c -o hello.i` | `cl /P hello.c`（生成 `hello.i`） |
| 编译到汇编 | `gcc -S hello.c -o hello.s` | `cl /Fa hello.asm /c hello.c`（较新版本支持汇编输出） |
| 编译到目标文件 | `gcc -c hello.c -o hello.o` | `cl /c hello.c`（生成 `hello.obj`） |
| 链接 | `gcc hello.o -o hello` | `link hello.obj` 或直接 `cl hello.c` |
| 一步到位 | `gcc hello.c -o hello` | `cl hello.c` |
| 指定头文件目录 | `-Iinclude` | `/Iinclude` |
| 定义宏 | `-DDEBUG` | `/DDEBUG` |
| 警告 | `-Wall -Wextra` | `/W4` |
| 调试信息 | `-g` | `/Zi` |
| 输出名 | `-o app` | `/Fe:app.exe` |

---

## 6. C 语言核心语法速览

这一章不是语法大全，而是帮你快速建立"能看懂、能写小项目"的最小知识集。

### 6.1 基本数据类型

| 类型 | 典型大小（64 位 Linux） | 格式符 | 说明 |
|---|---|---|---|
| `char` | 1 字节 | `%c` | 字符，本质是小整数 |
| `short` | 2 字节 | `%hd` | 短整型 |
| `int` | 4 字节 | `%d` | 最常用的整数 |
| `long` | 8 字节（Windows 4 字节） | `%ld` | 平台相关 |
| `long long` | 8 字节 | `%lld` | 至少 64 位 |
| `float` | 4 字节 | `%f` | 单精度浮点 |
| `double` | 8 字节 | `%f` / `%lf`（scanf） | 双精度浮点 |
| `size_t` | 8 字节 | `%zu` | 无符号，表示大小 |
| `bool` | 1 字节 | `%d` | C99 起用 `<stdbool.h>` |

固定宽度整数（跨平台推荐）在 `<stdint.h>`：

```c
#include <stdint.h>
int8_t a = -1;
uint32_t b = 0xFFFFFFFFu;
int64_t c = 1000000000000LL;
```

### 6.2 变量、常量与作用域

```c
int global_var = 10;            // 全局变量：整个程序可见，默认初始化为 0

void func(void) {
    int local = 20;             // 局部变量：栈上分配，函数返回即失效
    static int counter = 0;     // 静态局部变量：只初始化一次，函数返回后仍保留
    counter++;
    const int limit = 100;      // 只读变量（不是编译期常量）
}
```

- 局部变量未初始化时是垃圾值，**必须初始化**。
- `const` 修饰的变量不能被修改，但它是运行期只读，不是 C++ 的编译期常量。
- 真正的编译期常量用 `#define` 或 `enum`。

### 6.3 运算符

```c
int a = 10, b = 3;
a + b;      // 13
a - b;      // 7
a * b;      // 30
a / b;      // 3（整数除法，向下取整）
a % b;      // 1（取余）
a++ / ++a;  // 自增
a > b ? a : b;  // 三目运算符

// 位运算
a & b;      // 按位与
a | b;      // 按位或
a ^ b;      // 按位异或
~a;         // 按位取反
a << 1;     // 左移
a >> 1;     // 右移
```

注意：

- 整数除法截断小数：`5 / 2 == 2`，要得到 `2.5` 需写 `5 / 2.0`。
- 逻辑运算符 `&&`、`||` 有短路特性。
- 优先级复杂，拿不准就加括号。

### 6.4 控制流

```c
if (cond) {
    // ...
} else if (cond2) {
    // ...
} else {
    // ...
}

switch (value) {
    case 1:
        // ...
        break;          // 忘了 break 会穿透到下一个 case
    case 2:
    case 3:
        // 2 和 3 共用
        break;
    default:
        break;
}

for (int i = 0; i < 10; i++) { /* ... */ }

while (cond) { /* ... */ }

do {
    // 至少执行一次
} while (cond);

// 跳转
for (int i = 0; i < 10; i++) {
    if (i == 5) continue;   // 跳过本次
    if (i == 8) break;      // 跳出循环
}
```

### 6.5 函数

```c
// 声明（原型）：告诉编译器函数长什么样
int add(int a, int b);

// 定义：真正实现
int add(int a, int b) {
    return a + b;
}

// 无返回值
void print_hello(void) {
    printf("hello\n");
}

// 值传递：C 只有值传递，想修改调用者的变量必须传指针
void swap(int *a, int *b) {
    int tmp = *a;
    *a = *b;
    *b = tmp;
}
```

### 6.6 数组与字符串

```c
int arr[5] = {1, 2, 3, 4, 5};      // 一维数组
int matrix[2][3] = {{1, 2, 3}, {4, 5, 6}};  // 二维数组
int n = sizeof(arr) / sizeof(arr[0]);       // 数组长度（仅在数组所在作用域有效）

// 字符串：以 '\0' 结尾的字符数组
char name[32] = "Tom";             // 自动补 '\0'
const char *greeting = "Hello";    // 字符串字面量，不可修改
char buf[64];
snprintf(buf, sizeof(buf), "%s, %s!", greeting, name);  // 安全格式化
printf("%s\n", buf);               // 输出：Hello, Tom!
```

- **数组越界不会报错**，可能读写到相邻变量或导致崩溃，务必自己保证边界。
- 数组传参时会退化为指针，函数内 `sizeof(arr)` 得到的是指针大小，所以通常要额外传长度。
- 字符串函数在 `<string.h>`：`strlen`、`strcmp`、`strcpy`（危险，推荐 `strncpy`/`snprintf`）、`strcat`、`memcpy`、`memset`。

### 6.7 指针（重点）

指针是 C 的灵魂，也是初学者最大的坎。

```c
int x = 10;
int *p = &x;       // p 保存 x 的地址；& 取地址，* 解引用
printf("%d\n", *p); // 10
*p = 20;           // 通过指针修改 x
printf("%d\n", x);  // 20

int arr[3] = {1, 2, 3};
int *q = arr;      // 数组名退化为首元素地址
printf("%d\n", *(q + 1));  // 2，等价于 arr[1]
printf("%d\n", q[2]);      // 3
```

关键概念：

| 概念 | 说明 |
|---|---|
| 指针类型 | `int *` 指向 int，`char *` 指向 char，类型决定解引用时读多少字节和指针算术步长 |
| `NULL` | 空指针，未指向任何对象，解引用会崩溃 |
| 指针算术 | `p + 1` 前进 `sizeof(*p)` 个字节 |
| 函数指针 | `int (*fp)(int, int) = add; fp(1, 2);` |
| 二级指针 | `int **pp` 指向指针的指针 |
| 野指针 | 指向已释放或未初始化的内存，解引用是未定义行为 |

常见用法：

```c
// 用指针作为输出参数
int divide(int a, int b, int *result) {
    if (b == 0) return -1;
    *result = a / b;
    return 0;
}

// 遍历数组
void print_array(const int *arr, int len) {
    for (int i = 0; i < len; i++) {
        printf("%d ", arr[i]);
    }
    printf("\n");
}
```

### 6.8 结构体、枚举、联合体、typedef

```c
// 结构体：把多个不同类型打包在一起
struct Point {
    int x;
    int y;
};

// typedef 起别名
typedef struct {
    char name[32];
    int age;
} Student;

Student s = {"Tom", 18};
Student *p = &s;
printf("%s is %d\n", p->name, p->age);   // 指针用 ->，变量用 .

// 枚举
enum Color { RED, GREEN, BLUE };
enum Color c = GREEN;
printf("%d\n", c);    // 1，枚举值本质是 int

// 联合体：所有成员共享同一块内存
union Data {
    int i;
    float f;
    char str[20];
};   // 大小等于最大成员的大小
```

### 6.9 动态内存管理

C 没有垃圾回收，堆内存要自己申请、自己释放。

```c
#include <stdlib.h>

int n = 100;
int *arr = malloc(n * sizeof(int));   // 申请 n 个 int
if (arr == NULL) {                    // 必须检查是否申请失败
    fprintf(stderr, "out of memory\n");
    return 1;
}

for (int i = 0; i < n; i++) {
    arr[i] = i;
}

free(arr);                            // 释放
arr = NULL;                           // 避免野指针
```

| 函数 | 作用 |
|---|---|
| `malloc(size)` | 申请 `size` 字节，内容未初始化 |
| `calloc(n, size)` | 申请 `n * size` 字节，内容清零 |
| `realloc(ptr, size)` | 调整已申请内存大小，可能搬家 |
| `free(ptr)` | 释放内存 |

常见内存错误：

- **内存泄漏**：申请后忘记 `free`，长时间运行内存持续增长。
- **重复释放**：`free(p)` 两次，未定义行为。
- **释放后使用（use-after-free）**：`free(p)` 后继续 `*p`。
- **越界写**：`arr[n] = 1` 写坏堆管理元数据。
- **栈溢出**：在栈上开超大数组，如 `int arr[100000000];`。

内存分区：

```
高地址
┌──────────────┐
│     栈 stack  │  局部变量、函数调用帧，自动管理，向下增长
├──────────────┤
│      ↓       │
│              │
│      ↑       │
├──────────────┤
│    堆 heap    │  malloc/free 管理，向上增长
├──────────────┤
│   .bss        │  未初始化的全局/静态变量
├──────────────┤
│   .data       │  已初始化的全局/静态变量
├──────────────┤
│   .rodata     │  常量、字符串字面量
├──────────────┤
│   .text       │  代码
└──────────────┘
低地址
```

### 6.10 标准库常用头文件

| 头文件 | 常用内容 |
|---|---|
| `<stdio.h>` | `printf`、`scanf`、`fopen`、`fclose`、`fgets`、`fprintf`、`snprintf` |
| `<stdlib.h>` | `malloc`、`free`、`realloc`、`atoi`、`strtol`、`rand`、`exit`、`qsort` |
| `<string.h>` | `strlen`、`strcmp`、`strncmp`、`strcpy`、`strncpy`、`memcpy`、`memset` |
| `<math.h>` | `sqrt`、`pow`、`sin`、`cos`、`fabs`（链接需 `-lm`） |
| `<stdint.h>` | `int8_t`、`uint32_t`、`int64_t` |
| `<stdbool.h>` | `bool`、`true`、`false` |
| `<stddef.h>` | `size_t`、`NULL`、`offsetof` |
| `<ctype.h>` | `isdigit`、`isalpha`、`toupper`、`tolower` |
| `<assert.h>` | `assert(cond)` 断言 |
| `<errno.h>` | `errno` 错误码 |
| `<limits.h>` | `INT_MAX`、`CHAR_BIT` 等 |
| `<time.h>` | `time`、`clock`、`struct tm` |

---

## 7. 多文件工程：.c 与 .h 如何关联（重点）

这是本文最核心的一章。前面说过：**编译器一次只编译一个 `.c` 文件**。那多个 `.c` 之间怎么互相调用？答案就是：**头文件提供声明，`.c` 提供定义，链接器把两边对上。**

### 7.1 为什么要把代码拆成多个文件

单文件几百行还能忍，几千行就难以维护。拆分的意义：

- **职责分离**：一个模块一个 `.c` + `.h`，比如 `list.c`/`list.h`、`http.c`/`http.h`。
- **便于复用**：模块可以单独编译成库给别人用。
- **增量编译**：改一个 `.c` 只需重编那一个文件，其他 `.o` 复用（大项目编译时间从几十分钟降到几秒）。
- **并行开发**：不同人改不同文件，减少冲突。
- **隐藏实现**：`.h` 只暴露接口，`.c` 里的 `static` 函数和内部数据结构外部看不到。

### 7.2 核心概念：编译单元（Translation Unit）

**一个 `.c` 文件 + 它直接或间接 `#include` 的所有 `.h` 文件的内容 = 一个编译单元（TU）。**

```
main.c ──#include──> math_utils.h ──#include──> stdio.h
   │
   └── 预处理后合并成一个巨大的 .i 文件 → 编译 → main.o

math_utils.c ──#include──> math_utils.h ──#include──> stdio.h
   │
   └── 预处理后合并成另一个 .i 文件 → 编译 → math_utils.o
```

两个关键推论：

1. **头文件内容会被复制进每一个包含它的 `.c`**。所以头文件里写了定义，就会在每个 `.o` 里都有一份，链接时冲突。
2. **每个 `.c` 编译时只能看到自己包含的头文件**。`main.c` 想调用 `math_utils.c` 里的 `add`，就必须在 `main.c` 能看到的地方看到 `add` 的声明——通常就是 `#include "math_utils.h"`。

### 7.3 声明（Declaration）与定义（Definition）

理解这一对概念，多文件问题就解决了一半。

| | 声明 | 定义 |
|---|---|---|
| 作用 | 告诉编译器"这个名字存在，类型是这样" | 真正创建实体、分配存储、生成代码 |
| 是否分配内存 | 否 | 是 |
| 是否生成符号 | 否（引用时生成 U） | 是（生成 T/D/B） |
| 函数 | `int add(int a, int b);` | `int add(int a, int b) { return a + b; }` |
| 变量 | `extern int g_count;` | `int g_count = 0;` |
| 类型 | — | `struct Point { int x; int y; };`（类型定义不产生链接符号，可放头文件） |
| 能否重复 | 可以重复声明 | 整个程序只能定义一次（ODR 的 C 版本） |

记忆口诀：**带函数体的是定义，带初始化的是定义；带 `extern` 且无初始化的是声明；以分号结尾无函数体的是声明。**

编译器在编译 `main.c` 时只需要看到 `add` 的**声明**就能生成调用代码，它会在 `.o` 里留下一个 `U add`。真正的**定义**在 `math_utils.c` 里，由链接器负责对上。

### 7.4 完整示例：一个两文件项目

目录结构：

```
project/
├── include/
│   └── math_utils.h
├── src/
│   ├── main.c
│   └── math_utils.c
└── Makefile
```

`include/math_utils.h`：

```c
#ifndef MATH_UTILS_H
#define MATH_UTILS_H

// 函数声明：告诉使用者有这些函数
int add(int a, int b);
int multiply(int a, int b);

// 全局变量声明：定义在 math_utils.c 中
extern int g_call_count;

#endif /* MATH_UTILS_H */
```

`src/math_utils.c`：

```c
#include "math_utils.h"

// 全局变量定义（只在这里定义一次）
int g_call_count = 0;

// 内部辅助函数：static 表示只在本文件可见
static void count_call(void) {
    g_call_count++;
}

int add(int a, int b) {
    count_call();
    return a + b;
}

int multiply(int a, int b) {
    count_call();
    return a * b;
}
```

`src/main.c`：

```c
#include <stdio.h>
#include "math_utils.h"

int main(void) {
    int sum = add(3, 4);
    int product = multiply(3, 4);

    printf("%d + %d = %d\n", 3, 4, sum);
    printf("%d * %d = %d\n", 3, 4, product);
    printf("函数共被调用 %d 次\n", g_call_count);

    return 0;
}
```

编译运行：

```bash
gcc -Wall -Wextra -g -Iinclude src/main.c src/math_utils.c -o app
./app
```

预期输出：

```
3 + 4 = 7
3 * 4 = 12
函数共被调用 2 次
```

> `-Iinclude` 告诉编译器去 `include/` 目录下找 `"math_utils.h"`。

### 7.5 分别编译再链接

一步编译只是方便，真实项目都是"分别编译成 `.o`，最后统一链接"：

```bash
# 1. 编译每个 .c 成目标文件
gcc -Wall -Wextra -g -Iinclude -c src/main.c -o build/main.o
gcc -Wall -Wextra -g -Iinclude -c src/math_utils.c -o build/math_utils.o

# 2. 链接所有 .o
gcc build/main.o build/math_utils.o -o app
```

（需要先 `mkdir -p build`。）

这两个步骤对应前面的两个阶段：

```
main.o 的符号表：           math_utils.o 的符号表：
  U add                       T add
  U multiply                  T multiply
  U g_call_count              D g_call_count
  U printf                    t count_call（static，仅本文件可见）
  T main
```

链接器看到 `main.o` 缺 `add`，在 `math_utils.o` 找到 `T add`，对上；缺 `g_call_count`，找到 `D g_call_count`，对上；缺 `printf`，去 libc 里找。全部对上，生成 `app`。

> 如果你只编译不链接：`gcc -c src/main.c -o main.o` 是能成功的，因为编译器只检查声明。但一链接就会报 `undefined reference to 'add'`，因为你没把 `math_utils.o` 加进来。

### 7.6 `#include` 的真相与搜索路径

`#include` 不是"导入模块"，它是**预处理阶段的文本插入**。

两种写法：

| 写法 | 搜索顺序（GCC） |
|---|---|
| `#include "math_utils.h"` | ① 当前 `.c` 文件所在目录 → ② `-I` 指定的目录 → ③ 系统头文件目录 |
| `#include <stdio.h>` | ① `-I` 指定的目录 → ② 系统头文件目录（不搜当前目录） |

实践约定：

- 项目自己的头文件用双引号 `"..."`。
- 标准库和第三方系统头文件用尖括号 `<...>`。
- 用 `-I` 添加头文件搜索路径：`gcc -Iinclude -I../common/include main.c`。
- `#include` 也可以写相对路径：`#include "../include/math_utils.h"`，但可移植性差，推荐用 `-I`。

查看头文件实际来自哪里：

```bash
gcc -H -c src/main.c -o /dev/null     # 打印所有被包含的头文件层级
gcc -M src/main.c                     # 输出 Makefile 格式的依赖关系
gcc -MM src/main.c                    # 同上，忽略系统头文件
```

**头文件本身不参与编译**，不会被单独编译成 `.o`。你在项目里写 `gcc math_utils.h` 是错的，`.h` 只能被 `.c` 包含。

### 7.7 头文件保护（Include Guard）

同一个 `.h` 可能被多次包含。比如 `main.c` 包含 `a.h` 和 `b.h`，而 `b.h` 又包含 `a.h`，那么 `a.h` 的内容在 `main.c` 的编译单元里会出现两次。如果 `a.h` 里有 `struct` 定义，就会出现 `redefinition of 'struct xxx'` 错误。

解决办法：头文件保护。

```c
#ifndef MATH_UTILS_H
#define MATH_UTILS_H

// 头文件内容

#endif /* MATH_UTILS_H */
```

原理：第一次包含时 `MATH_UTILS_H` 未定义，条件成立，定义它并包含内容；第二次包含时宏已定义，整个块被预处理器跳过。

规则：

- 宏名要全局唯一，推荐用 `项目_模块_文件_H` 或 `路径转下划线`，如 `STUDY_MATH_UTILS_H`。
- `#ifndef` 和 `#define` 的宏名必须一致。
- 每个 `.h` 都要加，不要偷懒。

另一种写法：

```c
#pragma once
```

`#pragma once` 是编译器扩展（GCC、Clang、MSVC 都支持），由编译器根据文件路径去重，更简洁，但严格来说不是 C 标准。学习和小项目用 `#pragma once` 没问题，跨平台严谨项目推荐传统 include guard（或两者都用）。

### 7.8 修改 `.h` 后为什么要重新编译所有包含它的 `.c`

因为预处理会把 `.h` 内容复制进每个包含它的 `.c`。你改了 `math_utils.h`，所有包含它的 `.o` 都可能过期。手工维护依赖不现实，解决办法：

- 用 `gcc -MMD -MP` 自动生成 `.d` 依赖文件（见第 11 章 Makefile）。
- 用 CMake 等构建系统自动追踪。
- 最粗暴的办法：每次 `make clean` 全量重编（小项目可行，大项目太慢）。

### 7.9 头文件循环包含

`a.h` 包含 `b.h`，`b.h` 又包含 `a.h`，会形成循环。include guard 能防止无限展开，但通常说明设计有问题。正确做法是**前向声明**：

```c
// node.h
#ifndef NODE_H
#define NODE_H

struct Node;   // 前向声明：告诉编译器有这么一个类型，细节稍后再说

struct Node *create_node(int value);
void destroy_node(struct Node *node);

#endif
```

```c
// node.c
#include "node.h"
#include <stdlib.h>

struct Node {
    int value;
    struct Node *next;
};

struct Node *create_node(int value) {
    struct Node *n = malloc(sizeof(struct Node));
    if (n != NULL) {
        n->value = value;
        n->next = NULL;
    }
    return n;
}
```

只要不需要知道 `struct Node` 的大小和成员，用指针 + 前向声明就够了。这也是一种隐藏实现细节的手段（不透明指针）。

### 7.10 更进一步：把多个 `.o` 打包成库

当模块多了，可以打包成库：

**静态库**：

```bash
gcc -Wall -Wextra -g -Iinclude -c src/math_utils.c -o build/math_utils.o
ar rcs build/libmath.a build/math_utils.o          # 打包成静态库
gcc build/main.o build/libmath.a -o app            # 链接静态库
# 或者：gcc build/main.o -Lbuild -lmath -o app
```

**动态库**：

```bash
gcc -Wall -Wextra -g -Iinclude -fPIC -shared src/math_utils.c -o build/libmath.so
gcc build/main.o -Lbuild -lmath -Wl,-rpath,'$ORIGIN/build' -o app
```

- `-fPIC`：生成位置无关代码，动态库必需。
- `-shared`：生成共享库。
- `-Wl,-rpath,...`：告诉运行时去哪里找 `.so`（否则要设 `LD_LIBRARY_PATH`）。
- Windows 上对应 `.lib` 和 `.dll`；macOS 上对应 `.a` 和 `.dylib`。

### 7.11 一图总结多文件关联

```
                    ┌──────────────────────────────┐
                    │      math_utils.h（声明）      │
                    │  int add(int, int);          │
                    │  extern int g_call_count;    │
                    └───────┬──────────────┬───────┘
                            │ #include     │ #include
                ┌───────────▼──────┐  ┌────▼──────────────┐
                │     main.c       │  │   math_utils.c    │
                │  调用 add()       │  │  实现 add()        │
                │  使用 g_call_count│  │  定义 g_call_count │
                └───────────┬──────┘  └────┬──────────────┘
                            │ 编译          │ 编译
                ┌───────────▼──────┐  ┌────▼──────────────┐
                │     main.o       │  │  math_utils.o     │
                │  U add           │  │  T add            │
                │  U g_call_count  │  │  D g_call_count   │
                │  T main          │  │  t count_call     │
                └───────────┬──────┘  └────┬──────────────┘
                            └───────┬──────┘
                                    │ 链接（符号解析 + 重定位）
                                    ▼
                                ┌───────┐
                                │  app  │
                                └───────┘
```

---

## 8. 头文件的设计规范

### 8.1 头文件里该放什么、不该放什么

| 应该放 | 说明 |
|---|---|
| 函数声明（原型） | `int add(int a, int b);` |
| 宏定义 | `#define MAX_SIZE 1024` |
| 类型定义 | `struct`、`union`、`enum`、`typedef`（类型不产生链接符号，多个编译单元各有一份定义没问题） |
| `extern` 变量声明 | `extern int g_count;` |
| `static inline` 函数 | 小工具函数，每个 TU 一份副本，避免链接冲突 |
| 必要的 `#include` | 头文件自己用到的类型，比如用到 `size_t` 就 `#include <stddef.h>` |
| 注释和接口文档 | 说明参数、返回值、所有权、错误处理 |

| 不应该放 | 原因 |
|---|---|
| 普通函数定义（带函数体） | 每个包含它的 `.c` 都会生成一份定义 → `multiple definition` |
| 全局变量定义（如 `int g = 0;`） | 同上，多个 `.o` 重复定义 |
| `const` 全局变量定义（C 语言中文件作用域 `const` 默认外部链接） | 同上；要共享就用 `extern` 声明 + 一个 `.c` 定义，或用 `static const` 放头文件 |
| 只在单个 `.c` 内部用的实现细节 | 应放在 `.c` 里并用 `static` 隐藏 |
| 可变的静态状态 | 每个 TU 一份，容易出 bug |
| 大段实现代码 | 头文件应保持接口清晰、编译快 |

### 8.2 `.c` 文件的结构模板

```c
// math_utils.c

#include "math_utils.h"   // 第一行包含自己的头文件，验证头文件自包含

#include <stdio.h>        // 然后才是其他需要的头文件
#include <stdlib.h>

// 本文件私有的宏和类型
#define INTERNAL_BUFFER_SIZE 128

// 本文件私有的静态函数
static int validate(int x) {
    return x >= 0;
}

// 全局变量定义
int g_call_count = 0;

// 公开函数实现
int add(int a, int b) {
    if (!validate(a) || !validate(b)) {
        return 0;
    }
    g_call_count++;
    return a + b;
}
```

**为什么第一行要包含自己的头文件？** 这样如果头文件里声明和实现不一致（比如参数类型改了但 `.c` 没改），编译器会立刻报错。这叫"头文件自包含"检查。

### 8.3 命名与组织约定

- 一个模块一个 `.c` + 一个同名 `.h`：`list.c` / `list.h`。
- 头文件保护宏用路径大写：`PROJECT_MODULE_LIST_H`。
- 公开函数加模块前缀避免冲突：`list_create`、`list_push`、`list_free`。
- 内部函数全部 `static`。
- 头文件只暴露必要接口（最小接口原则）。
- 公共头文件放 `include/`，内部头文件放 `src/`。
- 不要在头文件里写 `using namespace`（那是 C++）。

### 8.4 让头文件自包含

头文件应该能单独被包含而不依赖包含顺序：

```c
// good.h —— 自己包含自己需要的头文件
#ifndef GOOD_H
#define GOOD_H

#include <stddef.h>   // 因为下面用到了 size_t
#include <stdint.h>   // 用到了 uint32_t

size_t good_length(const char *s);
uint32_t good_crc(const void *data, size_t len);

#endif
```

反例：头文件里用了 `size_t` 却没包含 `<stddef.h>`，依赖调用方先包含 `<stdio.h>`，换个包含顺序就编译失败。

### 8.5 与 C++ 互操作

如果头文件可能被 C++ 代码包含，加 `extern "C"`：

```c
#ifndef MATH_UTILS_H
#define MATH_UTILS_H

#ifdef __cplusplus
extern "C" {
#endif

int add(int a, int b);

#ifdef __cplusplus
}
#endif

#endif
```

原因：C++ 会对函数名做名字修饰（name mangling），`add` 变成 `_Z3addii` 之类；加 `extern "C"` 告诉 C++ 编译器按 C 的方式生成符号名，链接器才能找到 C 编译出来的 `add`。

---

## 9. 跨文件共享：extern、static 与 inline

### 9.1 `extern`：引用别的文件里的全局变量

```c
// counter.h
#ifndef COUNTER_H
#define COUNTER_H
extern int g_count;     // 声明：告诉使用者 g_count 存在，类型是 int
void increment(void);
#endif
```

```c
// counter.c
#include "counter.h"
int g_count = 0;        // 定义：真正分配内存，只能有一个 .c 这样做
void increment(void) {
    g_count++;
}
```

```c
// main.c
#include <stdio.h>
#include "counter.h"

int main(void) {
    increment();
    increment();
    printf("%d\n", g_count);   // 2
    return 0;
}
```

要点：

- `extern int g_count;` 是声明，不分配内存。
- `int g_count = 0;` 是定义，分配内存并初始化。
- `extern int g_count = 0;` 带初始化，**也是定义**，不要写进头文件。
- 全局变量默认初始化为 0（在 `.bss` 段）。
- 全局变量会破坏封装、增加耦合，能不用就不用；确需共享时优先考虑函数接口。

### 9.2 `static`：把符号限制在文件内部

`static` 用在不同的地方含义不同：

| 位置 | 含义 |
|---|---|
| 函数内 `static int x;` | 静态局部变量：生命周期是整个程序，只初始化一次，函数返回后值保留 |
| 文件作用域 `static int x;` | 静态全局变量：只在本编译单元可见，符号表里是本地符号（小写 `b`/`d`） |
| 文件作用域 `static void f(void)` | 静态函数：只在本文件可见，其他 `.c` 调不到 |
| 头文件里 `static inline int max(...)` | 每个包含它的 TU 各生成一份内部副本，不会链接冲突 |

```c
// math_utils.c
static int helper(int x) {   // 只有 math_utils.c 能调用
    return x * 2;
}

int add(int a, int b) {
    return helper(a) + helper(b);
}
```

如果 `main.c` 里直接调用 `helper`，编译会警告隐式声明，链接会报 `undefined reference to 'helper'`，因为 `helper` 是本地符号，不对外导出。

`static` 是实现封装、避免命名冲突的利器：**所有不需要对外暴露的函数和全局变量，都应该加 `static`。**

### 9.3 `inline` 与头文件里的函数

C99 的 `inline` 语义比较绕（涉及外部定义、内联定义），初学建议：

- 头文件里的小工具函数用 **`static inline`**：

```c
// utils.h
#ifndef UTILS_H
#define UTILS_H

static inline int max_int(int a, int b) {
    return a > b ? a : b;
}

#endif
```

每个包含它的 `.c` 会各自生成一份内部函数，不会产生 `multiple definition`；编译器可以选择内联展开。

- 普通函数不要放头文件，放 `.c` 里。
- 不要用裸 `inline` 在头文件里定义函数（C99 规则下可能导致链接时找不到定义），除非你非常清楚自己在做什么。

### 9.4 链接属性小结

| 写法 | 链接属性 | 跨文件可见 | 多个 TU 同时出现 |
|---|---|---|---|
| 普通全局函数/变量 | 外部链接（external） | 是 | `multiple definition` |
| `static` 函数/变量 | 内部链接（internal） | 否 | 各一份，互不干扰 |
| `extern` 声明 | 引用外部符号 | 是（需要某处有定义） | 可以重复声明 |
| 函数内 `static` 局部变量 | 无链接，静态存储期 | 仅函数内 | 每个函数一份 |
| `static inline` 头文件函数 | 内部链接 | 否 | 各一份，不冲突 |

---

## 10. 常见编译与链接错误

### 10.1 编译期错误（语法/语义）

| 错误信息（GCC） | 原因 | 解决 |
|---|---|---|
| `expected ';' before ...` | 缺分号、括号不匹配 | 看报错行和上一行 |
| `'xxx' undeclared (first use in this function)` | 变量未声明，或忘了 `#include` | 声明变量或包含对应头文件 |
| `implicit declaration of function 'add'` | 调用函数但没看到声明 | `#include "math_utils.h"` 或补函数原型 |
| `redefinition of 'struct Point'` | 头文件被重复包含且没加 include guard | 加 `#ifndef/#define/#endif` |
| `conflicting types for 'add'` | 声明和定义参数/返回值不一致 | 统一原型，确保 `.c` 包含自己的 `.h` |
| `'xxx' has no member named 'yyy'` | 结构体成员名写错，或用了 `->`/`.` 混了 | 检查结构体定义和访问运算符 |
| `assignment to expression with array type` | 试图给数组整体赋值 `arr = ...` | 用循环或 `memcpy` |
| `invalid operands to binary *` | 指针不能直接相乘 | 检查是否忘了 `*` 解引用 |
| `warning: unused variable 'x'` | 定义了没用 | 删除或使用，或用 `(void)x;` |
| `warning: control reaches end of non-void function` | 有返回值的函数没写 return | 补 return |
| `fatal error: xxx.h: No such file or directory` | 头文件路径不对 | 检查拼写，加 `-I` 路径 |

### 10.2 链接期错误（符号问题）

#### 错误 1：`undefined reference to 'add'`

```
/usr/bin/ld: build/main.o: in function `main':
main.c:(.text+0x1a): undefined reference to `add'
collect2: error: ld returned 1 exit status
```

排查顺序：

1. **是不是没把定义所在的 `.c`/`.o` 加进链接命令？** 最常见。`gcc main.o -o app` 忘了 `math_utils.o`。
2. **函数名拼写是否一致？** 声明写 `add`，定义写 `addd`。
3. **是否只写了声明没写定义？** 头文件声明了，但 `.c` 里没实现。
4. **是否忘了链接库？** 用了 `sqrt` 要加 `-lm`；用了 pthread 要加 `-lpthread`。
5. **C/C++ 混用是否忘了 `extern "C"`？** C++ 编译的头文件被 C 代码包含时符号名不匹配。
6. **`static` 函数是不是想跨文件调用？** 去掉 `static` 或提供公开包装函数。

#### 错误 2：`multiple definition of 'add'`

```
/usr/bin/ld: build/math_utils.o: in function `add':
math_utils.c:(.text+0x0): multiple definition of `add';
build/main.o:main.c:(.text+0x0): first defined here
```

排查顺序：

1. **函数定义写进了头文件**，且头文件被多个 `.c` 包含。解决：头文件只留声明，定义放 `.c`；或改成 `static inline`。
2. **全局变量定义写进了头文件**（如 `int g_count = 0;`）。解决：头文件写 `extern int g_count;`，一个 `.c` 里定义。
3. **同一个 `.c` 被编译了两次并一起链接**（Makefile 写错或命令行重复）。解决：检查链接命令和构建脚本。
4. **两个不同的 `.c` 定义了同名全局函数**。解决：加模块前缀或 `static`。
5. **`#include "math_utils.c"`**（包含了 `.c` 文件）。解决：永远不要 `#include` `.c` 文件。

#### 错误 3：警告但能编译，运行出问题

| 警告 | 风险 |
|---|---|
| `warning: implicit declaration of function 'malloc'` | 没包含 `<stdlib.h>`，返回值被当成 `int`，64 位下指针被截断，运行时崩溃 |
| `warning: format '%d' expects argument of type 'int', but argument has type 'size_t'` | `printf` 格式符不匹配，输出错乱 |
| `warning: assignment makes pointer from integer without a cast` | 指针和整数混用 |
| `warning: 'x' may be used uninitialized` | 局部变量未初始化 |
| `warning: comparison of integer expressions of different signedness` | 有符号和无符号比较，负数可能变成大正数 |
| `warning: return type defaults to 'int'` | 函数没写返回类型（C89 遗留） |

**务必开启 `-Wall -Wextra`，把警告当错误看。** 很多线上崩溃的源头就是被忽略的警告。

### 10.3 运行时错误

| 现象 | 可能原因 |
|---|---|
| `Segmentation fault`（段错误） | 解引用空指针/野指针、数组越界写、栈溢出、访问已释放内存 |
| `double free or corruption` | 重复 `free`、堆越界写破坏了元数据 |
| `malloc(): corrupted top size` | 堆缓冲区溢出 |
| 程序输出乱码 | 字符串没以 `\0` 结尾、格式符不匹配、指针未初始化 |
| 内存持续增长 | 内存泄漏（malloc 后没 free） |

用第 12 章的 ASan/Valgrind 可以精确定位。

---

## 11. 构建工具：Makefile 与 CMake

### 11.1 为什么需要构建工具

多文件项目手工敲 `gcc a.c b.c c.c -o app` 有几个问题：

- 文件多了命令太长。
- 改一个文件要全量重编，慢。
- 头文件依赖难追踪。
- 不同平台编译选项不同。

构建工具解决这些问题：**描述依赖关系，只重编变化的部分。**

### 11.2 Makefile 入门

针对 7.4 的示例项目，在项目根目录创建 `Makefile`（**命令行必须以 Tab 开头，不能用空格**）：

```makefile
CC      := gcc
CFLAGS  := -Wall -Wextra -g -Iinclude -MMD -MP
SRCS    := src/main.c src/math_utils.c
OBJS    := $(SRCS:src/%.c=build/%.o)
DEPS    := $(OBJS:.o=.d)
TARGET  := app

all: $(TARGET)

$(TARGET): $(OBJS)
	$(CC) $(OBJS) -o $@

build/%.o: src/%.c
	@mkdir -p build
	$(CC) $(CFLAGS) -c $< -o $@

-include $(DEPS)

clean:
	rm -rf build $(TARGET)

.PHONY: all clean
```

关键点：

- `$(SRCS:src/%.c=build/%.o)` 把源文件列表转换成目标文件列表。
- `$@` 是规则的目标名，`$<` 是第一个依赖，`$^` 是所有依赖。
- `-MMD -MP` 让 GCC 在编译时生成 `build/xxx.d` 依赖文件，记录该 `.o` 依赖哪些 `.h`；`-include $(DEPS)` 把这些依赖读进来。这样改了 `.h`，`make` 会自动重编所有受影响的 `.o`。
- `@mkdir -p build` 前面的 `@` 表示不回显命令。
- `.PHONY` 声明伪目标，防止目录里有同名文件导致不执行。

使用：

```bash
make          # 构建
make clean    # 清理
make -j4      # 并行编译
```

Windows 上如果没有 `mkdir -p`（cmd 环境），可以在 MinGW/MSYS2 的 bash 里运行，或用 Git Bash，或改用 CMake。也可以把创建目录改成 `if not exist build mkdir build`，但跨平台最省心的是 CMake。

### 11.3 CMake 入门

CMake 不直接编译，而是生成各平台的构建文件（Linux 下生成 Makefile 或 Ninja，Windows 下生成 Visual Studio 工程）。

`CMakeLists.txt`：

```cmake
cmake_minimum_required(VERSION 3.16)
project(demo C)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)

add_executable(app
    src/main.c
    src/math_utils.c
)

target_include_directories(app PRIVATE include)

if(MSVC)
    target_compile_options(app PRIVATE /W4)
else()
    target_compile_options(app PRIVATE -Wall -Wextra -g)
endif()
```

使用（out-of-source 构建）：

```bash
cmake -S . -B build
cmake --build build
./build/app
```

常用命令：

```bash
cmake -S . -B build -DCMAKE_BUILD_TYPE=Debug     # 配置 Debug
cmake -S . -B build -DCMAKE_BUILD_TYPE=Release   # 配置 Release
cmake --build build -j4                          # 构建
```

### 11.4 Makefile vs CMake 对比

| | Makefile | CMake |
|---|---|---|
| 本质 | 直接描述构建规则 | 描述项目，生成平台构建文件 |
| 跨平台 | 差（命令和路径依赖 shell） | 好 |
| 学习成本 | 低（简单项目） | 中 |
| 大项目 | 难维护 | 主流选择 |
| 依赖追踪 | 手动配合 `-MMD` | 自动 |
| 生态 | Linux 传统项目 | 现代 C/C++ 项目标配 |

建议：学习阶段先手写 Makefile 理解原理，实际项目用 CMake。

---

## 12. 调试与内存检查

### 12.1 编译选项

```bash
# 开发调试推荐
gcc -std=c11 -Wall -Wextra -Wpedantic -Wshadow -Wconversion -g -O0 \
    -Iinclude src/main.c src/math_utils.c -o app

# 发布推荐
gcc -std=c11 -O2 -DNDEBUG -Iinclude src/main.c src/math_utils.c -o app
```

- `-g` 生成调试符号，配合 gdb。
- `-O0` 关闭优化，方便单步调试（优化后变量可能被优化掉、行号错位）。
- `-DNDEBUG` 关闭 `assert`。
- `-Wpedantic` 严格标准检查；`-Wshadow` 变量遮蔽警告；`-Wconversion` 隐式类型转换警告（会很啰嗦，按需开）。

### 12.2 gdb 基本命令

```bash
gcc -g -O0 main.c math_utils.c -o app
gdb ./app
```

| 命令 | 作用 |
|---|---|
| `break main` / `b math_utils.c:10` | 设断点 |
| `run` / `r` | 运行 |
| `next` / `n` | 单步跳过（不进入函数） |
| `step` / `s` | 单步进入函数 |
| `continue` / `c` | 继续运行到下一个断点 |
| `print x` / `p x` | 打印变量 |
| `print *p` / `p arr[2]` | 打印指针指向/数组元素 |
| `backtrace` / `bt` | 查看调用栈 |
| `frame n` | 切换到第 n 层栈帧 |
| `info locals` | 打印当前函数所有局部变量 |
| `watch x` | 监视变量变化 |
| `list` / `l` | 查看源码 |
| `quit` / `q` | 退出 |

Windows 上 MinGW 自带 gdb；VS Code 装 C/C++ 扩展后可以图形化断点调试。

### 12.3 AddressSanitizer（ASan）

GCC/Clang 自带的内存错误检测器，比 Valgrind 快很多：

```bash
gcc -g -O1 -fsanitize=address -fno-omit-frame-pointer main.c math_utils.c -o app
./app
```

能检测：堆/栈/全局缓冲区溢出、use-after-free、double free、内存泄漏（Linux 默认开启）。

示例输出：

```
==12345==ERROR: AddressSanitizer: heap-buffer-overflow on address 0x602000000018 ...
WRITE of size 4 at 0x602000000018 thread T0
    #0 0x... in main /path/main.c:8
```

Windows 上 MSVC 也支持 `/fsanitize=address`，MinGW 可能不支持，可用 WSL。

### 12.4 Valgrind（Linux/macOS）

```bash
gcc -g -O0 main.c math_utils.c -o app
valgrind --leak-check=full ./app
```

能看到内存泄漏的具体位置和字节数。

### 12.5 常用调试技巧

- **二分法定位**：注释掉一半代码，看问题是否还在。
- **打印调试**：在可疑位置 `fprintf(stderr, "x=%d\n", x);`，注意用 `stderr` 不污染标准输出。
- **`assert`**：在关键不变量处断言，`assert(arr != NULL);`。
- **开启所有警告**：很多问题编译期就能发现。
- **写最小复现**：把问题代码抽到一个独立小文件里，往往抽的过程中就发现 bug 了。

---

## 13. 常见误区 FAQ

### Q1：为什么 C 需要头文件，Java/Go 不需要？

因为 C 编译器一次只编译一个 `.c` 文件，且不做跨文件分析。编译 `main.c` 时它看不到 `math_utils.c`，必须靠头文件里的声明知道 `add` 的参数和返回类型。Java 编译器会读取 class 文件里的类型信息，Go 会扫描整个包，所以不需要头文件。C 的"头文件 + 链接"就是它的模块机制。

### Q2：`#include "a.c"` 行不行？

语法上可行，但几乎总是错的。这相当于把 `a.c` 的代码复制进当前文件，如果 `a.c` 又被单独编译，就会 `multiple definition`。**只 `#include` `.h`，永远不要 `#include` `.c`。**

### Q3：`#include` 会不会把 `.h` 编译一次？

不会。`.h` 不单独编译，它只是被复制到每个包含它的 `.c` 里。所以你在项目里写 `gcc xxx.h` 是错的。

### Q4：头文件里能不能定义函数？

普通函数定义不行（多个 `.c` 包含会重复定义）；`static inline` 函数可以；`static` 函数也可以但每个 TU 一份副本，容易让人困惑。最佳实践：头文件只放声明，定义放 `.c`。

### Q5：头文件里能不能定义全局变量？

不能。`int g = 0;` 在头文件里被两个 `.c` 包含就会 `multiple definition`。正确做法：头文件 `extern int g;`，一个 `.c` 里 `int g = 0;`。

### Q6：为什么头文件里可以定义 `struct`？

因为 `struct` 定义是类型信息，不是链接符号。每个编译单元各自有一份相同的类型定义没问题（只要一致）。函数和变量才会生成符号、参与链接。

### Q7：声明了但没定义，什么时候报错？

编译不报错（编译器只检查声明），链接时报 `undefined reference`。所以"编译通过"不代表"能生成程序"。

### Q8：为什么改了 `.h` 有时候没生效？

可能：

1. 没重新编译包含它的 `.c`（构建系统没追踪依赖，需要 `make clean` 或配 `-MMD`）。
2. 修改的是另一个目录下的同名头文件，`-I` 顺序导致包含了旧版本。
3. IDE 缓存问题，重启或清理构建目录。

用 `gcc -H` 确认实际包含的是哪个路径的头文件。

### Q9：`extern` 和 `static` 能一起用吗？

不能，语义矛盾：`extern` 表示外部链接，`static` 表示内部链接。编译器会报错或警告。

### Q10：`const int N = 10;` 放头文件里为什么也报重复定义？

C 语言中文件作用域的 `const` 变量默认具有外部链接（这点和 C++ 不同，C++ 的 `const` 默认内部链接）。所以在头文件里定义 `const int N = 10;` 被两个 `.c` 包含，链接时会重复定义。解决：头文件写 `extern const int N;`，`.c` 里定义；或者头文件用 `#define N 10`；或者 `static const int N = 10;`（每个 TU 一份）。

### Q11：`main` 是程序的真正入口吗？

C 标准规定 `main` 是 C 程序的入口函数。但从可执行文件角度，入口点是 C 运行时启动代码 `_start`，它初始化运行时后调用 `main`，`main` 返回后再调用 `exit`。你不需要关心 `_start`，但面试可能问。

### Q12：为什么 `gcc main.c -lm` 有时报 `undefined reference to 'sqrt'`，要写成 `gcc main.c -lm` 才行？

GCC 默认链接顺序是从左到右，库要放在引用它的目标文件后面。`gcc -lm main.c` 时链接器先扫 `-lm`，此时还没看到 `sqrt` 的引用，库就被跳过了；`gcc main.c -lm` 时先看到 `main.o` 里的 `U sqrt`，再扫 `-lm` 就能解析。同理，项目里的 `.o` 顺序也有讲究：被依赖的放后面。

### Q13：`-I`、`-L`、`-l` 有什么区别？

- `-I目录`：头文件搜索路径（预处理用）。
- `-L目录`：库文件搜索路径（链接用）。
- `-l库名`：链接某个库，如 `-lm` 链接 `libm.so`/`libm.a`（去掉 `lib` 前缀和扩展名）。
- `-Wl,-rpath,目录`：运行时动态库搜索路径。

### Q14：C 和 C++ 能一起编译吗？

可以，但要注意：

- C 文件用 `gcc` 编译，C++ 文件用 `g++` 编译。
- C++ 调用 C 函数时，C 头文件要加 `extern "C"`。
- 最终链接用 `g++`（因为它会自动链接 C++ 标准库）。
- 不要用 C 的方式（如隐式 `void*` 转换、`malloc` 不检查）写 C++。

### Q15：为什么我的程序在 Windows 上 `long` 是 4 字节，Linux 上是 8 字节？

C 标准只规定 `sizeof(long) >= sizeof(int)`，具体大小由平台 ABI 决定：Windows 64 位是 LLP64（`long` 4 字节，指针 8 字节），Linux 64 位是 LP64（`long` 8 字节）。需要固定宽度时用 `<stdint.h>` 的 `int32_t`、`int64_t`。

### Q16：`sizeof` 是函数吗？

不是，是编译期运算符（除了变长数组）。`sizeof(arr)` 在数组作用域内得到整个数组字节数；数组传参后退化成指针，`sizeof` 得到指针大小。

### Q17：为什么会有"未定义行为"（UB）？

C 标准对一些操作不做规定（如越界访问、有符号整数溢出、解引用空指针、修改同一变量两次而中间无序列点），编译器可以假设它们不会发生并据此优化，结果不可预测。**UB 是 C 最危险的特性**，写代码要严格避免。

---

## 14. 学习路线与练习

### 14.1 学习路线

| 阶段 | 内容 | 目标 |
|---|---|---|
| 第 1 周 | 基本语法、输入输出、条件循环、函数 | 能写计算器、猜数字 |
| 第 2 周 | 数组、字符串、指针基础 | 能写冒泡排序、字符串反转 |
| 第 3 周 | 结构体、动态内存、文件读写 | 能写学生成绩管理（内存版） |
| 第 4 周 | 多文件工程、头文件、Makefile | 能把单文件拆成模块化项目 |
| 第 5 周 | 数据结构（链表、栈、队列、哈希表） | 能实现简单容器 |
| 第 6 周 | 调试工具（gdb、ASan）、位运算、函数指针 | 能排查段错误和内存泄漏 |
| 进阶 | 编译链接原理、静态/动态库、系统编程 | 能读懂开源 C 项目结构 |

### 14.2 推荐练习（按难度）

1. **Hello World 拆成多文件**：把打印逻辑放到 `greet.c`/`greet.h`，`main.c` 调用，用 `gcc` 分别编译再链接。
2. **命令行计算器**：`calc.c` + `calc.h` 实现 `add/sub/mul/div`，`main.c` 解析 `argc/argv`。
3. **动态数组**：`vector.c`/`vector.h`，用 `malloc/realloc` 实现可扩容的 `int` 数组，提供 `push/pop/get/free`。
4. **链表**：`list.c`/`list.h`，实现单向链表的增删查改，注意释放内存。
5. **学生管理系统**：多模块（`student.c`、`file_io.c`、`main.c`），用 Makefile 构建，支持保存到文件。
6. **用 gdb 调试一个段错误程序**：故意写一个空指针解引用，用 `bt` 找到出错行。
7. **用 ASan 抓内存泄漏**：故意忘记 `free`，看 ASan 报告。
8. **把模块打包成静态库**：`ar rcs` + 链接。
9. **阅读一个真实小项目**：如 [cJSON](https://github.com/DaveGamble/cJSON)（两个文件）、[sqlite](https://www.sqlite.org/)（单文件 amalgamation），看它的 `.h` 怎么暴露接口、`static` 怎么隐藏实现。

### 14.3 推荐资源

- 《C 程序设计语言》（K&R）：经典，但偏老，配合现代编译器使用。
- 《C Primer Plus》：适合入门，例子多。
- 《深入理解计算机系统》（CSAPP）：第 2、3、7 章讲数据表示、汇编、链接，和本文第 5 章呼应。
- 《C 和指针》：指针和内存管理讲得透。
- 《C 陷阱与缺陷》：避坑指南。
- cppreference C 语言参考：https://en.cppreference.com/w/c
- Compiler Explorer（godbolt）：在线看不同编译器的汇编输出：https://godbolt.org/

---

## 15. 命令与语法速查表

### 15.1 GCC 常用命令

```bash
# 四阶段
gcc -E hello.c -o hello.i              # 预处理
gcc -S hello.c -o hello.s              # 编译到汇编
gcc -c hello.c -o hello.o              # 编译到目标文件
gcc hello.o -o hello                   # 链接

# 一步到位
gcc hello.c -o hello                   # 编译 + 链接
gcc -Wall -Wextra -g hello.c -o hello  # 带警告和调试信息

# 多文件
gcc -Iinclude main.c math_utils.c -o app
gcc -c -Iinclude main.c -o main.o
gcc main.o math_utils.o -o app

# 库
gcc main.c -lm -o app                  # 链接数学库
gcc main.c -lpthread -o app            # 链接 pthread
ar rcs libfoo.a foo.o                  # 创建静态库
gcc -fPIC -shared foo.c -o libfoo.so   # 创建动态库
gcc main.o -L. -lfoo -o app            # 链接库

# 信息与调试
gcc -v hello.c -o hello                # 查看详细调用过程
gcc -H -c hello.c -o /dev/null         # 查看头文件包含层级
gcc -M hello.c                         # 输出依赖关系
gcc -MM hello.c                        # 输出依赖关系（不含系统头）
gcc -fsanitize=address -g main.c -o app # 开启 ASan
nm hello.o                             # 查看符号表
objdump -d hello.o                     # 反汇编
ldd hello                              # 查看动态库依赖
size hello.o                           # 查看段大小
gdb ./app                              # 启动调试
```

### 15.2 常用编译选项

| 选项 | 作用 |
|---|---|
| `-o 文件名` | 指定输出文件名 |
| `-c` | 只编译/汇编，不链接，生成 `.o` |
| `-E` | 只预处理 |
| `-S` | 只编译到汇编 |
| `-g` | 生成调试信息 |
| `-O0`/`-O1`/`-O2`/`-O3`/`-Os` | 优化级别 |
| `-Wall` | 打开常用警告 |
| `-Wextra` | 更多警告 |
| `-Wpedantic` | 严格标准警告 |
| `-Werror` | 警告当错误 |
| `-std=c11` | 指定标准 |
| `-I目录` | 头文件搜索路径 |
| `-L目录` | 库搜索路径 |
| `-l库名` | 链接库 |
| `-D宏名[=值]` | 定义宏 |
| `-U宏名` | 取消宏 |
| `-static` | 静态链接 |
| `-fPIC` | 位置无关代码（动态库用） |
| `-shared` | 生成共享库 |
| `-MMD -MP` | 生成 `.d` 依赖文件 |
| `-fsanitize=address` | 启用 AddressSanitizer |
| `-fsanitize=undefined` | 启用 UBSan |
| `-pthread` | 启用 pthread 支持 |

### 15.3 预处理指令速查

```c
#include <stdio.h>          // 系统头文件
#include "my.h"             // 项目头文件
#define MAX 100             // 宏
#undef MAX                  // 取消宏
#ifdef DEBUG                // 如果定义了 DEBUG
#ifndef MY_H                // 如果没定义 MY_H
#if defined(_WIN32)         // 如果定义了 _WIN32
#elif defined(__linux__)
#else
#endif
#pragma once                // 头文件只包含一次（非标准扩展）
#error "message"            // 编译期报错
#line 100 "file.c"          // 修改行号信息
```

### 15.4 声明/定义/链接属性速查

| 代码 | 位置 | 含义 |
|---|---|---|
| `int add(int, int);` | `.h` | 函数声明 |
| `int add(int a, int b) { ... }` | `.c` | 函数定义（全局符号） |
| `static int add(int a, int b) { ... }` | `.c` | 内部函数，仅本文件可见 |
| `static inline int add(int a, int b) { ... }` | `.h` | 每个 TU 一份，不冲突 |
| `extern int g;` | `.h` | 变量声明，引用别处定义 |
| `int g = 0;` | `.c` | 变量定义（全局符号） |
| `static int g = 0;` | `.c` | 内部变量，仅本文件可见 |
| `extern int g = 0;` | 任意 | 带初始化的 `extern` 也是定义，不要放 `.h` |
| `struct S { ... };` | `.h` | 类型定义，不产生链接符号 |
| `typedef struct S S;` | `.h` | 类型别名 |

### 15.5 常见错误关键词速查

| 报错关键词 | 阶段 | 一句话定位 |
|---|---|---|
| `expected ';'` | 编译 | 语法错误，缺分号/括号 |
| `undeclared` | 编译 | 名字没声明或没包含头文件 |
| `implicit declaration` | 编译 | 函数没原型，缺头文件 |
| `redefinition of struct` | 编译 | 头文件重复包含，缺 include guard |
| `conflicting types` | 编译 | 声明和定义不一致 |
| `No such file or directory`（头文件） | 预处理 | 路径错误，加 `-I` |
| `undefined reference` | 链接 | 找不到定义：漏 `.c`/`.o`/库、拼写错、static 不可见 |
| `unresolved external symbol` | 链接 | MSVC 版的 undefined reference |
| `multiple definition` | 链接 | 定义重复：头文件里定义函数/变量、同一 `.o` 链接两次 |
| `Segmentation fault` | 运行 | 野指针/空指针/越界 |
| `double free` | 运行 | 重复释放 |
| `stack smashing detected` | 运行 | 栈缓冲区溢出 |

---

## 结语

回到最初的问题：**多个 `.c` 文件和 `.h` 文件到底是怎么关联的？**

三句话：

1. **头文件是声明**：被 `#include` 复制进 `.c`，让每个编译单元知道别的模块有什么接口。
2. **`.c` 是定义**：每个 `.c` 独立编译成 `.o`，`.o` 里带着"我提供什么（T）、我还缺什么（U）"的符号表。
3. **链接器是媒人**：把所有 `.o` 和库的符号表对起来，填好地址，拼成可执行文件。

理解了这个模型，`undefined reference`、`multiple definition`、`#include` 路径、头文件保护、`extern`/`static` 这些概念就都是同一套逻辑的不同侧面，不再需要死记硬背。
