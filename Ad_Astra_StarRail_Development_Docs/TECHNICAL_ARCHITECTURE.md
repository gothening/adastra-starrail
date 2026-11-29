# 技术架构与实现约束

## 分层

-   `common/registry`：维度、方块、物品、实体、声音注册。
-   `common/station`：Ad Astra 新空间站接入。
-   `common/structure`：结构检测、旋转、事务式放置。
-   `common/travel`：门、传送、玩家状态快照。
-   `common/protection`：冒险模式、无敌、建筑保护、边界。
-   `common/npc`：NPC 服务端实体与锚点。
-   `common/dialogue`：VNDialog 适配层。
-   `common/compat/waystones`：可选软兼容。
-   `client/render`：NPC 与窗外背景渲染。
-   `client/screen`：仅必要的 UI 扩展。
-   `resources/assets` 与 `resources/data`：模型、纹理、结构和对话资源。

## Ad Astra 接入策略

先审计用户实际
JAR，找到空间站建造成功并登记归属的准确时机。优先公开事件/API；没有可用事件时检查公开方法与数据存储；最后才考虑窄范围
Mixin。不能在预览、建造失败或客户端同步时生成停靠区。幂等键至少包含玩家
UUID 与空间站锚点。结构生成失败不能破坏 Ad Astra 原生建站结果。

公开源码可见 `SpaceStationHandler` 按 UUID
存储空间站集合，但必须以实际依赖 JAR
核验：[源码参考](https://github.com/terrarium-earth/Ad-Astra/blob/1.21.1/src/main/java/earth/terrarium/adastra/common/handlers/SpaceStationHandler.java)。

## 结构放置服务

统一服务接收世界、原点、旋转、结构资源
ID、放置策略和调用者。预先检查完整旋转包围盒、世界边界、高度、区块、方块占用、实体占用、权限和支撑条件。失败时不写入任何方块。成功时按变更清单放置并记录结构实例；中途异常回滚或保留可恢复事务日志。禁止自动清空冲突区域。

## 玩家状态持久化

按玩家 UUID
保存来源维度、坐标、朝向、空间站归属、原游戏模式、进入状态和数据版本。进入前先保存，再切模式和传送；退出先验证返回点，再恢复模式，最后清理状态。处理断线、重启、重复点击、无记录异常进入和返回点失效。

## 列车边界

服务端维护合法内部区域（AABB/多个区域）。对移动、传送和维度切换进行轻量检查。越界后强制送回安全点并清理异常速度。覆盖命令传送、末影珍珠/传送物品、死亡重生和其他模组传送路径。客户端渲染不能作为安全边界。

## VNDialog

先审计实际 JAR 的 JSON schema、会话状态、选项回调、网络包和 UI
扩展点。通过本模组适配层隔离依赖。每个玩家独立会话；服务端校验交互距离、NPC
和选项 ID。优先公开 API/资源覆盖；Mixin 仅用于必要 UI
层，不应侵入服务端会话逻辑。

## Waystones

通过软依赖检测隔离引用；仅安装时加载兼容类。核验真实方块注册名和激活流程。未安装时不得加载
Waystones 类型或放置失效方块。

## Mixin 门槛

每个 Mixin 必须记录：需求、已检查
API、不可用原因、目标类/方法/描述符、注入时机、版本范围、失败行为和回归测试。禁止预防性大范围注入。
