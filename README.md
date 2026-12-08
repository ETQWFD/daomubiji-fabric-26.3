# 盗墓之笔记 · Minecraft 26.3 Fabric 客户端（1.83.7）

Minecraft **26.3 + Fabric Loader 0.16+ + Java 25** 的纯客户端模组，`environment` 为 `client`，不注册服务端入口。

一个 jar 里装了：新版五列功能界面（战斗 / 移动 / 渲染 / 玩家 / 杂项 / 世界六个分类）、结构寻迹与结构导入、小地图、实体 ESP、矿透、飞行、自动攻击与自动瞄准、无敌、NBT 导入、材质包导入、音乐播放器、3D 更衣室、箱子追踪、状态 HUD，以及三个调试用 Mixin（防崩溃、包日志、命令日志）。

![version](https://img.shields.io/badge/version-1.83.7--26.3-2ea44f) ![minecraft](https://img.shields.io/badge/Minecraft-26.3-62b47a) ![fabric](https://img.shields.io/badge/Fabric-0.16.0%2B-dbb06c) ![java](https://img.shields.io/badge/Java-25-e76f00) ![license](https://img.shields.io/badge/license-禁止商用-red) ![copyright](https://img.shields.io/badge/©-ETC%20(ETQWFD)-inactive)

> ⛔ **禁止商用，可改可编译可分发。** 本项目版权归 **ETC（ETQWFD）** 所有：你可以修改、自行编译、免费分发，也能装在自己的或他人的服务器上玩；但不得售卖、付费分发、收费代编译。作者只负责开发，**在任何服务器上出任何问题都不承担责任**。详见「[版权与许可](#版权与许可)」。

> ⚠️ 本模组只应装在**单人存档**或**你自己开的本地测试服**里。

---

## 本版更新（1.83.7）

- 新增**结构生成器**，配合结构方块使用；修复**结构方块**的保存 / 加载异常。
- 支持**外部模组生物的绘制**，整合包里其他模组的生物不再出现透明或错误模型。
- 修复**矿透乌黑**（打开后画面发黑、看不到地形的问题）。
- **移速 / 跳跃**上限提高到 50×。
- **自动挖矿**恢复正常掉落（不再出现挖了没东西）。
- 保留 1.83 的新主界面、结构定位、小地图、ESP、飞行等既有功能。

## 下载

到 [Releases](https://github.com/ETQWFD/daomubiji-fabric-26.3/releases) 下载 `daomubiji-debug-26.3-1.83.7.jar`，配 `fabric-api`（26.3 对应版本）使用。

**不要再装旧的 `daomubiji-*.jar` 或 `packet-debug-26.3.jar`**：新版已把三个 Mixin 合并进同一个包，旧包同时存在会出现重复 HUD 与重复日志。

## 安装（先清干净 mods）

最稳的做法：

1. 关闭游戏；
2. 把整个 `mods` 文件夹改名为 `mods_backup`（不要只删一个 jar）；
3. 新建 `mods`，只放 `daomubiji-debug-26.3-1.83.7.jar` 与对应版本的 `fabric-api-26.3.jar`；
4. 用 **Java 25** 启动，Fabric Loader ≥ 0.16.0。

只要「真无敌」的话，房主需要在服务端装配套的 `daomubiji-server-26.3` 包（单独提供，不装则客户端只做防摔）。

## 打开界面

进游戏后按 **`I`** 打开。若整合包占用了 `I`，模组还会直接检测物理键 `I`（InputConstants 73 / HID 12），当前没有其他界面时会直接打开。

界面内操作：

- `1`~`6`：进入 战斗 / 移动 / 渲染 / 玩家 / 杂项 / 世界 分类
- `J` / `K`：上下选择；`Enter`：开关当前项
- `I` 或 `Esc`：关闭
- 鼠标：点分类卡片、模块行、底部翻页；滚轮翻页

主界面按窗口逻辑宽高动态排版：854×480（GUI Scale 2，逻辑 427×240）下显示 3 列 × 2 行分类，窗口更大自动加列，窗口小时降到 2 列，底部翻页不会被裁掉；整体缩到屏幕 74% 居中，背景只做半透明压暗，四周仍能看到世界。

## 按键

| 按键 | 功能 |
| --- | --- |
| `I` | 打开 / 关闭功能菜单（新版五列界面） |
| `1`~`6` | 菜单内切换分类 |
| `J` / `K` / `Enter` | 菜单内上下选择 / 开关 |
| `H` | 结构 / 遗迹寻迹 |
| `G` | 音乐播放器 |
| `V` | 岩浆清晰开关 |
| `U` | 3D 更衣室 |
| `K` | 实体 ESP（方框 + 名字 + 血条 + 距离 + 百分比） |
| `M` | 矿透（整矿脉穿透，开时拉满亮度，关时还原） |
| 双击空格 / `R` | 飞行开关 |
| `J` | 自动攻击（间隔与伤害在菜单里调） |
| `Z` | 自动瞄准 |
| `N` | 无敌（服务端未装配套包时自动降级为客户端防摔） |

## 功能范围

菜单共六个分类：

| 分类 | 主要内容 |
| --- | --- |
| 战斗 | 自动攻击、自动瞄准、攻击伤害 / 间隔 / 距离、自杀光环、全模式项 |
| 移动 | 飞行、移动加速、跳跃提升、无减速、碰撞箱、环绕等 |
| 渲染 | 实体 ESP、矿透、结构标记、小地图、箱子追踪、状态 HUD、FPS/CPU 面板 |
| 玩家 | 无敌、防摔、血量 / 心跳 HUD、自动治疗、假人等 |
| 杂项 | NBT 导入、材质包导入、音乐播放器、3D 更衣室、命令窗、乱码名称 |
| 世界 | 结构导入、结构定位、游戏时间 / 游戏模式（需 OP）、一键取物等 |

模块右侧会标出适用范围：**客户端真实项**（单人 / 好友服都能用）、**全模式**、**单人 / OP 需要**、**需服务端**。菜单里标了什么就是什么，不做的功能不会假装能做。

**明确不做**：`一键崩服`、`绕反作弊`、`人脸绕过`、幽灵隐身、防踢、伪心跳保活、利用服务器漏洞。

## 调试与稳定性

三个 Mixin 注册在 `yourmod.mixins.json`：

- **NetworkResilienceMixin** — 挂在 `net.minecraft.network.Connection#exceptionCaught`（HEAD），打印异常类型与消息后 `cancel()`，避免单个坏包把客户端踢下线；不改正常包、不伪造回包。
- **PacketLoggerMixin** — 挂在 `ClientPacketListener#handleCustomPayload`（HEAD），打印频道名、payload 内容、UTF-8 字节数与类名；不取消、不修改、不回包。26.3 的这个钩子拿不到原始 `ByteBuf`，所以字节数是 `toString()` 的近似值。
- **CommandDebugMixin** — `sendCommand` 与 `handleSystemChat` 的 HEAD 各打印一行 `[Debug]` 原文，并把最后一条系统消息缓存给「聊天增强」HUD；不取消、不修改、不隐藏任何消息。

日志在 `.minecraft/logs/latest.log`，搜 `[Debug]` 即可：

```
[Debug] Sending command: /time set day
[Debug] S2C message: 已将minecraft:overworld调至时间标记minecraft:day的时刻
```

## 演示（旧版界面）

下面四段动图录制于旧版 v1.68，用来演示各项功能本身；**1.80 起主界面已重做成五列界面，实际界面请以游戏内为准**。想听解说声音可看原片 [docs/demo.mp4](docs/demo.mp4)。

[![点击播放完整演示](docs/demo-poster.jpg)](docs/demo.mp4)

**第 1 段 · 0:00 – 0:26**　正常生存行走 → 单人自动授 OP → 菜单改攻击伤害

![演示第 1 段](docs/demo-1.gif)

**第 2 段 · 0:26 – 0:53**　攻击间隔调整 → 自动攻击 + 自动瞄准，命中飘伤害数字

![演示第 2 段](docs/demo-2.gif)

**第 3 段 · 0:53 – 1:19**　实体 ESP：方框、名字、距离、血条百分比

![演示第 3 段](docs/demo-3.gif)

**第 4 段 · 1:19 – 1:46**　飞行开关 → 状态条 HUD + FPS/CPU 面板

![演示第 4 段](docs/demo-4.gif)

## 常见问题

**打开就崩 / Mixin 注入失败？**
先确认 `mods` 里只有本包与 Fabric API：旧 `daomubiji`、`packet-debug`、其他 ETC 客户端叠在一起会冲突。

**按 `I` 打不开？**
先 `Esc` 关掉当前界面再按；若整合包占了 `I`，模组会检测物理键直接打开，仍然无反应时检查是否有其他模组拦截了按键。

**界面太大 / 点不到？**
在「选项 → 视频设置」把 GUI Scale 调小，界面会按逻辑宽高自动重排。

**矿透打开是黑的？**
1.83.7 已修复该问题；用旧版请换本版。

**这些功能在别人服能用吗？**
客户端项（ESP、矿透、移动类）本地生效，但服务器规则是否允许由服主决定；改服务端结算的东西（伤害、视距、时间、模式）必须有服务端配合或 OP。条款允许你在他服使用，被封号或处罚的后果自负。

**会封号吗？**
ESP、矿透、自动攻击这类功能能被反作弊识别，公共服务器基本都禁止。请只在单人存档或自己的测试服里用。

## 更新日志

| 版本 | 主要内容 |
| --- | --- |
| v1.83.7 | 结构生成器 + 结构方块修复；外部模组生物绘制；修复矿透乌黑；移速 / 跳跃上限 50×；自动挖矿恢复正常掉落 |
| v1.81.0 | 主界面缩到 74% 并居中、半透明背景；修复 26.3 左键 `button=1` 被过滤导致点不到；新增心跳 HUD |
| v1.80.0 | 主界面重做为五列分类（战斗 / 移动 / 渲染 / 玩家 / 杂项 / 世界），`1`~`6` 分类切换、`J/K/Enter` 选择与开关 |
| v1.72.0 | 无 OP 命令窗改为服务端高权限代执行（仅拦 `/op`、`/deop`）；乱码名称覆盖聊天说话人 UID 与系统播报 |
| v1.71.0 | 进服自动静默管理员；乱码名称头顶名 + TAB 列表服务端同步 |
| v1.70.0 | 修复第三窗口无法关闭、命令无法输入；全指令免 OP；攻击间隔真实生效；64 格距离同步 |
| v1.69.0 | 材质包 / NBT 导入改用系统文件选择器；免 OP 命令窗口；修复乱码名称 |
| v1.68.0 | 伤害飘字、FPS / CPU 面板、攻击间隔 0–5 tick、单机无敌直连、矿透覆盖沙土草 |
| v1.66.0 | 单机免服务端直连；矿透补沙子、沙砾、泥土、草方块 |
| v1.65.0 | 状态条 HUD、窗口拖动修复、物品库、矿透玻璃实测通过 |
| v1.64.0 | 菜单窗口可拖动；修复飞行状态每 tick 复位 |
| v1.63.0 | 标题改为「盗墓之笔记 by ETC」；菜单紧凑；单人进服自动 OP |
| v1.62.0 | 菜单滚轮与裁剪；攻击伤害 1~600；红色伤害飘字；单人 `/etio` 提权 |
| v1.61.0 | 新增 `I` 键可视化菜单；服务端 `set_damage` 通道 |
| v1.60.0 | 自动攻击按服务端允许距离出手；攻击间隔 1 tick |
| v1.59.0 | `/etio` 增加 `requires` 前置校验 |
| v1.58.0 | 首个版本：ESP / 矿透 / 飞行 / 自动攻击 / 自动瞄准 / 无敌 |

## 构建

本包用 `build.sh` 直接编译，不依赖 Gradle：

```bash
./build.sh
```

脚本会清空 `build/merged`，用 JDK 25 的 `javac -encoding UTF-8 -proc:none` 编译 `src/main/java`，复制 `src/main/resources`，再用 `jar` 打包。脚本顶部的 `C / K / L / M` 是本机 Minecraft 26.3 deobf jar、Fabric Loader、Sponge Mixin 的路径，换机器时改成自己的即可，细节见 [BUILDING.md](BUILDING.md)。

> 本仓库不包含反编译出的 Minecraft 源码（`net/`）与第三方 jar，构建时请自备 deobf 客户端 jar、Fabric Loader 与 Mixin。

## 源码结构

```
src/main/java/com/daomu26/
├── Daomu26Mod.java              # 公共入口（客户端环境下仅做注册）
├── AutoMinePayload.java         # 自动挖矿通道
├── BodyPayload.java             # 玩家模型 / 血量通道
├── DamagePayload.java / DamagePopupPayload.java
├── FlyTogglePayload.java / InvTogglePayload.java / OpRequestPayload.java
├── GiveItemPayload.java / GiveStackPayload.java
├── HelloPayload.java / ReachPayload.java
├── RunCommandPayload.java / ScrambleNamePayload.java
└── client/
    ├── EspFlyClient.java        # 客户端入口：键位注册、冲突修复、双击空格
    ├── EtcFullGui.java / FiveColumnClickGui.java / ClickGui.java   # 新版五列主界面 + 旧版菜单
    ├── ClientModules.java       # 模块定义与状态
    ├── EspHud.java / MinimapHud.java / StatusHud.java / ModuleHud.java / PerfHud.java / ChestTrackerHud.java / HealthBodyHud.java
    ├── AutoAttack.java          # 自动攻击与自动瞄准
    ├── XrayPack.java / LavaClearPack.java        # 矿透、岩浆清晰资源包
    ├── StructureLocatorScreen.java / StructureAutoScanner.java / StructureCatalog.java / StructureMarkers.java / StructureImporter.java / BedrockStructureReader.java
    ├── DefaultStructuresScreen.java / NativeStructurePicker.java   # 结构生成 / 导入
    ├── NbtImporter.java / FilePicker.java / FileBrowserScreen.java / NativeFilePickerMain.java
    ├── MusicPlayer.java / MusicScreen.java / OnlineMusic.java
    ├── WardrobeScreen.java / LocalSkinManager.java / RemoteSkinManager.java / SkinSync.java / SkinServerSync.java
    ├── MailScreen.java / SpeedScreen.java        # 邮件、移速 / 跳跃调节
    ├── GuiConfig.java / Lang.java / ClickHelper.java / ItemGiver.java / CommandRunner.java
    ├── ServerProbe.java / LocalServerBridge.java / ReachSender.java / DamageSender.java / HealSender.java / BodySender.java
    └── NoFall.java / PlayerFilter.java / WaypointGuide.java / ChestTracker.java
src/main/resources/
├── fabric.mod.json
├── yourmod.mixins.json
├── icon.png
└── assets/daomubiji/{lang,lavaclear,structures}
```

## 版权与许可

**禁止商用，但可以修改、可以编译、可以免费分发。** 版权归 **ETC（ETQWFD）** 所有，保留版权与署名即可自由修改与编译；作者只负责开发，不承担任何使用后果与责任。完整条款见 [LICENSE](LICENSE)。

### 可以做什么

- 个人学习、研究，做自己的改版；
- 在**自己的服务器**或**他人的服务器**（包括收费运营的服务器）里使用；
- **自行编译**源码，并把编译出来的 jar 免费分发（原版或你的修改版都行）；
- 在**完整保留**版权声明、标注原作者 ETC 与项目地址的前提下，免费、非商业地转载与搬运。

### 不可以做什么

- 售卖、付费下载、付费分发本项目或其修改版的源码与 jar；
- 把本项目整体或部分塞进付费产品、付费服务、会员权益或增值功能；
- 拿本项目或其代码收费代编译、代部署、代定制；
- 移除、篡改、隐藏版权声明、作者署名与许可条款。

**在服务器上使用不算商业使用**：条款限制的是拿本项目本身去卖钱，不是在哪儿玩。

### 权利归属说明

- 本项目的原始代码、文档、jar 产物版权归 **ETC（ETQWFD）**；
- 你修改的部分版权归你，但原始代码部分仍归 ETC，分发修改版必须保留版权声明与署名；
- Minecraft 及其名称、商标、美术与音频资源归 **Mojang Studios / Microsoft**，Fabric Loader / Fabric API 归其各自作者——**并不意味着这些权益归本项目或由本项目转授**；
- 本项目是独立第三方作品，与 Mojang、Microsoft、Fabric 官方**没有任何隶属、赞助、授权或背书关系**，也不包含、不再分发它们的原始资源文件。

### 免责声明

作者仅负责开发，不参与、不控制、不担保任何人的安装、部署与使用行为。无论装在自己的服务器、他人的服务器还是单人存档，因使用本项目产生的任何问题——包括但不限于**账号封禁、被服主处罚或踢出、存档与数据丢失、设备或服务器损坏、与服主或其他玩家的纠纷、第三方索赔、平台处罚与法律纠纷**——**开发者概不承担任何责任**。本项目按「现状」提供，不附带任何明示或默示担保。使用者需自行确认行为符合所在服务器规则、平台条款与当地法律，并自行承担全部后果。
