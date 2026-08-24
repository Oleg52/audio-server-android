package com.local.audio_server;

public final class Config {
    public final static String STATION_NAME = "Android Audio Server";
    public final static int SERVER_PORT = 3221;
    public final static int IN_SAMPLE_RATE = 44100;
    public final static int OUT_SAMPLE_RATE = 44100;
    public final static int PCM_BUFFER_SIZE = 4096;
    public final static int OUT_BITRATE = 128;
    public final static int PCM_BYTES_PER_SECOND = OUT_SAMPLE_RATE * 2 * 2; // for 16 bit stereo
    public final static double PCM_BUFFER_DURATION_MS = (double) PCM_BUFFER_SIZE * 2 * 1000 / PCM_BYTES_PER_SECOND;
    public final static int MAX_CACHE_DURATION_MS = 10000; // max duration of audio capture cache
    public final static int INITIAL_PRE_BUFFER_DURATION_MS = 600; // duration to buffer in memory before sending to the client, must be less than MAX_CACHE_DURATION_MS

    public static int getMp3BufferSize() {
        return OUT_SAMPLE_RATE * 5 / 4 + 7200;
    }

    public static int getCacheBuffersSize() {
        return (int) (MAX_CACHE_DURATION_MS / PCM_BUFFER_DURATION_MS);
    }

    public static int getPreCacheBufferOffset() {
        return Math.max(0, (int) (INITIAL_PRE_BUFFER_DURATION_MS / PCM_BUFFER_DURATION_MS));
    }

    public static int calculatePreCacheBufferIndex(int index) {
        var preBufferOffset = getPreCacheBufferOffset();
        return index - preBufferOffset >= 0
                ? index - preBufferOffset
                : getCacheBuffersSize() - preBufferOffset + index;
    }
}
