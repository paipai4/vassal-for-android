# VASSAL for Android

把 VASSAL（Java 17 + Swing 桌面兵棋引擎，源码位于 `E:\dsh\vassal源码\vassal-main`）以**原生 Android 方式重写**为可安装 APK。
目标是运行现成的 `.vmod` 模块，并把全部棋盘/棋子操作适配为**触屏手机手势**。

当前版本：0.1.12（内置阿拉曼战役、哈尔科夫攻防战、罗盘行动、敦刻尔克四个 vmod；0.1.12 将地图级「标记未移动 / Mark all pieces on this map as not moved」固定显示在顶栏前缀并强制显示中文文字标签，不再被 BCS 等按钮较多的模块折叠进「更多 19」；0.1.11 修复清除 moved 标记联动清空 Footprint 移动轨迹，并同步 selected 状态使 Show Movement Trail 轨迹可见。）

## 当前已实现

- `.vmod` 选择与加载：SAF 文件选择器（复制到私有目录）或从应用外部目录列表选择。
- 原生全屏棋盘：`BoardView` 直接使用 Android Canvas 绘制，支持单手/双手触屏。
- 模块解析（`VASSAL.android.player.VmodModule`）：
  - 解析 `buildFile.xml` 中的 `Map` / `WidgetMap`、`BoardPicker` / `Board`、`SetupStack` / `PieceSlot`、`PrototypeDefinition`、棋子面板列表。
  - 解析 VASSAL 棋子定义 `+/null/type/state`（`PieceDecoder`）：
    - 正确实现 VASSAL 的**分层转义** `SequenceEncoder` 解码（`Seq` 移植自 VASSAL `SequenceEncoder.Decoder`）；
    - 按 `PieceCloner` 规则展开 `prototype`（含嵌套、默认状态）。
  - 已实现 trait：`piece`(BasicPiece)、`prototype`、`emb2`/`emb1`(Embellishment 图层/翻面)、`markmoved`(已移动标记)、`mark`(Marker 属性，用于 followProperty)、`delete`、`clone`；其余 trait 会被跳过并保持状态链对齐。
- 大图支持：超过约 1600 万像素/5000px 的棋盘图使用降采样整图 + `BitmapRegionDecoder` 瓦片按需解码 + LRU 缓存，放大后保持清晰。
- 触屏操作：
  - 单指拖棋子；空白处单指拖动平移棋盘；双指捏合缩放；双击放大/恢复适应；「适应」按钮复位；
  - 点选棋子显示底部操作条（棋子名称 + trait 命令按钮，如「混乱/恢复」「标记为已移动」）；
  - 长按棋子弹出操作菜单（删除/复制/图层切换/移动标记等）；
  - 顶部工具栏显示模块自带 `launch=true` 地图按钮（如敦刻尔克的「回合/增援」「部队战损」），点击打开可拖动/可关闭的浮动地图弹窗；「棋子」打开棋子面板（缩略图网格，点击添加到棋盘中心）。
- 自动存档：退出/切后台/切换地图时把棋子（定义、位置、emb2 层值、markmoved、marker 值）写入应用私有目录 `files/saves/*.json`，再次打开自动恢复。
- 验证过的真实模块：罗盘行动、敦刻尔克、为祖国母亲奋战（大地图 8755×11705）；`为祖国母亲奋战` 的 604 个棋子面板项全部可浏览添加。

## 构建

环境：JDK 17、Android SDK（API 36）、Gradle 9.8.1（已配置 `local.properties`，AGP 9.5.3）。

```bash
cd E:\dsh\vassal-android
gradle :app:assembleDebug
# 产物: app/build/outputs/apk/debug/app-debug.apk
```

安装到模拟器/设备：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 快速加载测试模块

把 `.vmod` 放到应用外部目录（无需存储权限），然后点开 App 列表或带 `path` 参数启动：

```bash
adb push E:/dsh/vmods/_tests/test-compass.vmod /sdcard/Android/data/org.vassalengine.android/files/test-compass.vmod
adb shell am start -n org.vassalengine.android/.MainActivity \
  --es path /storage/emulated/0/Android/data/org.vassalengine.android/files/test-compass.vmod
```

（Windows Git Bash 下执行 adb 路径命令前设置 `export MSYS_NO_PATHCONV=1`，避免 `/sdcard/...` 被改写成 Windows 路径。）

## 模块结构

```
vassal-android/
├─ app/      Android 应用（Java，纯原生 View，无 AndroidX 依赖）
│  ├─ MainActivity.java   模块选择页
│  ├─ GameActivity.java   游戏页：工具栏/底部操作条/棋子面板/自动存档
│  └─ BoardView.java      棋盘 View：绘制、手势、选中、拖动、瓦片渲染
└─ engine/   引擎库（Android library）
   ├─ VASSAL/android/player/
   │  ├─ Seq.java           VASSAL SequenceEncoder.Decoder 移植
   │  ├─ PieceDecoder.java  棋子/原型/分层状态解码
   │  ├─ Trait.java         棋子 trait 配置与运行态
   │  ├─ GPiece.java        棋子实例：绘制/边界/操作/克隆
   │  ├─ VmodModule.java    .vmod 解析（地图/棋盘/SetupStack/原型/面板）
   │  └─ ModuleImages.java  图片缓存 + 大图瓦片/降采样
   └─ java/awt/** 等        AWT 兼容层（阶段二引擎移植基础，见下）
```

## 关于引擎复用（阶段二基础）

为最终能原生运行 VASSAL 的完整 trait/规则引擎，本仓库已在 `engine/` 中实现了 Android 版 `java.awt` 兼容层（保留 `java.awt.*` 包名，ART 实测可加载）：
`Graphics2D`→`android.graphics.Canvas`、`BufferedImage`→`Bitmap`、几何/AffineTransform/Area/Path2D(基于 Android Path.Op)、Color/Font/FontMetrics、事件类、`VASSAL.awt.font.TextLayout` 等（独立冒烟测试已验证形状旋转、Area 布尔裁剪、描边、文字渲染）。
后续阶段计划把 `VASSAL.counters`/`VASSAL.build` 核心类移植到该层上，`PieceDecoder` 可逐步替换为 VASSAL 原生 `BasicCommandEncoder`，App 的 `BoardView` 已通过 `GPiece` 抽象与引擎解耦。

## 已知限制 / 路线图（阶段一旧记录；后续已实现项见下方第三、四阶段）

- 目前为**离线本地对局**：未实现联机、日志回放(.vlog)、保存/读取 .vsav、撤销。
- 未实现网格吸附、堆叠展开、Zone/Region 移动、卡牌/Deck/DrawPile、移动轨迹(footprint)、表达式/BeanShell 脚本、GlobalKeyCommand、触发器(macro)等 trait 行为（部分 trait 仅解析占位）。
- 棋子面板未分组/搜索（大地图模块 600+ 项需滚动查找）。
- 视口旋转后操作条状态保持、平板布局等可继续优化。

## 版权

VASSAL 引擎为 LGPL-2.1 许可；本仓库为独立的 Android 移植实现。AWT 兼容层与播放器代码为本项目编写。

## 界面风格与屏幕方向（2026-12-16 更新）

- 界面模仿 VASSAL 桌面原版质感：浅灰渐变工具栏/立体倒角按钮、深色文字、VASSAL 图标标题、棋盘用模块 `backgroundcolor` 作为底色；各面板入口统一为顶栏按钮（棋子 / 适应 / 旋转，原版没有通用「地图」切换按钮，模块 `launch=true` 的 Map 按 `buttonName` 生成顶栏按钮打开浮动地图弹窗），选中的开关按钮显示按下状态。
- **默认横屏（sensorLandscape）**，同时支持竖屏；顶栏「旋转」按钮在横屏/竖屏间切换并记住选择（SharedPreferences `vassal.portrait`）。横屏时棋子面板为左侧抽屉（3 列），竖屏时为底部抽屉（4 列）；旋转屏幕后棋盘自动重新适配。
- 触控优化：顶栏/底栏按钮加大触控高度；棋子操作条末尾提供「取消」按钮；长按仍弹出操作菜单。

## 2026-12-16 第二阶段进展（向完整移植推进）

### 已实现
- **网格/区域吸附**（移植 VASSAL `HexGrid`/`RegionGrid`/`ZonedGrid` 几何规则）：
  - 解析 `Board` 下的 `HexGrid`、`RegionGrid`（Region 原点 `originx/originy`）、`ZonedGrid`/`Zone` 多边形及各 Zone 内网格、背景网格。
  - 六角网格按 `dx/dy/x0/y0/sideways` 奇偶列偏移计算最近格心（与 VASSAL `HexGrid.hexPoint` 等价）；区域网格吸附到最近 Region 原点；先按 Zone 多边形选网格再回退背景网格。
  - 拖动松手与面板添加棋子时自动吸附；触摸命中增加屏幕像素容差，小比例下更易点中。
- **堆叠**：
  - 棋子位置重合（≤0.75 像素）即视为同格堆叠；在堆叠最上方绘制数量徽标（2、3…）。
  - 选中堆叠棋子时底部操作条优先出现「叠(N) 下一枚」按钮，可在同格棋子间循环切顶。
- **VASSAL 按键命令系统**（在原生引擎内实现）：
  - 解析 `NamedKeyStroke` 编码：命名键按**名称**匹配（不同存储键码也等价），普通键按 keyCode+modifiers 匹配；并兼容单字符键（Ctrl+char）与按键数组的逗号转义。
  - 按 VASSAL `Decorator.keyEvent` 语义由**内层向外层**分发按键；依次实现/接入 trait：
    - `emb2/emb1`：激活/上一级/下一级/重置命令及按键；
    - `markmoved`：移动标记（含自动标记已移动）；
    - `delete` / `clone`；
    - `sendto`（`SendToLocation`）：按 mapId/boardName/x/y 传送到目标地图（`L` 类型；含 board 偏移、跨地图棋子存储、回退位置记录）；
    - `macro`（`TriggerAction`）：监听 `watchKeys` 并执行 `actionKeys`（支持嵌套分发与递归保护；当前仅非循环模式，`propertyMatch` 过滤暂未实现）；
    - `report`（`ReportState`）：按监听键输出格式化报告（支持 `$property$`：棋子名、Marker、全局属性、地图名等基础替换，复杂表达式未实现）；
    - `setprop`（`SetGlobalProperty`）：解析 `DynamicKeyCommand` 列表，支持数值增减（`I`）与直接赋值（`P`），`R/E` 交互提示类型暂标记不支持。
  - 全局属性：解析模块 `GlobalProperty`（如 `GVP` 初始值/数值约束），运行时保存在内存并随存档 JSON 持久化。
  - **日志/报告面板**：顶栏新增「日志」开关按钮（横屏右侧抽屉 / 竖屏底部面板，与棋子面板互斥），显示报告、属性变化与传送系统消息；面板未打开时新报告以 Toast 提示；可清空。
- **多地图棋子状态**：按地图懒加载初始 SetupStack 棋子并分别保存/恢复；`saveAll()` 在暂停/销毁时保存所有已加载地图；`sendto` 可把棋子移到尚未打开过的目标地图，切换地图后可见。
- **交互/布局**：顶栏按钮加大触控高度；日志/棋子两个面板由顶栏按钮切换并高亮选中态。

### 验证（敦刻尔克模块，模拟器实测）
- 选中「比利时第1军」→ 操作条出现「混乱/恢复」「被消灭」按钮。
- 点击「被消灭」触发完整 VASSAL 脚本链：`sendto` 传送到「壊滅」地图 → `report` 输出「比利时第1军被歼灭了！」→ `macro` 监听到同名键执行「计分」→ `setprop` 使全局属性 `GVP` 从 0 变为 2 → `report` 输出「德军当前分数是2！」；日志面板正确显示全部记录，棋子从当前地图移除并加入目标地图。
- 罗盘行动：拖动棋子坐标由 `(2225.79,689.43)` 精确吸附到六角格心 `(2206,737)`；连续添加两枚到同一格显示数量徽标与「叠(2) 下一枚」。

### 仍待推进
- 表达式/属性名求值（`{}` BeanShell、`$prop$` 的完整表达式与动态属性/CalculatedProperty）、`macro` 循环模式与 `propertyMatch`、`immob` 选择/移动限制、`return`、`placemark`、`footprint` 路径绘制、`playSound` 音频。
- 模块级工具栏按钮（骰子/随机文字 `RandomTextButton`、`GlobalKeyCommand`、`ChartWindow` 图表/说明/笔记窗口）、PredefinedSetup、`.vsav` 导入导出、联机与日志回放。
- 继续复用阶段二 AWT 兼容层移植 VASSAL 核心类（`counters`/`build`），逐步以原版 trait 实现替代当前原生实现。

## 2026-12-16 UI 桌面化重做

按 VASSAL 桌面版（Windows LookAndFeel 单窗口布局）重做游戏页：

- **菜单栏**：左上 VASSAL 图标 + 模块标题（`敦刻尔克 v1.0`），右侧「文件 / 工具 / 帮助」文本菜单（新游戏重置、重置全部存档、退出；棋子面板、适应窗口、旋转屏幕、清空日志；操作说明、关于）。
- **图标工具栏**（JToolBar 风格，可横向滚动）：撤销/步进（原版 `Undo16.gif`/`StepForward16.gif` 图标）、分隔线、**模块自带工具栏按钮**（解析 `RandomTextButton`/`ToolbarMenu`/`DoActionButton`/`launch=true` 地图：敦刻尔克实测显示「战斗掷骰」菜单、「6:1」…「1:2」7 个掷骰按钮、「查看分数」按钮、「回合/增援」「部队战损」浮动地图按钮；掷骰结果与查看分数报告输出到聊天区）、分隔线、界面按钮（棋子/适应/旋转，使用 VASSAL 原版 `counter.gif`/`zoom.png`/`recenter.gif` 图标）。
- **地图区域**：白色模块背景（`backgroundcolor`）+ 经典 Swing 风格横竖滚动条（含箭头按钮、渐变滑块，可拖动浏览）。选中棋子的操作条贴在「地图区底部、聊天区上方」，不再遮挡聊天区。
- **棋子面板**：改为桌面停靠窗口样式（标签页标题栏「棋子」+ 关闭），横屏为左侧停靠（3 列），竖屏为底部抽屉（4 列）。
- **底部常驻聊天/日志区**（VASSAL Chatter 样式）：顶栏「聊天 / 日志 + 清空 + 收起/展开」、白色 inset 文本框（等宽/灰色系统消息：`[系统]`/`[属性]` 显示为灰色）、底部白色输入框（回车发送，显示 `我: ...`）。新报告在聊天区底部自动滚动；收起时用 Toast 提示。
- **状态栏/导航栏**：浅色 chrome + 深色系统图标，和桌面窗口色调一致。

### 仍与桌面版有差距的地方
- 地图在桌面版是独立/标签页窗口并可拖出；安卓已为 `launch=true` 的 Map 实现同屏浮动地图弹窗（原版增援/战损等地图按钮直接弹出），主地图本身仍常驻主地图区。
- 模块独立窗口（ChartWindow 图表/说明/笔记、PredefinedSetup 存档选择）尚未做成桌面标签/窗口；工具栏里的 `GlobalKeyCommand` 等按钮目前显示为按钮但点击提示暂不支持。
- 撤销/步进按钮目前仅占位（提示后续接入日志回放）；聊天输入仅本地回显，未接入联机。
- 棋子面板未实现 VASSAL 的多级 Tab/分组树（当前把所有棋子/初始算子平铺在网格）。

## 2026-12-16 第三阶段进展（继续补齐）

### 已实现
- **撤销 / 步进（重做）**：基于完整状态快照（所有已加载地图棋子、当前地图、全局属性）的命令历史（最多 80 步）。棋子拖动/自动已移动、图层切换、标记、删除/复制、传送、格子添加、重置、全局命令都纳入历史；工具栏「撤销」「步进」已从占位变成真实功能，聊天区记录「已撤销 / 已步进 / 重做」。
- **模块图表窗口（ChartWindow）**：解析所有 `<VASSAL.build.module.ChartWindow>` 与其 `Chart` 列表，工具栏自动增加对应按钮（如敦刻尔克「战斗结果表」、为祖国母亲奋战「辅助表 / 地形效果表 / 战斗结果表」）；点击打开桌面窗口风格浮动面板（标题标签 + 多图表 tab + 关闭 + 滚动查看图表图片）。
- **帮助 / 关于**：解析模块 `HelpFile`（如 help.txt / Intro.html，按标题列在 帮助 菜单并渲染 HTML 文本）；`AboutScreen` 显示模块封面图 + 标题、模块名称/版本/描述/地图数与棋子模板数。
- **预置开局（PredefinedSetup）与 .vsav 载入**：
  - 解析模块内 `<PredefinedSetup>`（菜单项「文件 → 预置开局…」）。
  - 新增 `VsavLoader` 解码 `.vsav`：支持旧版 `!VCSK` HEX/XOR 混淆格式与 VASSAL 3.8+ XZ 压缩格式；解析 `savedGame` 命令流（AddPiece/Stack/Deck/ChangePiece/MovePiece/RemovePiece），还原 Stack / Deck 成员位置与棋子状态（emb2 层值、markmoved、Marker、位置等），并通过 `PieceDecoder.applyStateTokens` 应用到扩展后的 trait 链。
  - 支持「文件 → 打开 .vsav 存档…」通过系统文件选择器导入外部 .vsav。
  - 实测：为祖国母亲奋战预置开局「1.转折点」成功载入 **219 枚棋子**（原存档 355 条命令 / 103 个 Stack）；敦刻尔克预置文件结构同样可解析。
- **模块工具栏按钮扩展**：
  - `DiceButton` / `SpecialDiceButton`：按 nDice/nSides/plus/reportTotal/sortDice 掷骰并按 reportFormat（`$name$`/`$result$`/`$numericalTotal$`/`$playerName$` 等）输出到聊天区（实测为祖国母亲奋战 1d6：`** 骰子1D6 = 1 *** <单人>`）。
  - `GlobalKeyCommand`：解析 hotkey 与 filter，对全部已加载地图棋子做（简化）属性表达式过滤（支持 `GetProperty("x")=="v"`、`x!="v"`、`&&`、真假值），分发按键并支持 reportFormat 报告；操作纳入撤销历史。
  - `ToolbarMenu`（子按钮菜单）与 `DoActionButton`（`$prop$` 报告）此前已实现。
- **界面细节**：大图缩小时堆叠数量徽标自动隐藏（避免整图缩放下徽标遮挡地图）；仅当棋子屏幕尺寸足够大时显示。
- 新增 `org.tukaani:xz` 依赖以读取 VASSAL 3.8+ 的 XZ 压缩存档。

### 仍待完成（按优先级）
1. **.vsav 导出**：目前只支持导入/预置开局读取；应用内自动存档仍是私有 JSON。导出需实现 trait 链的分层重新编码（`SequenceEncoder` 反向）+ 旧版/VCSK/新 XZ 写出。
2. **更多 trait 行为**：`label`(Labeler 文本)、`footprint` 轨迹绘制、`immob` 选择/移动限制、`return`、`placemark`、`playSound`、`FreeRotator`/`Pivot` 旋转、`Mat`/`MatCargo`、`Attachment`、`AreaOfEffect`、`Obscurable`/`Hideable` 隐藏显示、`GlobalHotKey`；Deck 目前按普通堆叠显示牌堆成员，不按真实牌堆规则。
3. **表达式引擎**：VASSAL `PropertyExpression` / `FormattedString` 表达式、BeanShell、`CalculatedProperty`、`DynamicProperty`、全局属性约束/作用域（Zone/Map/Module）与 `$GVP$` 动态计算；当前只支持常量属性与简单过滤器。
4. **模块窗口**：`NotesWindow`、独立 HTML 帮助窗口、`PredefinedSetup` 子菜单层级、地图标签页/窗口拖拽停靠；`GlobalKeyCommand` 图标按钮的模块图片图标显示。
5. **联机与日志**：VASSAL 服务器/节点/P2P 协议、聊天发送到服务器、`.vlog` 回放、BasicLogger 文本日志导出；目前聊天仅本地回显，撤销/步进为快照式而非 VASSAL 命令日志回放。
6. **棋子面板分组**：按 PieceWindow/TabWidget/ListWidget/BoxWidget 的分组/层级树显示；`PredefinedSetup` 的「自定义剧本」（无 file 时新建空局）完善。
7. **原版引擎代码复用**：阶段二 AWT 兼容层仍是基础，尚未把 `VASSAL.counters`/`VASSAL.build` 原版类大规模编译进 APK；目前引擎 core 仍是原生兼容实现。

## 2026-12-16 第四阶段进展（导出与剩余 trait 补齐）

### 已实现
- **进入模块后的开始设置界面（StartSetupScreen）**：仿 VASSAL 启动向导，在模块加载完成后先弹出桌面风格「开始游戏设置」面板：模块封面/版本/简介、玩家姓名输入、解析 `PlayerRoster` 的阵营/座位单选（如母亲节 Solo/Soviet/Germany，按模块持久化）、开局选择（模块预置开局列表优先列出并默认选中第一项；无预置模块提供「继续上次进度（自动存档）」与「默认初始设置」；含「自定义剧本（初始空局）」）、底部「返回 / 载入 .vsav 存档… / 开始游戏」。开始后日志显示开局/玩家/阵营；玩家名与阵营接入聊天前缀及 `$playerName$/$PlayerName$/$playerSide$/$PlayerSide$` 属性替换，骰子/随机按钮报告也使用实际玩家名；外部载入/预置开局会清理旧自动存档避免跨地图残留。
- **`.vsav` 导出**（`VsavWriter` + `Seq.Encoder`）：
  - 移植 VASSAL `SequenceEncoder` 反向编码：trait 链按 `	` 分层转义重新编码 type/state，AddPiece 为 `+/id/type/state`（`/` 参数转义）；`BasicPiece` 状态重写为当前地图/坐标/唯一 gpId。
  - 写出与 VASSAL 一致的 ESC 分隔命令流：`begin_save`、空 conditional、AddPiece 块、`GlobalProperty	;name;value;` 全局属性恢复命令、`PLAYER`、各非内嵌地图 `BoardPicker` 命令（含棋盘名/位置、空棋盘名与 `/` 转义）、`SETUP_STACK`、`end_save`。
  - 写 `savedGame`（旧版 `!VCSK` 十六进制 XOR 混淆，VASSAL 3.8 `DeobfuscatingInputStream` 仍可读）、`savedata`、`moduledata` 三个 zip 条目。
  - UI：文件菜单「导出 .vsav 存档…」经 SAF `ACTION_CREATE_DOCUMENT` 保存；文件菜单「导出日志/聊天记录…」导出当前日志文本。
  - 往返验证：为祖国母亲奋战「1.转折点」导入 219 枚棋子后导出，顶层 20 个 token 与 VASSAL 原生存档结构一致，全部 219 枚棋子/全部 trait 层正确重编码（含 24 条非空轨迹、3 个 AreaOfEffect、return/placemark/immob 配置），导出文件再次导入成功还原 219 枚棋子。
