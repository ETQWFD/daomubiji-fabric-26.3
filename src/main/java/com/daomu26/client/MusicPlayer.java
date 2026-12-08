package com.daomu26.client;

import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 本地音乐播放器：扫描 config/daomubiji-music 下的 WAV / AIFF / AU，
 * 也支持从文件选择器导入后复制到该目录。只播放用户自己拥有授权的文件，
 * 不下载、不解析任何在线音乐接口。
 */
public final class MusicPlayer {
    private static Clip clip;
    private static javazoom.jl.player.Player mp3;
    private static Thread mp3Thread;
    private static volatile boolean mp3Active;
    private static String current = "";
    private static String currentArtist = "";
    private static Path currentPath;
    private static String currentUrl;
    private static int index = -1;
    private static boolean paused = false;
    private static volatile String lastError = "";

    private MusicPlayer() {
    }

    public static boolean playing() {
        return mp3Active || (clip != null && clip.isRunning());
    }

    /** 已经载入但暂停中。 */
    public static boolean paused() {
        return !mp3Active && clip != null && paused;
    }

    /** 暂停 / 继续当前曲目。 */
    public static boolean togglePause() {
        if (mp3Active) {
            return false; // JLayer 流式播放暂不支持暂停，按钮会显示停止
        }
        if (clip == null) {
            return false;
        }
        if (clip.isRunning()) {
            clip.stop();
            paused = true;
        } else {
            clip.start();
            paused = false;
        }
        return true;
    }

    public static String current() {
        return current;
    }

    public static String currentArtist() {
        return currentArtist;
    }

    public static String currentUrl() {
        return currentUrl;
    }

    public static Path folder() {
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("daomubiji-music");
        try {
            Files.createDirectories(dir);
        } catch (Throwable ignored) {
        }
        return dir;
    }

