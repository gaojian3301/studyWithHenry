# Crash Course 计算机科学速成课（40 集）逐集提纲

> 视频：B站精校版 `BV1EW411u7th`，每集约 10 分钟。
> 用途：语速较快，先看提纲熟悉脉络和术语，再去看视频会轻松很多。
> 说明：每集给出「一句话主线 + 核心要点 + 关键术语（中英对照）」。英文术语是视频字幕里的原词，提前认脸能大幅降低听懂门槛。

---

## 第一段：历史与硬件基础（1-9）

### 第 1 集 早期的计算 Early Computing
**主线**：从纯机械装置一步步走向"可编程"的思想萌芽。
- 算盘、计算尺等早期计算工具
- 机械计算器：帕斯卡（Pascaline）、莱布尼茨（Stepped Reckoner）
- **提花织机**（Jacquard Loom）：用打孔卡控制图案——"程序"概念的雏形
- **巴贝奇**（Charles Babbage）：差分机 → 分析机（Analytical Engine，通用计算机设计）
- **阿达·洛芙莱斯**（Ada Lovelace）：为分析机写算法，公认第一位程序员
- 关键术语：算盘 abacus / 机械计算器 mechanical calculator / 可编程 programmable / 打孔卡 punched card / 提花织机 Jacquard loom / 差分机 Difference Engine / 分析机 Analytical Engine / 算法 algorithm / 齿轮 gears

### 第 2 集 电子计算 Electronic Computing
**主线**：电替代机械，计算速度实现数量级飞跃。
- 继电器（relay）→ 真空管（vacuum tube）：开关的进化
- **图灵机**（Turing Machine）：通用计算的理论模型
- 二战推动：Colossus（英国，破译密码）、ENIAC（美国，第一台通用电子计算机）
- **晶体管**（transistor，贝尔实验室 1947）：更小、更省电、更可靠
- **摩尔定律**（Moore's Law）：芯片上晶体管数量约每两年翻倍
- 关键术语：继电器 relay / 真空管 vacuum tube / 图灵机 Turing machine / 密码破译 codebreaking / 晶体管 transistor / 半导体 semiconductor / 摩尔定律 Moore's Law / 大规模生产 mass production / 电子管 vacuum tube

### 第 3 集 布尔逻辑与逻辑门 Boolean Logic & Logic Gates
**主线**：用电路的"开/关"表达真/假，构建一切数字逻辑的基石。
- **二进制**与布尔代数（George Boole）：true / false、1 / 0
- 三个基础门：NOT（非）、AND（与）、OR（或）
- 派生门：XOR（异或，相同为 0 不同为 1）
- 用晶体管搭出门电路，门再搭出复杂电路
- 关键术语：二进制 binary / 布尔代数 Boolean algebra / 逻辑门 logic gate / 真值表 truth table / 非门 NOT gate / 与门 AND gate / 或门 OR gate / 异或门 XOR gate / 晶体管 transistor / 电路 circuit

### 第 4 集 二进制 Representing Numbers and Letters with Binary
**主线**：一切信息——数字、文字、颜色——最终都是二进制。
- 十进制 vs 二进制；位（bit）与字节（byte，8 位）
- 二进制转十进制：每一位的位权（2ⁿ）
- 文字编码：**ASCII**（7 位，英文字符）→ **Unicode**（统一全球字符，含 emoji）
- 颜色：**RGB**（红绿蓝各一字节，0-255）
- 二进制加减法、溢出（overflow）
- 关键术语：位 bit / 字节 byte / 二进制 binary / 十进制 decimal / 位权 place value / 字符编码 character encoding / ASCII / Unicode / RGB / 溢出 overflow / 字长 word size

