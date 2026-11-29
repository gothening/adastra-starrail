# 跨机接续入口

当前版本为 0.1.0-dev，Minecraft 1.21.1，NeoForge 21.1.236，Java 21。
先读 TEST_REPORT.md、KNOWN_ISSUES.md 与原始开发文档。

## 收包检查

先运行 handoff/verify_package.ps1 校验交接文件，再运行环境检测。
主包内 dist 为最新开发版及源码 JAR；libs 内为用户提供的两个实际依赖。
handoff/metadata 为发布清单与下载索引，handoff/download-sources.json 记录已核验发布地址。
可选存档包解压到主包根目录，保留其中 run 目录层级。文件校验应在第一次构建和修改前执行。
本机生成的 environment-report.json 不随包传输，目标机器运行检测后重新生成。

可先安装资源和编译必需项，客户端资源按需要审批准备。
Python 辅助脚本使用 Python 3 和 requests，缺少它们同样先说明并取得安装审批。
Windows PowerShell 如因本机执行策略阻止脚本运行，应说明原因并按目标用户认可的方式处理。
历史报告开头的当前状态优先于旧审计记录。旧日志中的历史路径只作为证据，禁止作为搜索或复用范围。

## 目标机器的资源准备顺序

1. 运行 tools/detect_environment.ps1。此步骤只检查和生成本项目内的检测报告。
2. 检测范围为当前工程、PATH 中的工具、JAVA_HOME、GRADLE_USER_HOME 及用户标准 Gradle 缓存。其他位置只能通过用户明确提供的资源目录加入。保持独立开发范围。
3. 按报告复用已有资源。Java 必须为 21；依赖 JAR 和 Minecraft 文件按 SHA 清单验证。JDK 21 的补丁版本可以不同，记录实际版本。部分缓存只代表候选可用，需要后续离线解析确认。
4. 向用户说明每项缺失资源的用途、固定版本、发布来源、预计下载量和项目内保存位置。区分开发构建所需与客户端测试所需。合并成一份资源清单请求审批，用户可以批准其中一部分。
5. 等待明确审批后，只下载获批项。下载完成逐个校验，失败项记录原因并重试已批准的下载。新增资源或超出批准范围时再次说明并请求审批。
6. 所需资源准备完成后，重新检测，再继续构建和接续验收。缺少客户端测试资源时可以继续已具备条件的源码审阅和构建，客户端验收保持待办。

本次对交接流程的同意，只授权检测与制定下载清单。目标机器的实际下载审批需要在目标机器上获得。

## 检测命令

```powershell
.\tools\detect_environment.ps1
# 用户明确提供额外的独立资源目录时
.\tools\detect_environment.ps1 -ResourceRoots 'E:\MinecraftDevCache'
```

报告写入 handoff/environment-report.json。available 表示通过此项检查，
partial 表示部分资源命中，missing 表示未发现，candidate 表示需要进一步离线核实。
检测结果只覆盖声明范围，missing 不能推断为整台机器不存在资源。

## 获批之后

现有 prepare_server.py、prepare_client.py、prepare_mojang_mirror.py 和 Gradle
可能触发联网。每次使用前，依据本次批准清单确认下载范围。构建可先用
Gradle --offline 检查已有依赖，收集缺项后再请求补充审批。
这些底层工具尚未整合成逐项审批的统一下载器，接续 Agent 必须落实上面的审批步骤。

图形测试先启动专服并确认协议响应，然后启动一个客户端确认登录，再启动第二个。
单人测试另行运行，每次设置超时并清理本项目进程。Minecraft EULA 由目标机用户确认。

## 当前开发边界

真实双客户端已验证同一列车、同一 NPC 的不同分支，以及各自返回来源坐标并恢复游戏模式。
UI 绘制顺序修复后，在单人客户端重新跑通并检查截图。完整生存建站路线、
长期运行、最终高精度 NPC 与列车美术仍待完成。具体证据和包哈希见 TEST_REPORT.md。
