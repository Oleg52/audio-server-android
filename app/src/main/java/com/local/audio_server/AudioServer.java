package com.local.audio_server;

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
    private final Buffer[] buffers = new Buffer[Config.CACHE_BUFFERS];
    private int currentBufferIndex;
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

                    socket.setTcpNoDelay(true);
                    socket.setSendBufferSize(128 * 1024);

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

        serverThread.start();
    }

    public void stop() {
        if (serverSocket != null) {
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

                var currentIndex = currentBufferIndex;
                while (!socket.isClosed()) {
                    var buffer = buffers[currentIndex];
                    var offset = 0;
                    // lcg jukebox works better with small chunks rather than with one big
                    while (offset < buffer.count) {
                        var size = Math.min(256, buffer.count - offset);

                        outputStream.write(buffer.value, offset, size);
                        outputStream.flush();

                        offset += size;
                        Thread.sleep(10);
                    }

                    var nextIndex = currentBufferIndex;
                    while (currentIndex == nextIndex) {
                        Thread.sleep(5);
                        nextIndex = currentBufferIndex;
                    }

                    currentIndex = nextIndex;
                }
            } catch (Exception e) {
                try {
                    socket.close();
                } catch (Exception ignored) {
                }
            }

        }).start();
    }
}