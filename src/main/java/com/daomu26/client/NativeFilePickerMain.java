package com.daomu26.client;

import java.awt.FileDialog;
import java.awt.Frame;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * 系统文件选择弹窗的独立进程入口。
 *
 * <p>Minecraft 26.3 默认用 GLFW，JVM 启动时 java.awt.headless=true；如果在游戏进程里
 * 临时打开 AWT，会和 GLFW 的 X11/Windows 事件循环冲突（实测 Linux 下直接 SIGSEGV）。
 * 因此把 AWT 弹窗放到一个只依赖 JDK 的小进程里，选中路径写临时文件，游戏进程只读结果。</p>
 */
public final class NativeFilePickerMain {
    private NativeFilePickerMain() {
    }

    public static void main(String[] args) {
        Path result = null;
        try {
            if (args.length < 2) return;
            Path output = Path.of(args[1]);
            String start = args[0];
            FileDialog dialog = new FileDialog((Frame) null,
                    "选择结构文件 - .nbt / .snbt / .mcstructure / .mbt", FileDialog.LOAD);
            if (start != null && !start.isBlank() && Files.isDirectory(Path.of(start))) {
                dialog.setDirectory(start);
            }
            dialog.setMultipleMode(false);
            dialog.setFilenameFilter((dir, name) -> name != null && supported(name));
            // 全屏 Minecraft 下 FileDialog 很容易被游戏窗口盖住；强制置顶并抢焦点。
            dialog.setAlwaysOnTop(true);
            dialog.setLocationRelativeTo(null);
            dialog.setVisible(true);
            dialog.toFront();
            dialog.requestFocus();
            String file = dialog.getFile();
            String directory = dialog.getDirectory();
            dialog.dispose();
            if (file != null && !file.isBlank()) {
                Path selected = Path.of(directory == null ? "." : directory, file).toAbsolutePath().normalize();
                Files.writeString(output, selected.toString(), StandardCharsets.UTF_8);
            } else {
                Files.writeString(output, "", StandardCharsets.UTF_8);
            }
        } catch (Throwable t) {
            try {
                if (args.length >= 2) {
                    Files.writeString(Path.of(args[1]), "ERROR:" + t.getClass().getSimpleName()
                            + (t.getMessage() == null ? "" : ":" + t.getMessage()), StandardCharsets.UTF_8);
                }
            } catch (Throwable ignored) {
            }
        } finally {
            System.exit(0);
        }
    }

    private static boolean supported(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".nbt") || n.endsWith(".snbt") || n.endsWith(".mcstructure")
                || n.endsWith(".mbt") || n.endsWith(".txt") || n.endsWith(".json");
    }
}
