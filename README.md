# 盗墓之笔记 · Minecraft 26.3 Fabric 模组

面向 **Minecraft 26.3 + Fabric Loader 0.16.0+ + Java 25** 的客户端 / 服务端双端模组。按 `I` 打开可视化菜单，战斗、移动、视觉、保护、物品、自定义全部收在一个可拖动的窗口里；ESP、矿透、飞行、自动攻击、自动瞄准、无敌、伤害飘字都能在菜单里点开关，也保留原快捷键。

![version](https://img.shields.io/badge/version-1.69.0--26.3-2ea44f) ![minecraft](https://img.shields.io/badge/Minecraft-26.3-62b47a) ![fabric](https://img.shields.io/badge/Fabric-0.16.0%2B-dbb06c) ![java](https://img.shields.io/badge/Java-25-e76f00) ![license](https://img.shields.io/badge/license-MIT-blue)

> ⚠️ 请先读「使用边界」一节，再决定要不要在多人服务器上使用。

---

## 演示

完整演示 1 分 46 秒，按时间顺序完整切成 4 段动图，全部在页面里直接循环播放，依次对应视频里的 8 个测试。想听解说声音就看原片：[docs/demo.mp4](docs/demo.mp4)（854×480，H.264 + AAC，13.8 MB），也可以点下面封面播放：

[![点击播放完整演示](docs/demo-poster.jpg)](docs/demo.mp4)

录制版本是 v1.68，v1.69 在其基础上又加了材质包 / NBT 导入与免 OP 命令窗口，其余功能与当前版本一致。

**第 1 段 · 0:00 – 0:26**　测试 1 正常生存行走 → 测试 2 单人进服自动授 OP，在菜单里把攻击伤害 600 改成 300

![演示第 1 段：正常行走、自动授 OP、菜单改伤害](docs/demo-1.gif)

**第 2 段 · 0:26 – 0:53**　测试 3 攻击间隔改成 2 tick（可循环 0/1/2/3/5）→ 测试 4 自动攻击 + 自动瞄准，僵尸被秒、头顶掉红色伤害数字

![演示第 2 段：攻击间隔、自动攻击、自动瞄准、伤害飘字](docs/demo-2.gif)

**第 3 段 · 0:53 – 1:19**　测试 4 收尾 → 测试 5 实体 ESP：方框、名字、距离、血条与百分比

![演示第 3 段：实体 ESP](docs/demo-3.gif)

**第 4 段 · 1:19 – 1:46**　测试 6 飞行开关（R 键 / 双击空格）→ 测试 7 状态条 HUD + 右上角 FPS / CPU 实时面板 → 测试 8 继续行走收尾

![演示第 4 段：飞行、状态条 HUD、FPS/CPU 面板](docs/demo-4.gif)

## 下载

到 [Releases](https://github.com/ETQWFD/daomubiji-fabric-26.3/releases) 下载 `daomubiji-1.69.0-26.3.jar`，和 `fabric-api`（26.3 对应版本）一起丢进 `.minecraft/mods/` 即可。服务端可选装同一份 jar。

## 功能一览

| 入口 | 功能 | 说明 |
| --- | --- | --- |
| `I` | 可视化菜单 | 解除鼠标锁定，窗口可拖动、滚轮滚动；分类为战斗 / 移动 / 视觉 / 保护 / 物品 / 自定义 / 设置，条目点一下即开关 |
| `K` | 实体 ESP | 方框 + 头顶名字 + 血条（绿 >60% / 黄 >30% / 红）+ 血量百分比 + 距离 |
| `M` | 矿透 | 43 种地底石头类方块模型替换为玻璃材质，矿石模型不动所以照常可见；开启时自动拉满 gamma，关闭时还原你原来的亮度 |
| 双击空格 | 飞行 | 再双击关闭；`R` 为备用键 |
| `J` | 自动攻击 | 间隔 1 tick、蓄力 5% 即出手（单体，不做范围攻击）；距离按服务端实际允许值取用 |
| `Z` | 自动瞄准 | 自动对准最近生物的头部 |
| `N` | 无敌 | 服务端装了本模组 = 完全免疫（摔落 / 溺水 / 爆炸 / 箭 / 怪物 / 虚空）；没装 = 自动降级为客户端防摔 |
| 命中时 | 伤害飘字 | 目标头顶掉落红色伤害数字并淡出，数值由服务端广播，别人打也看得到 |
| 常驻 | 状态条 HUD | 左上角显示各模块开关状态与 ESP 计数，右上角 FPS / CPU 实时面板 |
| 菜单 → 物品 | 物品库 | 点击图标直接发放常用物品，免手打指令 |
| 菜单 → 自定义 | 材质包 / NBT 导入 | 系统文件选择器，支持 zip 材质包与 `.nbt` 结构文件（含二进制格式）导入 |
| 菜单 → 自定义 | 免 OP 命令窗口 | `give` 等白名单指令直接在客户端窗口执行 |
| 菜单 → 设置 | 主题 / 语言 | 9 种主题色，中英双语实时切换 |

指令：

| 指令 | 作用 |
| --- | --- |
| `/etio` | 把执行者提升为 OP（等价于控制台 `op <玩家名>`） |

矿透只替换模型，方块的 ID、硬度、掉落、碰撞完全不变。

## 按键冲突与改键

26.3 的 `Options` 键码是 HID usage 码（A=4…Z=29）。`L` 被成就占用、`G` 被快捷操作占用、`O` 被好友列表占用，所以本模组的功能键选了完全空闲的 `I / K / M / J / Z / N / R`。

首个客户端 tick 会比对功能键之间以及与原版键位的冲突，有冲突才重排，没冲突就保留你自己改过的键位。需要改键就去「选项 → 控制 → 按键绑定」，分类名是「盗墓笔记」。

## 使用边界（必读）

这条边界由 Minecraft 的权限模型决定，不是本模组的实现缺陷：

1. OP 名单（`ops.json`）与指令权限校验全部在服务端。客户端敲指令只是把文字发给服务端，由服务端查自己的名单决定给不给权限。
2. 因此 `/etio` 只在安装了本模组的服务端上存在并生效；在没有安装本模组的服务端上，本模组不会也无法让你获得 OP。本模组不包含、也不打算包含任何绕过服务端权限校验的漏洞利用代码。
3. 客户端本地把游戏模式字段改成创造同样无效：服务端下一个同步包就会把它刷回去。

单人存档与自己开的局域网世界属于例外 —— 此时你的游戏进程本身就是服务端，模组直接调用内置服务端发 OP，只装客户端即可生效（进服会自动提权）。

### `/etio` 的权限收口

指令注册时带 `requires` 前置校验：非管理员连这条指令都看不到，输入即报「未知指令」，可用性判断发生在派发之前，处理器内部还有同样的校验做二次兜底。放行条件：

1. 玩家名等于 `Daomu26Mod.DEFAULT_OWNER`（默认 `etio`）；或
2. 玩家名等于 `config/daomubiji-op-owner.txt` 中记录的名字；或
3. 该文件尚不存在时，由首次执行者绑定为唯一管理员。

其余玩家既看不到也无法执行该指令；若绕过前置校验，处理器仍会拒绝并记录服务端日志。

注意：该指令由服务端注册，因此输入它不需要客户端安装本模组 —— 真正的门槛是上面的管理员名字校验，而不是「有没有装客户端」。

如果你要把服务端 jar 部署到公开服务器，请务必先改掉 `Daomu26Mod.OP_KEY` 与 `DEFAULT_OWNER` 两个常量再编译，否则任何知道触发串、且名字恰好匹配的人都可能提权。删除 mods 里的本模组 jar 即可彻底停用该指令。

### 多人服务器风险

ESP、矿透、自动攻击、自动瞄准属于会破坏公平性的客户端功能，绝大多数公共服务器明确禁止，使用可能导致封号。请只在自建服务器或与房主明确约定的场合使用。

## 安装

客户端：把 `daomubiji-1.69.0-26.3.jar` 与 `fabric-api`（26.3 对应版本）一起放进 `.minecraft/mods/`。

服务端（可选，但决定 `/etio`、完全无敌、9 格攻击距离是否可用）：同样两个 jar 放进服务端 `mods/`，重启服务器。

客户端与服务端的 jar 必须同版本，且不要同时存在多个版本。

## 常见问题

**装了没反应 / 游戏起不来？**
确认三件事：Minecraft 版本是 26.3、Fabric Loader ≥ 0.16.0、Java 是 25；并且 `mods/` 里同时有 26.3 对应的 `fabric-api`。

**按键全都没反应？**
先按 `I` 看菜单能不能打开。菜单能开但快捷键没用，说明键位被别的模组抢了 —— 去「选项 → 控制 → 按键绑定」找到「盗墓笔记」分类，重新绑一次。

**矿透打开看不到矿石？**
矿透是把石头类方块的模型换成玻璃，只在有地底石头的地方生效；地表和矿石本身不替换。开关时游戏会重载资源包，卡顿一下是正常的。

**多人服 `/etio` 没反应？**
服务端没装本模组时这条指令根本不存在，这是设计如此，见「使用边界」。

**在服务器上用会封号吗？**
ESP、矿透、自动攻击、自动瞄准都能被反作弊检测到，公共服务器基本都禁止。自己开服或和房主说好了再用。

## 更新日志

| 版本 | 主要内容 |
| --- | --- |
| v1.69.0 | 材质包 / NBT 导入改用系统文件选择器，支持多格式（含二进制 nbt）；新增免 OP 命令窗口（`give` 等白名单）；修复乱码名称；附演示视频 |
| v1.68.0 | 材质包 / NBT 导入窗口；玩家伤害飘字（服务端广播）；FPS / CPU 面板；攻击间隔可调 0–5 tick；单机无敌直连；矿透覆盖沙土草 + 夜视全亮 |
| v1.66.0 | 单机免服务端直连（伤害 / 距离直接写集成服务端属性）；矿透补沙子、沙砾、泥土、草方块 |
| v1.65.0 | 状态条 HUD（ESP 计数 / 模块开关）；窗口拖动与勾选修复；物品库；矿透玻璃实测通过；`pack.mcmeta` 补 `supported_formats` |
| v1.64.0 | 菜单窗口可拖动；修复飞行状态每 tick 复位、进服不推送设置 |
| v1.63.0 | 标题改为「盗墓之笔记 by ETC」；菜单缩小紧凑；单人进服自动 OP |
| v1.62.0 | 菜单滚轮与裁剪；攻击伤害 1~600；红色伤害飘字；单人 `/etio` 直接提权 |
| v1.61.0 | 新增 `I` 键可视化菜单（分类列表 / 9 色主题 / 中英双语 / 自定义攻击伤害）；服务端新增 `set_damage` 通道 |
| v1.60.0 | 自动攻击改为按服务端实际允许距离出手（修复 9 格打空）；攻击间隔 1 tick + 服务端 `ATTACK_SPEED` 提升 |
| v1.59.0 | `/etio` 增加 `requires` 前置校验，非管理员不可见不可执行 |
| v1.58.0 | 首个版本：ESP / 矿透 / 飞行 / 自动攻击 / 自动瞄准 / 无敌 + `/etio` 管理指令 |

## 构建

```bash
# 依赖：JDK 25、Minecraft 26.3 客户端 jar、Fabric API 26.3、Fabric Loader 及其依赖库
CP="client-26.3.jar:$(find libraries -name '*.jar' | tr '\n' ':')$(find api_jars -name '*.jar' | tr '\n' ':')"
javac --release 25 -encoding UTF-8 -proc:none -cp "$CP" -d build \
      $(find src/main/java -name '*.java')
cd build && cp -r ../src/main/resources/* . && jar cf daomubiji-1.69.0-26.3.jar .
```

源码结构已是标准 Loom 布局，自己补一个 `build.gradle`（Fabric Loom）即可用 Gradle 构建。

## 源码结构

```
src/main/java/com/daomu26/
├── Daomu26Mod.java            # 服务端入口：飞行/无敌/OP 指令、攻击属性、每秒兜底巡查
├── FlyTogglePayload.java      # C→S：切换飞行
├── InvTogglePayload.java      # C→S：无敌期望状态（显式布尔，杜绝状态错位）
├── OpRequestPayload.java      # C→S：请求提升 OP
├── DamagePayload.java         # C→S：伤害通道
├── DamagePopupPayload.java    # S→C：伤害数字广播
├── ReachPayload.java          # C↔S：攻击距离同步
├── GiveItemPayload.java       # C→S：按物品 ID 发放
├── GiveStackPayload.java      # C→S：按整组发放
├── RunCommandPayload.java     # C→S：免 OP 命令白名单
├── HelloPayload.java          # 握手 / 能力探测
└── client/
    ├── EspFlyClient.java      # 客户端入口：键位注册、冲突自动修复、双击空格、/etio 客户端分支
    ├── ClickGui.java          # I 键菜单：分类 / 滚动 / 拖动 / 主题 / 物品库 / 导入窗口
    ├── EspHud.java            # ESP 方框 + 头顶名字 / 血条 / 距离 / 百分比
    ├── AutoAttack.java        # 自动攻击与自动瞄准
    ├── XrayPack.java          # 运行时生成资源包实现矿透 + 配套全亮
    ├── DamageNumbers.java     # 伤害数字渲染与淡出
    ├── StatusHud.java         # 模块状态条
    ├── PerfHud.java           # FPS / CPU 面板
    ├── ItemGiver.java         # 物品库发放
    ├── FilePicker.java        # 系统文件选择器（材质包 / NBT）
    ├── CommandRunner.java     # 免 OP 命令窗口
    ├── GuiConfig.java         # 菜单配置持久化（主题 / 语言 / 伤害 / 间隔 / 距离）
    ├── Lang.java              # 中英双语
    ├── LocalServerBridge.java # 单人 / 局域网直连内置服务端
    ├── ServerProbe.java       # 服务端能力探测
    ├── ReachSender.java       # 攻击距离上报
    ├── NoFall.java            # 未装服务端模组时的客户端防摔
    └── DamageSender.java      # 伤害上报
```

### 几个实现要点

- 键位冲突自动修复：首个客户端 tick 用反射比对功能键之间及与原版键位的冲突，有冲突才重排；`KeyMappingHelper.registerKeyMapping` 必须在 `Minecraft.options` 初始化之前调用，且不能在 tick 里重试。
- 一次按键只翻转一次：所有功能键统一走 `pressOnce(KeyMapping)`，吃掉积压点击后只翻转一次，避免「一次按下排进两个点击 → 开→关 → 看起来按了没反应」。
- 无敌三重保险：免疫标记 + `ServerLivingEntityEvents.ALLOW_DAMAGE` / `ALLOW_DEATH` 取消伤害，外加每秒巡查清零坠落高度、灭火、回满血。26.3 没有 `setInvulnerable(boolean)`，正确 API 是 `setPermanentlyInvulnerable(boolean)`。
- 矿透用资源包而非渲染层 API：26.3 已移除 `ItemBlockRenderTypes` 与 `BlockRenderLayerMap`，渲染层由模型决定；玻璃的官方写法就是贴图项带 `"force_translucent": true`。开关通过写入 / 删除覆盖文件实现，而不是切换资源包选中状态，因此关闭后一定能恢复原材质。
- 攻击距离为什么客户端说了不算：26.3 服务端在 `ServerGamePacketListenerImpl.handleInteract` 里用 `Player.isWithinEntityInteractionRange(AABB, 3.0)` 校验，判定式为「眼睛位置到目标包围盒的距离 < `ENTITY_INTERACTION_RANGE` 属性值 + 3.0」。原版属性值 3.0，故未装服务端模组时上限约 6 格。本模组服务端把该属性提到 9.0（上限 12 格），并把 `ATTACK_SPEED` 提到 20.0，使满蓄力冷却为 1 tick。客户端选目标时使用与服务端完全相同的度量，因此不会对打不到的目标空挥。
- 客户端防摔原理：`ServerGamePacketListenerImpl.handleMovePlayer` 使用客户端上报的 onGround 调用 `doCheckFallDamage` / `resetFallDistance`，因此腾空时上报 `onGround=true` 可让服务端不结算摔落伤害。该路径不依赖服务端安装任何模组，但只防摔落。

## 许可

本项目以 **MIT License** 发布，完整条款见 [LICENSE](LICENSE)，正文如下：

```
MIT License

Copyright (c) 2026 ETC (ETQWFD)

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

简单说：你可以自由使用、修改、分发、商用，保留版权声明与许可声明即可；作者不提供任何担保。Minecraft 及 Fabric 相关权利归 Mojang / Fabric 团队所有，本项目与它们无隶属关系。