### 第 5 集 算术逻辑单元 How Computers Calculate — the ALU
**主线**：CPU 里真正做运算的部件是怎么用逻辑门搭出来的。
- **ALU**（Arithmetic Logic Unit，算术逻辑单元）= 算术单元 + 逻辑单元
- 加法器的进化：半加器 → 全加器 → 8 位/32 位行波进位加法器（ripple-carry adder）
- 减法用补码（two's complement）转成加法
- 逻辑单元：AND/OR/XOR 等位运算
- **标志位**（flags）：溢出、零、负数等状态输出
- 关键术语：算术逻辑单元 ALU / 加法器 adder / 半加器 half adder / 全加器 full adder / 进位 carry / 补码 two's complement / 逻辑单元 logic unit / 标志位 flag / 算术运算 arithmetic / 位运算 bitwise operation

### 第 6 集 寄存器与内存 Registers and RAM
**主线**：从能"记住 1 位"的电路，到能存大量数据的内存。
- **锁存器**（latch）→ **触发器**（flip-flop）：用反馈电路存住 1 位
- **寄存器**（register）：一组触发器，存一个多位数
- **RAM**（随机存取存储器）：按地址寻址的存储阵列
- 地址线 / 数据线 / 使能线；行列寻址减少引脚
- 内存层级概念（容量 vs 速度取舍）
- 关键术语：锁存器 latch / 触发器 flip-flop / 寄存器 register / 随机存取存储器 RAM / 地址 address / 寻址 addressing / 存储器 memory / 易失性 volatile / 使能 enable / 反馈 feedback

### 第 7 集 中央处理器 The Central Processing Unit (CPU)
**主线**：CPU 如何一遍遍"取指—解码—执行"来跑程序。
- CPU 与内存配合；**时钟**（clock）驱动节拍，时钟速度（Hz）
- 核心部件：**PC**（程序计数器）、指令寄存器、地址寄存器、ALU、寄存器组
- **取指 → 解码 → 执行**（fetch-decode-execute）循环
- **指令集架构**（ISA）：CPU 支持的指令集合（如 x86、ARM）
- 超频（overclocking）与散热
- 关键术语：中央处理器 CPU / 时钟 clock / 时钟周期 clock cycle / 取指 fetch / 解码 decode / 执行 execute / 程序计数器 program counter / 指令寄存器 instruction register / 指令集架构 ISA / 超频 overclocking

### 第 8 集 指令和程序 Instructions & Programs
**主线**：把指令串起来，加上跳转和条件，就有了真正的程序。
- 指令集举例：LOAD、ADD、STORE、JUMP、JMP-NEQUAL、HALT
- **程序计数器**推进 + **JUMP** 改变执行顺序
- 条件跳转实现 **if / 循环**；用内存存变量
- 函数调用与栈的雏形
- 关键术语：指令 instruction / 指令集 instruction set / 操作码 opcode / 加载 LOAD / 存储 STORE / 跳转 JUMP / 条件跳转 conditional jump / 程序计数器 program counter / 循环 loop / 停机 HALT

### 第 9 集 高级 CPU 设计 Advanced CPU Designs
**主线**：如何让 CPU 更快——并行与缓存思想。
- **缓存**（cache）：把常用数据放近处，命中/未命中
- **流水线**（pipelining）：像工厂装配线重叠执行多条指令
- **超标量**、乱序执行、**分支预测**（branch prediction）
- **多核**（multi-core）、多 CPU
- 关键术语：缓存 cache / 缓存命中 cache hit / 流水线 pipelining / 超标量 superscalar / 乱序执行 out-of-order execution / 分支预测 branch prediction / 多核 multi-core / 并行 parallelism / 时钟速度 clock speed

---

## 第二段：编程与软件（10-17）

### 第 10 集 编程史话 Early Programming
**主线**：从拨开关到汇编，编程方式不断"抽象升级"。
- 早期：面板开关、插线板编程
- **打孔卡**（punched card）编程与批处理
- **存储程序**概念（指令和数据都放内存）
- **汇编器**（assembler）：助记符替代二进制机器码
- 关键术语：打孔卡 punched card / 插线板 plugboard / 批处理 batch processing / 存储程序 stored program / 汇编 assembly / 汇编器 assembler / 助记符 mnemonic / 机器码 machine code / 抽象 abstraction

