#!/bin/bash
set -e
cd /home/user/Doubao/chats/38453982343708162/daomubiji-26.3-fabric
C=/home/user/.gradle-mod263/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-clientonly-deobf/26.3/minecraft-clientonly-deobf-26.3.jar
K=/home/user/.gradle-mod263/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-common-deobf/26.3/minecraft-common-deobf-26.3.jar
L=/home/user/.gradle-mod263/caches/modules-2/files-2.1/net.fabricmc/fabric-loader/0.20.1/7c7f9831e9f27b303d5d08decb5f4258a9f03296/fabric-loader-0.20.1.jar
M=/home/user/.gradle-mod263/caches/modules-2/files-2.1/net.fabricmc/sponge-mixin/0.17.5+mixin.0.8.7/cef8519a91129d0c21fa03bb9378f0e8ca810e5/sponge-mixin-0.17.5+mixin.0.8.7.jar
CP="$C:$K:$L:$M:$(find /home/user/26.3-test/libraries -name '*.jar' | tr '\n' ':')$(find /home/user/26.3-test/api_jars -name '*.jar' | tr '\n' ':')"
rm -rf build/merged
mkdir -p build/merged
/home/user/jdk-25/bin/javac -encoding UTF-8 -proc:none -cp "$CP" -d build/merged $(find src/main/java -name '*.java')
cp -r src/main/resources/* build/merged/
cd build/merged
/home/user/jdk-25/bin/jar cf /home/user/Doubao/chats/38453982343708162/daomubiji-debug-26.3-1.83.0.jar .
echo BUILT_OK