- **新增 trait 行为**：
  - `footprint`（移动轨迹）：完整解析颜色/半径/透明度/线宽/按键，拖拽/传送/跨图移动时记录历史坐标点，按透明度绘制轨迹线与圆点，支持选中时高透明度、切换/显示/隐藏/清除按键命令；轨迹纳入 JSON 存档、快照撤销与 `.vsav` 导出。
  - `label`（文本标签）：解析字体/字号/样式/前景背景色/对齐与偏移/旋转/propertyName，支持 `$pieceName$`、`$label$` 与 Marker 属性替换绘制。
  - `immob`（Immobilized）：解析 neverSelect / neverMove / moveIfSelected / ignoreGrid / canStack；不可选棋子不参与点选，未选中时不可拖拽、neverMove 禁止拖动、ignoreGrid 跳过网格吸附。
  - `return`（ReturnToDeck）：解析模块 `DrawPile`（名称/所属棋盘/x/y/宽高），支持把棋子送回指定牌堆/盒（按棋盘偏移定位，跨地图也在目标图堆叠）。
  - `placemark`（PlaceMarker）：按 `PieceSlot` 路径末段匹配棋子面板模板（母亲节 96 处全部可解析）或独立 AddPiece 模板，在当前棋子位置偏移处创建标记、网格吸附并可选触发 afterBurner 键。
  - `AreaOfEffect`：解析颜色/透明度/半径/激活键与显示隐藏菜单，操作条可切换显示范围（估算网格半径绘制半透明圆域），状态纳入存档与导出。
- **棋子面板分组**：修正分组为最近容器组件（PieceWindow/TabWidget/ListWidget/BoxWidget 的 entryName/name），面板顶部新增可横向滚动的分组标签（「全部(N)」+ 各分组计数），点击即过滤网格；例如母亲节 604 项分为 41 组、罗盘 3 组。
- **模块窗口与 UI 细节**：
  - 模块工具栏按钮（GlobalKeyCommand 的 `苏军标.png` 等）及窗口按钮加载 `.vmod` 内图标图片显示（替代纯文字）。
  - 解析 `NotesWindow`，工具栏按钮打开备注编辑对话框（按窗口名保存到 SharedPreferences）。
  - 预置开局列表支持无文件的「自定义剧本」条目（重置为初始空局）；修复工具栏只有窗口无普通按钮时窗口按钮不显示的问题。
- **验证**：模拟器实测母亲节预置开局 219 子：选中「第11步兵军」操作条含「放置标记 / 拆分部队 / 返回生产盒」等；点击「放置标记」成功生成「步兵战斗群」并记录日志；随后触发返回牌堆/盒成功；罗盘行动拖动棋子生成绿色轨迹线与圆点，点「移动轨迹」按钮可隐藏/恢复；工具栏模块图标与棋子面板分组标签正常显示。

### 仍待完成 / 客观边界
- **联机对战**：VASSAL 服务器/节点/P2P 协议、聊天发送到服务器、房间/同步尚未实现（当前为单机本地对局，聊天仅本地日志）。
- **日志回放**：`.vlog` 读取/快进回放、VASSAL 命令日志式撤销（当前撤销/步进为快照历史）。
- **表达式引擎**：完整 BeanShell / PropertyExpression / FormattedString 表达式、CalculatedProperty、DynamicProperty、全局属性约束与作用域、sendto 非 L 目标（Z/R/A/C/N）、macro 循环与 propertyMatch、emb2 onlyProperty/随机层等仍需补全。
- **测试模块未用到的 trait**：`FreeRotator`/`Pivot`、`Mat`/`MatCargo`、`Attachment`、`Obscurable`/`Hideable`、`PlaySound`、`GlobalHotKey`、Deck 抽牌/洗牌/翻面规则等（当前牌堆成员按同位置堆叠显示，可点击轮换）。
- **模块层级 UI**：嵌套 PredefinedSetup 子菜单树、多地图标签页/独立窗口拖拽停靠。
- **原版引擎复用**：阶段二 AWT 兼容层已就绪，但仍未大规模编译 `VASSAL.counters`/`VASSAL.build` 原版类进 APK；当前引擎 core 为原生兼容实现。

## 2026-12-16 第五阶段扩展（继续补齐规则引擎）

- **表达式求值器 `ExprEval`**：支持 `&& || ! and or not`、`== != = <> < <= > >=`、`+ - * / %`、括号、字符串/数字/布尔/null 字面量、`GetProperty("x")` 与裸属性名（含 `-`/`.`）、字符串方法（`equals`/`equalsIgnoreCase`/`length`/`contains`/`startsWith`/`endsWith`/`trim`/`substring`/`replace`/`matches`/`toLowerCase` 等）和 `Math.*`、`parseInt` 等函数；接入属性过滤、TriggerAction while/until/propertyMatch、SendTo 过滤器等，并在 JVM 上用桩类测试通过。
- **新增/完善的 trait**：
  - `PROP`（DynamicProperty：状态值、数值约束/回绕、按键修改 I/P/R/E，R/E 弹出 Android 输入框，值纳入存档快照导出）；
  - `setpieceprop`（SetPieceProperty：按过滤/范围修改其他棋子的 DynamicProperty）；
  - `calcProp`（CalculatedProperty：基于表达式动态计算属性，带递归保护）；
  - `globalhotkey`（GlobalHotKey：触发模块工具栏 `buttonHotkey` 对应按钮）；
  - `globalkey`（CounterGlobalKeyCommand：对过滤/范围棋子广播全局按键）；
  - `translate`（Translate/MoveFixedDistance：距离 + 偏移、考虑旋转方向、网格吸附、可选整叠移动与轨迹记录）；
  - `rotate`（FreeRotator：固定朝向/自由角度、顺逆时针/随机/直接旋转、旋转绘制与包围盒）；`pivot`（围绕 FreeRotator 的固定角度 Pivot）；
  - `playSound`（PlaySound：从 vmod 根或 `sounds/` 解析 wav/mp3/ogg 并用 MediaPlayer 播放）；
  - `obs`（Obscurable 基础：遮挡/揭示切换、遮罩图片或遮罩名绘制、状态存档导出）；`basicName`、`deselect`、`replace`；
  - `report` 循环报告（cycleDownKeys / cycleReportFormats / 状态持久化）；`emb2` 随机层按键命令；`label` 按键弹出标签编辑对话框。
- **SendToLocation 全目标类型**：在 L 之外新增 Z（Zone 中心，解析 Zone 名称/多边形/中心）、R（Region 原点，解析 Region 名称）、A/C/N（按 propertyFilter 选择 Other/Cycle/Nearest 目标棋子）；支持 xIndex/yIndex/xOffset/yOffset 高级偏移与 propertyFilter 表达式。
- **DrawPile 初始卡牌**：解析 `DrawPile` 下 `CardSlot` 棋子定义加入所属地图初始棋子与棋子面板（敦刻尔克「増援」地图实测载入 8 枚含牌堆卡片）。
- 实测回归：母亲节开始设置选「1.转折点」正常载入 219 子；敦刻尔克清档后开始游戏主图 44 子、増援图 8 子；罗盘正常。

### 仍待完成（客观边界）
- 复杂容器/组合 trait：`Mat`/`MatCargo` 货物随垫子移动、`Attachment` 附件、`Hideable` 按方隐藏、`Obscurable` 的高级样式/peek/access 权限、`NonRectangular` 非矩形命中、`PropertySheet`/`Table`/`BorderOutline` 等。
- Deck 真实牌堆规则（抽牌/洗牌/翻面/牌堆菜单）目前仍以同位置堆叠方式呈现卡片。
- 联机对战/服务器聊天、`.vlog` 回放、命令日志式撤销、完整 BeanShell 与 VASSAL 原版 `counters/build` 引擎类整体复用仍未完成（当前为原生兼容实现）。

## 2026-12-16 联机基础与触控体验优化

### 联机相关检查结果与新增基础
- **检查结果**：此前 App 没有任何网络代码、没有 INTERNET 权限；聊天仅为本地日志，工具栏 GlobalKeyCommand / 存档 / 撤销均为本地单机实现；VASSAL 官方 Node 服务器协议（`VASSAL.chat.node`，TCP 5050，注册/房间/命令广播）也未接入。
- **新增局域网联机基础 `LanSession`**（文件 → 联机对战（局域网）…）：
  - 创建房间（主机，TCP 监听 5050，显示本机 IPv4 地址）或加入房间（输入 `主机IP:端口`，默认端口 5050）；
  - 文本行协议：`HELLO`（玩家名/阵营/模块标识）→ `WELCOME` + `STATE`；`STATE` 为 gzip+base64 的完整状态快照（复用本地存档 JSON：所有已加载地图棋子、位置、trait 运行态、全局属性、当前地图）；`CHAT` 为 base64 玩家名/文本；模块不一致返回 `ERR`；
  - 主机负责中继：任意一端提交状态后广播给其余连接；加入时自动收到主机最新状态；聊天在房间内广播；玩家加入/离开系统消息；
  - `BoardView` 新增 `exportSyncState()/applySyncState()` 与 `Listener.onStateCommitted()`，拖拽/按键操作/撤销/重置/载入等提交后自动同步；应用远端状态时不回发，避免回环；
  - 已在 AndroidManifest 添加 `INTERNET` 权限。
  - 实测：模拟器罗盘模块创建房间，`adb forward tcp:15050 tcp:5050` 后用 Python TCP 客户端发送 HELLO（`罗盘行动|1.0|1521165`），收到 `WELCOME` 与 `STATE`（解压后 12776 字节完整快照），发送 `CHAT` 在主机聊天区显示「测试客户端: 你好，联机测试」，断开后主机记录离开并恢复 1 人状态。
- **说明**：这是原生 Android 自建的局域网状态同步协议（last-write-wins），不等同于 VASSAL 官方在线服务器/Node/P2P 协议；无自动发现、无密码/加密房间。

### 触屏操作优化
- **触控目标放大**：工具栏/模块按钮最小高度 40dp、宽度 42dp、图标 18dp；棋子操作条按钮 40dp 高；菜单栏 38dp 高；棋子面板分组标签 34dp 高；聊天清空/收起链接 34dp 高；聊天输入框 38dp 高；开始设置界面按钮/单选项/姓名框 38–40dp 高；棋盘滚动条触区由 14dp 增至 18dp。
- **点选更快**：单击改为 `onSingleTapUp` 立即选中/取消，不再等待双击确认超时；选中/拖拽开始/长按/双击增加触感反馈（HapticFeedback）。
- **堆叠操作**：放大堆叠数量徽标（18dp 高、11sp 字、命中区四周额外 4dp），直接点击徽标即可轮换堆叠顶牌，无需先选中再点操作条。
- **拖拽稳定性**：拖拽超过阈值后才创建撤销快照（轻点不再做全量快照）；拖到屏幕边缘 38dp 内自动平移地图；多指按下或 ACTION_CANCEL 取消拖拽并回退到起始位置，修复多指切换后位置未提交/未回退的问题；松手成功吸附后触感反馈。
- **聊天/日志栏深度收起**：点击「收起」后整个聊天栏（标题栏、文本区、输入框和底部占位）完全隐藏，地图区铺满可用高度，仅在地图右下角保留一个小按钮「聊天 ▴」（避开滚动条与系统导航栏）；再次点击小按钮恢复完整聊天/日志栏；选中棋子时小按钮自动上移避开操作条。开始设置面板也加入窗口尺寸变化监听，横竖屏切换/旋转后自动重新适配不裁切。
- **缺陷修复**：`loadStateInto` 恢复自动存档前未清空模块初始棋子，导致重复启动后 SetupStack 棋子叠加重复（罗盘曾出现 49 枚）；现先 `target.clear()` 再载入，清档后罗盘正确为 15 枚初始棋子。


## 2026-12-16 VASSAL 原版 Node 协议联机（官方服务器）

### 已实现
- **原版协议客户端 `VassalNetCodec` / `VassalOnlineClient`**：
  - 完整对接 VASSAL 官方 Node 服务器默认 `game.vassalengine.org:5050`（连线测试通过）：`REG`（id/module/room/Properties 玩家信息）、`REG_REQUEST` 重注册、`LIST` 解析房间/玩家（`SequenceEncoder('=')` + 路径 `/` 解码）、`ROOM_INFO` 双层 `PropertiesEncoder`（`|` 分隔、`=` 转义、owner/locked/members）、`JOIN`（含锁定房间密码）、`FWD` 房间广播 `module/room/~myId`、私聊/定向 `module/*/playerId`、`STATS`、`KICK` 解析。
  - 消息 >1000 字符自动 `!ZIP!` + Base64(ZIP deflate `Dummy` entry) 压缩，接收端自动解压；后台 writer 线程队列发送，修复 Android 主线程网络异常。
  - 玩家 id 按模块持久化到 `SharedPreferences("vassal")`，上报 `client=3.8.5` 与模块版本，桌面版兼容性检查可匹配。
- **棋子级状态同步（`BoardView` 在线模式 + `VsavWriter` 扩展）**：
  - `GPiece.vassalId` 稳定棋子 ID，保存到 JSON 自动存档/快照，恢复不丢；`VsavWriter` 暴露 `encodeRestoreStream()`（原始 ESC 命令流，可直接作为 `GameState.getRestoreCommand()` 同步流）、`encodeType/encodeState/encodeTraitSignature`，`AddPiece` 使用真实 ID/完整展开 trait 链。
  - 本地提交时按 baseline 差分生成并发送 VASSAL 命令流：新增 `+/id/type/state`、删除 `-/id`、移动 `M/id/newMap/newX/newY/null/oldMap/oldX/oldY/null/playerId`、状态变化 `D/id/newState`、全局属性 `GlobalProperty	;name;value;`；重复 `onVassalReport`（ReportState 等）与骰子/随机/DoAction 报告发送 `CHAT`，PlaySound 发送 `AUDIO	clip`；主房间按原版 MainRoomChecker 仅允许聊天/报告，不发送游戏状态命令。
  - 接收命令流递归按 ESC 扁平化（`VassalNetCodec.splitCommandStream`，与 `GameModule.decode` 一致），处理 `begin_save/end_save`、`+/`（含 `stack`/`deck` 容器解析与子棋子落位解析）、`-/`、`D/`、`M/`、`GlobalProperty`、`MutableProperty`、`CHAT`（HTML 转纯文本显示）、`AUDIO`、`SYNC`；并跟踪 Stack/Deck 容器状态更新（`D/`/`M/` 容器 id 时更新子棋子位置/归属，改善抽牌/还牌/牌堆移动的同步）。应用远端状态时更新 baseline，不回发。
  - 进房同步：socket `LIST` 更新发现进入非默认房间且非房主时，客户端清空本地局面并向房主发送 `SYNC` + 玩家信息；房主 `BoardView.applyOnlineStream` 触发 `onVassalSyncRequest`，以 `VsavWriter.encodeRestoreStream` 生成完整恢复流经私聊压缩发回（我方 ID/玩家名/阵营写入 `PLAYER` 命令）；等待方收到 `begin_save` 清空状态、按 `end_save` 落位并建立新 baseline。
- **联机大厅 UI**：工具栏左侧固定「联机」按钮 + 文件菜单「VASSAL 联机对战（官方服务器）…」；全屏遮罩式面板：服务器地址编辑（持久化）、连接/断开、状态栏（服务器/当前房间/我的名字/房主标识）、新建/进入房间输入框、房间列表（当前房间置顶、人数、`[锁]`、房主名，点击进入，锁定房间弹窗输入房主 ID 作为密码）、当前房间玩家列表（我/★房主/客户端版本/模块版本）、返回主房间、锁定/解锁房间（房主通过向服务器发送 `ROOM_INFO` 更新）、断开连接；底部聊天/日志栏继续作为房间聊天输入/显示，主房间仅聊天，进入游戏房间自动同步。
- **保留局域网联机**：原 `LanSession` 及「文件 → 局域网联机…」保留，作为无服务器场景备用。

### 实测记录
- JVM 桩环境协议自测：`Properties` 中文/`=`/`|`/反斜杠/引号往返一致；`LIST`/`ROOM_INFO` 模拟解析正确；嵌套 ESC 命令流拆分正确；mock Node 服务器上两个客户端完成建房/进房/聊天/压缩长命令与 `SYNC` 请求-响应（4819 字节局面流压缩传输一致）。
- 官方服务器实测（模拟器 + 官方 `game.vassalengine.org:5050`）：
  - 罗盘行动注册成功，房间列表/玩家/`Main Room` 显示正常；创建测试房间成功；模拟桌面端加入房间后收到压缩恢复流（`begin_save`/`end_save`、15 个 AddPiece、PLAYER 命令，共 6004 字节解压文本）。
  - 聊天双向互通：桌面端发送显示为 `<DesktopPeer> - hello-from-desktop`；App 发送聊天桌面端收到 `CHAT&lt;玩家&gt; - ...`；App 掷骰报告桌面端收到 `CHAT掷骰的结果是  2`。
  - 桌面端模拟房主向 App 发 `MovePiece`，App 日志 `online apply move ... found=true` 成功移动（修复了 `ensureOnlineIds` 重复列表导致 ID 重排的 bug）。
  - App 本地拖动棋子后生成并发送 `M/...` + `D/...` 命令流，模拟桌面端成功收到（含新坐标与 markmoved/状态链）。
  - 桌面真实 `.vsav` 恢复流测试：从「为祖国母亲奋战」`转折点.vsav` 解出 122590 字节真实桌面存档命令流（354 个叶子命令、335 个 AddPiece、15 个 BoardPicker、2 个 PLAYER），模拟房主发给 App，App 完整应用无崩溃，日志 `online restore done pieces=111 maps=6 offmap=0`（当前地图 111 枚，共 6 张地图）。
  - 房主锁定测试：官方服务器上发送 `ROOM_INFO` 后房间行显示 `[锁]`，按钮变为「解锁房间」。

### 仍待完成 / 边界
- 联机高级交互：私聊、房间邀请/踢人、观战/玩家名单踢出 UI 尚未实现；玩家侧 `PLAYER`/`PYREMOVE` 命令接收仅忽略，未维护桌面式玩家名册/座位切换。
- Deck/Stack 内部拖拽的完整桌面级呈现仍有限：我方以同位置堆叠呈现牌堆卡片；容器 `ChangePiece`/`MovePiece` 已做基本同步，但复杂的牌堆展开/排序/翻面视觉与 `Mat`/`MatCargo` 货物随垫子移动仍未移植。
- 原有未完成项继续保留：`.vlog` 回放、命令日志式撤销、完整 BeanShell/原版 `VASSAL.counters` 编译复用、Mat/Attachment/Hideable/NonRectangular/PropertySheet 等高级 trait。


## 2026-12-16 堆叠长按展开

- **长按/双击堆叠展开**：未展开且同位置棋子数 >1 时，长按或双击堆叠（与 VASSAL `StackExpander` 一致）或点操作条「展开堆叠」均在原地扇开，不弹独立堆叠窗口；再双击/点「收起堆叠」/顶部「收起」胶囊收回。
- **展开后单枚棋子操作**：`findPiece` 按展开位置命中（选中棋子在先、其余自上而下），点选任意展开棋子即选中该单枚（不改变组顺序）；拖动时从展开组脱离并以当前扇开位置为起点，按单枚棋子执行吸附/移动轨迹/`markmoved`/撤销/联机差分；多指或取消时恢复到原堆叠位置并还原展开组；长按展开后的单枚棋子弹出其自身操作菜单；操作条按钮（混乱/恢复、移动轨迹、标记为已移动、被消灭等）只作用于该枚棋子；拖出后剩余 1 枚自动结束展开，≥2 枚保持展开并重新排布；展开组随远端命令/删除/移动/地图切换/载入/撤销自动剔除失效棋子。
- **收起**：点击「收起」胶囊、操作条「收起堆叠」或点空白地图收起；收起后回到普通堆叠（数量徽标与「叠(N) 下一枚」轮换继续可用）；未展开堆叠长按不再直接弹菜单而是展开（单枚棋子长按仍直接弹菜单，保持原操作）。同位置判定容差放宽到 2.5 世界像素，以兼容网格吸附中心与存档坐标 1–2px 的偏差。
- **实测**：模拟器罗盘行动在中心叠放多枚模板棋子后长按堆叠：弹出扇开布局与黄色选中框、「收起」胶囊和「收起堆叠」操作条；点选下层棋子切换操作条为该棋子（如 1CCNN 219）；长按展开后上层棋子打开其自身菜单（1CCNN 233）；拖动单枚从堆叠位置拖出并吸附到新六角格，产生绿色轨迹、仅该棋子 markmoved=true；点击胶囊/操作条「收起堆叠」均恢复普通堆叠与「叠(N) 下一枚」。


### 顶栏紧凑化（2026-12-16）
- 菜单栏：竖向 padding 2dp→1dp，菜单按钮 13sp/38dp/7dp padding → 12sp/28dp/3dp padding，标题 11.5sp、图标 14dp；实测高度约 74px（原 100px）。
- 图标工具栏：按钮 12sp/40dp/4dp padding/18dp 图标 → 11.5sp/31dp/2dp padding/16dp 图标，最小宽度 42dp→38dp，分隔条 20dp→15dp；实测高度约 81px（原 105px）。
- 顶部两栏合计高度约 215px → 161px，地图区多出约 54px 可视高度。


