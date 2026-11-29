> 2026-11-10 交接状态更新
>
> 核心工程已实现并构建。独立专服有、无 Waystones 均完成 26 项自动检查，真实双客户端和单人流程证据见 TEST_REPORT.md。仅按当前独立工程与用户提供的实际 JAR 接续。早期跨范围读取本机整合包属于范围判断错误，相关旧记录保留作历史，旧路径不得作为目标机搜索或依赖来源。当前阻塞集中于最终美术、完整生存路线和长期验收。
>
> VNDialog 原生命令包的非管理员提权入口已由本模组公开 CommandEvent 防护并在专服测试中检查。旧记录中“风险仍无防护”的描述已过时，其他依赖版本尚未验证。

# 阶段 0 只读审计报告

审计日期：2026-11-10（Asia/Shanghai）。状态：**用户已补充两个实际必需依赖；二进制审计已补齐到可开始工程实施的程度。下文原始搜索记录保留为历史，当前结论以本节补充为准。**

## 本轮补充审计（用户提供 JAR 后）

只读核验后才创建工程、复制开发依赖和保存证据；源 JAR 未修改。

| 依赖 | 实际路径 | metadata 版本 / mod ID | SHA-256 |
| --- | --- | --- | --- |
| Ad Astra | `D:\Downloads\adastra-1.21.1-1.16.26-neoforge.jar` | 1.16.26 / `ad_astra` | `B8D1441E284DB2E1E8CE5FFE739452633C90725312E476DB8D8A0A4B64126856` |
| VNDialog | `D:\Downloads\[VN对话框引擎] VNDialog-1.0.6-1.21.1.jar` | 1.0.6-1.21.1 / `dialog` | `743BD04532C77A33877C54C22A3F564444CCD1E05B07DF62951A83FF810386CB` |

Ad Astra metadata 要求 resourcefullib >=3.0.0、resourcefulconfig >=3.0.0、common_storage_lib >=0.0.10。VNDialog metadata 要求 NeoForge >=21、Minecraft [1.21.1,1.22)。项目将 Minecraft 固定 1.21.1，依赖锁定到已审计版本。

### Ad Astra：真实建站时序

证据：`audit/evidence/adastra-javap.txt`，类 `ServerboundConstructSpaceStationPacket$Type` 私有静态 `lambda$handle$0(packet, Player)`：

1. 检查 ServerLevel/ServerPlayer、planet/orbit、isSpace、canTeleportToPlanet、Cadmus claim、recipe、附近空间站、材料。
2. 字节码偏移 173–176 consumeIngredients。
3. 以玩家当前 chunk 中心减模板 X/Z 尺寸一半、Y=100 计算原点，增加 portal chunk ticket。
4. 偏移 275–296 调用 StructureTemplate.placeInWorld；299 **pop 掉 boolean 返回值**。
5. 偏移 300–307 调用 SpaceStationHandler.constructSpaceStation 登记归属。
6. 随后记录原生来源、land 玩家，并做 Cadmus claim。

SpaceStationHandler.constructSpaceStation 本身只按玩家 UUID 向 Set 加入 `(玩家 chunkPosition, name)`；不能单独把该方法 RETURN 当成结构成功证据。getOwnedSpaceStations(UUID, ServerLevel) 和 getAllSpaceStations(ServerLevel) 是 public static，可用于后续验证。AdAstraEvents 公开列表仅有氧气/温度/重力/酸雨/环境事件，没有建站成功事件。

接入设计：只在该精确建站调用点包裹原生 placeInWorld，保留原参数、返回值和原生异常；只有返回 true 才登记待处理项。服务端后续 tick 再核实该 UUID 对应站点已登记，才尝试附属结构。失败/异常的附属逻辑不能向原生调用栈传播。禁止扫描既有站点补建。Mixin 必要性见 MIXIN_JUSTIFICATION.md。

GravityApiImpl.getGravity(ResourceKey) 对未定义为 Ad Astra planet 的维度采用 9.807/9.807=1 的正常重力；本项目不把列车维度登记成 planet，也不改原生空间站环境。

### VNDialog：schema、会话、网络、UI

证据：`audit/evidence/vndialog-javap.txt`、`vndialog-models.txt` 和 JAR 中 `data/dialog/dialogs/test_dialog.json`。