### 第 11 集 编程语言 The First Programming Languages
**主线**：高级语言让程序员远离机器细节。
- **编译**（compile）vs **解释**（interpret）
- 早期语言：FORTRAN（科学计算）、LISP（AI）、COBOL（商业）、ALGOL
- C（贴近硬件、可移植）→ C++（面向对象）→ Python 等现代语言
- 语言的抽象层次越来越高
- 关键术语：编译 compile / 解释器 interpreter / 编译器 compiler / 源代码 source code / FORTRAN / LISP / COBOL / ALGOL / 可移植 portable / 抽象层次 abstraction layer

### 第 12 集 编程原理：语句和函数 Programming Basics — Statements & Functions
**主线**：任何语言都有的三件套——变量、控制流、函数。
- **变量**（variable）与赋值
- 控制流：if / else、while、for 循环
- **函数**（function）：参数、返回值、复用代码
- 递归（recursion）概念
- 关键术语：变量 variable / 赋值 assignment / 控制流 control flow / 条件语句 conditional / 循环 loop / 函数 function / 参数 parameter / 返回值 return value / 递归 recursion / 语句 statement

### 第 13 集 算法入门 Intro to Algorithms
**主线**：同一件事有快慢之分，算法好坏用复杂度衡量。
- 算法定义；**排序**：选择排序、冒泡排序、归并排序（merge sort）
- **搜索**：线性搜索、**二分搜索**（binary search，要求有序）
- **大 O 表示法**（Big O）：O(n)、O(log n)、O(n²) 等
- 关键术语：算法 algorithm / 排序 sorting / 选择排序 selection sort / 冒泡排序 bubble sort / 归并排序 merge sort / 搜索 search / 线性搜索 linear search / 二分搜索 binary search / 大O表示法 Big O notation / 复杂度 complexity

### 第 14 集 数据结构 Data Structures
**主线**：数据怎么组织，决定操作快慢。
- **数组**（array）：连续存储，随机访问快，插入慢
- **链表**（linked list）：灵活插入，访问慢
- **栈**（stack，后进先出）、**队列**（queue，先进先出）
- **树** / **二叉搜索树**（BST）、**图**（graph）
- **哈希表**（hash table）：键值对，快速查找
- 关键术语：数组 array / 链表 linked list / 栈 stack / 队列 queue / 树 tree / 二叉搜索树 binary search tree / 图 graph / 哈希表 hash table / 键值对 key-value pair / 索引 index

### 第 15 集 阿兰·图灵 Alan Turing
**主线**：计算理论的奠基人，及其悲剧性结局。
- 图灵机与**可计算性**（computability）
- **停机问题**（halting problem）：有些问题计算机永远无法判定
- **图灵测试**（Turing Test）：机器能否思考
- 生平：破译 Enigma、对 AI 的贡献、被迫害与平反
- 关键术语：图灵机 Turing machine / 可计算性 computability / 停机问题 halting problem / 图灵测试 Turing test / 判定问题 decision problem / 通用机 universal machine / 人工智能 artificial intelligence

### 第 16 集 软件工程 Software Engineering
**主线**：软件变复杂后，如何管理"人"和"代码"。
- **软件危机**：项目延期、超支、bug 丛生
- **抽象与模块化**：分解问题、封装
- **面向对象编程**（OOP）：类、对象、继承
- 测试（testing）、**版本控制**（Git）、文档
- 敏捷开发（agile）vs 瀑布模型（waterfall）
- 关键术语：软件工程 software engineering / 软件危机 software crisis / 抽象 abstraction / 模块化 modularity / 封装 encapsulation / 面向对象编程 OOP / 测试 testing / 版本控制 version control / 敏捷开发 agile / 瀑布模型 waterfall model