### 顶栏动态换行（2026-12-16）
- 新增 `FlowLayout` 流式布局替换图标工具栏的 `HorizontalScrollView`：按可用宽度自动把按钮折到下一行，不再把后面的「适应/旋转/模块按钮」裁到屏幕外；竖屏时自动多行并撑高顶栏，旋转回横屏放得下后自动恢复单行，模块工具栏按钮（`addModuleToolbarButtons`）同样参与动态换行。
- `onConfigurationChanged` / `toggleOrientation` 触发 `toolbarRow.requestLayout()` 并重新计算面板与聊天区布局。实测罗盘行动竖屏（1080px 宽）工具栏折为两行：第一行「撤销/步进/联机/掷骰/表格/棋子/地图」，第二行「适应/旋转」，全部可点；横屏恢复单行。


## 2026-12-16 掷骰悬浮数字与点击移动

- **掷骰悬浮卡片**：点击掷骰后在 `mapArea` 顶层悬浮显示数字卡片（顶部居中、最多同时 3 张、新卡在左）：左上角标注「己方 · 玩家名」或「对方 · 玩家名」，右上角 `×` 手动关闭，大号数字显示骰子结果（`reportTotal` 或原始点数串）；4.2 秒后自动淡出消失（250ms 淡出），重复掷骰/关闭互不干扰，Activity 销毁时清理全部 timer 与卡片。
- **阵营/多人颜色**：己方固定蓝色 `#1E88E5`；其他玩家按 `rollerId` 哈希稳定映射到 8 色确定性调色板（红/橙/绿/紫/青/棕/粉/蓝灰），多人时不同玩家显示不同颜色并带名字与「对方」前缀。
- **联机同步**：悬浮骰子通过原版 `CHAT` DisplayText 同步，在报告文本后附加不可见 HTML 注释 `<!--VDICE|url编码id|url编码name|url编码value-->`；桌面 VASSAL 只显示原报告不受影响，安卓端 `VassalNetCodec.parseDiceMarker` 提取并剔除标记，正常写聊天日志后触发 `BoardView.Listener.onVassalDiceRoll` 显示对应颜色卡片；同时兼容局域网 `LanSession.sendChat` 广播。实测官方服务器：本地掷骰弹出蓝色卡片并发送 `CHAT...<!--VDICE|and...|%E7%8E%A9%E5%AE%B6|4-->` 给对方；模拟桌面端发送 `CHAT桌面端掷骰结果 6<!--VDICE|peer|DesktopPeer|6-->`，App 显示紫色「对方 · DesktopPeer」卡片数字 6 并照常写入聊天日志；自动消失与 × 关闭均验证。
- **点击选中 → 点格默认移动**：点选棋子/堆叠后，再点击棋盘上另一位置/格即默认移动；未展开堆叠移动整叠（同位置所有棋子一起到目标格，全部 `markmoved`/轨迹/撤销/联机 `MovePiece` 差分），展开堆叠后选中单枚再点目标格只移动该单枚并从展开组脱离；网格吸附规则沿用当前地图 Hex/Zone/Region。点击棋盘外空白取消选中；点选展开组内的其他单枚仍优先切换选择。
- **拖拽整叠**：未展开时拖动堆叠任一枚即带动整叠共同移动（保持相对偏移、吸附后一起落位、整叠标记移动与轨迹、可撤销/联机差分）；只有展开后拖动选中单枚才只移动该单枚，取消拖拽恢复全部原位置。
- **固定取消键**：底部操作条右侧固定常驻「取消」按钮（不随横向操作条滚出屏幕），点击取消选中/退出待移动状态；棋子操作条右侧留出 58dp 避免内容被遮挡。


### 默认竖屏（2026-12-16）
- 默认启动方向改为竖屏：`AndroidManifest.xml` 的 `GameActivity` 改为 `sensorPortrait`；`onCreate` 读取 `SharedPreferences("vassal").getBoolean("portrait", true)` 默认竖屏并设置 `SENSOR_PORTRAIT`，此前保存过 `portrait=false` 的横屏选择仍会保留。
- 工具栏「旋转」按钮仍在竖屏 `SENSOR_PORTRAIT` / 横屏 `SENSOR_LANDSCAPE` 间切换并持久化；清掉 `shared_prefs/vassal.xml` 后实测默认进入竖屏（工具栏两行：第一行撤销/步进/联机/掷骰/表格/棋子/地图，第二行适应/旋转）。


## 2026-12-16 联机同步补齐与牌堆

### 玩家名册/阵营、私聊、踢人、邀请
- **PLAYER/PYREMOVE 名册同步**：`VassalNetCodec.encodePlayerCommand/decodePlayerCommand/encodeRemovePlayerCommand`；进入游戏房间后自动发送本人 `PLAYER\tid\tname\tside`（空阵营用 `<observer>`）并写入本地 roster；远端 `PLAYER`/`PYREMOVE` 在 `BoardView.applyOnlineLeaf` 解析更新 `onlineRoster`，`Listener.onVassalRosterChanged` 刷新联机面板。面板玩家行显示 `阵营:xxx`（`<observer>` 显示观察者）。
- **私聊**：兼容原版 `PrivateChatEncoder` 的 `PRIV_CHAT/<sender properties>/<text>`；玩家列表点击其他玩家 →「私聊消息」弹输入框发送（`VassalOnlineClient.sendPrivateChat` 走 `module/*/id` 私聊转发，Main Room 亦可用）；收到后聊天区显示 `[私聊] 对方 → 我: 文本`，本地发送显示 `[私聊] 我 → 对方: 文本`。
- **踢人**：房主点击同房间玩家 →「踢出房间」，发送服务器 `KICK\t<playerId>`；被踢者由服务器移回 Main Room 后客户端 LIST 更新自动切回主房间。
- **邀请**：房主面板「邀请玩家」列出其他房间玩家并发送原版 `INVITE\t房主名\t房主ID\t房间` 私聊；收到邀请弹出「房间邀请」对话框，接受后以邀请人 ID 作为锁定房间密码 `JOIN`；也支持玩家行菜单中的邀请操作。
- **实测**：官方服务器 + Python 模拟桌面端：App 进入房间后 roster 同步正常（观察者/Axis 显示）；模拟端发 `PRIV_CHAT` App 日志显示 `[私聊] DesktopOwner → 我: hello private from desktop`；App 点玩家行私聊发送成功写入本地日志；JVM 测试 Player/Private/Invite 编解码含中文/空格/斜杠/竖线均通过。

### 牌堆/容器
- **保存的 Deck 追踪**：`VsavLoader.Result` 新增 `containers`（id/map/x/y/deck/faceDown/children）且加载棋子写入真实 `vassalId`；`BoardView.loadExternalGame` 接收并恢复 Deck/Stack 容器；模块 `DrawPile`（含无名牌堆）在 `VmodModule` 标记合成 deckId/faceDown，模块初始 `DrawPile` CardSlot 自动组成牌堆容器。
- **牌堆操作**：选中牌堆棋子时操作条显示「抽牌(N)」「洗牌」「翻面/翻正」：
  - 抽牌：从牌堆末尾（顶牌）移除并放到牌堆右侧（超出棋盘则左侧），自动选中抽出的牌；牌堆容器 children 减少。
  - 洗牌：打乱 children 顺序并同步调整地图棋子绘制顺序；翻面：翻转 `faceDown` 状态。
  - 所有操作进入快照撤销（`snapshotState/restoreSnapshot` 新增 `containers` 序列化，撤销/重做可还原牌堆顺序/翻面/抽牌）；`syncLocalDeckContainers` 根据棋子实际位置同步牌堆成员（拖出/放回自动更新 children）。
- **联机牌堆同步**：`onlineBaselineContainers` 记录牌堆状态签名，`buildLocalOnlineCommands` 对变化的 Deck 发送 `D/<deckId>/<map;x;y;faceDown;children>`；远端 `D/` 容器变更更新 `updateContainer`（同时按 children 重排棋子顺序与位置）；`VsavLoader` 导入的 `.vsav` 牌堆与在线恢复的 Deck 均支持。
- **实测**：敦刻尔克模块「増援」地图 7 张随机援军牌堆：选中牌堆显示「抽牌(7)/洗牌/翻正」，抽牌得到「法国第23军」并偏移到牌堆右侧（牌堆变 6 张），点牌堆位置又自动将选中牌移回牌堆恢复 7 张；洗牌日志 `[牌堆] 已洗牌（7 张）`、翻面 `正面朝上`、操作条按钮同步切换。


## 2026-12-16 高级 trait、牌堆规则、VLOG、命令日志撤销与 BeanShell

### 高级 trait（解析 / 运行态 / 绘制 / 操作 / 快照 / 联机差分）
- **Hideable（`hide;`）**：完整解析 hideKey/command/bgColor/access/transparency/desc/disableAutoReportMove；状态 `hiddenBy|null`；按 access（player/side/sides）判断 `invisibleToMe`，对他人隐藏时半透明 + 背景色绘制；操作条「隐藏/显示」；状态写入 `VsavWriter.ownState`、快照与联机 `D/`。
- **Mat / MatCargo（`mat;` / `matPiece;`）**：解析 MatName/desc 与 MatCargo 检测距离/找垫/离开垫键；Mat 状态保存货物 ID 列表，MatCargo 状态保存所属 Mat ID；暴露 `MatName/MatID/MatNumCargo/MatContents/CurrentMat/CurrentMatID/CurrentMatX/Y/CurrentMatOffsetX/Y/CurrentMatPieceName/CurrentMatBasicName/IsCargo`；货物在垫子上时随垫子拖动/点格移动/吸附（保持相对位置），拖离/移出自动找新垫或解除；操作条提供找垫/离开垫。
- **Attachment（`attach;`）**：解析全部 21 个配置字段；`AttachName/AttachList/AttachCount`，支持 `attachName_属性` 转发到首个附加棋子；自动附加（autoAttach，新增棋子/载入时按同名附件互相附加）与手动「附加/清空/清除匹配」（含范围/过滤表达式、beforeAttach clear、onAttach 回附/attachAll、onDetach remove）。
- **Obscurable 完整权限/peek（`obs;`）**：解析 access/options/display styles（B/I/2/P/G）、peekCommand/peekKey/autoPeek/dealKey/dealExpr；`obscuredToMe/Others` 按 access 与持有者判断，支持 `nobody` 背面、`canModify` + `ObscurableOptions` 允许列表；操作条「遮挡/揭示」「查看（peek）」「发牌」；按 B/I/2/P/G 样式绘制遮罩/半尺寸叠图/查看牌面/覆盖图片；状态完整写成 `obscuredBy;options` 并参与快照/差分。
- **NonRectangular（`nonRect2;` / 旧 `nonRect;`）**：解析 scale + 路径 spec（`d M/L/Q/C/Z` 与旧逗号格式），按缩放路径做 `Region` 命中测试；无显式路径时按底图 alpha 透明像素命中；非矩形棋子仍可正常选中/拖动/展开。
- **PropertySheet（`propertysheet;`）**：解析定义/菜单名/快捷键/提交方式/背景色/描述；字段状态按 `~` 分割，支持文本、多行文本、只读标签、刻度、数字与 Spinner；所有字段作为棋子属性暴露，可在表达式/脚本中读取；操作条菜单弹出字段编辑对话框（确定时写回并提交撤销/同步）。
- **TableInfo（`table;`）**：解析行列/菜单/快捷键/说明，状态为逗号序列；操作条菜单弹出可编辑行列网格对话框，修改写回并触发撤销/同步。
- **BorderOutline（`border;`）**：解析属性名1/属性名2/AND-OR-XOR-NOR/粗细/颜色，按棋子属性条件在棋子外框绘制彩色边框。
- 以上新 trait 已接入 `PieceDecoder`、`Trait`、`GPiece`（属性/绘制/命中/动作/克隆）、`VsavWriter.ownState`、`GPiece` 快照 JSON（每 trait 存 `s` 原始 state token，兼容旧 `v/m/...` 格式）、自动存档与联机 `Add/Change` 差分。

### Deck 完整配置规则与桌面格式容器恢复流
- `VmodModule.DrawPileDef` 扩展全部 DrawPile 配置字段（`allowMultiple/allowSelect/drawFaceUp/reversible/canSave/selectDisplayProperty/selectSortProperty/restrictOption/restrictExpression/restrictAccess/owners/maxStack/expressionCounting/countExpressions/shuffle/reverse/faceDown/消息/快捷键/颜色/尺寸/输出轮廓/reshufflable/save/load...`），解析 `<DrawPile>` 全部属性；`deckType()` 按原版 `Deck.getType()` 49 字段顺序编码，`fromDeckType()` 可从桌面恢复流反解。
- **牌堆规则**：抽牌按 `shuffle` 配置（`Always` 随机抽取，否则顶牌）；支持「抽多张牌」数量输入、「抽特定牌」按 `selectDisplayProperty` 显示并多选、「倒序」（reversible）、「洗牌」（`Never` 禁用）、「翻面/翻正」（按钮文字使用 faceDown/faceUpMessage）、权限限制 `deckRestrictAccess/owners`（无权时按钮禁用并显示遮盖 `?`）、背面遮罩（faceDown 时在牌堆区域绘制卡背盖板及牌名/数量，抽出的牌按 `drawFaceUp` 决定保留遮挡/揭示）。
- **桌面格式容器**：`VsavWriter.encodeRestoreStream(..., List<RestoreContainer>)` 在棋子 AddPiece 之后输出 `+/<id>/<deckType>/<map;x;y;faceDown;children>` 与 `+/<id>/stack/<map;x;y;children;@@-1>`；`buildOnlineRestoreStream` 从当前追踪的 restoreContainers 导出牌堆完整 deck type（合成牌堆来自 DrawPile 配置，导入/远端牌堆保留原 deckType）与 Stack；联机 `D/` 容器更新保留 deckType。

### 嵌套预置开局、.vlog 回放、命令日志撤销、BeanShell
- **嵌套 PredefinedSetup**：`PredefinedSetupDef` 增加 `parent/children`，按 XML 父子关系构建菜单树；文件菜单「预置开局…」递归显示 `▶ 子菜单` 与叶子项，支持空局重置、`useFile=false` 提示、加载模块内 `.vsav`。
- **`.vlog` 回放**：新增 `VlogLoader`（提取 vlog zip 的 savedGame 文本，拆分初始恢复流与 `LOG\t` 回放命令）；文件菜单「打开 .vlog 回放…」加载初始局面后提供「下一步 / 全部播放 / 关闭」对话框，单步执行并写日志，忽略 `UNDO\t` 控制标记；支持 XZ 与旧 `!VCSK` 格式。
- **命令日志式撤销/重做**：`UndoEntry` 保存前后快照与由 `buildSnapshotDiff` 生成的正向/反向 VASSAL 命令流（`+/`、`-/`、`M/`、`D/`、`GlobalProperty`、容器 `D/`）；撤销/重做优先通过 `applyOnlineStream` 执行反向/正向命令日志，输出「反向命令 N 条」日志，命令流为空或异常时回退快照恢复；快照仍保留作为兼容与回退。
- **完整 BeanShell**：将 VASSAL 自带的 BeanShell 核心源码（`bsh` 包，去除依赖 Android 缺失 Swing/AWT 的 `JThis`、`bsh.util`、GUI `Console`）编译进 engine；新增 `BsEval`：每次求值建立独立子 NameSpace，动态绑定表达式中所有棋子/全局属性变量（自动转 boolean/int/double），预置 `GetProperty/GetModuleProperty/SetModuleProperty/Alert/GetString/If/SumStack/CountStack/SumAttach/CountAttach/MaxAttach/MinAttach/unwrap/booleanValue` 等 VASSAL 脚本帮助函数，支持赋值/三元/数组/Java 对象方法/多语句；`ExprEval` 在轻量解析失败或返回空时回退到 BeanShell。
  - JVM 自测：`Integer.parseInt("2")+3` → 5、`Math.max` 三元 → yes、`GetProperty("X").toUpperCase()` → HELLO、`If(1<2,"a"+"b","c")` → ab。

### 实测（模拟器 / JVM）
- 合成 `.vmod` 注入 9 个高级 trait 的测试棋子：解码出全部 trait 与状态 token，属性 `CalcTest=5`，操作条显示隐藏/显示、遮挡/揭示、附加、清空、清除匹配、打开表格、属性表；Hideable 点击后按钮变为「显示」；Obscurable 点击后变为「揭示」；Table 2×2 对话框预填 `A/B/C/D`，PropertySheet 对话框预填 `甲/乙`。
- 母亲节模块预置开局「1.转折点」正常载入 219 枚棋子；`test-traits` 调色板分组正常出现；APK 构建与安装成功（`app/build/outputs/apk/debug/app-debug.apk`）。
- JVM 自测：`DrawPileDef.deckType()/fromDeckType()` 往返一致；`VsavWriter.encodeRestoreStream` 输出桌面格式 `+/<id>/deck;.../<state>` 容器命令；BeanShell 测试 4 项全部通过。

## 2026-12-16 完整度追加补齐（第二批）

### 高级 trait 补齐
- **MatCargo 相对朝向**：`getEffectiveRotationAngle()` 叠加所属 Mat 的 FreeRotator 角度；绘制、包围盒命中、Translate 方向全部使用相对朝向；`MatCargo` 在垫子上时 `ignoresGrid()` 返回 true。
- **Restricted（`restrict;`）**：解析 sides/restrictByPlayer/restrictMovement/description，状态保存 `owningPlayer`；暴露 `Restricted/RestrictedMovement` 属性；受限时禁用全部按键命令/动作并阻止拖动与点格移动。
- **RestrictCommands（`hideCmd;`）**：解析名称、Hide/Disable 模式、属性过滤表达式、watched key strokes；`Hide` 隐藏匹配的按键动作，`Disable` 在操作条中显示为禁用按钮；按键分发时拦截被禁止的按键；支持单键 `code,mods` 与数组编码解析。
- **ActionButton（`button;`）**：解析按键、bounds、description、launchPopupMenu、useWholeShape、version、热点多边形；`hitActionButton` 支持旋转/多边形/矩形热点检测；点击热点直接触发其按键命令（launchPopupMenu 则选中棋子），热点测试通过。
- **MultiLocationCommand（`locCommand;`）**：解析 locType/filter/menuText/key/curMapOnly/sort/numeric/subMenu；按 Region 或 Zone 枚举当前/全部地图位置，按过滤表达式筛选并生成位置菜单动作，动作写入 `LocationOfCommand/ZoneOfCommand/BoardOfCommand/MapOfCommand/XOfCommand/YOfCommand` 属性后分发按键，供 SendToLocation 等 trait 使用。
- **Comment/TranslatableMessage/SubMenu/MenuSeparator**：解析为无运行期副作用 trait，类型/状态正常保留在存档与联机链中。

### 模块与联动补齐
- **Obscurable UNMASK**：联机接收 `UNMASK\t<id...>` 命令更新可揭示列表（`ObscurableOptions.SetAllowed` 等价）；工具菜单新增「允许对手揭示我的遮挡：开/关」持久化偏好并广播 `UNMASK`（本机 id + 当前阵营）；`canModifyObscured` 同时检查持有者、棋子 options、全局 UNMASK 列表。
- **Deck 存取牌/计数/限制**：`encodeDeckForSave/loadDeckFromText` 按 VASSAL `DECK\t` + AddPiece 格式保存/加载牌堆（SAF 文件选择，操作条按 persistable 显示保存/加载按钮）；`deckPropertyValue` 暴露 `<牌堆名>_numPieces` 与 `countExpressions` 计数属性；`restrictOption/restrictExpression` 在 ReturnToDeck 和自动归入牌堆时强制校验。
- **DrawPile 子命令**：解析 `DeckGlobalKeyCommand`（按过滤/deckCount 对牌堆顶起 N 张牌分发按键）、`DeckSendKeyCommand`（发送匹配/停止/limit/包含停止牌/目标牌堆/表达式/洗牌顺序，跨牌堆移动并校验目标权限与 restrictOption）、`DeckSortKeyCommand`（多字段属性排序，数值/字符串、升降序）；操作条显示对应命令按钮。
- **DoActionButton 完整执行**：解析并执行 doReport/reportFormat、doSound/soundClip、doHotkey/hotkeys、循环（counted/while/until、loopCount、while/until 表达式、pre/post loop key）、循环索引属性（index/indexProperty/indexStart/indexStep）。
- **StartupGlobalKeyCommand**：解析 whenToApply/globalHotkey/hotkeyOrKeyCommand/filter 等字段；新游戏/预置开局开始后执行启动全局按键命令并写日志。
- **HidePiecesButton**：解析模块工具栏按钮；工具条增加隐藏/显示棋子开关，隐藏时跳过棋子绘制/命中/堆叠徽标。
- **Zoomer**：解析地图 zoomLevels 预设；工具菜单新增「缩放级别…」按当前视口中心切换缩放比例/适应窗口。
- **模块级 BeanShell 脚本**：`VmodModule` 收集 `ScriptContainer` 下 `ActionScript/GeneralScript`（name/script），`BsEval` 求值前在当前命名空间编译为可调用方法，模块脚本函数可在表达式里调用。

### 实测
- JVM：Bundle 解码 `hideCmd` 正确得到 `C:72:0` 并禁用对应「隐藏」动作（enabled=false）；ActionButton 上半多边形命中=true、下半=false；`restrict` 在 Solo 阵营非受限、Germany 阵营受限且 movement 同步受限；`BsEval` 4 项与 `CalcTest=42` 通过。
- 模拟器：`test-features.vmod` 载入并添加棋子后，操作条「隐藏」按钮为禁用状态（RestrictCommands Disable）、「打开表格」正常；母亲节模块工具栏出现「隐藏/显示棋子」并正常加载 219 子；旧功能回归无崩溃；APK 构建安装成功。

