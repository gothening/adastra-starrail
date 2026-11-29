> 2026-11-10 交接状态更新
>
> 核心工程已实现并构建。独立专服有、无 Waystones 均完成 26 项自动检查，真实双客户端和单人流程证据见 TEST_REPORT.md。仅按当前独立工程与用户提供的实际 JAR 接续。早期跨范围读取本机整合包属于范围判断错误，相关旧记录保留作历史，旧路径不得作为目标机搜索或依赖来源。当前阻塞集中于最终美术、完整生存路线和长期验收。
>
> VNDialog 原生命令包的非管理员提权入口已由本模组公开 CommandEvent 防护并在专服测试中检查。旧记录中“风险仍无防护”的描述已过时，其他依赖版本尚未验证。

# Mixin 必要性审查

日期：2026-11-10。用户补包后：批准工程内一个有二进制依据的精确 Ad Astra 建站 Mixin；无 VNDialog/Waystones Mixin。下文原始未取包结论保留为历史。

## 当前必要目标：StationConstructionMixin

- 需求：只在原生结构放置成功后、归属登记完成后处理新建站；不能对旧站或原生失败流程生成。
- 包版本/哈希：Ad Astra 1.16.26，`B8D1441E284DB2E1E8CE5FFE739452633C90725312E476DB8D8A0A4B64126856`。
- 已审计 API：SpaceStationHandler 公共查询可验证归属，但 constructSpaceStation 仅登记且不知 placeInWorld 返回值；AdAstraEvents 没有建站成功事件。
- 目标类：`earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket$Type`。
- 目标方法：`lambda$handle$0(Learth/terrarium/adastra/common/network/packets/ServerboundConstructSpaceStationPacket;Lnet/minecraft/world/entity/player/Player;)V`。
- 唯一调用点：`StructureTemplate.placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z`。
- 方式：窄范围 Redirect 调用原方法并原样返回结果；仅 true 时排队。后续服务器 tick 只读公共归属 API，确认登记后独立事务生成；自己的失败捕获并通知，不回滚原生站点。
- 线程：依赖原建站处理的服务端执行上下文；附属写入只能在服务器 tick。
- 适用版本：metadata 固定已审计版本；required mixin/defaultRequire=1，目标不匹配则拒绝启动，避免静默伪装集成成功。
- 回归要求：原生 false/exception 不排队；true 但无归属不生成；旧站不生成；双玩家各自生成；冲突不修改；重启幂等；附属故障不传播。尚未实测的条目必须保持未验证。

VNDialog 复用公开模型/OptionButton，并新增本模组会话层；不修改依赖服务端协议。其原生命令包风险仍存在，不能宣称通过本模组适配层已经修复依赖本身。

## 初始审查（历史）

## Ad Astra 建站成功接入

- 需求：仅在原生新建站成功且归属登记完成后，按玩家 UUID 与站点锚点幂等尝试生成停靠区；附属结构失败不得影响原生站点。
- 已检查证据：开发文档的约束；未获得实际 Ad Astra JAR。
- 未能检查：实际公开事件、方法、访问级别、线程、建造成功时序、保存与同步路径。
- 结论：**Mixin 必要性无法判定，禁止先写注入再补证据。** 文档的 SpaceStationHandler 名称不是二进制目标证据。

## VNDialog UI

- 需求：复用 VNDialog 分支/会话和 UI，提供符合目标风格的中文文本框/选项。
- 已检查证据：开发文档；未获得实际 VNDialog JAR。
- 未能检查：资源覆盖、screen factory、渲染回调、公开 API。
- 结论：**未证明需要 Mixin。** 不向服务端会话逻辑注入；先审计公开扩展途径。

## Waystones

实际候选 21.1.37 已发现公开放置 API、原生方块和原生交互激活路径。目前没有需要新增 Mixin 的证据；尚未完成运行回归。依赖包自带的 mixin 配置不代表本项目需要添加 Mixin。

## 将来新增 Mixin 的必要记录

每个目标必须补齐：用户实际包版本与 SHA-256、公开 API 搜索结果及不可用原因、目标类/方法/描述符、注入位置与线程、兼容版本范围、目标匹配失败行为、原生流程不受干扰的证据及回归测试。回归至少包括新/旧站、失败建站、重复同步、双人归属、结构冲突与服务端重启；UI 则覆盖重复打开和双人独立会话。
