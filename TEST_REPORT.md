# 独立测试记录

环境为 Windows、Temurin 21.0.13、Minecraft 1.21.1、NeoForge 21.1.236，必需模组为用户提供的 Ad Astra 1.16.26 和 VNDialog 1.0.6。独立工程使用官方发布的构建工具和经过哈希核验的依赖。

| 测试 | 实际结果 | 证据 |
| --- | --- | --- |
| Gradle 构建 | 通过，生成开发版模组及源码 JAR | audit/qa-build.log |
| 事务与四方向旋转 | 11 项通过 | audit/independent-core-tests.log |
| 资源检查 | 两种结构、五组中文对话和模型文件通过静态检查 | audit/independent-asset-tests.log |
| 独立专服，无 Waystones | 26 项通过，包含重启读取持久化记录 | audit/standard-restart.log |
| 独立专服，带 Waystones 21.1.37、Balm 21.0.63 | 26 项通过，包含原生方块右键激活 | audit/waystones.log |
| 单人客户端 I1 | 已载入测试存档，使用测试门进入列车、切换冒险、与帕姆对话、收到分支回复、经门返回个人坐标并恢复生存。修复对话框绘制顺序后重新完成全流程 | audit/client-ExpressSolo.log、run/ExpressSolo/screenshots/dialogue.png |
| 双客户端 I2 | 14:42:36 与 14:43:32 两个测试身份相继登录专服，在同一列车中相互可见；与同一帕姆选择不同选项，收到分支回复。14:43:39 两人均回到自己的出发点，分别恢复生存和创造 | audit/real-multiplayer.log、audit/client-ExpressOne.log、audit/client-ExpressTwo.log |

客户端由单独的测试插件操作游戏交互。专服与单人游戏均通过实际 Minecraft 客户端与模组包运行。真实客户端流程使用预设测试门；原生建站、旧站与冲突、站主归属、模拟玩家传送和两种 Waystones 配置另由专服自动测试覆盖。完整生存建站路线、长期运行和最终美术仍待验收。

双客户端录制后发现背景模糊盖住了对话正文，已经修正绘制顺序。更新包在单人客户端通过复验，截图中姓名、台词与四个选项均可读。双客户端记录对应修复前版本。最新开发包 SHA-256 为 `7D9D5B10C16D3AF20AFA87A79240F483C291FC5088A4A72008BC15A495E980F3`。本次测试仅使用独立项目环境。
