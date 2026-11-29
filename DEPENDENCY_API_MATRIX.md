> 2026-11-10 交接状态更新
>
> 核心工程已实现并构建。独立专服有、无 Waystones 均完成 26 项自动检查，真实双客户端和单人流程证据见 TEST_REPORT.md。仅按当前独立工程与用户提供的实际 JAR 接续。早期跨范围读取本机整合包属于范围判断错误，相关旧记录保留作历史，旧路径不得作为目标机搜索或依赖来源。当前阻塞集中于最终美术、完整生存路线和长期验收。
>
> VNDialog 原生命令包的非管理员提权入口已由本模组公开 CommandEvent 防护并在专服测试中检查。旧记录中“风险仍无防护”的描述已过时，其他依赖版本尚未验证。

# 实际依赖 API 矩阵

日期：2026-11-10。用户补充 JAR 后的实际结论优先于下方保留的初始矩阵。

| 能力 | 当前核验结论 | 接入方案 |
| --- | --- | --- |
| Ad Astra metadata/hash | 1.16.26 / ad_astra，哈希见 AUDIT_REPORT.md | 锁定实际依赖 |
| 建站成功 | packet Type.lambda$handle$0 先 placeInWorld，再 constructSpaceStation；前者返回值被原生忽略 | 精确包裹该次调用，只对 true 排队，后续 tick 核验归属 |
| 归属 | public getOwnedSpaceStations(UUID, ServerLevel)，Set<SpaceStation>；position 为 ChunkPos | 使用 UUID + dimension + station chunk 幂等键 |
| 正常重力 | GravityApiImpl 对非 planet 维度返回 1 倍 | 列车不登记为 planet |
| VNDialog metadata/hash | 1.0.6-1.21.1 / dialog，哈希见 AUDIT_REPORT.md | 必需依赖准确声明 |
| JSON | 只扫描 data/dialog/dialogs；start/next/target，JSON Component 文本 | 复用 GSON 和 DialogSequence/Entry/Option |
| 服务端会话 | 未发现 NPC/UUID 会话授权；currentEntry 等是 singleton 状态 | 自有 UUID 会话 + 单次 token + entry/option 校验 |
| UI | OptionButton 和模型 API 公开；DialogScreen 私有分支回调无服务端扩展 | 复用 OptionButton，适配 screen 用本模组网络；无 VNDialog Mixin |
| 依赖风险 | 原生 ExecuteServerCommandPacket 将任意客户端命令提权为 2 | 本模组不调用；依赖整体风险另列 KNOWN_ISSUES |

## 初始矩阵（历史，缺包状态已由上表解除）

| 依赖/能力 | 实际证据 | 状态 | 实施约束 |
| --- | --- | --- | --- |
| Ad Astra 版本、mod ID、加载器、SHA-256 | 未定位实际 JAR | 阻塞 | 不生成猜测的依赖声明或调用 |
| 建站请求/成功/登记时序 | 文档仅给 SpaceStationHandler 源码参考；实际二进制缺失 | 阻塞 | 不在预览、失败、客户端同步或站点加载时生成 |
| 归属 UUID、站点锚点、登记/查询 API | 未核验可访问性、方法签名和存储结构 | 阻塞 | 不凭文档类名假设 hook；不得旧站补建 |
| Ad Astra 对自定义维度的重力/氧气/伤害处理 | 未核验配置、维度数据和事件优先级 | 未核验 | 不能宣称列车正常重力/全伤害免疫已成立 |
| VNDialog 版本、mod ID、加载器、SHA-256 | 未定位实际 JAR | 阻塞 | 不猜测 Maven 坐标或 mod ID |
| VNDialog JSON schema、入口、分支/选项 ID | 无实际资源样例与解析器证据 | 阻塞 | 不伪造可加载的 JSON 对话 |
| VNDialog 多人会话隔离/生命周期 | 未追踪 session store、断线和重开路径 | 阻塞 | 必须按玩家验证，不能用共享 NPC 字段储存选项状态 |
| VNDialog 网络协议和服务端验证 | 未核验 packet codec、方向、receiver | 阻塞 | 目标/距离/选项不能信任客户端 |
| VNDialog UI、资源覆盖和扩展 API | 未核验 screen、公开回调、资源位置 | 阻塞 | 暂不决定 UI Mixin |
| NeoForge | 本地 universal JAR 21.1.236 存在、已取 SHA-256 | 候选已定位 | 待与必需依赖匹配后锁定工程版本 |
| Waystones metadata | 实际 21.1.37、mod ID waystones、Balm required | 静态已核验 | 可选兼容仍需用户目标包确认及有/无包启动测试 |
| Waystones 注册名 | ModBlocks.initialize + id 字节码 | 静态已核验 | 原生 `waystones:waystone`；必须保留完整上下部分和 block entity 生命周期 |
| Waystones 放置 API | public static `Optional<Waystone> WaystonesAPI.placeWaystone(Level, BlockPos, WaystoneStyle)` | 签名及委托已核验 | 尚未审计 InternalMethods 实现中的全部副作用/事务边界，不能直接认定回滚安全 |
| Waystones 激活 API | public static `void WaystonesAPI.activateWaystone(ServerPlayer, Waystone)` | 签名及委托已核验 | 原则上保留玩家原生交互激活，不默认自动解锁 |
| Waystones 原生交互 | WaystoneBlock.handleActivation → PlayerWaystoneManager；已激活 → BalmNetworking.openGui | 静态路径已核验 | 不接管原生解锁和菜单 |
| Waystones 缺失时类隔离 | 尚无本项目代码或运行测试 | 未验证 | 后续隔离模块，不从通用/客户端注册直接引用可选类型 |

## 二进制证据复现

工具：`D:\新蒸程\你好新蒸程1.7.2-Server\Oracle-jdk-21\bin\jar.exe` 与 `javap.exe`。

以审计报告中的 Waystones JAR 为 classpath，只读运行：

```text
jar tf <实际Waystones-JAR>
javap -classpath <实际Waystones-JAR> -p net.blay09.mods.waystones.api.WaystonesAPI
javap -classpath <实际Waystones-JAR> -c -p net.blay09.mods.waystones.block.ModBlocks
javap -classpath <实际Waystones-JAR> -c -p net.blay09.mods.waystones.block.WaystoneBlock
javap -classpath <实际Waystones-JAR> -c -p net.blay09.mods.waystones.api.WaystonesAPI
```

这些是已运行命令的参数模板，不是已经启动游戏的证据。依赖版本或哈希变化后必须重新核验。