### 第 17 集 集成电路、摩尔定律 Integrated Circuits & Moore's Law
**主线**：把整个电路刻在一块硅片上，开启指数级增长。
- **集成电路**（IC）：光刻（photolithography）制造
- **摩尔定律**：晶体管密度约每两年翻倍
- 制程不断缩小（纳米级）、成本下降
- 摩尔定律的挑战与未来（发热、量子隧穿）
- 关键术语：集成电路 integrated circuit / 芯片 chip / 光刻 photolithography / 硅 silicon / 摩尔定律 Moore's Law / 制程 process node / 纳米 nanometer / 量子隧穿 quantum tunneling / 晶体管 transistor

---

## 第三段：系统与图形（18-27）

### 第 18 集 操作系统 Operating Systems
**主线**：操作系统如何管理硬件、让多个程序共存。
- 批处理 → **多道程序** → **分时系统**（time-sharing）
- **进程**（process）与内存保护
- **虚拟内存**（virtual memory）：每个程序以为自己独占内存
- **内核**（kernel）：OS 核心；**驱动**（driver）与硬件交互
- 关键术语：操作系统 operating system / 批处理 batch processing / 多道程序 multiprogramming / 分时 time-sharing / 进程 process / 内存保护 memory protection / 虚拟内存 virtual memory / 内核 kernel / 驱动程序 device driver

### 第 19 集 内存与存储介质 Memory & Storage
**主线**：不同存储技术的速度与持久性取舍。
- **易失性**（volatile）vs **非易失性**（non-volatile）
- 磁带（tape）、磁鼓、磁盘/硬盘（HDD）
- **固态硬盘**（SSD / flash）：无机械部件
- 存储层级：寄存器 → 缓存 → RAM → 磁盘
- 关键术语：易失性 volatile / 非易失性 non-volatile / 磁带 magnetic tape / 磁盘 disk / 硬盘 HDD / 固态硬盘 SSD / 闪存 flash memory / 存储层次 memory hierarchy / 磁头 read-write head

### 第 20 集 文件系统 Files & File Systems
**主线**：磁盘上的 0 和 1 如何变成"文件"和"文件夹"。
- **文件**（file）与文件格式；**元数据**（metadata）
- 目录（directory）、路径（path）
- **碎片**（fragmentation）与整理（defragmentation）
- 文件系统：FAT、NTFS、ext 等
- 删除的真正含义（标记空间可覆写）
- 关键术语：文件系统 file system / 文件 file / 元数据 metadata / 目录 directory / 路径 path / 碎片 fragmentation / 碎片整理 defragmentation / 格式化 format / FAT / NTFS

### 第 21 集 压缩 Compression
**主线**：利用冗余，用更少空间表示同样信息。
- 为什么能压缩：**冗余**（redundancy）
- **无损压缩**：行程编码（RLE）、字典编码（dictionary）、霍夫曼编码（Huffman）
- **有损压缩**：JPEG（图像）、MP3（音频）、视频（帧间压缩）
- 压缩比与质量取舍
- 关键术语：压缩 compression / 冗余 redundancy / 无损压缩 lossless / 有损压缩 lossy / 行程编码 run-length encoding / 字典编码 dictionary coding / 霍夫曼编码 Huffman coding / JPEG / MP3 / 压缩比 compression ratio

### 第 22 集 命令行界面 Keyboards & Command Line Interfaces
**主线**：人与计算机交互从打孔卡走向键盘和命令行。
- 键盘的演进（打字机 → 计算机键盘）
- **命令行**（CLI）、**shell**、提示符（prompt）
- 常见命令：导航目录、文件操作
- **Unix** 与早期终端；脚本（script）
- 关键术语：命令行界面 CLI / 键盘 keyboard / shell / 终端 terminal / 提示符 prompt / 脚本 script / Unix / 目录导航 directory navigation / 可执行文件 executable

