package com.daomu26.client;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.FutureTask;

/** 调系统原生文件选择框（AWT FileDialog），用于导入材质包 / NBT。 */
public final class FilePicker {
    private FilePicker() {
    }

    public static Path pickZip() {
        return pick("选择材质包（zip）", "zip");
    }

    public static Path pickNbt() {
        return pick("选择 NBT / SNBT 文件", "snbt", "txt", "nbt", "dat", "json");
    }

    public static Path pickAudio() {
        return pick("选择本地音乐（WAV / AIFF / AU / OGG）", "wav", "aiff", "aif", "au", "ogg");
    }

    public static Path pickStructure() {
        return pick("选择原版结构文件（.nbt / .snbt）", "nbt", "snbt");
    }

    public static Path pickSkin() {
        return pick("选择本地皮肤（64x64 或 64x32 PNG）", "png");
    }

    private static Path pick(String title, String... extensions) {
        try {
            FutureTask<Path> task = new FutureTask<>(() -> {
                java.awt.Frame frame = new java.awt.Frame();
                frame.setAlwaysOnTop(true);
                java.awt.FileDialog dialog = new java.awt.FileDialog(frame, title, java.awt.FileDialog.LOAD);
                dialog.setFilenameFilter((dir, name) -> {
                    String lower = name.toLowerCase(Locale.ROOT);
                    return Arrays.stream(extensions).anyMatch(lower::endsWith);
                });
                dialog.setMultipleMode(false);
                dialog.setVisible(true);
                String file = dialog.getFile();
                String dir = dialog.getDirectory();
                frame.dispose();
                if (file == null || dir == null) {
                    return null;
                }
                return new File(dir, file).toPath();
            });
            if (java.awt.EventQueue.isDispatchThread()) {
                task.run();
            } else {
                java.awt.EventQueue.invokeAndWait(task);
            }
            return task.get();
        } catch (Throwable t) {
            return null;
        }
    }
}