- DialogManager 的资源加载器只接受 namespace `dialog`，路径 `dialogs` 下的 JSON；资源必须置于 `data/dialog/dialogs/`。
- DialogSequence 字段 id/title/description/entries，`startId` 注解对应 JSON `start`。DialogEntry 有 id、speaker/text（JSON Component）、portraits、`next`、options 等。DialogOption 的 targetId 对应 `target`，命令列表实际注解是 **`commands`**；内置示例却写 `command`，不能把示例中全部字段当作正确 schema。
- 公开 `getFirstEntry/findEntryById/getNextEntry`、entry/option getters 可复用；选项没有独立 ID，适配层使用当前 entry ID + 索引，并逐次发放会话 token。
- DialogManager 是 singleton，currentSequence/currentEntry/history 是客户端推进状态；不是以 UUID 为键的服务端交互会话。服务端适配层应保存每玩家独立会话，禁止复用这些全局 current 字段。
- RequestDialogPacket 接受字符串 ID，只做序列查找/发送，不验证 NPC、距离或交互权限；不能用它作为本模组授权入口。
- NetworkHandler 注册 C2S ExecuteServerCommandPacket 和 RequestDialogPacket。ExecuteServerCommandPacket handler 在 enqueueWork 后，将客户端字符串交给 `createCommandSourceStack().withPermission(2).withSuppressedOutput()` 执行，未发现会话/命令白名单检查。这是实际依赖自身的权限风险；本模组不调用此通道，也不能把依赖风险当作已修复。
- DialogScreen 构造器、OptionButton 构造器和模型访问器公开；选项创建/回调和当前状态私有。实现采用独立的服务器会话适配层，复用 VNDialog 模型解析/分支查询与 OptionButton UI，不侵入依赖的服务端会话逻辑，不添加 VNDialog Mixin。

Gradle 官方 MDK 模板已核查：ModDevGradle 2.0.148 / wrapper Gradle 9.2.1；项目显式使用本机 Java 21。官方框架文档仅用于工程/API 配置，不替代用户依赖审计：<https://docs.neoforged.net/docs/1.21.1/gettingstarted/>、<https://docs.neoforged.net/docs/1.21.1/networking/payload/>。

## 范围与操作边界

用户授权从 `D:\Downloads\Ad_Astra_StarRail_Development_Docs.zip` 解压开发文档，按其中 AGENT_INSTRUCTIONS.md 先审计再实施。解压是审计前的资料准备；解压后至本轮审计取证结束没有修改工作区、依赖 JAR 或已有整合包。此报告及其他交付记录在只读取证结束后创建。

开发基线保留于 `Ad_Astra_StarRail_Development_Docs/`，七份文档均已阅读。文档内外部源码链接仅作参考，本轮没有读取网络源码或以网络发行版本替代实际依赖。

## 工作区与文件冲突

- 初始 `D:\Ad_Astra` 为空，无源码、模型、结构、配置、Gradle 文件或隐藏 Git 仓库。
- `git status --short --branch` 返回 `fatal: not a git repository (or any of the parent directories): .git`。
- 未初始化 Git、未重置历史、未覆盖或删除用户文件。
- ZIP 含七个 Markdown 文件，路径均在 `Ad_Astra_StarRail_Development_Docs/` 内，无源码、JAR、图片、Blockbench 或结构模板。
- ZIP SHA-256：`8C2EF284DCE4020BA18B2F85A2416133DF90709AFD7F59A9F7F8F2C6546D73E4`。

## Java、Gradle、NeoForge

| 项目 | 实测结果 | 含义 |
| --- | --- | --- |
| PATH Java / javac | Microsoft OpenJDK 25.0.4；`D:\Program Files\Microsoft\jdk-25.0.4.7-hotspot\bin` | 不能把默认 Java 当成本项目已经配置的工具链 |
| 本机 Java 21 | `D:\新蒸程\你好新蒸程1.7.2-Server\Oracle-jdk-21\bin\java.exe -version`：21.0.3+7-LTS-152 | 后续构建可显式选择；本轮没有改全局环境变量 |
| Gradle | PATH 无 `gradle`，工作区无 wrapper | 尚未建立或执行构建 |
| 其他工程 wrapper | `D:\Downloads\voxy.1.7.2\voxy-src\voxy-mc_1211-sodium0.8.12\gradle\wrapper\gradle-wrapper.properties` 指向 Gradle 9.4.1 | 仅发现配置，未运行，不能据此宣称适用于本项目 |
| 已有整合包 NeoForge | `D:\新蒸程\你好新蒸程1.7.2-Server\libraries\net\neoforged\neoforge\21.1.236\neoforge-21.1.236-universal.jar` | 本地候选版本，不等于用户已选定的开发目标版本 |