### 第 23 集 屏幕与 2D 图形显示 Screens & 2D Graphics
**主线**：像素如何组成屏幕上的画面。
- **CRT**（阴极射线管）、矢量显示 vs 光栅显示
- **像素**（pixel）、分辨率（resolution）
- **帧缓冲**（frame buffer）：内存里存像素颜色
- 位图（bitmap）、刷新率
- 关键术语：阴极射线管 CRT / 矢量显示 vector display / 光栅显示 raster display / 像素 pixel / 分辨率 resolution / 帧缓冲 frame buffer / 位图 bitmap / 刷新率 refresh rate / 隔行扫描 interlacing

### 第 24 集 冷战和消费主义 The Cold War and Consumerism
**主线**：冷战与商业如何把计算机从实验室推向大众。
- 冷战背景下的科研投入（DARPA、NASA）
- 消费电子兴起：电视、计算器
- 计算机商业化，成本下降
- 从"巨型机"走向"个人设备"的社会背景
- 关键术语：冷战 Cold War / 军备竞赛 arms race / 科研资助 research funding / DARPA / NASA / 消费主义 consumerism / 商业化 commercialization / 大众市场 mass market

### 第 25 集 个人计算机革命 The Personal Computer Revolution
**主线**：微机诞生，计算机进入家庭和办公室。
- 微处理器（microprocessor）让 PC 成为可能
- Altair、Apple II、IBM PC
- 关键人物：比尔·盖茨（Bill Gates）、史蒂夫·乔布斯（Steve Jobs）
- 微软与软件产业；"计算机"从玩具变工具
- 关键术语：微处理器 microprocessor / 个人计算机 personal computer / 微型计算机 microcomputer / 晶体管 transistor / 比尔·盖茨 Bill Gates / 史蒂夫·乔布斯 Steve Jobs / 微软 Microsoft / 苹果 Apple

### 第 26 集 图形用户界面 Graphical User Interfaces
**主线**：鼠标 + 窗口，让普通人也能用电脑。
- 鼠标的发明：道格拉斯·恩格尔巴特（Douglas Engelbart）
- 施乐 PARC 的 GUI 研究
- **WIMP**：窗口（Window）、图标（Icon）、菜单（Menu）、指针（Pointer）
- Macintosh、Windows 的普及
- 关键术语：图形用户界面 GUI / 鼠标 mouse / 窗口 window / 图标 icon / 菜单 menu / 指针 pointer / WIMP / 施乐PARC研究中心 Xerox PARC / 麦金塔 Macintosh

### 第 27 集 3D 图形 3D Graphics
**主线**：从 2D 到 3D，计算机如何生成立体画面。
- 2D 变换（平移、旋转、缩放）与矩阵
- 3D 模型：多边形（polygon）、顶点（vertex）
- 投影（projection）、透视
- **渲染管线**：光照、材质、纹理、光栅化
- **GPU**：专为图形并行计算设计
- 关键术语：二维图形 2D graphics / 变换 transformation / 平移 translation / 旋转 rotation / 缩放 scaling / 多边形 polygon / 顶点 vertex / 投影 projection / 渲染 rendering / 光栅化 rasterization / 图形处理器 GPU

---

## 第四段：网络与前沿（28-40）

### 第 28 集 计算机网络 Computer Networks
**主线**：多台计算机如何可靠地交换数据。
- 网络目的：资源共享、通信
- **局域网**（LAN）、拓扑结构
- **包交换**（packet switching）：数据拆包传输
- **协议**（protocol）：共同遵守的规则
- IP 地址、**路由器**（router）
- **TCP**（可靠）vs **UDP**（快速）
- 关键术语：计算机网络 computer network / 局域网 LAN / 拓扑 topology / 包交换 packet switching / 数据包 packet / 协议 protocol / IP地址 IP address / 路由器 router / 传输控制协议 TCP / 用户数据报协议 UDP

