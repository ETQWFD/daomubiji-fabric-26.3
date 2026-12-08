package com.daomu26.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 在线音乐 API：Audius 公共曲库（无需登录、可直接流式播放）。
 *
 * <p>只做公开 API 的检索与播放，不下载/破解付费歌曲；播放的是 Audius 的
 * 公开 stream 地址。网络失败会明确显示错误，不会假装成“正在播放”。</p>
 */
public final class OnlineMusic {
    public record Track(String id, String title, String artist, int duration, String streamUrl) {
    }

    private static final String BASE = "https://api.audius.co/v1";
    private static final String APP = "daomubiji";
    private static volatile String lastError = "";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private OnlineMusic() {
    }

    public static String lastError() {
        return lastError;
    }

    private static String str(JsonObject o, String key) {
        try {
            return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** 在后台线程检索；回调切回客户端线程。 */
    public static void search(String query, Consumer<List<Track>> callback) {
        Thread worker = new Thread(() -> {
            List<Track> out = new ArrayList<>();
            String q = query == null ? "" : query.trim();
            String err = "";
            try {
                String url;
                if (q.isEmpty()) {
                    url = BASE + "/tracks/trending?limit=20&app_name=" + APP;
                } else {
                    url = BASE + "/tracks/search?query=" + URLEncoder.encode(q, StandardCharsets.UTF_8)
                            + "&limit=20&app_name=" + APP;
                }
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(12))
                        .header("Accept", "application/json")
                        .GET().build();
                HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() / 100 != 2) {
                    err = "API HTTP " + resp.statusCode();
                } else {
                    JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
                    JsonArray data = root.has("data") && root.get("data").isJsonArray()
                            ? root.getAsJsonArray("data") : new JsonArray();
                    for (int i = 0; i < data.size(); i++) {
                        if (!data.get(i).isJsonObject()) continue;
                        JsonObject o = data.get(i).getAsJsonObject();
                        String id = str(o, "id");
                        if (id.isEmpty()) continue;
                        String title = str(o, "title");
                        if (title.isEmpty()) title = "未命名曲目";
                        String artist = "";
                        if (o.has("user") && o.get("user").isJsonObject()) {
                            artist = str(o.getAsJsonObject("user"), "name");
                        }
                        int duration = o.has("duration") ? o.get("duration").getAsInt() : 0;
                        String stream = BASE + "/tracks/" + id + "/stream?app_name=" + APP;
                        out.add(new Track(id, title, artist, duration, stream));
                    }
                    if (out.isEmpty()) err = "API 没有返回可播放曲目";
                }
            } catch (Throwable t) {
                err = "网络不可用：" + t.getClass().getSimpleName();
            }
            // Audius 在部分网络/地区不可用或没有中文歌时，回退到 Deezer 的公开 30 秒试听流。
            if (out.isEmpty()) {
                List<Track> fallback = deezer(q);
                if (!fallback.isEmpty()) {
                    out = fallback;
                    err = "";
                } else if (err.isEmpty()) {
                    err = "没有找到可播放曲目";
                }
            }
            lastError = err;
            final List<Track> result = out;
            Minecraft.getInstance().execute(() -> callback.accept(result));
        }, "daomubiji-online-music");
        worker.setDaemon(true);
        worker.start();
    }

    /** Deezer 公开搜索/榜单；返回的 preview 是可直接播放的 MP3（30 秒）。 */
    private static List<Track> deezer(String q) {
        List<Track> out = new ArrayList<>();
        try {
            String url = q == null || q.isBlank()
                    ? "https://api.deezer.com/chart/0/tracks?limit=20"
                    : "https://api.deezer.com/search?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8) + "&limit=20";
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .header("User-Agent", "Mozilla/5.0")
                    .GET().build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() / 100 != 2) return out;
            JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
            JsonArray data = root.has("data") && root.get("data").isJsonArray()
                    ? root.getAsJsonArray("data") : new JsonArray();
            for (int i = 0; i < data.size(); i++) {
                if (!data.get(i).isJsonObject()) continue;
                JsonObject o = data.get(i).getAsJsonObject();
                String preview = str(o, "preview");
                if (preview.isEmpty()) continue;
                String title = str(o, "title");
                if (title.isEmpty()) title = "未命名曲目";
                String artist = "";
                if (o.has("artist") && o.get("artist").isJsonObject()) {
                    artist = str(o.getAsJsonObject("artist"), "name");
                }
                int duration = o.has("duration") ? o.get("duration").getAsInt() : 30;
                out.add(new Track("dz_" + str(o, "id"), title, artist, duration, preview));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