该 NeoForge universal JAR SHA-256：`325B3CE5098EA46BFC29E903E14420EA3DC253FCA024F0896E3BCE741B1D911A`。同目录也存在 server JAR。本轮没有启动原有服务器或读取、修改其世界。

## 必需依赖搜索

使用 `rg --files --hidden --no-ignore` 在以下存在的目录中按文件名检索 Ad Astra、VNDialog、Waystones、NeoForge 和工具链：

- `D:\新蒸程`
- `D:\Downloads`（含 `你好，新蒸程！V1.7.2` 与 voxy 开发目录）
- `D:\14453`
- `D:\Codex`
- `D:\Program Files\Microsoft`（工具链）

另尝试访问 `C:\Users\14453\AppData\Roaming\.minecraft`，目录读取被拒绝，**不能排除其中存在依赖**。搜索不是全盘穷举，不能据此断言用户未安装所需模组。

为避免中文或重命名文件漏检，另只读打开 `D:\新蒸程\你好新蒸程1.7.2-Server\mods` 下全部 **251 个 JAR**，检查 `META-INF/neoforge.mods.toml`、`META-INF/mods.toml`、`fabric.mod.json` 中的相关标识。未发现声明 Ad Astra 或 VNDialog 的候选。包含 Waystones 字样的其他两个包是 `ftbxmodcompat` 和 `waystonessable`，不是必需依赖。

**Ad Astra 和 VNDialog 的实际 JAR 均未定位，因此它们的版本、SHA-256、metadata、API 和运行行为均未核验。** 不填造版本、不猜测 VNDialog mod ID/schema、不根据文档中的类名建立 Mixin。

## Waystones 实际二进制证据

本机候选：`D:\新蒸程\你好新蒸程1.7.2-Server\mods\[传送石碑／指路石] waystones-neoforge-1.21.1-21.1.37.jar`。

- SHA-256：`F7864120E9474519140BEB6F136314D0A3D9A5E8AB45B5951359E22049D0A14B`。
- `META-INF/neoforge.mods.toml`：`modId="waystones"`，`version="21.1.37"`，`modLoader="javafml"`。
- metadata 依赖：Minecraft `[1.21,)`、NeoForge `[21-beta,)`、Balm `[21.0.39,)`，均 required。该声明不代表本附属模组应采用相同的宽版本范围。
- `jar tf` 确认 WaystonesAPI、ModBlocks、WaystoneBlock、WaystoneBlockEntity 和 `assets/waystones/blockstates/waystone.json` 存在。
- Java 21 `javap -c -p`：`ModBlocks.initialize(BalmBlocks)` 将字符串 `waystone` 交给 `id(String)` 后注册；`id` 用命名空间 `waystones` 调用 `ResourceLocation.fromNamespaceAndPath`，因此该包原生方块 ID 是 **`waystones:waystone`**。
- `WaystonesAPI.placeWaystone(Level, BlockPos, WaystoneStyle)` 返回 `Optional<Waystone>` 并委托 InternalMethods；`activateWaystone(ServerPlayer, Waystone)` 为 public static。
- `WaystoneBlock.handleActivation(...)` 先查询 PlayerWaystoneManager 的激活状态：未激活时走原生 activateWaystone；已激活且玩家是 ServerPlayer 时取得 selection menu provider，并通过 BalmNetworking 打开 GUI。

以上只证明这个候选包的静态接口和可见字节码路径；未执行方块放置、原生激活、软依赖缺失或联机测试，也尚未确认它就是用户打算采用的目标包。

## 审计门槛与后续

1. 定位用户实际 Ad Astra / VNDialog JAR 与目标运行目录，核验两者 metadata、SHA-256、Minecraft/加载器匹配及传递依赖。
2. 从 Ad Astra 字节码确定建造成功、结构写入和归属登记顺序，找公开事件/API，明确幂等键及旧站排除方式。
3. 从 VNDialog 实际资源与字节码追踪 schema、分支、每玩家会话、服务端选项验证、网络包方向及 UI 扩展点。
4. 更新 API 矩阵和 Mixin 必要性结论，解除实施门槛后按阶段 1 起顺序开发。
5. 确认布局参考和原创模型资产路径；这些资源缺口不单独阻止工具链准备，但阻止声称视觉成品符合规格。

未启动客户端或服务器，未生成 Release JAR，未将静态审计写作游戏验收通过。