### 仍待补齐（不把当前当终点）
- TurnTracker（回合/阶段层级、下一回合/上一回合、回合报告、索引属性）、PrivateMap/PlayerHand、ChessClock、LOS 工具、CounterDetailViewer 悬停详情、GamePieceImage 程序化绘图、桌面菜单子菜单分组与快捷键映射尚未实现。
- Deck 全局命令的复杂 Fast-Match/参数、牌堆全局热键（仅操作条按钮）、Desktop Save/Load Deck 中旧 id 精确复用语义仍为近似。
- BeanShell 的内置 `init_expression.bsh` 全部辅助函数（仅移植常用集合）、完整反射/类定义与模块级脚本持久化状态尚未完全覆盖；`.vlog` 的 UNDO 标记依赖日志内逆命令顺序，命令日志撤销在容器新增/删除等场景仍需加固。
- 原版 `VASSAL.counters/build` 全量源码编译复用与剩余桌面 Swing 窗口（偏好设置、日志管理器、编辑器等）未移植。

## 2026-12-16 首页资料库与导入导出交互

- **首页重构为「VASSAL 资料库」**：不再只是单选导入按钮 + ListView。
  - 顶部工具栏（VASSAL 图标、标题、说明）。
  - 两个主入口：「＋ 导入 .vmod 模块」「＋ 导入 .vsav 存档」。
  - **已加载模块** 卡片列表：解析 `buildFile.xml` 的 `name/version`（轻量只读 zip 前 16KB 缓存，后续 onResume 不重复解析），显示版本、大小、修改时间；同名模块额外显示文件名。卡片按钮「开始游戏 / 导出 / 删除」，点卡片也可以开始。
  - **存档库** 卡片列表：列出应用私有 `files/savedgames/*.vsav`，解析 `moduledata/savedata` 的模块名与描述，显示模块名、时间、大小、文件名；卡片按钮「继续游戏 / 导出 / 删除」；点击卡片同样续玩。
  - 空状态引导文案；文件扫描与元数据解析放在后台线程，完成后回主线程刷新，不阻塞首页。
- **导入即加入资料库**：系统文件选择器选中 `.vmod` / `.vsav` 后，后台复制到应用私有 `files/modules` 或 `files/savedgames`，校验 zip 内容（`buildFile.xml` / `savedGame`），自动补全扩展名、重名自动加 ` (2)`，成功后刷新首页卡片；不再强制立即进入游戏，首页可见并可直接打开/导出。`.vlog` 提示在游戏内文件菜单回放。
- **导出功能**：模块和存档卡片均可「导出」，走 SAF `ACTION_CREATE_DOCUMENT` 选择手机保存位置，后台拷贝字节；导出过程中不阻塞 UI。
- **删除功能**：删除前弹确认框；删除模块不影响存档库，删除存档同时从首页列表移除。
- **存档库续玩闭环**：`GameActivity` 新增 `EXTRA_VSAV`：从首页点存档卡片时传模块路径 + 存档路径，模块加载完成后后台读取 `.vsav` 并 `loadExternalGame`，跳过开始设置界面直接进入存档局面；找不到匹配模块名时弹窗选择模块。文件菜单新增「保存到首页存档库」：把当前战局 `exportVsav()` 写入 `files/savedgames/<模块名>_<yyyyMMdd_HHmmss>.vsav`，返回首页自动出现存档卡片。
- **实测（模拟器）**：首页显示 5 个模块卡片（版本/大小/时间）；游戏内「保存到首页存档库」生成 `files/savedgames/敦刻尔克_20261216_210728.vsav`，返回首页存档库显示 1 条；点「继续游戏」直接载入 52 枚棋子并记录「已从存档库载入」，未弹开始设置。

## 2026-12-16 浮动地图弹窗（`Map launch=true`）与移除通用「地图」按钮

- **原版 `launch=true` 地图弹窗**：`VmodModule.MapDef` 解析 `Map@launch`；`GameActivity.addModuleToolbarButtons()` 将 `launch=true` 的地图按 `buttonName`（回退 `name`）加入顶部工具栏（敦刻尔克实测出现「回合/增援」「部队战损」），点击 `BoardView.toggleMapWindow(md)` 打开/关闭同屏浮动地图弹窗。
- **`BoardView.MapWindow`**：弹窗绘制在主地图区域上层（阴影/标题栏/关闭 ×/裁剪内容/棋盘图与棋子/牌堆盖板/选中高亮），高度按该地图棋盘宽高比自适应，保持紧凑并留出主地图可见区域；标题栏可拖动，`clampMapWindow` 保证整个窗口（含标题栏与关闭键）始终留在可视区域内；`onSizeChanged` 重算布局；`setModule/loadExternalGame/resetAll/clearForOnlineSync/beginOnlineRestore` 清理弹窗。
- **弹窗内交互与跨地图拖拽**：`handleMapWindowTouch` 在 `BoardView.onTouchEvent` 最前拦截弹窗区域触摸（标题拖动/关闭/选中弹窗棋子/弹窗内拖动）；弹窗棋子可拖到弹窗外主地图区域，`transferWindowPieceToMain` 从所属地图列表/牌堆容器移除、屏幕坐标转主地图坐标并吸附网格、加入主地图 `pieces`、记录移动轨迹与撤销日志（`[地图] ... 从「増援」移至「Main Map」`）；`finishWindowPieceMove` 提交弹窗内移动；`ownerListFor/ownerMapFor` 支持按所属地图列表定位；`SendToLocation`/`movePieceTo`/`movePieceToRaw` 跨地图移动使用所属地图列表（弹窗内卡牌「被消灭」可送往「壊滅」/部队战损地图）；`select/selectByIdentity/applyAction` 阻止选中不可见地图中的棋子，修复跨地图后操作条残留。
- **移除通用「地图」按钮**：确认原版 VASSAL 没有通用地图切换按钮，删除顶栏「地图」按钮及工具菜单「切换地图」项和 `showMapPicker()`；启动 `launch=true` 地图弹窗统一走模块顶栏按钮。
- **实测（模拟器，敦刻尔克）**：顶栏显示「回合/增援」「部队战损」；点「回合/增援」打开紧凑浮动弹窗（回合记录条、随机援军堆 7 张、援军预览），点牌堆出现抽牌(7)/シャッフル/正面朝上 等操作条；抽牌后牌堆变 6 张、抽出「法国第3装甲师」牌背带选中框；拖出弹窗投放到主地图六角格成功移动并生成操作条；撤销可将牌退回弹窗且牌堆保持 6 张；关闭弹窗再打开牌堆与已抽牌状态保留；弹窗内「被消灭」触发 sendto 到「壊滅」地图与计分报告。APK 构建安装成功。

## 2026-12-16 联机大厅界面易读性优化

- **联机面板重构**（`GameActivity.ensureOnlinePanel/refreshOnlinePanel`）：
  - 顶部状态卡：彩色圆点 + 主状态标题（`● 未连接服务器` / `● 已连接 · 主大厅（公共区）` / `● 已连接 · 游戏房间「xxx」（你是房主）`），第二行显示服务器地址、我的昵称、当前房间与房主。
  - 服务器区单独标签+输入框+主按钮（`连接服务器`/`断开连接`）；连接后禁用服务器输入，按钮选中高亮。
  - 蓝色步骤提示条：未连接时显示「① 连接服务器 ② 选择已有房间或创建新房间 ③ 进入游戏房间后开始联机对战」；主大厅提示如何进入/创建房间；游戏房间提示同步范围与房主权限。
  - 房间区标题改为「房间列表（N）」，每项为双行卡片（状态圆点/房间名/在线人数/[已锁定]，副标题显示类型、房主、进入条件、点击提示；当前房间高亮，主大厅显示为「主大厅（公共区）」）。
  - 成员区标题「当前房间成员（N）」与每项双行卡片（昵称/我/★房主；阵营/客户端版本/模块版本/点击可私聊或管理）。
  - 新建游戏房间输入框 + 「创建并进入」按钮（断开时禁用半透明；创建后自动收起键盘）；底部 `返回主大厅 / 邀请玩家 / 锁定房间（解锁房间）` 按连接状态与房主权限启用/禁用并半透明显示。
- **实测（模拟器 + 本地 mock 节点 + adb reverse）**：未连接状态完整显示步骤/灰色禁用按钮；连接 `127.0.0.1:15050` 后标题变绿「已连接 · 主大厅（公共区）」，房间列表高亮主大厅、成员卡片显示「玩家（我）/阵营：未声明/客户端：3.8.5/模块 v1.0」；创建并进入 `testroom` 后状态标题变「已连接 · 游戏房间「testroom」（你是房主）」，提示条更新房主权限，房间列表把 testroom 置顶高亮、主大厅显示 0 人在线。APK 构建安装成功。

## 2026-12-16 兼容性硬标准（不接受简化）与已关闭的显式缺口

- **用户要求**：最终手机版必须完整拥有全部桌面版功能，不能以简化/近似/跳过作为最终实现；未知 trait/组件与全量模块兼容是核心，后续逐项补齐并以模块加载兼容回归验证。
- **已关闭的显式缺口（本轮）**：
  - `SquareGrid` 完整支持：`GridArea.TYPE_SQUARE` + `GridSnap.snapSquare` 按 VASSAL `SquareGrid.snapTo` 精确移植（dx/dy/x0/y0/snapTo/edgesLegal/cornersLegal）；`VmodModule.parseBoardGrid` 支持顶层/Zone 内/背景 SquareGrid（不再出现 “SquareGrid snapping is not implemented yet”）。
  - GridNumbering 支持：解析 `HexGridNumbering` / `ObliqueHexGridNumbering` / `SquareGridNumbering` 的 first/sep/hType/vType/hLeading/vLeading/hOff/vOff/hDescend/vDescend/stagger/locationFormat 等字段；`GridSnap.gridLocation` / `gridLocationName` 按 VASSAL RegularGridNumbering 规则解析/生成格子编号，`SendToLocation` 的 `G`（GridLocation）目标已接入（其余 L/Z/R/A/C/N 原有保留）。
  - `SetupStack` 内 `CardSlot` 不再跳过：按 VASSAL `CardSlot extends PieceSlot` 语义作为堆叠棋子加入初始 SetupStack。
  - 工具栏按钮补齐：`MultiActionButton` 按 `menuItems` 顺序执行组合按钮；`AnimatedDiceButton` / `InternetDiceButton` 纳入解析并按 Dice 按钮掷骰（不再弹出“暂不支持该模块工具栏按钮”）。
- **仍待完整补齐（不当作已完成）**：TurnTracker、PrivateMap/PlayerHand、ChessClock、LOS_Thread、CounterDetailViewer、GamePieceImage 程序化绘制与布局、Mesh/MapShader、LayerControl、MassKeyCommand、MovementReporter、TextSaver/ImageSaver、GlobalOptions 偏好、ChangePropertyButton/ScenarioOptions/ZoneProperty/SumProperties、模块扩展 `.vmdx`/自定义 Java、完整 `init_expression` 函数、Deck Fast-Match/全局热键、桌面 Swing 窗口、全量 VASSAL 模块库自动化兼容回归。上述项目验收标准为“原版完整行为”，不得再以简化实现收尾。

## 2026-12-16 TurnTracker 完整实现（第一批）

- **引擎模型** `VASSAL.android.player.TurnTrackerModel`：按 VASSAL 原版解析 `<VASSAL.build.module.turn.TurnTracker>`，支持 `name/buttonText/icon/tooltip/hotkey/nexthotkey/prevhotkey/turnFormat/reportFormat/lengthStyle/fwdOnly` 等属性；递归解析 `CounterTurnLevel`（`start/incr/loop/loopLimit`）与 `ListTurnLevel`（`list/configList/configFirst/prompt`）及嵌套子层级；解析 `TurnGlobalHotkey`（`hotkey/match/reportFormat`）。
- **状态机**：完整移植 `TurnLevel` / `CounterTurnLevel` / `ListTurnLevel` 的 `reset/setLow/setHigh/advance/retreat/rolledOver/subLevelRolledOver` 与 active 列表跳过逻辑、`getValueString/getTurnString` 的 `$value$`/`$property$` 格式化；`TurnTrackerModel.getState()/setState()` 按原版 `currentLevel|levelState...` 与 `;` 转义格式编码，层/牌堆/阶段状态可精确往返。
- **属性与报告**：层级 `property` 属性名、`<name>_value`、`<name>_command` 接入 `BoardView.lookupTextProperty`（表达式/格式化可读取）；推进后按 `reportFormat` 输出 `$oldTurn$`/`$newTurn$`/玩家信息到日志；`TurnGlobalHotkey` 按 `match` 表达式判断后对全部棋子分发热键按键并输出报告。
- **存档/撤销/联机**：快照 JSON 增加 `turns` 数组（撤销/重做快照与命令日志 `TURN<id>\t<state>` 双向差分）；`.vsav` 导出/在线恢复流写入 `TURN<id>\t<state>` 命令；`VsavLoader` 解析并带回 `Result.turnStates`；载入存档恢复各 TurnTracker 状态；联机差分 `buildLocalOnlineCommands` 比较状态并发送 `TURN` 命令，`applyOnlineLeaf` 接收后更新对应 Trackers；`resetAll/clearForOnlineSync/beginOnlineRestore` 重置并清理基线。
- **UI**：模块工具栏按 TurnTracker 生成按钮（显示 `buttonText/name + 当前回合文本`，模块图标）；点击弹出回合对话框：大号当前回合、`◀ 上一`/`下一 ▶`（`fwdOnly` 禁用上一）、多顶层层级选择、当前活动层级数值编辑（Counter 数值输入 / List 下拉选择）、`应用设置`；推进/撤销/载入/联机更新后自动刷新工具栏与对话框。APK 编译安装成功；JVM 自测 List+Counter 嵌套推进/回退/状态往返/直接设置通过。

## 2026-12-16 PrivateMap / PlayerHand 完整实现（第二批）

- **XML/模型**：`VmodModule.walk` 识别 `VASSAL.build.module.PrivateMap` / `PlayerHand`（含 Map 全部属性）；`MapDef` 增加 `privateMap/playerHand/privateVisibleToAll/privateSides/useBoards`，解析 `side`（SequenceEncoder 数组）与 `visible`/`useBoards`；`useBoards` 指向其他地图时复制其 Board 列表（相当于 VASSAL `PrivateMap.setBoards` 代理棋盘）；提供 `isPrivateAccessible/isPrivateVisible/isPrivateReadOnly` 判定。
- **权限语义**：按 VASSAL `PrivateMap.isAccessibleTo/isVisibleTo`：`side` 列表包含当前玩家阵营才可交互（房主/所属阵营）；`visible=true` 时非所属阵营可见但只读（允许看窗、拖动标题/关闭，不能选中/拖动棋子/操作牌堆）；非可见阵营不显示地图、弹窗不绘制/不响应触摸，切换玩家阵营时自动关闭无权私有窗口；模块顶部栏私有地图按钮按可见性启用/半透明禁用，点击无权时提示“仅对指定阵营可见”。
- **PlayerHand / HandMetrics**：`playerHand` 地图无棋盘时最小 200×200 世界尺寸，弹窗按手牌边界自适应扩展；`layoutHandWindow` 按 VASSAL HandMetrics 将同位置重叠牌组横向展开（间隔 12，不重叠），绘制、选中高亮、命中检测使用展开后的视觉位置；拖动牌组中的单张牌时从原堆叠脱出并按指针移动，支持拖出弹窗进入主地图；`snapWorld`/传送对 `playerHand` 地图不进行网格吸附（保持手牌自由位置）。
- **存档/联机/撤销**：手牌/私有地图棋子仍存在 `mapPieces`/容器与通用快照、牌堆、联机差分/恢复流中，无额外丢失路径。
- 已重新构建安装 APK：`E:\dsh\vassal-android\app\build\outputs\apk\debug\app-debug.apk`。

## 2026-12-17 全量兼容补齐（第五阶段）

### GamePieceImage 运行时程序化绘制
- 新增 `VASSAL.android.player.GpiModel`：递归解析 `<GamePieceImageDefinitions>` 下的 `ColorManager`（命名 `ColorSwatch`）、`FontManager`（`FontStyle`：family/style/size/outline）、`GamePieceLayoutsContainer` / `GamePieceLayout`（name/width/height/border/layout items）与 `GamePieceImage`（name/bgColor/borderColor/props 实例覆盖/version），含容器/文件夹嵌套与扩展追加。
- 完整移植 `Item.decode` / `ItemInstance.decode` 编码：`Box`（宽高/形状/圆角 bevel）、`Image`（固定图/实例图）、`Text`（字体样式/固定文本/实例文本/描边/对齐/旋转）、`TextBox`（宽高/HTML/多行换行绘制）、`Symbol`（NATO 军标集全部符号与规模标记：Team/Squad/Platoon/Section/Echelon/Company/Battalion/Regiment/Brigade/Division/Corps/Army/ArmyGroup/Region 及全部兵种符号）与实例颜色覆盖。
- 布局边框：Plain/Fancy/3D/None、配色/高光/阴影；背景填充与每层 item 绘制顺序同原版；`GamePieceLayout` 位置计算（Center/N/S/E/W/NE/NW/SE/SW + x/y offset + rotation）同原版。
- `ModuleImages` 接入 GPI 回退：模块引用的图片若归档中缺失（或扩展/模块未内嵌生成的 PNG），按 `gpi.png` / 同名 GPI 定义动态渲染并以 ARGB Bitmap 缓存；`size()` 同步返回布局宽高；`@gpi:` 缓存随扩展覆盖失效。
- 实测：合成 `gpi-test.vmod`（layout 80×80：Rounded Rectangle Box + 实例 Image + 固定 Text/字体覆盖）在模拟器真实渲染，并与 `.vmdx` 扩展同时加载；JVM 断言全部字段与实例覆盖通过。

### 模块扩展 `.vmdx` 精确挂载
- `VmodModule.load(file, extensions)` 保留可修改的 `workRoot` DOM 树；解析 `ModuleExtension` 里的 `ExtensionElement@target`（VASSAL `ComponentPathBuilder` 路径 `FQCN:configureName/...`），支持按组件类名 + `configureName`（Map=mapName、Widget=entryName、Chart=chartName、其余 name）精确解析，含前一个扩展新增组件的路径回溯挂载。
- 扩展组件按目标类型接入模型：`Map/PrivateMap/PlayerHand`（`parseMapChild` 全部地图子组件）、`BoardPicker/Board/ZonedGrid`、`LayeredPieceCollection`、`GamePieceImageDefinitions/ColorManager/FontManager/GamePieceLayoutsContainer/GamePieceLayout`、`PieceWindow/TabWidget/ListWidget/BoxWidget/MapWidget`（`PieceSlot` 进入对应调色板分组）、`PrototypesContainer`（PrototypeDefinition）、`GlobalOptions` 下 `VASSAL.preferences.*` 等；扩展图片资源通过 overlay archive 覆盖基础模块，`extensionApplies` 正确区分 `anyModule`/`module` 归属，避免把 A 模块扩展误载入 B 模块。
- 识别 `Plugin`/`ModulePlugin` 标记与插件归档中的 `.class` 文件并记录诊断；XML/图片资源可正常并入（原生 Android 无法执行 JVM `.class` 字节码）。
- 实测：`test-ext.vmdx` 精确把 `MapShader` 挂到 `Map:Main Map`、把 `PrototypeDefinition` 挂到 `PrototypesContainer`；`widget-ext.vmdx` 挂到 `ChartWindow:Unit/TabWidget:Unit/MapWidget:イタリア軍` 成功加入调色板 `EXT Piece(gpid=999)`；不同 base 模块不再误应用扩展。

### 地图组件与渲染
- **MapShader**：解析全部属性（name/alwaysOn/startsOn/buttonText/tooltip/icon/hotkey/addToMapToolbar/boards/boardList/type Foreground|Background/drawOver/pattern 25%/50%/75%/Solid/Custom Image/color/image/scaleImage/opacity/border/borderColor/borderWidth/borderOpacity）；工具栏按钮与热键开关；棋盘选择（全部/排除/仅列表）；Background=棋盘区域扣除匹配 AreaOfEffect 形状，Foreground=匹配 AreaOfEffect 形状并集；2×2 图案/图片平铺（scaleImage=false 保持屏幕像素尺寸）、透明度、边框；主地图与浮动地图窗口均绘制（含地图窗口内 AreaOfEffect 半径 1~N 的 Hex/Square 网格精确格子并集）。
- **LayeredPieceCollection / LayerControl**：解析 `property`/`layerOrder`/`LayerControl`（command/skip/layers）；`Rotate Layer Order Up/Down`（skip 空层）、`Make Layer Active/Inactive`、`Switch Layer between Active and Inactive`、`Reset All Layers`；棋子按层属性分组按底部层循环绘制，隐藏层同时跳过绘制与点击命中（含 PlayerHand 弹窗）；工具栏生成 LayerControl 按钮并支持热键。
- **ZoneHighlight / ZonedGridHighlighter**：解析多 ZoneHighlight（name/color/coverage Entire Zone|Zone Border/width/style Plain|Striped|Crosshatched|Tiled Image/image/opacity）；Zone 的 `useHighlight`/`highlightProperty`/`ZoneProperty` 与 Map/Module 全局属性联动；按 Zone 多边形绘制填充/边框、条纹/交叉/图片纹理与透明度。
- **SelectionHighlighters**：解析全部 `SelectionHighlighter`（name/match/color/thickness/useImage/image/xoffset/yoffset）；选中棋子上在默认选中框之后逐个绘制，支持属性表达式匹配（ExprEval）、图片高亮与线宽；主地图与浮动窗口同步。
- **MovementReporter**：地图移动报告 `moveWithinFormat/moveToFormat/createFormat/changeFormat` 与 `onlyReportChangedLocation/suppressAuto/autoReport` 模式完整接入；拖拽/点格移动同位置去重、创建报告、跨图报告参数；`markMoved` 尊重 Always/Never/Use Preferences Setting；`sendToLocationMoveTrails` 控制轨迹。
- **CounterDetailViewer 高级模式**：`display`（top-most layer/all layers/listed layers/other layers）、`showNoStack/showNonMovable/showMoveSelected/showOverlap/showOnlyTopOfStack/showDeck/showDeckMasked/showNumberFromDeck`、`propertyFilter`、`unrotatePieces`、`centerPiecesVertically`、`stretchWidthSummary/Pieces`、`extraTextPadding`、`borderThickness/borderInnerThickness`、`zoomLevel/graphicsZoom`；地形显示 `showTerrainBeneath`（never/ifOne/always + 宽度/高度/缩放/吸附/地形文本格式化）；`enableHTML` 文本转换；主地图与浮动窗口锚点定位。
- **GlobalMap**：解析按钮/图标/热键/scale/color；工具栏按钮与热键打开总览对话框（按缩放渲染全部棋盘+棋子+当前视口遮罩与红框，点击总览定位主地图视口）。
- **PieceRecenterer / MoveCameraButton**：居中地图棋子；L/G/Z/R/A/C/N 定位、偏移、缩放、视角平移（含热键）。
- **全局搜索/定位辅助**：新增 `zoneNameAt/boardNameAt` 等用于 zone/location 快速匹配。

