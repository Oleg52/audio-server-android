package com.local.audio_server;

public final class Config {
    public final static String STATION_NAME = "Android Audio Server";
    public final static int SERVER_PORT = 3221;
    public final static int IN_SAMPLE_RATE = 44100;
    public final static int OUT_SAMPLE_RATE = 44100;
    public final static int PCM_BUFFER_SIZE = 4096;
    public final static int OUT_BITRATE = 128;
    public final static int CACHE_BUFFERS = 4; // effects amount of seconds to cache: CACHE_BUFFERS * ((PCM_BUFFER_SIZE / 2) / IN_SAMPLE_RATE)

    public static int getMp3BufferSize() {
        return OUT_SAMPLE_RATE * 5 / 4 + 7200;
    }
}
