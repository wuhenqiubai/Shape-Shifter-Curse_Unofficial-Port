# 按文件迁移 Yarn 源码

根项目提供 `migrateYarnToMojmap`，用于把明确给出的 Yarn 命名 Java 文件转换成当前 Loom 配置使用的命名：

```powershell
.\gradlew.bat migrateYarnToMojmap `
  --files src/legacy/Foo.java,src/legacy/Bar.java `
  --yarn-mappings net.fabricmc:yarn:1.21.1+build.3:v2
```

`--files` 可以重复，也可以在同一参数中用逗号分隔。`--yarn-mappings` 必须明确给出，其 Minecraft 版本必须与根项目的 `minecraft_version` 相同。`--output <目录>` 可以改变结果位置。

默认情况下，无法解析的源码会使任务失败且不发布结果。加入 `--skip-unresolved` 后，任务会保留无法确定名称的引用和其他无法解析的部分，继续改写能够确定的 Minecraft 名称；每个输出文件的未解决诊断数量会写入 `manifest.json`，便于随后在 Mojmap 环境中手工移植不兼容的 API。

任务默认把文件复制到 `build/mapping-migration/yarn-to-mojmap`，按照新包名和公开顶层类型名放置，并写出 `manifest.json`。输入文件不会改变。所有引用都经过 Java 编译器的声明绑定；重载、继承成员、接口默认方法、用户覆写、静态导入、Javadoc 符号链接和常见 Mixin 选择器按其绑定或语法迁移。普通字符串、反射、资源标识符、参数名和局部变量名不会改变。

分析在项目外建立临时的 Yarn 命名类路径。Yarn 映射从 Fabric 仓库解析，目标映射只读取 Loom 为当前项目取得的映射文件；拼接结果只保存在内存中。任务不启用 Gradle 缓存，临时类路径和结果暂存目录在运行后删除，报告与发布物不包含映射表。此规则也意味着测试只能使用人工构造的名称和映射。

这是命名迁移，不是 Minecraft 版本或依赖 API 迁移。无法解析的源码、缺失的目标名称、无法唯一确定的 Mixin 选择器以及改名后的方法冲突都会使任务失败，失败时不会发布部分结果。
