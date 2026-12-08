# 构建说明（26.3 合并版）

环境：Linux x86_64 + JDK 25 + Minecraft 26.3 客户端 deobf jar。

本目录的 `build.sh` 是实际构建脚本，使用以下输入：

- `minecraft-clientonly-deobf-26.3.jar`
- `minecraft-common-deobf-26.3.jar`
- Fabric Loader 0.20.1
- Sponge Mixin 0.17.5+mixin.0.8.7
- 26.3 的 libraries/ 与 Fabric API 的 api_jars/

脚本会：

1. 清空 `build/merged`
2. 用 `javac -encoding UTF-8 -proc:none` 编译 `src/main/java` 下全部源码
3. 复制 `src/main/resources` 到输出目录
4. 用 JDK 25 的 `jar` 打出 `daomubiji-debug-26.3-1.79.0.jar`

在别的机器上构建时，把脚本顶部的 `C/K/L/M` 和 `26.3-test` 路径换成自己的对应 jar 路径即可。

产物不包含任何服务端入口；`fabric.mod.json` 的 `environment` 为 `client`。
