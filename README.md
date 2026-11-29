# Ad Astra：星穹铁道

Minecraft 1.21.1、NeoForge 21.1.236、Java 21。开发版 0.1.0-dev 为新建地球轨道空间站添加固定停靠区，通过列车门进入共享列车，提供五名乘员的中文分支对话。

## 安装开发版

1. 在客户端与专服的 `mods` 目录中安装 [模组 JAR](build/libs/adastra_starrail-0.1.0-dev.jar)。
2. 两端同时安装 Ad Astra 1.16.26、VNDialog 1.0.6-1.21.1、Resourceful Lib 3.0.12、Resourceful Config 3.0.11 和 Common Storage Lib 0.0.10 的对应 NeoForge 版。
3. 如需原生传送石，两端再安装 Waystones 21.1.37 和 Balm 21.0.63。启动后按 Ad Astra 原生流程新建地球轨道空间站，右键停靠区的列车门。管理员可用 `/starrail component` 领取手动生成组件。

## 工程与验证

跨机接续先执行 `tools/detect_environment.ps1` 并阅读 `handoff/HANDOFF.md`。
复用版本和哈希校验通过的现有资源。缺项先向目标机器用户说明并取得下载审批，
资源准备完成后再继续构建及验证。现有底层下载工具的调用由接续 Agent 按批准范围控制。

使用独立 JDK 21，将上述必需依赖放入工程 `libs`，文件名以 `build.gradle` 为准。Windows 构建命令为 `gradlew.bat assemble`。源码包与安装包均输出至 `build/libs`。独立的客户端测试插件只用于项目测试实例。

[实际测试记录](TEST_REPORT.md) · [已知问题](KNOWN_ISSUES.md) · [依赖审计](AUDIT_REPORT.md) · [依赖接口矩阵](DEPENDENCY_API_MATRIX.md) · [建站 Mixin 说明](MIXIN_JUSTIFICATION.md) · [原始开发文档](Ad_Astra_StarRail_Development_Docs/README.md)
