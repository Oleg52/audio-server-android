package com.local.audio_server;

import android.os.Process;
import android.util.Log;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class AudioServer {
    private static final class Buffer {
        public final byte[] value = new byte[Config.getMp3BufferSize()];
        public int count;
    }

    public static final AudioServer Instance = new AudioServer();
    private final Buffer[] buffers = new Buffer[Config.getCacheBuffersSize()];
    private volatile int currentBufferIndex;
    private volatile boolean isRunning;
    private volatile boolean isReady;
    private ServerSocket serverSocket;
    private Thread serverThread;

    AudioServer() {
        for (var i = 0; i < buffers.length; i++) {
            buffers[i] = new Buffer();
        }
    }

    public void setBuffer(byte[] buffer, int count) {
        var nextBufferIndex = currentBufferIndex == buffers.length - 1
                ? 0
                : currentBufferIndex + 1;

        var nextBuffer = buffers[nextBufferIndex];
        System.arraycopy(buffer, 0, nextBuffer.value, 0, count);
        nextBuffer.count = count;

        currentBufferIndex = nextBufferIndex;

        if (!isReady) {
            isReady = nextBufferIndex == Config.getPreCacheBufferOffset();
        }
    }

    public void start() {
        try {
            serverSocket = new ServerSocket(Config.SERVER_PORT);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        serverThread = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    Socket socket = serverSocket.accept();

                    socket.setSendBufferSize(128 * 1024);
                    // socket.setSoTimeout(2000);

                    handleClient(socket);
                } catch (Exception e) {
                    Log.e("SERVER", Objects.requireNonNull(e.getMessage()));
                }
            }

            try {
                if (serverSocket != null) {
                    serverSocket.close();
                }
            } catch (IOException e) {
                Log.e("SERVER", Objects.requireNonNull(e.getMessage()));
            }
        });

        isRunning = true;
        serverThread.start();
    }

    public void stop() {
        if (serverSocket != null) {
            isRunning = false;
            serverThread.interrupt();
            serverThread = null;

            try {
                serverSocket.close();
                serverSocket = null;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private void handleClient(Socket socket) {
        new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);

            try (socket) {
                var outputStream = socket.getOutputStream();
                var headers =
                        "HTTP/1.0 200 OK\r\n" +
                                "Content-Type: audio/mpeg\r\n" +
                                "Connection: keep-alive\r\n" +
                                "icy-br: " + Config.OUT_BITRATE + "\r\n" +
                                "icy-name: " + Config.STATION_NAME + "\r\n" +
                                "\r\n";

                outputStream.write(headers.getBytes(StandardCharsets.US_ASCII));

                while (isRunning && !isReady) {
                    Thread.sleep(50);
                }

                var estimatedSleepMs = (long) Config.PCM_BUFFER_DURATION_MS;
                var estimatedSleepNanos = (int) ((Config.PCM_BUFFER_DURATION_MS - (int) Config.PCM_BUFFER_DURATION_MS) * 1000000);
                long accumulatedDelayMs = 0;

                var currentIndex = Config.calculatePreCacheBufferIndex(currentBufferIndex);
                while (isRunning) {
                    var buffer = buffers[currentIndex];
                    outputStream.write(buffer.value, 0, buffer.count);
                    outputStream.flush();

                    var sleepTimeMs = estimatedSleepMs - accumulatedDelayMs;
                    if (sleepTimeMs > 0) {
                        sleepTimeMs = getAdjustedSleepTime(currentIndex, sleepTimeMs);
                        Thread.sleep(sleepTimeMs, estimatedSleepNanos);
                        accumulatedDelayMs = 0;
                    } else {
                        accumulatedDelayMs = -sleepTimeMs;
                    }

                    var shouldEndBurst = accumulatedDelayMs > 0 && currentBufferIndex == currentIndex;
                    if (shouldEndBurst) {
                        accumulatedDelayMs = 0;
                    }

                    long waitStartTime = System.currentTimeMillis();
                    while (isRunning && currentBufferIndex == currentIndex) {
                        Thread.sleep(5);
                    }

                    accumulatedDelayMs += System.currentTimeMillis() - waitStartTime;

                    // prevent many short sleeps in while loop
                    if (shouldEndBurst && accumulatedDelayMs > estimatedSleepMs / 2) {
                        accumulatedDelayMs = Math.max(0, estimatedSleepMs - accumulatedDelayMs);
                    }

                    currentIndex = (currentIndex == buffers.length - 1)
                            ? 0
                            : currentIndex + 1;
                }
            } catch (Exception e) {
                Log.e("SERVER", "Exception in handleClient: " + e.getMessage());
                try {
                    socket.close();
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private long getAdjustedSleepTime(int currentIndex, long sleepTimeMs) {
        var liveIndex = currentBufferIndex;
        var distance = liveIndex >= currentIndex
                ? liveIndex - currentIndex
                : buffers.length + liveIndex - currentIndex;

        // if we are slowing down
        if (distance > Config.getPreCacheBufferOffset()) {
            return (long) (sleepTimeMs / (1.2));
        }

        // if we are starting to run too fast
        if ((float) distance / Config.getPreCacheBufferOffset() <= 0.8) {
            return (long) (sleepTimeMs * 1.2);
        }

        return sleepTimeMs;
    }
}