### 骰子与 Flare
- **DiceButton**：完整移植 DR 逻辑：`nDice/nSides/plus/addToTotal/reportTotal/sortDice/keepDice/keepOption(>/</=/l/s)/keepCount/promptAlways/lock*`；保留骰（阈值过滤/最大最小 N 个/排序/重新计算数值总和）、原始骰值统计 `rawRolls/rawCountN/countN`、`$summary$`（`数字 xN，…`）、`$result1..N$/$numericalTotal$/$keepDice$/$keepCount$/$nDice$/$nSides$/$plus$/$addToTotal$` 报告格式；写入 `<按钮名>_result/_total/_keep/_summary` 全局属性；结果悬浮卡（己方/对方/多玩家颜色区分+4.2s 自动消失/手动×）；联机聊天骰子标记与 LAN 同步。
- **SpecialDiceButton**：解析多个 `SpecialDie`（name/format）及 `SpecialDieFace`（text/value/icon/image）；随机面、逐骰文本/数值格式化（`$result$/$numericalValue$/$name$`）、汇总报告、结果窗口/按钮开关、`SHOW_RESULTS\t<标识>\t<rolls...>` 联机命令（远端同步展示自定义骰面/图片与文本），窗口标题格式、背景色、按钮文字/图标。
- **MultiRoll / promptAlways**：多组骰配置对话框（10 行：启用/说明/nDice/nSides/plus/addToTotal/reportTotal，遵守 `promptAlways/lock*` 锁定），逐行掷骰并输出各自报告。
- **Flare 联机同步**：FlareDef 使用 VASSAL `Flare0..N` 顺序 ID；长按空白地图/工具栏「信号弹」触发本地动画 + `FLARE\t<id>\t<x>\t<y>` 联机命令；远端 `applyOnlineLeaf` 识别并播放对应地图 Flare（含浮动地图窗口）；报告文本同步联机聊天；顺带修复非英文/空 report 时的显示。

### GlobalOptions / 模块偏好 / Refresher / 其它
- **GlobalOptions 混合模式**（Always/Never/Use Preferences Setting）与玩家偏好：`markMoved`、`autoReport`、`sendToLocationMoveTrails`、`chatterHTMLSupport`、`soundGlobalMute`、`soundWakeupMute`、`nonOwnerUnmaskable`、`inventoryForAll`、`playerIdFormat`（`$PlayerName$/$PlayerSide$/$PlayerId$` 格式化）全部接入运行态；`ObscurableOptions` 支持 module Never/Always/UsePref 覆盖、UNMASK 列表、固定模式下忽略远端覆盖；偏好设置对话框扩展为可滚动完整面板（含 markMoved/autoReport/trails/HTML/静音/唤醒静音/遮挡权限 + 模块自定义偏好）。
- **模块自定义偏好**：解析 `GlobalOptions` 内嵌 `VASSAL.preferences.BooleanPreference/StringPreference/TextPreference/IntegerPreference/DoublePreference/EnumPreference`（name/tab/desc/default/list），默认值写入模块全局属性；偏好对话框按类型生成 CheckBox/EditText/Spinner，按模块持久化并以同名全局属性注入 `BoardView`。
- **GlobalCommandTarget 精确过滤**（Fast Match）：解析并应用 `target` 16 字段（gkcType/fastMatchLocation/targetType MAP|ZONE|LOCATION|XY|DECK|CURSTACK|CURMAP|CURZONE|CURLOC|CURMAT|CURATTACH/fastMatchProperty/targetProperty/targetValue/compare EQUALS|NOT_EQUALS|GREATER|.../MATCH|NOT_MATCH/attachment）；用于 `StartupGlobalKeyCommand`、工具栏 `GlobalKeyCommand`、地图 `MassKeyCommand`、`CounterGlobalKeyCommand`；修正 CURMAT 语义（仅 Mat 本身或 Mat 上的 Cargo 才匹配而非普通棋子自匹配），修正 `StartupGlobalKeyCommand`/`GlobalKeyCommand`/`MassKeyCommand` 目标过滤；`CURZONE/CURLOC` 支持上下文棋子。
- **GameRefresher**：菜单「刷新棋子（GameRefresher）」与 GameState 窗口按钮；按 BasicPiece gpId 从当前模块调色板定义重建 traits，并保留位置/ID/主要可变状态（label/dynValue/emb 层/markmoved/rotate/marker/obs/hide/mat/matPiece/attach/footprint/macro index/AOE/table/propertysheet）；兼容 setupStack/调色板 gpId 映射（修复 `p.palette` 无 gpId 问题）。
- **EventLog / GameState / 模块编辑器**：工具菜单新增事件日志窗口（导出/清空）、游戏状态窗口（模块/地图/棋子数/全局属性/TurnTracker/棋钟/LOS/撤销栈 + 刷新按钮）；新增通用模块属性树编辑器：解析 buildFile DOM，树形列出全部 VASSAL 组件，点选编辑任意 XML 属性并可从文件选择器导出修改后的 `.vmod`（保留原 zip 全部资源）。
- **PDF / HTML 图表**：解析 `BrowserPDFFile`（帮助菜单显示「(PDF)」），使用 Android `PdfRenderer` 按页渲染并提供上一页/下一页；解析 `HtmlChart`（ChartWindow 中）并在 `WebView` 中以 base64 内嵌模块图片渲染 HTML 图表。
- **多模块/大模块性能**：加载线程预解码 GPI/棋子/图标/棋盘降采样缓存并预加载；新游戏初始化（`resetAll + runStartupCommands`）改为后台线程 + 加载遮罩 + `SuspendDraw` + `DeferredBoardListener` 队列转发，避免大模块初始化阻塞 UI 线程触发 ANR；`applyGlobalKey` 批处理期间抑制内层 snapshot/undo diff，启动命令不写撤销栈；BeanShell 模块脚本命名空间与解释器线程本地缓存；ExprEval 增加三元 `?:` 支持；工具栏按模块作用域生成：只显示模块级工具（`module.toolbar`）、主地图工具栏与 `launch=true` 地图按钮，不再把其他地图窗口的专属工具全部塞进顶栏；工具过多时自动折叠为竖屏 2 行 / 横屏 1 行 +「更多 N ▾」，点击展开（竖屏最多 8 行 / 横屏 4 行，超出可滚动）并显示固定「▲ 收起工具」栏；浮动地图窗口标题栏新增「工具」按钮，可打开该地图专属的 MapButton/MassKeyCommand/HidePiecesButton/LOS/MapShader/LayerControl/GlobalMap/信号弹等操作列表。

### 顶栏按模块作用域与折叠修复（2026-12-17）
- 修复旧顶栏只测量首行导致第二行及后续按钮被裁成 3px、以及 IS 等大模块把 13 张地图上的 71 个 MassKeyCommand/13 个 Flare/多份 HidePiecesButton 全部堆进顶栏（出现「更多 131」）的问题。
- `ToolbarDef` 增加 `mapName` 作用域；GameActivity 顶栏只加入模块级工具栏、主地图工具栏与模块 `launch=true` 地图按钮；主地图的 LOS/MapShader/LayerControl/GlobalMap/信号弹/MapButton 才进入顶栏。
- `MaxHeightScrollView` 按内容高度自适应并限制最大高度；工具栏折叠：竖屏默认 2 行、横屏 1 行，超出工具折叠为「更多 N ▾」；点击展开显示全部工具（竖屏最多 8 行、横屏 4 行，继续超高可滚动），外部固定「▲ 收起工具」栏随时可折叠，旋转屏幕后自动按新方向重算；无溢出时不显示更多/收起。
- 浮动地图窗口标题栏在存在地图专属工具时显示「工具」按钮，点击弹出该地图的工具列表（实测 IS 的 Spanish Succession 地图列出隐藏棋子、Deal French/British Basic War Tiles、Basic_Clean_BR/FR、BR1..BRM 等；不再把 65+ 个地图按钮堆到主顶栏）。
- 模拟器实测：IS 顶栏折叠为 2 行（撤销/步进/联机/隐藏棋子/NA Award/Europe Award/Caribbean Award/India Award/Discard Old Awards/更多 31），展开后显示全部模块级工具 + 12 个 launch 地图按钮 + 保存地图图片/信号弹/How to Play，底部「▲ 收起工具」可收起；横屏折叠 1 行（更多 6），展开 2 行并可收起；敦刻尔克 2 行完整显示骰子按钮/查看分数/回合/增援 + 更多 8，展开可点部队战损/棋子/适应/旋转，无裁切；Spanish Succession 地图窗口「工具」菜单可弹出并列出地图专属按钮。

### 运行时行为对齐补充（2026-12-17 第二批，编辑器不在范围）
- **SetupStack `useGridLocation=true`**：解析 `SetupStack@useGridLocation/owningBoard`；实现桌面 `ZonedGrid.getLocation`/`Zone.getLocation` 规则（Zone `locationFormat` 的 `$name$`/`$gridLocation$`、Zone 内 RegionGrid 区域名 → Region 原点、父背景网格 Hex/Square 编号、Zone 多边形包含判定），启动载入棋子时按网格/区域解析坐标并保留 x/y 回退；同时修复 SendToLocation `G`/MoveCameraButton 等 `gridLocationFor` 走同一解析（支持 ZonedGrid/RegionGrid）。JVM 验证 IS 262/262、太阳帝国 349/349 个网格定位 SetupStack 全部解析成功（IS 样例解析坐标 4225,2661 与桌面保存坐标一致）。
- **地图 `moveKey`（apply-on-move 按键）**：解析 Map/PrivateMap/PlayerHand `moveKey`（NamedKeyStroke），在拖拽、点格移动、弹窗内移动/跨窗拖回、SendToLocation、ReturnToDeck、Translate、DeckSendKeyCommand `applyOnMove=true` 后向移动棋子派发该按键（含 8 层防递归）。
- **地图内置“全部标记未移动”按钮**：解析 `markUnmovedHotkey/markUnmovedReport/markUnmovedText/markUnmovedIcon/markUnmovedTooltip`；主地图顶栏与浮动地图窗口「工具」菜单提供入口，热键可触发；清除该地图所有 `markmoved` 状态并按 `$MapName$` 格式输出/联机广播报告；`markMoved=Never` 时不提供。
- **地图 showKey/hideKey 与 edgeWidth/edgeHeight**：热键可打开/关闭浮动地图窗口；地图世界尺寸包含桌面 edge buffer。
- **LOS `hideCounters/hideOpacity`**：LOS 激活期间按 hideOpacity 百分比调整棋子绘制透明度，结束恢复；太阳帝国 CN 的 `hide=true/30` 设置已验证解析。
- **ChessClock 桌面命令兼容**：`CLOCK` 命令改为桌面格式 `CLOCK\t<who>\t<name>\t<elapsed>\t<verified>\t<ticking>\t<restore>`（并兼容旧 App 格式）；接收时按桌面 noChecks 语义将 elapsed 视为 verified，同时支持 (-1,-1) 重置。JVM 验证编解码往返与桌面格式完全一致。
- **枚举属性提示（EnumeratedPropertyPrompt）**：DynamicProperty / SetGlobalProperty 的 `E,prompt,validValues` 动作弹出单选列表（原先错误当文本输入），支持 `{表达式}` 求值与空白值过滤；新增 Listener `promptChoice` 并接入 DeferredBoardListener。
- **硬件热键修饰键规范化**：桌面模块的 AWT KeyStroke 可能同时含旧修饰位（SHIFT=1/CTRL=2/META=4/ALT=8）与扩展位（64/128/256/512），`parseKeyId` 统一归一化为扩展修饰位（如 `88,585` → `C:88:576`），使 Shift/Ctrl/Alt 组合与 Android KeyEvent 匹配。
- 已验证：17 模块 JVM 回归 139 地图 / 4352 调色板 / 6403 棋子定义 0 失败；`NewFixesTest` 通过 clock/热键/地图属性/网格定位/LOS ID 检查；APK 构建安装，IS 模拟器实测顶栏展开出现「标记未移动」按钮并可点击无崩溃。

### 棋盘网格布局与 ToolbarMenu 多级菜单修复（2026-12-17 第三批）
- **BoardPicker 2D 棋盘布局**：解析 `<BoardPicker><setup>` 的棋盘槽位（`boardName\tcol\trow`、`/rev`），`BoardDef` 增加 `col/row/reversed/width/height`；按桌面 `Map.setBoardBoundaries`/`getLocation(col,row)` 规则计算每块棋盘的世界坐标（按列累加同行宽度、按行累加同列高度），不再把所有棋盘简单横向拼接。IS 主地图（Cards and Tiles(0,0)、Map(1,0)、Bottom Strip(1,1)、Right Side(2,0)、Far Right(3,0)）现在按 10982×6600 正确 2D 排布，修复主地图比例被拉扁/错位与棋盘叠放错误；无图棋盘使用 XML 固定 `width/height`（如 PlayerHand 2250×525）。所有棋盘坐标相关路径同步改为 `(boardX, boardY)`：绘制/瓦片裁剪、缩放适应、ZoneHighlight、GridNumbering、AreaOfEffect/MapShader、格线吸附、CounterDetail 位置/地形 beneath、SendToLocation L/G/Z/R、MoveCamera、ReturnToDeck、Export PNG、GlobalMap 总览、GlobalCommandTarget XY、脚本 zoneName/boardName、SetupStack 网格定位。
- **ToolbarMenu 统一折叠与多级菜单**：
  - `ToolbarMenu` 的 label 回退 `text → buttonText → name → 菜单`（无名图标菜单不再被跳过）；顶栏与地图窗口工具列表按桌面 `ToolbarMenu.buildMenu` 规则查找 `menuItems` 引用的同级按钮并将其从工具栏隐藏（仅保留菜单按钮）。
  - 点击菜单按钮弹出分层对话框：普通按钮执行其原动作，引用的子 `ToolbarMenu` 显示「▸」并在点击后进入下一级菜单（支持任意层级嵌套）；`performToolbarAction` 的 ToolbarMenu 分支与 `ToolbarMenu` 热键也走同一层级菜单。
  - 顶栏热键匹配同时支持 `buttonHotkey` 与 `hotkey` 属性。
  - 实测敦刻尔克顶栏不再平铺 `6:1/5:1/…/1:2`，只显示「战斗掷骰 ▾」，点击弹出 6:1…1:2 子菜单；BCS / 哈尔科夫 / 太阳帝国的 ToolbarMenu（含单级与 Map 级菜单）按相同规则折叠。IS 等模块本身在桌面即无 ToolbarMenu、全部为顶层按钮，因此仍按原版逻辑保留顶层按钮并通过「更多」折叠。

### 官方模块库扩充回归与 BrowserHelpFile（2026-12-17 第四批）
- 从 VASSAL 官方 Module Library API（`https://vassalengine.org/api/gls/v1/projects/...`，下载文件自 `obj.vassalengine.org`）下载了 8 个完整模块到 `E:\dsh\vmods`：11 de Setembre. Setge 1714（旧版无扩展名 `buildFile`）、13 Days: The Cuban Missile Crisis（纸牌/隐藏/牌堆）、Ambush!（旧格式）、Afrika Korps WGA AFK-2.3.1（旧格式+模块内 Java 插件 `PBU.LookAt`+GPI）、Ancient Battles Deluxe（`BrowserHelpFile` 网页帮助）、Atlanta（GPI 战棋）、Austerlitz（GPI）、Air Force（10 地图/302 调色板/4166 解码）。
- 25 模块 JVM 回归：`modules=25 maps=172 palette=5583 decoded=11964 failed=0`（原 17 模块 + 上述 8 个官方下载模块）；Trait 审计未发现未知 trait 类型；XML 标签审计仅新增 `BrowserHelpFile`（已补解析）与 `PBU.LookAt` 自定义 Java 插件类（ART 无法执行，边界同前）。
- `BrowserHelpFile`：解析 `startingPage/title` 进入帮助菜单（标注「（网页）」），点击用应用内 WebView（JS/DOMStorage 开启）显示；ABD 的 `https://www.relativerange.com/ancient-battles-deluxe` 已验证解析。
- 模拟器实测：13 Days 正常载入 65 子、主地图/手牌按钮/牌堆计数显示正常；AFK 通过内置 `AFK-Quick-Start-200507.vsav` 载入 188 子（旧格式 vsav/容器 233），主地图 30 子/piece GIF 正常绘制；Atlanta 载入预置剧本 90 子（GPI 棋子绘制正常）+ Confederate/Union Cards 按钮；主地图比例与旧版 `buildFile` 兼容正常。

### 统一桌面风格弹窗（2026-12-17）
- 新增 `VassalDialog` / `VassalDialog.Builder`（drop-in 兼容原 `AlertDialog.Builder` 调用）：经典浅灰立体窗框（深色外框+高光内边+灰渐变面板）、带 VASSAL 图标/标题/关闭 × 的渐变标题栏、白底列表盒+行间分隔线+蓝色选中/按压高亮、底部凹陷按钮栏与立体按钮；支持 `setTitle/setMessage/setView/setItems/setItemIcons/setSingleChoiceItems/setMultiChoiceItems/setPositiveButton/setNegativeButton/setNeutralButton/create/show/setOnDismissListener`。
- GameActivity / MainActivity 全部 `AlertDialog.Builder` 替换为 `VassalDialog.Builder`（文件/工具/帮助菜单、ToolbarMenu 子菜单、偏好设置、棋钟/回合、联机、确认框、PDF/WebView 帮助等统一质感）；ToolbarMenu 子菜单支持条目图标；取消 Material 白色圆角+青色文字按钮外观。
- `VassalUi.styleCheckBox/styleRadioButton`：偏好/骰子/开始设置内 CheckBox、RadioButton 统一桌面蓝 `#2F5D8A` 选中色（去除默认 Material 青色）。
- 模拟器实测：哈尔科夫「结算VP」菜单显示经典标题栏/列表边框/行分隔/×，文件菜单（10 项+取消按钮）与偏好设置自定义内容/按钮显示正常；25 模块 JVM 回归不受影响。

### 回归验证
- JVM 加载回归（`tools/ModuleRegression.java`，2026-12-17 最新代码重跑）通过 17 个模块：7 个测试/合成模块 + 10 个真实模块（哈尔科夫攻防战、敦刻尔克、罗盘行动、阿拉曼战役、Imperial Struggle、BCS Arracourt、指挥与军旗：拿破仑、太阳帝国、为祖国母亲奋战、莫斯科攻防战），共 139 张地图、4352 个调色板项、6403 个棋子定义解码，0 失败。
- JVM 特性测试：GPI layout/实例/尺寸解析（`TestGpiExt`）、扩展精确挂载（地图 MapShader、PrototypesContainer、Widget 路径调色板）、SelectionHighlighters/LayeredPieceCollection/LayerControl/ZoneHighlight/GlobalMap/SpecialDiceButton/DiceButton（`TestFeature`）、真实模块模块偏好/PDF/HTMLChart/TurnTracker/GPI（`TestReal`）。
- 模拟器实测（API 36 模拟器）：`gpi-test.vmod` 实际绘制红底圆角+图片+文字计数器；`.vmdx` MapShader 显示蓝格纹+红边；`feature-test` 工具栏显示测试着色/图层旋转/切换地形层/总览/特殊骰/保留骰/多组骰，特殊骰显示「红」卡与 `*** Special = [红] ***`，保留骰输出 `total=7 keep=2 result=7`，PromptDice 输出结果，ZoneHighlight 蓝区生效，GlobalMap 总览显示棋盘/棋子/视口并可点击定位；Imperial Struggle 13 地图/585 调色板/32 按钮加载、约 5s 后台初始化无 ANR，模块偏好 UI 正常，PDF 帮助（20 页 Rules）渲染出第 1 页；敦刻尔克/罗盘/哈尔科夫等真实模块加载与基础操作正常。
- 联机回归（本地 Node 协议 mock + `adb reverse`）：连接/主大厅/创建 `testroom`/房主界面/第二客户端 REG 与聊天/`FLARE` 远端同步（截图确认地图出现红色脉冲圈）；聊天与玩家列表实时更新。

### 已知边界（原生 Android 平台限制）
- 模块附带的 JVM `.class` 自定义 Java 组件/插件字节码无法在 Android ART 上执行；XML、图片、脚本资源与基于标准组件的数据扩展可加载并记录诊断。完整桌面 Swing 编辑器（ConfigureTree 的增删/拖拽/向导页）由当前「属性树编辑器 + 存取 buildFile/zip」承担属性级编辑。