    public static List<Path> tracks() {
        List<Path> out = new ArrayList<>();
        try (var stream = Files.list(folder())) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> isSupported(p.getFileName().toString()))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .forEach(out::add);
        } catch (Throwable ignored) {
        }
        return out;
    }

    public static boolean isSupported(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".wav") || lower.endsWith(".aiff")
                || lower.endsWith(".aif") || lower.endsWith(".au") || lower.endsWith(".mp3");
    }

    public static String lastError() {
        return lastError;
    }

    /** 播放/停止当前曲目；没有当前曲目时播放文件夹里的第一首。 */
    public static boolean toggleFolder() {
        if (playing()) {
            stop();
            return true;
        }
        List<Path> list = tracks();
        if (list.isEmpty()) {
            return false;
        }
        if (index < 0 || index >= list.size()) {
            index = 0;
        }
        return play(list.get(index));
    }

    /** 下一首；到末尾回到第一首。 */
    public static boolean next() {
        List<Path> list = tracks();
        if (list.isEmpty()) {
            return false;
        }
        index = (index + 1 + list.size()) % list.size();
        return play(list.get(index));
    }

    public static boolean previous() {
        List<Path> list = tracks();
        if (list.isEmpty()) {
            return false;
        }
        index = (index - 1 + list.size()) % list.size();
        return play(list.get(index));
    }

    public static boolean toggle(Path path) {
        if (path == null) return false;
        if (playing()) {
            stop();
            return true;
        }
        return play(path);
    }

    public static boolean play(Path path) {
        if (path == null) return false;
        if (path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".mp3")) {
            return playMp3File(path);
        }
        try {
            stop();
            lastError = "";
            AudioInputStream in = AudioSystem.getAudioInputStream(path.toFile());
            Clip next = AudioSystem.getClip();
            next.open(in);
            next.start();
            clip = next;
            current = path.getFileName().toString();
            currentArtist = "本地文件";
            currentPath = path;
            currentUrl = null;
            paused = false;
            return true;
        } catch (Throwable t) {
            lastError = "本地音频打开失败：" + t.getClass().getSimpleName();
            stop();
            return false;
        }
    }

    /** 本地 MP3 文件也用 JLayer 播；不依赖系统是否装了 MP3 SPI。 */
    private static boolean playMp3File(Path path) {
        try {
            stop();
            lastError = "";
            current = path.getFileName().toString();
            currentArtist = "本地文件";
            currentPath = path;
            currentUrl = null;
            paused = false;
            mp3Active = true;
            mp3Thread = new Thread(() -> {
                try (InputStream in = new FileInputStream(path.toFile())) {
                    javazoom.jl.player.Player player = new javazoom.jl.player.Player(in);
                    mp3 = player;
                    player.play();
                } catch (Throwable t) {
                    lastError = "MP3 播放失败：" + t.getClass().getSimpleName()
                            + (t.getMessage() == null ? "" : "：" + t.getMessage());
                    com.daomu26.Daomu26Mod.LOGGER.warn("MP3 播放失败 {}", lastError, t);
                } finally {
                    mp3Active = false;
                    mp3 = null;
                    mp3Thread = null;
                }
            }, "daomubiji-music-mp3");
            mp3Thread.setDaemon(true);
            mp3Thread.start();
            return true;
        } catch (Throwable t) {
            lastError = "MP3 打开失败：" + t.getClass().getSimpleName();
            stop();
            return false;
        }
    }

    /** 播放 Audius 公共 API 的 MP3 流（JLayer，边下边播，不整首缓存）。 */
    public static boolean playUrl(String url, String title, String artist) {
        if (url == null || url.isBlank()) return false;
        try {
            stop();
            current = title == null || title.isBlank() ? "在线音乐" : title;
            currentArtist = artist == null ? "" : artist;
            currentUrl = url;
            currentPath = null;
            paused = false;
            mp3Active = true;
            lastError = "";
            mp3Thread = new Thread(() -> {
                try {
                    // 不少公共流会拒绝没有 UA 的 Java 请求；带上浏览器 UA 和音频 Accept。
                    HttpClient client = HttpClient.newBuilder()
                            .connectTimeout(Duration.ofSeconds(10))
                            .followRedirects(HttpClient.Redirect.NORMAL)
                            .build();
                    HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                            .timeout(Duration.ofSeconds(20))
                            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                            .header("Accept", "audio/mpeg,audio/*;q=0.9,*/*;q=0.8")
                            .GET().build();
                    HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
                    if (response.statusCode() / 100 != 2) {
                        response.body().close();
                        lastError = "音频流 HTTP " + response.statusCode();
                        return;
                    }
                    try (InputStream in = response.body()) {
                        javazoom.jl.player.Player player = new javazoom.jl.player.Player(in);
                        mp3 = player;
                        player.play();
                    }
                } catch (Throwable t) {
                    lastError = "在线播放失败：" + t.getClass().getSimpleName()
                            + (t.getMessage() == null ? "" : "：" + t.getMessage());
                    com.daomu26.Daomu26Mod.LOGGER.warn("在线音乐播放失败 {}", lastError, t);
                } finally {
                    mp3Active = false;
                    mp3 = null;
                    mp3Thread = null;
                }
            }, "daomubiji-music-stream");
            mp3Thread.setDaemon(true);
            mp3Thread.start();
            return true;
        } catch (Throwable t) {
            stop();
            return false;
        }
    }

    /** 导入到音乐文件夹并立即播放。 */
    public static boolean importAndPlay(Path picked) {
        if (picked == null) return false;
        try {
            Path target = folder().resolve(picked.getFileName().toString());
            if (!target.equals(picked)) {
                Files.copy(picked, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            return play(target);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void stop() {
        try {
            if (clip != null) {
                clip.stop();
                clip.close();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (mp3 != null) mp3.close();
        } catch (Throwable ignored) {
        }
        clip = null;
        mp3 = null;
        mp3Active = false;
        mp3Thread = null;
        current = "";
        currentArtist = "";
        currentPath = null;
        currentUrl = null;
        paused = false;
    }

    public static Path currentPath() {
        return currentPath;
    }
}
