# 盗墓笔记 · Minecraft 26.3 Fabric 模组

面向 **Minecraft 26.3 + Fabric Loader 0.16.0+ + Java 25** 的客户端/服务端双端模组，
提供实体 ESP、矿透、飞行、自动攻击、自动瞄准、无敌，以及一条服务端管理指令。

> ⚠️ 请先读 [使用边界](#使用边界必读) 一节再决定要不要在多人服务器上使用。

---

## 功能与按键

| 按键 | 功能 | 说明 |
| --- | --- | --- |
| `I` | 打开菜单 | 解除鼠标锁定，左上角分类列表（不可拖动，点标题展开/收起）；条目直接开关功能；设置里可选 9 种主题色与中英双语、自定义攻击伤害 |
| `K` | 实体 ESP | 方框 + 头顶名字 + 头顶血条（绿 >60% / 黄 >30% / 红）+ 血量百分比 |
| `M` | 矿透 | 43 种地底石头类方块的模型替换为玻璃材质，可直接看到矿石；再按一次恢复。开启时自动拉满亮度（gamma）做全亮，关闭时自动还原你原来的亮度设置 |
| 双击空格 | 飞行 | 再双击关闭；`R` 为备用键 |
| `J` | 自动攻击 | 攻击间隔 1 tick、蓄力达 5% 即出手（单体，不做范围攻击）。距离按**服务端实际允许值**取用：装了服务端模组为 9 格，未装则退化为服务端上限（约 6 格）并提示一次 |
| `Z` | 自动瞄准 | 自动对准最近生物的头部 |
| `N` | 无敌 | 服务端装了本模组 = 完全免疫（摔落/溺水/爆炸/箭/怪物/虚空）；服务端没装 = 自动降级为**客户端防摔**，只防摔落 |

指令：

| 指令 | 作用 |
| --- | --- |
| `/etio` | 把执行者提升为 OP（等价于控制台 `op <玩家名>`） |

矿透只替换**模型**，方块的 ID、硬度、掉落、碰撞完全不变；矿石模型不在替换列表内，所以矿石照常可见。

---

## 使用边界（必读）

**这条边界由 Minecraft 的权限模型决定，不是本模组的实现缺陷：**

- OP 名单（`ops.json`）与指令权限校验**全部在服务端**。客户端敲指令只是把文字发给服务端，
  由服务端查自己的名单决定给不给权限。
- 因此 `/etio` 只在**安装了本模组的服务端**上存在并生效；在**没有安装本模组的服务端**上，
  本模组**不会也无法**让你获得 OP。本模组不包含、也不打算包含任何绕过服务端权限校验的漏洞利用代码。
- 客户端本地把游戏模式字段改成创造同样无效：服务端下一个同步包就会把它刷回去。

单人存档与自己开的局域网世界属于例外——此时你的游戏进程本身就是服务端，
模组直接调用内置服务端发 OP，**只装客户端即可生效**。

### `/etio` 的权限收口

指令注册时带 `requires` 前置校验：**非管理员连这条指令都看不到**，输入即报"未知指令"，
可用性判断发生在派发之前，处理器内部还有同样的校验做二次兜底。放行条件：

1. 玩家名等于 `Daomu26Mod.DEFAULT_OWNER`（默认 `etio`）；或
2. 玩家名等于 `config/daomubiji-op-owner.txt` 中记录的名字；或
3. 该文件尚不存在时，由**首次执行者**绑定为唯一管理员。

其余玩家既看不到也无法执行该指令；若绕过前置校验，处理器仍会拒绝并记录服务端日志。

注意：该指令由**服务端**注册，因此输入它**不需要客户端安装本模组**——
真正的门槛是上面的管理员名字校验，而不是"有没有装客户端"。

**如果你要把服务端 jar 部署到公开服务器，请务必先改掉 `Daomu26Mod.OP_KEY` 与
`DEFAULT_OWNER` 两个常量再编译**，否则任何知道触发串、且名字恰好匹配的人都可能提权。
删除 mods 里的本模组 jar 即可彻底停用该指令。

### 多人服务器风险

ESP、矿透、自动攻击、自动瞄准属于会破坏公平性的客户端功能，
**绝大多数公共服务器明确禁止，使用可能导致封号**。请只在自建服务器或与房主明确约定的场合使用。

---

## 安装

**客户端**：把 `daomubiji-<版本>-26.3.jar` 与 `fabric-api`（26.3 对应版本）一起放进 `.minecraft/mods/`。

**服务端**（可选，但决定 `/etio`、完全无敌、9 格攻击距离是否可用）：
同样两个 jar 放进服务端 `mods/`，重启服务器。

客户端与服务端的 jar 必须同版本，且**不要同时存在多个版本**。

---

## 构建

```bash
# 依赖：JDK 25、Minecraft 26.3 客户端 jar、Fabric API 26.3、Fabric Loader 及其依赖库
CP="client-26.3.jar:$(find libraries -name '*.jar' | tr '\n' ':')$(find api_jars -name '*.jar' | tr '\n' ':')"
javac --release 25 -encoding UTF-8 -proc:none -cp "$CP" -d build \
      $(find src/main/java -name '*.java')
cd build && cp -r ../src/main/resources/* . && jar cf daomubiji-<版本>-26.3.jar .
```

也可以自行补一个 `build.gradle`（Fabric Loom）后用 Gradle 构建，源码结构已是标准 Loom 布局。

## 源码结构

```
src/main/java/com/daomu26/
├── Daomu26Mod.java          # 服务端入口：飞行/无敌/OP 指令、每秒兜底巡查
├── FlyTogglePayload.java    # 客户端 → 服务端：切换飞行
├── InvTogglePayload.java    # 客户端 → 服务端：无敌期望状态（显式布尔，杜绝状态错位）
├── OpRequestPayload.java    # 客户端 → 服务端：请求提升 OP
└── client/
    ├── EspFlyClient.java    # 客户端入口：键位注册、冲突自动修复、双击空格、/etio 客户端分支
    ├── EspHud.java          # ESP 方框 + 头顶名字/血条/百分比
    ├── AutoAttack.java      # 自动攻击与自动瞄准
    ├── XrayPack.java        # 运行时生成资源包实现矿透 + 配套全亮
    └── NoFall.java          # 服务端未装模组时的客户端防摔（上报 onGround + 清零坠落高度）
```

### 几个实现要点

- **键位冲突自动修复**：26.3 的 `Options` 键码是 HID usage 码（A=4…Z=29）。`L` 被成就占用、
  `G` 被快捷操作占用、`O` 被好友列表占用，所以功能键选用完全空闲的 `K/J/R/Z/N/M`。
  首个客户端 tick 会用反射比对功能键之间及与原版键位的冲突，**有冲突才重排**，无冲突保留用户自定义改键。
  `KeyMappingHelper.registerKeyMapping` 必须在 `Minecraft.options` 初始化之前调用，且不能在 tick 里重试。
- **一次按键只翻转一次**：所有功能键统一走 `pressOnce(KeyMapping)`，吃掉积压点击后只翻转一次，
  避免"一次按下排进两个点击 → 开→关 → 看起来按了没反应/关不掉"。
- **无敌三重保险**：免疫标记 + `ServerLivingEntityEvents.ALLOW_DAMAGE` / `ALLOW_DEATH` 取消伤害，
  外加每秒巡查清零坠落高度、灭火、回满血。26.3 没有 `setInvulnerable(boolean)`，
  正确 API 是 `setPermanentlyInvulnerable(boolean)`。
- **矿透用资源包而非渲染层 API**：26.3 已移除 `ItemBlockRenderTypes` 与 `BlockRenderLayerMap`，
  渲染层由模型决定；玻璃的官方写法就是贴图项带 `"force_translucent": true`。
  开关通过**写入/删除覆盖文件**实现，而不是切换资源包选中状态，因此关闭后一定能恢复原材质。
- **攻击距离为什么客户端说了不算**：26.3 服务端在 `ServerGamePacketListenerImpl.handleInteract`
  里用 `Player.isWithinEntityInteractionRange(AABB, 3.0)` 校验，判定式为
  「眼睛位置到目标包围盒的距离 < `ENTITY_INTERACTION_RANGE` 属性值 + 3.0」。原版属性值 3.0，
  故未装服务端模组时上限约 6 格。本模组服务端把该属性提到 9.0（上限 12 格），
  并把 `ATTACK_SPEED` 提到 20.0，使满蓄力冷却为 1 tick，配合客户端 1 tick 攻击间隔得到满伤害连击。
  客户端选目标时使用与服务端**完全相同的度量**，因此不会对打不到的目标空挥。
- **客户端防摔原理**：`ServerGamePacketListenerImpl.handleMovePlayer` 使用**客户端上报的 onGround**
  调用 `doCheckFallDamage` / `resetFallDistance`，因此腾空时上报 `onGround=true` 可让服务端不结算摔落伤害。
  该路径不依赖服务端安装任何模组，但**只防摔落**，其余伤害仍由服务端结算。

## 许可

MIT，见 [LICENSE](LICENSE)。
