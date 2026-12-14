package dev.asia.client.ping;

public final class PingColors {
    private PingColors() {
    }

    public static int forLatency(int latency) {
        if (latency < 0) return 0xFF535353;
        if (latency < 150) return interpolate(0x00E676, 0xD6CD30, latency / 150.0F);
        return interpolate(0xD6CD30, 0xE53935, (Math.min(latency, 300) - 150) / 150.0F);
    }

    private static int interpolate(int start, int end, float fraction) {
        int red = Math.round((start >> 16 & 255) + ((end >> 16 & 255) - (start >> 16 & 255)) * fraction);
        int green = Math.round((start >> 8 & 255) + ((end >> 8 & 255) - (start >> 8 & 255)) * fraction);
        int blue = Math.round((start & 255) + ((end & 255) - (start & 255)) * fraction);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
