package com.daomu26.client;

/**
 * 服务端能力探测：进服时服务端会发 HelloPayload（版本号），
 * 收到就说明这台服务端装了本模组；收不到就是纯客户端模式。
 */
public final class ServerProbe {
    /** 服务端模组版本；null 表示这次进服还没收到握手。 */
    public static volatile String version = null;
    private static volatile long stamp = 0L;

    private ServerProbe() {
    }

    public static void hello(String v) {
        version = v;
        stamp = System.currentTimeMillis();
    }

    public static void reset() {
        version = null;
        stamp = 0L;
    }

    /** 5 分钟内收到过握手才算“服务端装了本模组”。 */
    public static boolean modded() {
        return version != null && System.currentTimeMillis() - stamp < 300_000L;
    }

    public static String label() {
        if (version == null) {
            return "仅客户端";
        }
        // 单人存档里服务端和客户端是同一个进程，写“本地”比“服务端”更直白。
        if (net.minecraft.client.Minecraft.getInstance().hasSingleplayerServer()) {
            return "本地 v" + version;
        }
        return "服务端 v" + version;
    }
}