### 官方服务器全流程、复杂 trait 差分与扩充模块回归（2026-12-17 第五批）
- **官方服务器最新 APK 实测**（`game.vassalengine.org:5050`）：注册进入主大厅 / 创建并进入游戏房间 / 第二客户端 REG+JOIN / 新玩家进入触发 SYNC 与房主私发 `begin_save…end_save` 恢复流（约 16.7KB、57 棋子）/ 双向聊天 / 棋子移动双向 `M/…`+`D/…` / 棋钟双向 `CLOCK`（桌面 7 字段格式，UI 计时与暂停高亮正常）/ 双向 `FLARE` / 双向 `LOS` / 房主锁定→房间列表与成员区显示「[已锁定]」、解锁恢复 / 锁定期间第三客户端 JOIN 被服务器拒绝；`toggleRoomLock`、`ROOM_INFO` 广播、名单刷新、恢复流与命令应用全部通过。
- **LOS 联机修复**：LOS 报告改用 `addReportLog`/`onGameReport` 走联机 CHAT 广播（原先只写本地日志）；持久 LOS 在抬手/取消时立即提交状态并生成桌面格式 `LOS\t<id>\t<ax>\t<ay>\t<bx>\t<by>\ttrue\tfalse\tfalse`；关闭 LOS 时基于 online baseline 生成桌面 reset 命令 `LOS\t<id>\t0\t0\t0\t0\tfalse\tfalse\ttrue`（原先因 `losDef` 已置空无法产生 reset）。最终版实测对端依次收到 `CHAT* map to map: 13`、持久 LOS 命令与 reset 命令。
- **复杂 trait 对照与修复**：
  - 对照桌面 `Embellishment` 增加旧版 `emb;`（7 Ages 共 213 处）转换解析：旧键位 token、Reset 字段、图层 `image[,name]` 列表、初始 value；`TraitAudit` 全量模块未知 trait 归零，7 Ages 213 个旧图层组件全部解码。
  - 修复 3 处旧式单字符热键被错误写成 Android `4096` 修饰位的问题，统一为桌面 AWT Ctrl 归一化后的 `:128`：Obscurable PEEK 单字符 peeking 键、PropertySheet 旧 P 键启动、RestrictCommands 旧 watchKeys（桌面 `NamedKeyStroke.of(char, InputEvent.CTRL_DOWN_MASK)`）。
  - PlaceMarker/Replace 对齐桌面 `PlaceMarker.placeMarker`/`Replace.matchTraits`：`matchRotation` 时按父棋子 FreeRotator 角度旋转偏移并复制旋转角；`markerText` 生成聊天报告；Replace 仅在 `matchRotation` 下复制状态，DynamicProperty 按 `copyDPsByName`（否则完整 type 匹配），Label 仅可编辑（有 labelKey）时复制，其他 trait 按完整 type 匹配；替换后调用 `pruneTraitRefs` 清理 Mat/Attachment/MatCargo 悬空引用。
  - 解析/行为对照并验证：Obscurable（状态 `by;options`、显示样式/peek、access、autoPeek 默认）、Hideable（背景/透明度/access/state）、Mat/MatCargo（contents 计数状态、find/detach 键、垫子位置检测与随行）、Attachment/GlobalAttach（autoAttach、attach/clearAll/clearMatching、filter/range、beforeAttach/onAttach/onDetach、`attachTarget` 已解析）、PropertySheet/Table（版本字段、state 与属性表字段查询 `Name=甲/Level=乙`、2×2 表格状态）、NonRectangular（`nonRect2` scale/spec 与旧 `nonRect`）、DynamicProperty（嵌套 `E,prompt,{expr}` 枚举命令解析与 `P/I/R/E` 格式化；`calcProp` 求值 5）。仍存在的桌面高级边界：Attachment `GlobalCommandTarget` 的完整选牌堆/目标搜索语义未逐字段实现。
- **官方模块库扩充回归**：下载候选 21 个模块，20 个完整；`E:\dsh\vmods` 现集中存放全部 vmod：根目录 28 个完整官方模块、`_tests` 下 9 个合成/测试模块（含 2 个联调变体，回归使用其中 7 个）、`_partial` 下 6 个未完整下载文件；`ModuleRegression` 对 28+7 个有效模块结果 `modules=35 maps=165 palette=6237 decoded=13360 failed=0`，`TraitAudit` 无未知 trait；TraitBehavior/DynamicProperty/旧 emb 检查通过。
- **网络问题记录**：`obj.vassalengine.org` 下载连接频繁在 1.5–7MB 处被截断/断开，必须用 `curl -C -` Range 续传多轮；21 个目标中 20 个最终完成，`Aces_High_Aces101.vmod` 在 11,021,735/11,340,189 字节处 10 次重试仍失败，已移至 `E:\dsh\vmods\_partial`（另有 5 个旧部分文件也在该目录），未计入回归。
- **最终构建**：`app/build/outputs/apk/debug/app-debug.apk` 已安装到模拟器（API 36）；最新版本源码含 LOS/PlaceMarker/Replace/旧 emb/热键修饰修复，最终 APK 启动冒烟正常。

### 97 官方模块扩充回归与最后标准组件补齐（2026-12-17 第六批）
- **代理与下载**：检测到本机代理实际监听 `127.0.0.1:10090`（环境变量未设置）；通过该代理将 18 个候选模块一次续传完成（`dl_more2.py`，先写 `_partial` 校验后移入 `E:\dsh\vmods`）。加上随后集中到 `E:\dsh\vmods` 的模块，目录现有 97 个官方 `.vmod`（2.1GB）。
- **全量回归**：97 个官方模块 + 7 个合成测试模块 = 104 模块，`ModuleRegression` 结果 `modules=104 maps=776 palette=37040 decoded=58276 failed=0`。
- **Trait 审计**：95/97 个官方模块全部 trait 类型均被识别；仅 2 个使用自定义 Java 类的模块存在未知 trait：
  - `1914_Serbien_Muss_Sterbien`：`net.cantab.hayward.george.OCS.*` 自定义类；未知 `ar`(3)、`ca`(131)、`cc`(31)、`gc`(79)、`hq`(9)。
  - `AVL-v447b`：`avl.AvlCommandEncoder`/`terrain.*` 自定义类；未知 `TerrainMapAreaOfEffect`(541)、`TerrainMapCounterAreaCommand`(19)、`avlsendto`(12)。
  - 另外 `Bx-GOSS_Hurtgen_V2-2` 含 `pmeier82.vassal.LocationHighlighter` 自定义类，`afrika_korps_wga_AFK-2.3.1` 含 `PBU.LookAt`/`afk.ObliqueHexGridNumbering` 自定义类（ART 无法执行，边界同前）。
- **补齐标准组件**：
  - `ChangePropertyButton`：解析 GlobalProperty 内嵌按钮（属性名/当前值/数值约束/文本/图标/热键/tooltip/描述/reportFormat/propChanger），`BoardView.performChangePropertyButton` 支持 P/I/R/E（含 `{expr}` 表达式求值、数值范围校验、wrap、报告 `$oldValue$/$newValue$/$description$`、撤销与联机差分），工具栏与热键均接入。
  - `HandMetrics`：解析 PlayerHand 的 `exSepX` 到 `MapDef.handSepX`（默认 12），手牌水平展开间距按模块配置布局。
- **模拟器实测**：Catalans 模块（12.8MB，GPI+ChangePropertyButton）载入并开始游戏，顶栏折叠展开出现 `periode`/`jugadors` 按钮，点击 `periode` 输出 `[属性] periode = mitja`；最终 APK 已重新构建安装。
- **仍存问题**：自定义 Java 类/插件无法在 ART 执行（上述 4 个模块的相关自定义组件会失效）；`bcs最后的闪击战 (1).rar` 仅 173 字节（疑似下载失败残留）；97 个模块完成了 JVM 加载/解码回归，尚未逐个在模拟器渲染/交互（模拟器实测覆盖代表性子集：罗盘、敦刻尔克、哈尔科夫、IS、13 Days、AFK、Atlanta、Catalans 等）。

### 229 官方模块扩充、自定义插件兼容与剩余缺口（2026-12-17 第七批）
- **用户自行批量下载后统一整理**：`E:\dsh\vmods` 现有 229 个有效官方 `.vmod`（另 `_tests` 9、`_partial` 8；坏包 `NoRetreat4-1.2.vmod`、`Wellington_v3.1.vmod` 已移入 `_partial`，有效但扩展名为 `.zip` 的 `GJ 57  barbarossa.vmod.zip` 已更正为 `.vmod`）。全量 JVM 回归（229 官方 + 7 测试）：`modules=236 maps=2121 palette=117185 decoded=172623 failed=0`。
- **补齐的自定义插件/标准组件（以原生等价实现）**：
  - `pmeier82.vassal.LocationHighlighter`（Bx-GOSS）：解析 color/duration/radius/thickness；空地图长按/Ctrl 触发放置高亮圆环，超时自动消失；联机 `LOCATION_HIGHLIGHTER:x,y,broadcast` 收发（远端 broadcast 时居中）。
  - `PBU.LookAt`（AFK/Paths of Glory）+ `afk.ObliqueHexGridNumbering`：LookAt 圆环（`LOOKAT:x,y` 联机）；sideways 时按 `row += (col-1)/2` 校正编号（`GridSnap.gridCoord`/`gridLocation` 可逆）。
  - `net.cantab...OCS`（1914 Serbien）：`MapOverride`→Map、`SetupBoard`→Board、`PieceSlotOverride`→PieceSlot、`StackMetricsOverride`→StackMetrics、`MapOverride` 整图解析；自定义 trait `ca/ar/cc/hq/am/gc` 原生解析 side/factors/division 并暴露 `OCSSide/OCSFactors/OCSDivision/OCSCode` 与 `Invisible/Restricted/RestrictedMovement=false`；OCS 调色板从跳过 custom slot 恢复为 255 项 / 11 图。
  - `AVL-v447b`：`TerrainHexGrid`→HexGrid、`TerrainMapShader`→MapShader 解析；`TerrainMapAreaOfEffect`（toggle 指定 shader 热键/状态持久化）、`avlsendto`（目标地图/board/x/y + Offset 属性偏移 + back 返回键）、`TerrainMapCounterAreaCommand` 识别与按键日志。模拟器实测 AVL 载入 Standard Setup 并正常渲染地图/单位。
  - `VASL.counters.TextInfo`（LaBatt de Moscowa）：`info;` trait 解析、Ctrl+V/菜单 Show Values 切换，按 `^`/`,`/`r` 标记绘制白底黑框文本。
  - Paths of Glory 自定义标签按本地名复用标准解析：`TurnTracker/CounterTurnLevel/TurnGlobalHotkey/ChessClockControl/ChessClock` 等。
- **核心通用能力补齐**：
  - `Attachment/GlobalAttach`：解析 `GlobalCommandTarget` 16 字段；`matchesAttachmentTarget` 支持 CURSTACK/CURMAP/CURZONE/CURLOC/MAP/ZONE/LOCATION/XY/DECK/CURMAT/CURATTACH 以及 EQUALS/NOT_EQUALS/GREATER*/LESS*/MATCH/NOT_MATCH 属性快匹配（含 `{expr}`）。
  - `PlaceMarker/Replace`：`placePlacement` 默认 STACK_TOP 修正；新标记/替换按 top/bottom/above/below 调整堆叠顺序；`arrangePlacedMarker/arrangeReplacedMarker`。
  - `ChessClock` 联机握手：`applyClockCommandOnline` 复刻桌面 `UpdateTimerCommand`（reporter==me / clock==me / reporter==clock.side echo 校验 / referee），收到对方报时自动回发验证 `CLOCK`；`CLOCK` 分支接入 onCustomOnlineCommand。
  - BeanShell 全局函数补齐：`Range/RangePx`（attachment/xy/4 参数/带 map）、`SumMat/CountMat`、`SumRange/SumRangePx/CountRange/CountRangePx`（网格/像素距离、过滤、Mat 含本垫与 cargo）；JVM 测试全部通过（Range(3,4)=4、RangePx=5、SumRange=7、SumMat=17、CountMat=3）。
- **已知剩余缺口（诚实记录）**：
  - `Rsr-v408`（141 个自定义类）：`RsrGlobal/RsrTrait/rsr_immob/RsrAdvance/RsrMapShader*` 等专属规则框架尚未原生移植（仅加载基础棋子/地图，相关后勤/战斗规则不生效）。
  - `OCS` 的 `MapOverride` 视图限制、`StackOverride` 隐藏移动/可见性、`Statics` 规则、`ZoneDrawer` ZOC/HQ 绘制仍为近似/未执行；`AVL` 的 `terrain.*` 规则类（补给/Movement/Strategic 着色）与 `AvlInventory` 只做了静态 shader/trait 等价；`TraitAudit` 因此仍列出 Rsr 的 3 个未知 trait。
  - 其他之前记录的桌面边界：Swing 窗口非 1:1（编辑器按用户明确不做）、极端 vlog/容器撤销回退快照等。

### 工具栏桌面一致性修复（2026-12-17 第八批）
- **问题**：Catalans 顶栏出现大量文字按钮（`unox/dosx/tresx/...`、`periode`、`jugadors`、`CARTES`、`CONCESSIONS`、`保存地图图片`、`Overview`、地图名等），与桌面原版不符。
- **根因与修复**：
  - 桌面 `MultiActionButton extends ToolbarMenu`，会隐藏其 `menuItems` 引用的同级按钮；Android `buildToolbarMenuChildren` 原只识别 `ToolbarMenu`，已同时把 `MultiActionButton` 作为折叠容器处理（顶栏与地图工具列表均生效；`runMultiActionButton` 仍按顺序执行子按钮）。
  - 桌面 `LaunchButton.isNonBlank()` 规则：有文字显示文字（可带图标），空文字+有图标为仅图标按钮，空文字+空图标按钮不可见（热键仍有效）；`ChangePropertyButton` 也遵循该规则。`VmodModule` 解析 `ToolbarMenu/MultiActionButton/Map/Inventory/ChangePropertyButton/ImageSaver/ChartWindow/NotesWindow/MapShader/LayerControl/GlobalMap` 等时保留显式空文本/空图标，并区分属性缺失的桌面默认值；Android 顶栏不再用 `name/propertyName/type` 充当按钮文字，空文字+空图标直接不加入工具栏（热键/菜单仍可触发），仅图标按钮按紧凑布局并带 tooltip `contentDescription`。
  - 地图启动按钮（`PrivateMap`/`Map` 的 `launch=true`）按 `buttonName` 原始值与 `icon` 显示：Catalans 5 个阵营手牌与 VPT 现在为原版图标按钮；`ImageSaver/GlobalMap` 空 `buttonText` + 图标显示为图标按钮；3 个 Inventory 与 `Regles`/`Bloc de Notes` 同理。`HidePiecesButton` 使用 `showingIcon`（空文本时为仅图标）；`SpecialDiceButton` 在 `resultButton=true` 时按桌面 `setForceVisible/setIcon(resultsIcon)` 保持可见并回退到骰子图标。
- **验证**：Catalans 模拟器重测顶栏由 30+ 文字按钮收敛为图标按钮：`dau/CARTES/CONCESSIONS/5 flags/VPT/camera/overview/3 inventories/Regles/Notes` 均为图标按钮，额外「更多 3 ▾」为 App 内置的 `棋子/适应/旋转`，点击图标按钮 `CARTES` 仍正常输出 `Reparteix les Cartes` 并执行全局命令；AVL 重测顶栏图标按钮（含 `Hide all pieces on this map`）正常切换隐藏棋子；全量 JVM 回归（229 官方 + 7 测试）`modules=236 maps=2121 palette=117185 decoded=172623 failed=0`；最终 APK 已构建安装。
- **说明**：全量 236 个模块均通过 JVM 加载/解析/棋子解码回归；语义级模拟器交互仍按代表性子集（Catalans、AVL、AFK、IS、13 Days、Atlanta、罗盘、敦刻尔克、哈尔科夫等）执行，未逐个交互全部 229 个模块。