### 第 29 集 互联网 The Internet
**主线**：把全世界的网络连成一个"网络的网络"。
- Internet = 网络的网络（network of networks）
- **ISP**（互联网服务提供商）、骨干网
- 路由与 hops；延迟（latency）、带宽（bandwidth）
- 分组交换的规模化
- 关键术语：互联网 Internet / 网络互联 internetworking / 互联网服务提供商 ISP / 骨干网 backbone / 路由 routing / 跳 hop / 延迟 latency / 带宽 bandwidth / 分组交换 packet switching

### 第 30 集 万维网 The World Wide Web
**主线**：互联网之上的"网页世界"，Web ≠ Internet。
- **Web vs Internet** 的区别（Web 是运行在 Internet 上的服务）
- **URL**、**HTTP**（请求/响应）、**HTML**
- **浏览器**（browser）与**服务器**（server）
- 搜索引擎、电子商务、Web 2.0（社交、用户生成内容）
- 关键术语：万维网 World Wide Web / 统一资源定位符 URL / 超文本传输协议 HTTP / 超文本标记语言 HTML / 浏览器 browser / 服务器 server / 搜索引擎 search engine / 电子商务 e-commerce / Web 2.0

### 第 31 集 网络安全 Cybersecurity
**主线**：数字世界的攻防与基本安全目标。
- 安全三要素：**CIA**（保密性、完整性、可用性）
- **恶意软件**：病毒（virus）、蠕虫（worm）、木马（trojan）、勒索软件
- 社工（social engineering）、钓鱼（phishing）
- 攻击面（attack surface）
- 防御：认证、加密、防火墙、补丁
- 关键术语：网络安全 cybersecurity / 保密性 confidentiality / 完整性 integrity / 可用性 availability / 恶意软件 malware / 病毒 virus / 蠕虫 worm / 木马 trojan / 勒索软件 ransomware / 钓鱼 phishing / 认证 authentication / 防火墙 firewall

### 第 32 集 黑客与攻击 Hackers & Cyber Attacks
**主线**：常见攻击手法与背后的原理。
- 白帽/黑帽黑客
- **漏洞利用**（exploit）、零日漏洞（zero-day）
- **SQL 注入**、**XSS**（跨站脚本）
- **DDoS**（分布式拒绝服务）
- 社会工程学；防御思路
- 关键术语：黑客 hacker / 白帽 white hat / 黑帽 black hat / 漏洞利用 exploit / 零日漏洞 zero-day / SQL注入 SQL injection / 跨站脚本 XSS / 分布式拒绝服务 DDoS / 社会工程学 social engineering / 补丁 patch

### 第 33 集 加密 Cryptography
**主线**：用数学让信息只有该看的人能看懂。
- 古典密码：凯撒密码、替换密码
- **对称加密**（同一密钥）：DES、AES
- **密钥交换**（Diffie-Hellman）
- **非对称加密**（公钥/私钥）：RSA
- **哈希函数**（hash）与**数字签名**、HTTPS
- 关键术语：密码学 cryptography / 凯撒密码 Caesar cipher / 替换密码 substitution cipher / 对称加密 symmetric encryption / 密钥 key / 密钥交换 key exchange / 非对称加密 asymmetric encryption / 公钥 public key / 私钥 private key / 哈希函数 hash function / 数字签名 digital signature / HTTPS

### 第 34 集 机器学习与人工智能 Machine Learning & AI
**主线**：让机器从数据中"学"规律，而非硬编码规则。
- AI 的定义；早期**专家系统**（expert system）
- **机器学习**：用数据训练模型
- 监督学习、无监督学习、强化学习
- **神经网络**（neural network）、深度学习
- 过拟合、局限与伦理
- 关键术语：人工智能 artificial intelligence / 专家系统 expert system / 机器学习 machine learning / 训练 training / 模型 model / 监督学习 supervised learning / 无监督学习 unsupervised learning / 强化学习 reinforcement learning / 神经网络 neural network / 深度学习 deep learning / 过拟合 overfitting

