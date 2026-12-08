package com.daomu26.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 结构导入的系统文件选择器（独立进程版）。
 *
 * <p>不直接在当前游戏 JVM 里创建 AWT 窗口：26.3 默认 headless，且 AWT 与 GLFW 共用
 * 原生窗口系统会崩溃。这里启动一个只依赖 JDK 的 NativeFilePickerMain 子进程，
 * 弹出操作系统自己的文件选择框；选中路径通过临时文件回传，再由游戏线程复制/预览。</p>
 */
public final class NativeStructurePicker {
    private static volatile String lastDirectory = System.getProperty("user.home", ".");

    private NativeStructurePicker() {
    }

    public static void choose(Consumer<Path> onSelected, Runnable onFailure) {
        Thread thread = new Thread(() -> {
            Path temp = null;
            try {
                temp = Files.createTempFile("daomubiji-structure-", ".txt");
                List<String> command = new ArrayList<>();
                command.add(javaExecutable());
                command.add("-Djava.awt.headless=false");
                if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) {
                    command.add("-XstartOnFirstThread");
                }
                command.add("-cp");
                command.add(modClassPath());
                command.add("com.daomu26.client.NativeFilePickerMain");
                command.add(lastDirectory == null ? System.getProperty("user.home", ".") : lastDirectory);
                command.add(temp.toString());

                Process process = new ProcessBuilder(command)
                        .redirectErrorStream(true)
                        .start();
                int code = process.waitFor();
                String text = Files.readString(temp, StandardCharsets.UTF_8).trim();
                if (code != 0 || text.startsWith("ERROR:")) {
                    String detail = text.startsWith("ERROR:") ? text.substring(6) : "exit=" + code;
                    runOnGame(() -> {
                        StructureImporter.notify("系统文件弹窗不可用：" + detail + "，已切换内置文件列表");
                        onFailure.run();
                    });
                    return;
                }
                if (text.isEmpty()) {
                    return; // 用户取消
                }
                Path selected = Path.of(text).toAbsolutePath().normalize();
                if (!Files.isRegularFile(selected)) {
                    runOnGame(() -> StructureImporter.notify("文件不存在：" + selected));
                    return;
                }
                if (!StructureImporter.isSupportedFile(selected)) {
                    runOnGame(() -> StructureImporter.notify(
                            "不支持的文件类型：" + selected.getFileName()
                                    + "（支持 .nbt / .snbt / .mcstructure / .mbt）"));
                    return;
                }
                Path parent = selected.getParent();
                if (parent != null) lastDirectory = parent.toString();
                runOnGame(() -> onSelected.accept(selected));
            } catch (Throwable t) {
                runOnGame(() -> {
                    StructureImporter.notify("系统文件弹窗启动失败：" + simpleMessage(t) + "，已切换内置文件列表");
                    onFailure.run();
                });
            } finally {
                if (temp != null) {
                    try { Files.deleteIfExists(temp); } catch (Throwable ignored) { }
                }
            }
        }, "daomubiji-structure-file-dialog");
        thread.setDaemon(true);
        thread.start();
    }

    private static String javaExecutable() {
        String home = System.getProperty("java.home", "");
        String name = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")
                ? "java.exe" : "java";
        return Path.of(home, "bin", name).toString();
    }

    private static String modClassPath() {
        try {
            var container = FabricLoader.getInstance().getModContainer("daomubiji");
            if (container.isPresent()) {
                List<Path> paths = container.get().getOrigin().getPaths();
                if (!paths.isEmpty()) {
                    return paths.stream().map(Path::toString).collect(Collectors.joining(File.pathSeparator));
                }
            }
        } catch (Throwable ignored) {
        }
        return System.getProperty("java.class.path", "");
    }

    private static void runOnGame(Runnable action) {
        Minecraft.getInstance().execute(action);
    }

    private static String simpleMessage(Throwable t) {
        String s = t.getMessage();
        if (s == null || s.isBlank()) return t.getClass().getSimpleName();
        return s.length() > 80 ? s.substring(0, 80) + "..." : s;
    }
}
