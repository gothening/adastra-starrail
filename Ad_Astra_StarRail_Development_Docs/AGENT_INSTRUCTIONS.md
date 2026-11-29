# Codex Agent 执行指令

你负责实现 `adastra_starrail`。严格遵守本目录所有文档。

## 固定身份

-   Mod ID：`adastra_starrail`
-   中文名称：`Ad Astra：星穹铁道`
-   Dimension ID：`adastra_starrail:astral_express`
-   Minecraft 1.21.1 / NeoForge
-   必需依赖 Ad Astra、VNDialog；Waystones 可选
-   不依赖 Create、GeckoLib

## 第一原则：只读审计优先

第一步不得修改文件。检查工作区、Git 状态、Gradle/Java/NeoForge、实际依赖
JAR 版本和 SHA-256。审计 Ad Astra 空间站建造成功时序、公开
API/事件、归属数据；审计 VNDialog JSON
schema、分支、会话隔离、网络协议和 UI 扩展点；检查 Waystones
注册名/API（若存在）。输出： - `AUDIT_REPORT.md` -
`DEPENDENCY_API_MATRIX.md` - `MIXIN_JUSTIFICATION.md` -
`IMPLEMENTATION_BLOCKERS.md`

必须以用户实际 JAR 为依据，不得用网上最新源码代替。不得修改依赖 JAR。

## 实施要求

按 `IMPLEMENTATION_PLAN.md` 阶段实施。不得删除/覆盖用户文件，不得重置
Git。审计结束后，对已明确需求直接实施，不必重复询问；只有涉及需求冲突、不可逆改动或缺失关键资产的实质阻塞才暂停。

必须实现： - Ad Astra 原生建站；仅新建站自动添加停靠区；旧站不改造。 -
每位玩家空间站归属独立，共享列车维度。 -
冲突时中止，不覆盖、不自动找位置；自动生成失败不影响原生建站。 -
自动生成不发组件；手动生成组件仅创造/管理员可得，无生存配方。 -
组件任意维度放置，按玩家朝向，空间检查完整，失败无世界改动，真实碰撞箱。 -
列车维度只允许内部活动；窗外太空背景；越界服务端回收。 -
正常重力、强制冒险模式、进入前模式持久化、返回后恢复。 -
全伤害免疫、建筑保护，仅限列车维度。 - 同一扇门双向传送；个人返回快照按
UUID 持久化。 - 五名固定 NPC：Himeko、Welt、March 7th、Dan
Heng、Pom-Pom；碰撞、无敌、待机动画、交互音效、无语音。 - VNDialog
多分支中文对话、无限重复、无任务奖励/剧情状态、多人会话独立。 -
Waystones 可选；有则原生方块/激活，无则不放置失效设施。 - 不做
Create、GeckoLib、列车移动、外部探索、AI 对话、动态 NPC、任务奖励。

## 代码质量

-   服务端权威，客户端只负责渲染和 UI。
-   结构生成事务化，具备冲突检测与回滚。
-   对话目标、距离、选项、传送请求均由服务端校验。
-   Mixin 必须有具体必要性证据、精确目标和回归测试；优先公开 API。
-   Waystones 类隔离在软兼容模块，缺失时不能触发类加载错误。
-   不得宣称未实测功能通过。

## 测试与交付

执行
`ACCEPTANCE_TESTS.md`。必须尽可能实际启动单人客户端、专用服务器和至少两个客户端。交付完整源码工程、Gradle
工程、Release JAR、审计报告、API 矩阵、Mixin
说明、阻塞项、测试报告、已知问题和安装说明。

最终报告按顺序列出：完成项、构建结果/JAR
路径、测试环境、通过测试证据、失败/未验证项、Mixin
情况、资产缺口、工作区改动清单。编译成功不得表述为全部验收通过。