### 第 35 集 计算机视觉 Computer Vision
**主线**：让计算机"看懂"图像。
- 图像即像素矩阵；**边缘检测**（edge detection）
- 特征（feature）提取、模式识别
- **人脸检测**、物体识别
- **卷积**（convolution）/ 卷积神经网络（CNN）
- 应用：自动驾驶、医疗影像、影像搜索
- 关键术语：计算机视觉 computer vision / 像素 pixel / 边缘检测 edge detection / 特征提取 feature extraction / 模式识别 pattern recognition / 人脸检测 face detection / 物体识别 object recognition / 卷积 convolution / 卷积神经网络 CNN / 图像分类 image classification

### 第 36 集 自然语言处理 Natural Language Processing
**主线**：让计算机理解和生成人类语言。
- **语音识别**（speech recognition）与语音合成
- **机器翻译**（machine translation）
- 文本分析、情感分析
- 词向量（word embedding）、语言模型
- 聊天机器人（chatbot）
- 关键术语：自然语言处理 NLP / 语音识别 speech recognition / 语音合成 speech synthesis / 机器翻译 machine translation / 情感分析 sentiment analysis / 词向量 word embedding / 语言模型 language model / 聊天机器人 chatbot / 语料库 corpus

### 第 37 集 机器人 Robots
**主线**：感知—思考—行动的闭环。
- 机器人的定义；传感器（sensor）与执行器（actuator）
- **控制回路**（control loop）
- 自主性等级（从遥控到全自主）
- 类型与应用：工业、服务、探索
- 关键术语：机器人 robot / 传感器 sensor / 执行器 actuator / 控制回路 control loop / 反馈 feedback / 自主性 autonomy / 遥控 teleoperation / 工业机器人 industrial robot

### 第 38 集 计算机中的心理学 Psychology of Computing
**主线**：人的认知特点如何影响技术与界面设计。
- **人机交互**（HCI）
- **认知负荷**（cognitive load）、注意力
- 颜色、对比度、可读性与可访问性（accessibility）
- 心理模型（mental model）、反馈
- 关键术语：人机交互 HCI / 认知负荷 cognitive load / 注意力 attention / 可用性 usability / 可访问性 accessibility / 对比度 contrast / 可读性 readability / 心理模型 mental model / 反馈 feedback

### 第 39 集 教育型科技 Educational Technology
**主线**：技术如何改变"教"与"学"。
- 教育科技（EdTech）的发展：从教学机器到在线课程
- **MOOC**、在线学习平台
- 个性化学习、自适应教学
- **游戏化**（gamification）
- 局限与公平性问题
- 关键术语：教育技术 educational technology / 教学机器 teaching machine / 大规模开放在线课程 MOOC / 在线学习 online learning / 个性化学习 personalized learning / 自适应学习 adaptive learning / 游戏化 gamification / 教育公平 educational equity

### 第 40 集 奇点、天网与计算机的未来 The Singularity, Skynet, and the Future
**主线**：回顾历史，展望计算的边界与伦理。
- 摩尔定律的极限；新方向：量子计算（quantum computing）
- **奇点**（Singularity）：AI 超越人类智能的假想
- 超级智能的机遇与风险
- 自动化对就业、伦理、社会的影响
- 全系列总结
- 关键术语：奇点 singularity / 摩尔定律 Moore's Law / 量子计算 quantum computing / 超级智能 superintelligence / 人工智能 AI / 伦理 ethics / 自动化 automation / 失业 unemployment / 指数增长 exponential growth

---

## 附：观看建议

- **语速应对**：每集先看本提纲的要点和英文术语，再开视频；遇到听不懂的术语，对照这里的中文解释。
- **倍速**：1.25 倍速较舒适；完全听不懂的集数可先 1 倍速。
- **聚焦**：若时间有限，1-9（硬件底层）和 18-21、28-33（系统+网络+安全）最值得细看，与系统/Framework 工作关联最强。
- **延伸**：想深入某一主题，回到前面推荐的 MIT 6.S081（OS）、CSAPP（系统）、GAMES101（图形）三选一。