### E:\dsh\vmods 保守去重（2026-12-17）
- **去重规则**：只移除 SHA-256 完全一致的多余副本（`(1)`/`(2)` 下载副本及改名副本），每组保留一个规范文件名；字节不同、版本不同、自改/汉化变体全部保留。共移出 21 个重复 `.vmod`（约 539.7 MB），移至备份目录 `E:\dsh\tmp_count\work\dedupe_removed_20261217\`（未直接永久删除，可恢复），详细清单见 `E:\dsh\tmp_count\logs\dedupe_20261217.log`。
- **典型重复**：`BtB_ver2.4CN (1)/(2)`、`CCMedieval-2.2.0 (1)`、`Churchill-v113 (1)/(2)`、`EIT2_V081 (1)`、`EotSv6.0.1_CN (1)`、`Great+war+in+Europe+v0.92d (1)`、`Napoleonic_Wars (1)`、`Paths_of_Glory_10.5_CN (1)`、`Paths_of_Glory_9.6 (1)`、`PuGv1.0.6 (1)/(2)`、`PuGv2.0.3_CN (1)`、`Shifting_Sands_1.6_一木个人汉化 (1)`、`Unconditional_Surrender_2nd_Edition_v2.3.1 (1)`、`阿拉曼战役 (1)`；改名重复 `GJ 57  barbarossa.vmod` ≡ `激斗巴巴罗萨.vmod`（保留后者）、`功败垂成KV美工版2.0.vmod` ≡ `功败垂成美工版2.0.vmod`（保留后者）；`王冠落地 (1)/(2)` 为同内容旧 VASSAL 3.6.19 包，保留较新 3.7.13 的 `王冠落地.vmod`（旧副本在备份区）。
- **未动（避免过度去重）**：`_tests/` 9 个测试夹具（其中 `test-motherland/test-dunkerque/test-compass` 与根目录 3 个模块字节一致，但为回归专用副本，回归脚本继续引用）、`_partial/` 8 个未完整文件、`bcs最后的闪击战 (1).rar` 非 vmod 文件；根目录其余带 `(n)` 文件均哈希唯一（非重复）；同内部名/版本但字节不同的变体（`ANIR_v100自改版`、`CR十字军与革命_2.20一木个人汉化 (1)`、`Empires-of-the-Middle…中文地图`、`TofC_v2.1_r2`/`TofC_v2.1汉化`、`Shifting_Sands…(2)` 等）全部保留。
- **结果与回归**：根目录官方 `.vmod` 从 229 降至 208（另 `_tests` 9、`_partial` 8）；去重后 JVM 回归（208 根目录 + 7 测试 = 215 模块）`modules=215 maps=1946 palette=107474 decoded=157475 failed=0`。

### 硬编码像素/尺寸自适应修复（2026-12-17）
- **用户反馈**：旧截图（8:05 构建，早于第八批修复）顶栏按钮巨大且换行 7 行，同时棋盘坐标数字异常巨大；怀疑存在硬编码像素尺寸导致未适配。
- **确认与修复**：
  - 顶栏本身按钮尺寸使用 dp/sp，不是旧截图根因；旧截图问题是第八批修复前的 `MultiActionButton` 子按钮未折叠 + 空文本按钮错误回退为文字。最新 APK 顶栏已是图标按钮 2 行折叠。
  - 但代码中存在真实硬编码尺寸：`BoardView.drawGridNumbering` 曾用 `Math.max(8, Math.min(24, numFontSize)) * dens / pxScale` 把网格坐标字号固定成屏幕 8–24dp，不随地图缩放变化，缩小时坐标字巨大压住棋盘。现改为桌面 `RegularGridNumbering.forceDraw` 规则：`size = round(numFontSize * pxScale)` 屏幕像素，`size < 5` 时不绘制该网格编号（与桌面一致，随缩放自然适配）。
  - `GameActivity.applyToolbarState` 不再硬编码「每行 34dp」与固定展开行数：按实际测量按钮高度计算最大高度，展开行数按屏幕高度 42% 上限适配（小屏/大字体自动减少并滚动）。
  - 图片解码/显示尺寸不再硬编码：About 图 `1000×360` 与固定 180dp 高 → 按屏幕宽高自适应；StartSetupScreen 封面 `220×116` → 按 `dp(110)×dp(58)` 物理像素；PDF 渲染固定 `min 600/max 1600` → 按屏幕宽度；Chart 固定 `2400×2400` → 按屏幕宽高；预热棋盘图去除 `540/900` 硬编码最小尺寸。
- **验证**：Catalans 模拟器重测（`E:\dsh\tmp_count\screenshots\catalans_adaptive_fix.png`）：顶栏仍为紧凑图标按钮两行，地图初始适配后坐标数字不再巨大覆盖棋盘（缩小到桌面阈值以下时自动不画，放大后按比例出现）；APK 已构建安装。

### 自定义规则框架原生移植（2026-12-17，AVL/OCS/Rsr，进行中）
- **AVL `terrain.*`（已完成核心）**：新增 `TerrainModel` 解析 `terrain.TerrainDefinitions`（Hex/Edge/Line/Attribute 定义）与 `terrainMaps/<board>.txt`（h/e/l/a 行）；按 `terrain.TerrainHexGrid` 实现 `inverted sideways` 几何、邻接与精确 `HexGrid.getSingleHexShape` 多边形；`TerrainShaderEngine` 实现 `TerrainMapShader` 图搜索规则：`avl.AvlMapShaderSupply/Movement/Strategic/Reinforcement/Command`（ZOC、rail/road 线地形、河流/桥、StalingradPocket、Water/Impassable、回合阈值、MP 消耗、TraceOnly、父级回溯）；`TerrainMapAreaOfEffect` 切换与装饰器、`TerrainMapCounterAreaCommand` 过滤+区域键派发；`AvlInventory` 输出 VPs 统计（`Chat`/对话框）；修复 `emb2` 旧版 version 0 转换（`Active` 层 now works，`Active_Active`/`Control_Name` 属性）与 `Embellishment` 属性解析（按 layerName）。模拟器实测 AVL 载入、补给遮罩切换与 `VPs` 按钮数据路径；JVM 验证 `Active_Active=false`、`Control_Name=German`、AxisSupply 3 处。
- **OCS 核心（已完成主体）**：新增 `OcsRuntime`；解析全部 OCS 计数器 kind（`ca/cc/ar/hq/dc/tc/rs/ld/sc/ax/ac/ff/ab/hc/sp/rp/gc/am/rc/oc/uc` 及 Controlled 状态侧）、`BasicCommandEncoderOverride`/`DragHandlerReplace`/`Statics`（side/module id）与 `MapOverride.ViewsEnabled`、`SetupBoard` 尺寸标记；实现 `Statics` 指挥官/控制阵营/`OCS-cmd` 编解码与在线应用、OCS 隐藏移动 `StackOverride` 可见性算法（本方 blArray、Airbase/Aircraft/Transport/Replacement/Supply/Over/Under/Leader/Division、ZOC、PZ、Over/Under 继承、近距离 conceal/hide/air-hidden 阈值、`OCS-hiddenoff` 等偏好）、`Invisible/Restricted/RestrictedMovement` 属性与拖拽/快捷键/菜单限制、掩码绘制（`ObscurableOverride`）、`ZoneDrawer` 的 ZOC/PZ/HQ 六角范围绘制、`Command...` 工具栏菜单与合成偏好项。1914 Serbien 模拟器载入成功，工具栏显示 `Command...`；JVM 验证 255 个 OCS 计数器和偏好/Statics 解析。
- **Rsr-v408（已接入数据模型与入口，完整规则引擎未完成）**：解析 `RsrButton` 11 个工具栏按钮（图标/悬浮文本/参数）并在工具栏生成；解析 `RsrMapShader`（Allowed/Supply/Overstack）为遮罩配置；解析 `RsrGlobal`（31 字段状态）、`RsrTrait`（27 字段状态）、`rsr_immob` 全部 trait，暴露属性与状态序列化；`rsr_immob` 的 `cannotMove` 正常模式生效；`performRsrButton` 已接入 VP 汇总/补给开关/阶段动作入口。Red Star Rising 模块模拟器载入成功（335 棋子、工具栏完整）。**尚未完成**：`RsrAdvance/RsrAdvanceBase` 的完整阶段推进、战斗结果表、补给网/铁路线、增援/替换/分解/重建/incorporate、offboard 区域与完整补给/移动高亮规则；`RsrMapShader` 的真实着色集合仍为空。
- **仍未完成的边界（如实记录）**：OCS `MapOverride` 多视图/`OCS-views` 在线命令与视角限制 UI、`SetupBoard` 文本行绘制/`OCS-board`、`OcsHexZone/OcsSideZone/OcsAirZone` 精确区域、完整半径雾与 `BasicCommandEncoderOverride` 旧棋子转换、`DragHandlerReplace` 飞行范围；Rsr 完整规则引擎如上；官方库覆盖仍为根目录 208/3640（本批未继续批量下载）；Swing 窗口 1:1 与极端 `.vlog`/容器撤销回退快照未改。全量 JVM 回归（208+7=215）`modules=215 maps=1946 palette=107474 decoded=157475 failed=0`；最新 APK 已构建安装。
- **续修（OCS 状态/SetupBoard/多视图基础）**：新增 `OCS-board`（SetupBoard 文本行）、`OCS-res`（Statics 完整恢复）、`OCS-scen`、`PLAYER` 指令解析并接入 `VsavLoader` 与在线命令流；`BoardView.drawSetupBoardLines` 按字体/坐标绘制 SetupBoard 文本行；解析 `OCS-views`/`OCS-new-view`/`OCS-moved-view` 到 `MapDef.ocsViews`，主地图 `Views...` 工具栏按钮与 `switchOcsView`（视图缩放/位置切换、激活视图矩形裁剪）；Serbien 1914 存档/在线状态可恢复观测数据与指挥官；JVM 模拟验证 OCS-board/OCS-res/OCS-views 解析（views=1 owner=u1 here=true w=100 zoom=0.75）。仍未完成：OCS 旧棋子转换/飞行/精确区域雾、Rsr 完整规则引擎、Swing/撤销边界与官方库扩充。
- **继续完善（OCS 区域/可见性修正 + Rsr 原生核心 + 容器撤销）**：
  - OCS：解析 `OcsHexZone/OcsSideZone/OcsAirZone/OcsAirZoneKorea` 到 ZoneInfo（ocsZoneKind/ocsHex/ocsSideName/ocsEntryPoints）；`OcsRuntime.applyVisibility` 支持 OcsSideZone（受控/ZoneSecurity 可访问性）与侧区访问规则；修正 StackOverride 可见性常量误用（topCombat/topTransport/Airbase/Hedgehog/Ship/可进 Aircraft/Over/Reserve 应为 VISIBLE=2 而非 CONCEALED=1，已用 JVM 合成栈验证 Axis=3、敌方底层=1 遮罩、顶层=2 可见）；`Command...` 菜单新增批准/拒绝其他指挥官加入。
  - Rsr：新增 `RsrEngine` 原生核心：主地图 TerrainGrid/terrainMaps 数据读取、补给源/道路铁路补给范围图搜索、Main Map 堆叠超限检测、单位移动范围近似搜索、`calculateVP`（控制/轴心单位/AI资产按报告表）、11 个 `RsrButton` 动作接入（VP 汇总/补给高亮切换/clear/advance/breakdown/buildup/incorporate/phase 日志）、`RsrMapShader` 的真实六角格着色路径（SupplyShading 由补给按钮切换）。JVM 验证 Rsr 主地图几何/补给源 9+8、轴心/苏联补给高亮 2367/2315 格、VP 输出。**仍非完整 Rsr**：精确 RsrAdvance 阶段/战斗表/撤退推进/增援分解重建规则、精确多规则补给（Depot/HQ/级联）与 combat 流程尚未移植；Rsr `RsrTrait` 显示覆盖层/菜单命令仍缺。
  - 撤销/容器：`buildSnapshotDiff` 增加容器新增/删除命令（`+/id/stack|deck/state`、`-/id`），`applyRemoteRemove` 支持删除容器记录，减少极端容器撤销回退快照。
  - 官方库：下载代理端口 10090 已不可连接，本批未新增官方模块下载；Swing 1:1 与极端 vlog 边界仍在。
  - 构建/验证：最新 APK 构建安装；全量 JVM 回归 215 模块 0 失败；JVM `CheckOcsVis`/`CheckRsrEngine`/`CheckOcsRestore` 通过。

### 剩余项收尾同步（2026-12-17，OCS/Rsr/vlog/Swing 等价窗口）
- **OCS 补齐**：
  - `BasicCommandEncoderOverride.convertOldPiece` 等价：`PieceDecoder.decode/decodeTypeState` 接入 `OcsRuntime.convertLegacyPiece`，旧 OCS 存档/回放中缺少自定义计数器的 BasicPiece 按调色板图像/名称匹配当前 OCS 模板并补齐 `ca/cc/ar/hq/...` trait（带递归保护，不误转普通标记）。
  - `DragHandlerReplace` 飞行范围：`OcsRuntime.FlightInfo/beginFlight/flightRange` 解析 `OcsAirZone.entrypoints`（含 `=距离` 与 `OcsAirZoneKorea` 按地图棋子名）、`useNearest` 规则与 `Range Options` 六角/像素距离；`BoardView` 拖拽 OCS  Aircraft 时实时显示飞行距离游标，松手复位。
  - `StackOverride` 精确雾：`hasAttackMarker` 提前全栈可访问、`OcsHexZone` 按 y/x 合并同区多栈为虚拟栈、`OcsSideZone` 访问规则、`GridSnap.rangeArea` 精确六角距离与 `OcsHexZone` 中心锚点；`MapOverride` 视图完善：`switchOcsView` 起始视图、`createOcsViewHere/restrictOcsViewHere/saveOcsView/deleteOcsView/makeOcsViewFirst/setOcsDefaultZoom/resetOcsViewStart`，`Views...` 菜单支持新建/限定/保存/重命名/设首/删除/默认缩放/重置，并通过 `OCS-new-view`/`OCS-moved-view`/`OCS-views` 在线同步。
- **Rsr 规则引擎扩展**：
  - `RsrEngine` 支持 `RsrGlobal`/`RsrTrait` 状态读写、9 个阶段（Supply/Axis Reinforcement/Axis Movement/Axis Combat/Soviet Combat/Soviet Reinforcement/Soviet Movement/German Tank Movement/Administrative）及其自动收尾 part；进入/推进阶段更新 `phase_owner/phase_parts/phase_part`、Turn 地图阶段与回合标记，自动执行补给检查、超限检查、重置 `Moved/Placed/Reorganized` 等。
  - 新增 Depot/HQ 补给加权图（rail 0.5、沼泽/北极 2、道路 1、ZOC/敌军占格阻挡、4 点补给半径、来源含 Supply 标签/城市/Depot/HQ）、逐单位 `SupplyLevel/Isolated` 与孤立损耗；Rsr 补给按钮高亮（German/Romanian/Finnish/Soviet）返回真实可达格。
  - 战斗：10×10 RSR `COMBAT_TABLE`、战斗力计算（步数/补给/地形与城市修正）、`resolveCombat` 阶段 1..6（结果、双方损失/可选撤退、推进/清战斗）、`markCombatTarget` 从选中单位相邻敌军发起战斗、`clearCombat` 奖励；自动/可选损失、`stepLoss`/`eliminatePiece` 与 Offboard 淘汰箱；`breakdown/buildup/incorporate` 使用 Offboard 后备盒替换单位、相邻候选与重组标记。
  - `RsrEngine.performButton` 全部 11 个 RsrButton 参数生效（含阶段推进、VP、四国补给高亮、clear/advance、breakdown/buildup/incorporate）；`GPiece.drawRsrOverlay` 显示补给/移动/步数/攻防与撤退推进标记；`BoardView.performRsrButton` 自动加载 Turn/Offboard 地图并同步跨地图棋子列表。
- **vlog/撤销边界**：`VlogLoader` 支持递归剥除多层 `LOG\t`、保留 `UNDO\ttrue/false` 标记顺序并处理长流；`BoardView.replayNext/replayAll` 失败时回退到回放前快照并记录日志，`applyOnlineStream` 标记失败状态；容器撤销 diff（新增/删除/修改）继续覆盖。
- **Swing 窗口等价**：桌面独立窗口（Chart/HTML 图表、Notes、Predefined Setup、Help/PDF、地图浮动窗口、Inventory、TurnTracker、ChessClock、LOS、Flare、偏好设置等）均由 Android 原生桌面风格 `VassalDialog`/浮动地图窗口/面板提供功能等价实现（无编辑器）；剩余差异是 Android 不运行 Swing/AWT 窗口本身，而非缺少对应功能入口。
- **验证**：`CheckRsrRules`（阶段推进、补给高亮 353/791 格、VP 251、选中单位发起战斗并结算 `D1`、OCS 旧棋子转换成功且无关普通棋子不误转）、`CheckOcsFlightVlog`（OCS-new-view 编解码 round-trip、OCS-views 全量命令、vlog LOG/UNDO 回放命令 4 条）通过；全量 JVM 回归 `SUMMARY modules=215 maps=1946 palette=107474 decoded=157475 failed=0`；APK 构建安装并在模拟器启动 RSR 场景，点击 Advance 正常输出补给检查日志。
- **客观边界（如实记录）**：OCS 自定义六角标注的上游 `OcsHexGridNumberingOverride` 未逐标签反解，`OcsAirZone` 标签坐标按主网格近似换算；Rsr 骰子使用确定性公式而非桌面 RNG 流、撤退由玩家手动拖动完成、Offboard 箱子坐标沿用棋子原布局、`RsrTrait` 完整键命令菜单尚未逐项复刻；官方库仍以本地 208 个官方模块+7 测试夹具做回归（未下载全库 3641，约 100GB+），全库构成/抽样分析见上一批记录。

### 0.1.2 发布准备：内置 vmod 与联机堆叠同步（2026-12-18）
- **应用命名/版本**：项目名 **VASSAL for Android**；`versionName 0.1.2`、`versionCode 7`（0.1.1 基础上递增）；AndroidManifest label、关于页、README 与首页标题同步。GitHub 私有仓库 `https://github.com/paipai4/vassal-for-android`。
- **联机堆叠顺序同步（ChangePiece/Stack 状态）**：
  - `BoardView.syncLocalStackContainers` 按本地底→顶棋子顺序维护每个多枚堆叠的虚拟 Stack 容器（map;x;y;id1;id2;...;@@layer）；新增/变化时通过标准 VASSAL `ChangePiece`（`D/<stackId>/<stackState>`）或 `+/<stackId>/stack/<state>` 发出，恢复流 `buildOnlineRestoreStream` 同时携带 Stack 容器，兼容桌面 VASSAL 的 Stack 状态格式。
  - `applyRemoteChange` 支持已登记容器与未知 Stack id（按 `@@layer` 与子棋子 id 识别），调用 `updateContainer` 重排本地 `mapPieces`；`applyRemoteAdd`/`endOnlineRestore` 对 Stack 容器立即/恢复后重排子棋子顺序；`resetOnlineBaseline`/`buildLocalOnlineCommands` 同步 Stack 容器基线，避免重复发送或漏发。
  - 堆叠展开间距/双击缩放/详情弹窗冲突/上移·下移·置顶·置底按钮（上一轮）保留。
- **内置四个 vmod（APK assets/vmods）**：
  - `alamein.vmod`（阿拉曼战役，9.06MB）、`kharkov.vmod`（哈尔科夫攻防战，14.51MB，自 `E:\game\sheji\德国坦克军团系列` 复制并已统一复制到 `E:\dsh\vmods`）、`compass.vmod`（罗盘行动，1.52MB）、`dunkirk.vmod`（敦刻尔克，3.71MB）。
  - `MainActivity.ensureBundledVmods()` 首次启动/版本更新时在后台把 assets 解压到应用私有 `files/modules`（BUNDLED_TAG=0.1.2，带同步锁防止 onCreate/onResume 并发复制竞争），资料库直接显示四张内置模块卡片，可正常开始/导出/删除。
- **发布版 APK**：`app/build/outputs/apk/release/vassal-for-android-0.1.2-release.apk`（也备份至 `E:\dsh\tmp_count\outputs\vassal-for-android-0.1.2-release.apk`）。签名使用独立 release keystore（`E:\dsh\tmp_count\keys\vassal-for-android-release.jks`，密码文件同目录，不进 git；RSA2048，v2/v3 签名验证通过）。
- **验证**：全量 JVM 回归仍为 215 模块 / 1946 地图 / 0 失败；release APK `aapt2` 确认 `versionName=0.1.2 versionCode=7 application-label='VASSAL for Android'`，APK 内 4 个 assets/vmods 齐全；模拟器卸载旧版后全新安装 release APK，资料库显示「共 4 个模块」及敦刻尔克/罗盘行动/哈尔科夫攻防战/阿拉曼战役四张卡片，启动无崩溃。
- **0.1.3 联机实测与聊天输入修复（2026-12-18）**：0.1.2 在官方服务器 `game.vassalengine.org:5050` 实测房间创建/加入、SYNC 局面同步（罗盘行动 18693 字节，含 7 个 Stack 容器）、双向标准 Stack ChangePiece 顺序同步：本地点「下移」发出 `D/<stackId>/Main Map;1587;1094;<重排后子棋子ID>;@@-1`，对端回发 `D/<stackId>/...` 后本地应用，再点「上移」无多余命令、点「下移」按远端后的顺序发出，验证通过。发现软键盘弹出时聊天输入框留在键盘下方且仅靠 IME 发送不够顺手：0.1.3 给 GameActivity 增加 `windowSoftInputMode="adjustResize"`，聊天输入行新增可见「发送」按钮；复测发送 `out_chat_ok` 对端收到 `CHAT&lt;玩家&gt; - out_chat_ok`、本地日志显示 `玩家: out_chat_ok`，对端发来的聊天也正常显示。版本 `versionName=0.1.3`、`versionCode=8`；release APK `app/build/outputs/apk/release/vassal-for-android-0.1.3-release.apk`（副本 `E:\dsh\tmp_count\outputs\vassal-for-android-0.1.3-release.apk`）。

### 0.1.4 修复多棋盘/复杂模组/移动标记/辅助表交互（2026-12-18）
- **多棋盘拼接与 BoardPicker 选板**：
  - `VmodModule` 区分 BoardPicker 声明的 `possibleBoards` 与当前激活 `boards`，按 `<setup>` 精确还原选板、顺序、`/rev`、重复板与行列槽位；无默认 setup 且存在多块候选板时不再把全部板强行拼接成细条/错误地图，改为 `boardSelectionNeeded` 并在 `StartSetupScreen` 提供单选（`allowMultiple=false`，如 PoG Classic/Deluxe、1914 Nach Paris 12 个剧本板）或多选（如 LHY Europe / A3R / Air Force）。
  - `BoardView.layoutBoards` 对齐 VASSAL `Map.setBoardBoundaries`：板位置加上 `edgeWidth/edgeHeight` 边距偏移；`SetupStack/DrawPile` 按 `owningBoard` 板原点或地图 edgeBuffer 偏移放置棋子与牌堆，修复多板地图第二块板起棋子/牌堆堆到左上角的问题；`applyBoardSelection` 同步更新复用 `useBoards` 的私有地图。
  - 应用选板后 `BoardView.refreshBoardLayout` 重算 `boardLefts/boardTops/mapW/mapH` 并重新适配；棋盘选择 UI 在开始/载入存档前生效。
- **复杂模组报错/内存溢出修复**：
  - `PieceDecoder` 对无状态装饰器（PlaceMarker/Replace/Return/Delete/Clone/SubMenu/GlobalKey/CalcProp/Immobilized/注释菜单）按类型字符串在 `VmodModule` 内共享不可变 `Trait` 实例，避免 OCS 等模块数千棋子×数十 trait 重复占满堆；`VsavLoader` 改为流式解压/解码 `!VCSK`、XZ 与明文 savedGame（不再一次性分配 43MB 十六进制字符串/多个副本）。
  - `ModuleImages` 三组位图缓存改为有界 `LruCache`（24/24/16MB），内置 VASSAL 默认图片资源兜底，`OutOfMemoryError` 时清缓存并安全降级；`preloadModuleImages` 增加 16MB 预算，避免复杂模组一次性解码全部调色板/棋盘大图；地形预览改为 `getScaled`，不再全量解码巨型棋盘图；`GameActivity` 增加 `android:largeHeap="true"`，预置开局加载异常改为明确 toast 而非线程静默失败。
  - 实测 OCS - Ostfront 的 `Ostfront1.vsav`（43MB savedGame、3885 个棋子、1654 个容器、约 117k 个原始 trait）在 220MB JVM 堆下从 OOM 变为可成功加载（约 183MB）；模拟器 debug 安装后预置开局 3885 棋子载入成功并正常绘制，无 OOM。
- **已移动标记（markmoved）**：
  - 将 VASSAL 内置默认资源 `images/moved.gif`、`images/unmoved.gif` 及常用默认图标打入 APK 资源；`ModuleImages` 在模块未自带该图标时回退到内置资源（兼容 `/images/moved.gif`、`moved.gif` 等写法），修复 LaBatt、Ardennes、OCS、阿拉曼之战等模块移动后不显示 MOVED 标记的问题；`GPiece.drawMoved` 同时遵守模块 `showMarkMoved` 全局偏好。
  - 模拟器用「阿拉曼之战」实际拖动棋子后确认棋子右侧显示 VASSAL 原生竖排 MOVED 标记。
- **辅助表 ChartWindow 浮动窗口与辅助地图算子**：
  - `VmodModule` 新增 `WindowItem` 模型，递归保留 ChartWindow 内的 Chart/HtmlChart 及 **MapWidget/WidgetMap 嵌入地图**（AWAW Counter Trays/Forcepools、Bx 辅助表等，209 个本地 vmod 中 90 个 ChartWindow 含嵌入地图）；工具栏对仅含嵌入地图的窗口也生成入口。
  - `BoardView` 新增 Canvas 浮动辅助表窗口：标题栏拖动、四边/四角边缘缩放、×关闭、多窗口层叠与置顶；Chart 图片支持 `−/+` 按钮、双指捏合缩放、拖动平移、双击复位；HTML 图表点击打开；嵌入地图按 fit 渲染并支持缩放/平移/选中/拖动棋子/自动吸附网格/撤销与移动记录。
  - 辅助表之间移动算子：可把棋子拖到同一窗口其他标签页、另一辅助表窗口的嵌入地图或窗口外主地图完成跨地图转移（更新 `mapPieces`、牌堆容器、移动标记、轨迹、moveKey、undo 与日志）；实测 AWAW Counter Trays 将意大利 `1x3 Somalia` 拖到 Germany 标签成功移至 `Euro Axis Counter Tray` 并在日志显示跨图记录。
- **验证**：全量 JVM 模块回归 `SUMMARY modules=226 maps=1957 palette=107670 decoded=157861 failed=8`，其中 8 个失败全部为 `E:\dsh\vmods\_partial` 下损坏/截断的 zip（`zip END header not found`），根目录真实模块与 `_tests` 218 个全部通过；模拟器实测 PoG 选板后只剩 1 张 Classic 地图、Objective Moscow 4 板 2×2 无缝拼接、AWAW Counter Trays 打开/切页/拖动窗口/边缘缩放/放大与平移/图表缩放/跨标签移动算子均通过。
- **仍存边界**：BoardPicker 逆向选板/多板自定义排列（当前多选按列表顺序水平排列）、`reversed` 板的 180° 渲染/坐标映射、全库 3641 个官方模块未逐一实机回归（仅本地集合回归与抽样）；此前 OCS/Rsr 等自定义规则近似与 Swing 1:1 边界不变。


### 0.1.5 修复 EAK 牌堆归堆、手牌抽牌与弃牌重洗（2026-12-18）
- **EAK（Enemy Action: Kharkov）牌堆/手牌流程**：
  - 浮动地图窗（如 Soviet Hand / Soviet Command Card Display）中的 `ActionButton` 热点在点击松开时触发，并支持 `PlayerHand` 横向展开后的视觉坐标校正；修复手牌窗口抽牌按钮无法点击。
  - `BoardView.dispatchKey` 按 VASSAL `Decorator.keyEvent` 从外层 trait 到内层执行（`setprop` 先于 `globalkey`），修复 EAK 抽牌按钮先发 `GlobalKeyCommand` 导致 `CardNum` 仍为空的问题。
  - `lookupTextProperty` 暴露 `DeckName`/`DeckPosition`；新增 `formatValue` 解析 `$属性$` 与 `{表达式}`（`SetGlobalProperty` 的 `{CardSlot}`、报表/传送字段），过滤器仍保留原始 `{}` 交由属性表达式求值。
  - `handleGlobalKeyTrait`/`applyGlobalKey`/`findSendToCounter` 在小中型模块（≤8000 个初始棋子、≤160 张地图）按需加载全部地图；`GlobalKeyCommand` 按 VASSAL `GlobalCommandVisitor.visitDeck` 语义遍历牌堆（每牌堆 `selectFromDeckExpression` 限制、`Always` 洗牌随机顺序、顶牌优先），修复 EAK `DrawCards` 一次只从抽牌堆抽 1 张。
  - 为每个 `DrawPile`（含初始空牌堆）建立确定性 `ContainerInfo`；拖动/传送/跨地图移动与弹窗/辅助表转移统一执行 `settleDeckAfterMove`：落在牌堆范围内吸附到牌堆中心并归堆，离开则移出牌堆；修复次要卡拖入抽牌堆、弃牌落入对应弃牌堆、`SendToLocation` 落点归堆与空牌堆不可归堆。
  - 操作条新增 `reshufflable + reshuffleCommand + reshuffleTarget` 的“重洗送入目标牌堆”按钮（如 EAK `Send Cards to Soviet Draw Pile` / `Send Cards to Available Supplemental Cards Deck`），`sendDeckToTarget` 整体移动牌堆并同步地图列表与撤销快照。
  - `PlayerHand` 浮动窗的 `worldW/worldH` 纳入棋盘尺寸，牌堆成员不再参与手牌横向展开；已抽到手上的牌、牌堆顶牌显示与牌堆计数保持一致。
- **验证**：EAK 模块（v1.32，New Game／Referee-Solitaire）模拟器实测：次要卡从可用增援牌堆拖入抽牌堆后计数由 6→7 且选中牌可展开牌堆操作条；点击手牌区 `SovDrawCardsButton` 成功从抽牌堆抽 1 张到 Soviet Hand（日志 `CardNum = sc1`、`EAKh-sovcards-P-01_Init-Prim → 地图 Soviet Hand`，抽牌堆 6→5）；把 `EAKh-sovcards-P-09_Reinf3` 拖出后点「Discard」进入 `Soviet Discarded Supplemental Cards`（1 张），再点「Send Cards to Available Supplemental Cards Deck」后弃牌堆清零、可用增补牌堆由 11→12。全量 JVM 回归 `SUMMARY modules=227 maps=1964 palette=108041 decoded=158422 failed=8`（8 个失败仍全为 `_partial` 截断 zip，根目录与 `_tests` 全部通过，EAK 加载 7 地图/371 面板/561 解码）。

### 0.1.6 牌堆点击/空牌堆直接操作与底部栏完整模拟桌面右键菜单（2026-12-18）
- `BoardView.selectedDeck` 支持直接选中 `ContainerInfo` 牌堆，无需牌堆里存在可点击的牌：主地图单击/长按牌堆空白区域、浮动地图窗（MapWindow）点选牌堆矩形都会选中该牌堆（含空 DrawPile）；`findDeckAtForSelect` 不要求牌堆可访问，无权限牌堆也能被选中并显示“牌堆不可用”。
- `deckContainer(null)` 解析为当前选中的牌堆；抽牌/多张/特定牌、洗牌、倒序、翻面、保存/加载、DeckGlobalKeyCommand/Send/Stop/Sort 命令与 `sendDeckToTarget` 均支持空/非空选中牌堆；底部栏在选中空牌堆时也显示完整牌堆菜单（含重洗送入目标牌堆按钮）。
- 主地图 tap-to-move 选中棋子落到牌堆范围时也走 `settleDeckAfterMove` 吸附归堆；牌堆被移出/切换地图/撤销恢复时清理 `selectedDeck`。
- 模拟器实测（debug）：EAK Soviet Command Card Display 直接点空 `Soviet Discarded Primary Cards` 弹出底部栏「Soviet Discarded Primary Cards」+「Send Cards to Soviet Draw Pile」；将 `Cards Entering Play` 的 `P-09_Reinf3` 拖入空的 `Supplemental Discards` 后计数为 1 并显示「抽牌(1)」「Send Cards to Available Supplemental...」；手牌区抽牌按钮仍正常（抽到 `P-17_Init-Prim`）。

### 0.1.7 UI 细节修复与自定义模块容错保底（2026-12-18）
- **牌堆渲染**：`deckVisualRect` 在非空牌堆按顶牌实际 bounds（EAK 363×511）绘制牌堆盖板并用于命中/落点检测，空牌堆仍使用 DrawPile width/height；盖板文字自适应缩小并完整显示牌名与张数，修复 EAK 卡面露在盖板外/文字截断。
- **可翻转棋盘**：`BoardDef.reversed` 全链路接入——棋盘图在 1x/降采样/瓦片/浮动地图窗/ChartWindow 地图/概览/地图导出中旋转 180° 绘制；Zone 高亮、网格编号、SetupBoard 文字随棋盘旋转；`snapWorld`/`snapChartWorld`/`counterDetailLocation`/`zoneNameAt`/`formatTerrainBeneathText`/`zoneCenterFor`/`gridLocationFor`/`setupGridPosition`/`regionOriginFor`/AOE/脚本 zone/range/LOS 距离均按 VASSAL `Board.localCoordinates/globalCoordinates` 做 `(w-x, h-y)` 反转映射；`StartSetupScreen` 为含可翻转棋盘的 BoardPicker 显示「翻转棋盘 180°」开关，单块可翻转棋盘无默认 setup 时也进入棋盘选择；`applyBoardSelection` 保留翻转选择。
- **BoardPicker 多选排列**：`applyBoardSelection` 不再只排成单行，改为 2 张并排、3 张以上 `ceil(sqrt(n))` 列自动网格（4 张 2×2 等），仍记录 `(col,row)` 供 `layoutBoards` 精确拼接。
- **容错保底（不因自定义/异常内容卡死）**：
  - `VmodModule.walk` 包装为逐组件 try/catch 并记录 `loadWarnings`；地形/全局属性/OCS/GPI/选板初始化各自 try/catch；扩展 `.vmdx`/插件仍合并 XML 与资源但不执行 JVM `.class`；`GameActivity.onModuleLoaded` 记录跳过数，不阻止进入。
  - `PieceDecoder.decodeChain` 单 trait 解析失败只跳过该 trait 并继续内层；`VsavLoader` 逐命令、逐棋子读取/解码全部 try/catch，损坏/自定义棋子计入 `skipped` 而不使整局载入失败；`GPiece.draw` 与 `BoardView.onDraw` 全帧/逐棋子 try/catch，坏 trait 不会中断渲染；`BoardView.dispatchKey` 单 trait 按键异常被记录并继续；`runStartupCommands` 单条启动命令失败跳过后续继续。
  - 预置开局 `.vsav` 缺失/损坏/无法应用、或 `.vsav` 文件/存档库载入失败时，`GameActivity.fallbackToDefaultSetup` 提示并自动回退执行 `resetAll + runStartupCommands` 进入模块初始游戏；存档中个别自定义棋子跳过时日志提示数量并继续。
- **实测**：合成测试模块（含未知自定义组件、可翻转棋盘、缺失的预置开局文件）在模拟器：开始设置显示棋盘选择与「翻转棋盘 180°」；勾选翻转后红/绿标记与文字整体旋转 180°，棋子仍正确绘制；选中 Broken Predef 开始后日志显示回退并进入默认初始设置，托盘/日志无异常；EAK 的 Soviet Command Card Display 牌堆盖板按 363×511 卡牌完整覆盖并显示「Soviet Available Supplemental Cards × 11」「Soviet Draw Pile × 6」；全量 JVM 回归 `SUMMARY modules=227 maps=1964 palette=108041 decoded=158422 failed=8`（仍仅 `_partial` 截断 zip）。

### 0.1.8 底部操作条多行自适应与紧凑按钮（2026-12-18）
- `GameActivity` 底部操作条由单行 `HorizontalScrollView + LinearLayout` 改为 `MaxHeightScrollView + FlowLayout`：按钮按可用宽度自动换行成多行（覆盖在取消键左侧区域），竖屏最多 3 行、横屏最多 2 行，超出后条内纵向滚动，不挤占过多地图空间；每次重新选中棋子/牌堆回到顶部。
- `mkBottomButton` 压缩规格：11sp、单行省略、最小高度 30dp、内边距 7/2dp、外边距 2/1dp、宽度上限 `min(270dp, 屏宽/2)`；选中对象名称标签同步压缩为 11sp 单行省略、最大 180dp/半屏。
- `updateChatFabLayout` 按底部操作条实际测量高度动态抬高聊天悬浮按钮（最低按 36dp 估算，布局完成后再次校正）。
- **实测**：EAK 选中 `EAKh-sovcards-P-09_Reinf3`（牌堆内牌）时操作条自动分 3 行：名称+抽牌(5)+Draw specific cards… / Face down+Play Card+Mask/Unmask+40th Army Reserves / Discard；点击 Discard 正常执行并刷新为新牌堆菜单（Send Cards…/Face down/Play Card/Mask…/40th Army Reserves/Discard），不再需要横向滑动查找按钮。

### 0.1.9 接入 VASSAL 模块翻译 `VASSAL.i18n.Translation`（2026-12-18）
- 新增引擎 `ModuleI18n`，按桌面 VASSAL 规则读取模块和 `.vmdx` 扩展中的 `<VASSAL.i18n.Language><VASSAL.i18n.Translation locale="语言,国家"/></VASSAL.i18n.Language>`，从模块/扩展 zip 加载 `Module.properties`、`Module_<lang>.properties`、`Module_<lang>_<COUNTRY>.properties` 并依次合并（国家包覆盖语言包覆盖默认包，扩展覆盖基础模块）；`.properties` 同时支持 Java `\uXXXX` 转义和 UTF-8 原文。
- Locale 选择：优先匹配设备语言（如 `zh_CN` 选中 `zh,CN`/`zh,` 资源包）；设备语言没有对应翻译时，中文界面会回退到可用的中文翻译包；没有匹配翻译时保持模块原始文字。
- 属性翻译：按 VASSAL 的完整组件 i18n 前缀（如 `Map.Main Map.buttonName`、`Map.Main Map..DrawPile.Soviet Draw Pile.shuffleCommand`、`ChartWindow...`、`GlobalKeyCommand...`、`PredefinedSetup...`）在解析前替换按钮/提示/牌堆消息/报表格式/窗口文字等显示属性；`name`/`mapName`/`entryName`/`reshuffleTarget` 等标识符保持原文，另外为地图、棋盘、牌堆、牌堆命令、工具栏按钮、图表窗口、预置开局和玩家阵营提供 `localizedName`/`displayName()`，仅在界面显示译名，不破坏脚本属性、牌堆匹配和联机同步。
- 棋子显示：`GPiece.getActions()` 对全部 trait 菜单/子菜单按 VASSAL `Piece.<原文>` 规则翻译（含 MultiLocationCommand 子项和自动生成的层切换按钮），并新增 `getDisplayName()` 用于底部操作条、抽牌日志和棋子面板显示；模块标题、说明、开始设置页、关于对话框、游戏状态窗口和工具栏按钮均改用翻译后的显示名。
- **EAK 中文翻译扩展**：生成 `Enemy_Action_Kharkov_zh_CN.vmdx`（`VASSAL.i18n.Translation locale="zh,CN"` + `Module_zh_CN.properties`，276 条键），覆盖模块标题/说明、阵营（苏军/德军/裁判/单人）、预置剧本、地图/手牌窗口按钮、牌堆名称与 12 个牌堆的 `Shuffle/Face up/Face down/Draw multiple/Draw specific/Save/Load` 及重洗命令、28 个掷骰/地图工具/图表窗口文字、以及 `Play Card`/`Mask/Unmask`/`Discard`/`Activate ALL Reserve Units in Formation...`/`Activate ALL Units in Formation...` 等 68+ 条棋子菜单和卡牌标签。扩展可放在应用私有 `files/extensions`（首页「＋ 导入 .vmdx 模块扩展」导入），也兼容桌面 VASSAL 的扩展目录；文件交付副本位于 `E:\dsh\tmp_count\outputs\Enemy_Action_Kharkov_zh_CN.vmdx`。
- **实测**：
  - JVM：Agordat 1893（法语 `Module_fr_FR.properties`）验证 `fr_FR` 翻译生效（`Map.Destroyed Units.buttonName=Unités détruites`、`PlayerRoster.buttonText=Abandon`、阵营 `Italian=Italiens`、`Piece.Place Move=Mouvement`）；EAK + 中文扩展在 `en_US` 默认 Locale 下回退中文，模块名、阵营、剧本、地图按钮、全部牌堆消息/名称、工具栏按钮、图表窗口与 68 条动作菜单均解析为中文；全量 JVM 回归 `SUMMARY modules=227 maps=1964 palette=108041 decoded=158422 failed=8`（仍仅 `_partial` 损坏 zip）。
  - 模拟器（debug）：安装 EAK v1.32 + 中文 `.vmdx` 后开始设置显示「Enemy Action: 哈尔科夫（双人版）」、苏军/德军/裁判单人、剧本 15.1–15.3 中文；进入 New Game 后顶栏与窗口按钮为「显示/隐藏算子」「掷骰」「战斗算子」「苏军指挥卡展示区」「德军指挥卡展示区」「苏军手牌」；命令卡展示区窗口标题/牌堆盖板显示中文（「苏军可用补充卡牌堆 × 11」「苏军抽牌堆 × 5」）；选中 `EAKh-sovcards-P-09_Reinf3` 操作条显示「抽牌(5)」「抽特定牌…」「翻面」「打出卡牌」「遮挡/揭示」「第40集团军预备队」「弃牌」；点击「弃牌」后卡牌进入苏军补充卡弃牌堆并刷新出「抽牌(1)」「将卡牌送回可用补充卡牌堆」；点击重洗后 12 张牌回到可用补充卡牌堆，日志使用中文牌堆名。
  - 残余：翻译键遵循 VASSAL 3.x 的组件前缀与 `Piece.<原文>` 约定；极少数自定义 Java trait 在普通 VASSAL 中不参与翻译机制的文本仍按原样显示；官方库全量 3641 模块未逐一实机回归；本轮仍仅本地 227 模块 JVM 回归 + Agordat/EAK 翻译实测。

### 0.1.10 BCS/Dunkirk 辅助表手势、点选选择与移动标记修复（2026-12-19）
- **辅助表打开后点击/拖动失效并触发信号弹**：`BoardView.handleChartWindowTouch` 此前只判断 `activeChart != null`，只要打开过辅助表（ChartWindow，包括 Axis/Allied Reinfs 等地图辅助表），此后主地图上的 ACTION_MOVE/ACTION_UP 会被辅助表处理器接管；主地图只收到 DOWN，手势无法完成，GestureDetector 保持 DOWN 直到长按超时，空白处长按触发 `Flare`（信号弹），看起来“点什么都变信号弹”，在 BCS-Danger Forward 与敦刻尔克均可复现。新增 `chartTouchActive` 归属状态：仅当前手势在辅助表矩形内 ACTION_DOWN 时辅助表才处理后续 MOVE/UP/CANCEL；地图上的手势完整交还主地图，辅助表拖动/缩放/内嵌地图/跨窗拖算子不受影响。
- **点选第二个算子误移动**：`onSingleTapUp` 的点击移动只允许目标为空地（`p == null && isWorldOnMap`）；点击另一个算子改为直接选中新算子（同格堆叠也选中该枚/切叠），不再把已选算子移到被点中的算子位置；拖动已选算子仍按原手势移动。
- **空白处/页面周边取消选中**：点击地图棋盘之外的页面空白（以及点击空白处空白边距）会清除已选算子，取消底部操作条；同时清除 `lastMovedPieces` 的旧红色边框，避免出现两个红框。
- **移动后 MOVE/MOVED 标记**：模块的 `Moved-Marker-3.png`（BCS 为竖排红色 MOVED 字样）在正常缩放仍按原图绘制；缩放到很小（模块图标屏幕高度 <15px，原竖排字母已不可辨认）时，改为在棋子旁绘制屏幕固定大小的红底白字 **M** 徽标；`GPiece.drawMoved` 仍遵守 `showMarkMoved` 与 `hasMoved`。同时把棋子/选中/最后移动高亮边框的圆角限制在棋子尺寸的 12% 内，避免缩小时红框退化成圆形。
- **实测**：BCS-Danger Forward 5.2 Cent Beach（debug）：拖拽 `Am 3/179 45 Inf Div Inf Bn` 后消息 `26.06 -> 31.09`，棋子旁出现清晰 M 徽标且红色选中框保持矩形；点选 A 堆叠（USS Philadelphia/HMS Abercrombie）再点选 B（Am 3/179 45 Inf Div Inf Bn）成功切换选中、未移动且有 CounterDetailViewer 详情；点白色页面边距取消选中。打开 Chart Window 后拖动辅助表、平移主地图、在主地图上选中 `Blue-Red VP Hex Marker`、点击页面空白取消选中均正常，无信号弹误触。敦刻尔克及使用辅助表/Flare 的其他模块共用同一手势路径；JVM 227 模块回归结果继续通过（8 个失败仍仅 `_partial` 损坏 zip）。

### 0.1.11 清除移动标记与移动轨迹联动（2026-12-19）
- **桌面语义**：`PieceMover` 的「Mark All Pieces Unmoved」对每枚棋子设置 `Properties.MOVED=false`；`MovementMarkable` 与 `Footprint` 都会响应，其中 `Footprint.setMoved(false)` 会清空 `pointList`（仅保留当前位置点）。因此桌面清除 moved 标记时会同时清除移动轨迹。
- **Android 修复**：新增 `GPiece.setMovedState(boolean)`：同时更新所有 `markmoved` 的 `hasMoved` 并联动 `footprint`（`moved=false` 调用 `clearTrail` 清空轨迹点/重置 `trailLastPointListSize`/保留当前位置；`moved=true` 初始化轨迹、设置 `trailStartMap`、必要时追加当前点）。`BoardView.applyMapMarkUnmoved`（地图工具栏「标记未移动」/热键）改为对所有棋子调用 `setMovedState(false)`，即使 `markmoved=false` 但存在 `footprint` 轨迹也会清空，并同时清 `lastMovedPieces` 红框；单枚 `Mark Moved` / 自定义 `keyTrue` / `keyFalse` 也走同一 `setMovedState` 路径，关闭时同样清除该算子移动轨迹。状态变更继续进入快照/撤销/存档/在线差分。
- **移动轨迹显示修复**：`GPiece.selected` 此前没有任何赋值路径，`Footprint` 始终按 `unselectedTransparency` 绘制；BCS 的放置记录为选中 100%、未选中 0%，因此即使点击 `Show Movement Trail` 打开了全局可见性，轨迹仍全透明不可见。新增 `BoardView.syncSelectedFlags()` 在 `select`/`selectByIdentity`/`selectDeck`/每帧 `onDrawImpl` 同步选中状态：选中算子显示轨迹、点空白取消选中后按模块规则隐藏（BCS 0% 即隐藏），`lastMovedPieces` 仍保留 M 徽标；细线按桌面规则设最小屏幕线宽。另加 `GPiece.suppressTrail`，在 CounterDetailViewer 棋子预览、总览、辅助表嵌入地图和 PNG 导出这类非主地图画布中禁止绘制地图坐标系轨迹，修复打开轨迹后详情面板/预览里出现错位斜线的问题。
- **工具栏入口**：桌面 `PieceMover.initButton` 为每张 `markMoved != Never` 的地图添加「Mark all pieces on this map as not moved」按钮；BCS `Main Map` 为 `Always` 且 `markUnmovedIcon="/images/unmoved.gif"`、`markUnmovedText=""`。Android 因 BCS 工具栏有 30 多个按钮，该图标按钮收在顶栏「更多 19 ▾」展开区（第三行第 2 个，提示 “Mark all pieces on this map as not moved”）。
- **验证**：JVM 针对 BCS 同时含 `markmoved`+`footprint` 的棋子：预设 moved=true 与两点轨迹，`setMovedState(false)` 后 `hasMoved=false`、`trailPoints` 仅剩当前位置 1 点；移动后 `setMovedState(true)` 恢复 moved 并追加新轨迹点；全量 JVM 回归 `SUMMARY modules=227 maps=1964 palette=108041 decoded=158422 failed=8`（仍仅 `_partial` 损坏 zip）。模拟器 release 0.1.11（BCS-Danger Forward 5.2 Cent Beach）：拖拽 `Am 3/179 45 Inf Div Inf Bn` 26.06→30.11 后出现 M 徽标；点 `Show Movement Trail` 后选中状态显示从旧位置到当前位置的轨迹线，取消选中隐藏、重选恢复；点地图级按钮后 M 徽标与轨迹同时消失、撤销后两者同时恢复；单枚 `Mark Moved` 关闭时该棋子的 M 徽标与轨迹也一并清除；轨迹未再出现在 CounterDetailViewer 预览中。

### 0.1.12 地图级「标记未移动」按钮固定可见（2026-12-19）
- 用户反馈在 BCS 展开工具栏后仍“没有”清除移动标记按钮：实际上第二行「LOS」右侧那个竖排小图标就是 `markUnmovedIcon="/images/unmoved.gif"`，但模块 `markUnmovedText=""`，桌面/Android 仅显示 16px 图标且无悬停提示，难以辨认。
- `GameActivity` 将地图级「标记未移动」按钮移到工具栏固定前缀（撤销/步进/联机之后、模块工具之前），不再被 `更多` 折叠隐藏；模块 `markUnmovedText` 为空时 Android 端强制显示中文文字「标记未移动」（附带模块图标与 tooltip），`markMoved="Never"` 的模块不添加该按钮。`addModuleToolbarButtons` 负责按主地图配置插入/配置按钮，其余模块工具仍按原顺序插入。
- 实测：BCS-Danger Forward 5.2 Cent Beach 顶栏折叠状态直接显示「标记未移动」文字按钮，点击后清空 M 徽标和轨迹，撤销恢复；227 模块 JVM 回归保持通过（8 个仍仅 `_partial` 损坏 zip）。
