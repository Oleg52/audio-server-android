package com.local.audio_server;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.naman14.androidlame.AndroidLame;
import com.naman14.androidlame.LameBuilder;

public class MainActivity extends AppCompatActivity {

    private MediaProjectionManager projectionManager;
    WifiManager.WifiLock wifiLock;
    private AudioRecord audioRecord;
    private Intent notificationIntent;
    private Intent captureIntent;
    private Thread captureThread;
    private boolean isRunning;
    private float originalBrightness;

    private final AndroidLame androidLame = new LameBuilder()
            .setInSampleRate(Config.IN_SAMPLE_RATE)
            .setOutSampleRate(Config.OUT_SAMPLE_RATE)
            .setOutChannels(2)
            .setOutBitrate(Config.OUT_BITRATE)
            .setQuality(5)
            .build();

    private final ActivityResultLauncher<Intent> projectionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                            stopService(notificationIntent);
                            setStatusText("Status: Permission denied");
                            return;
                        }

                        MediaProjection projection =
                                projectionManager.getMediaProjection(
                                        result.getResultCode(),
                                        result.getData());

                        startAudioCapture(projection);
                    });

    private final ActivityResultLauncher<String> recordAudioPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    setupAudioCapture();
                    return;
                }

                setStatusText("Status: Permission denied");
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    ContextCompat.startForegroundService(this, notificationIntent);
                    projectionLauncher.launch(captureIntent);
                    return;
                }

                setStatusText("Status: Permission denied");
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        var startButton = findViewById(R.id.startServerBtn);
        startButton.setOnClickListener(v -> {
            if (isRunning) {
                Toast.makeText(MainActivity.this, "Already running", Toast.LENGTH_SHORT).show();
                return;
            }

            setStatusText("Status: Initializing");

            if (ActivityCompat.checkSelfPermission(v.getContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
                return;
            }

            setupAudioCapture();
        });

        var stopButton = findViewById(R.id.stopServerBtn);
        stopButton.setOnClickListener(v -> {
            stopAudioCapture();
            Toast.makeText(MainActivity.this, "Stopped", Toast.LENGTH_SHORT).show();
        });

        var dimScreenButton = findViewById(R.id.dimScreenBtn);
        dimScreenButton.setOnClickListener(v -> toggleDimView(true));

        var dimView = findViewById(R.id.dimView);
        dimView.setOnClickListener(v -> toggleDimView(false));
    }

    private void setupAudioCapture() {
        if (projectionManager == null) {
            notificationIntent = new Intent(this, AudioCaptureNotificationService.class);
            projectionManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            captureIntent = projectionManager.createScreenCaptureIntent();
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(this.getApplicationContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                return;
            }
        }

        ContextCompat.startForegroundService(this, notificationIntent);
        projectionLauncher.launch(captureIntent);
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private void startAudioCapture(MediaProjection projection) {
        var config = new AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .build();

        var format = new AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(Config.IN_SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_IN_STEREO)
                .build();

        var recordBufferSize = AudioRecord.getMinBufferSize(
                Config.IN_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_STEREO,
                AudioFormat.ENCODING_PCM_16BIT);

        audioRecord = new AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(recordBufferSize)
                .setAudioPlaybackCaptureConfig(config)
                .build();

        audioRecord.startRecording();

        captureThread = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);

            var pcmBuffer = new short[Config.PCM_BUFFER_SIZE];
            var mp3Buffer = new byte[Config.getMp3BufferSize()];

            while (!Thread.currentThread().isInterrupted()) {
                var read = audioRecord.read(pcmBuffer, 0, pcmBuffer.length);
                if (read <= 0) {
                    continue;
                }

                var encodedBytesCount = androidLame.encodeBufferInterLeaved(pcmBuffer, read / 2, mp3Buffer);
                if (encodedBytesCount <= 0) {
                    continue;
                }

                AudioServer.Instance.setBuffer(mp3Buffer, encodedBytesCount);
            }
        });
        captureThread.start();

        try {
            Thread.sleep(1000);
            AudioServer.Instance.start();
            isRunning = true;
        } catch (Exception e) {
            stopAudioCapture();
            setStatusText("Status: Failed to start server:\n" + e.getMessage());
            return;
        }

        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifiLock == null) {
            wifiLock = wifiManager.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "AudioServer:WifiLock");
        }

        wifiLock.acquire();
        Toast.makeText(MainActivity.this, "Started", Toast.LENGTH_SHORT).show();
        displayServerAddress();
    }

    private void displayServerAddress() {
        TextView statusLabel = findViewById(R.id.statusLabel);
        statusLabel.setText("Status: Running");
        var localIp = Helpers.getLocalIpAddress();
        if (localIp == null) {
            statusLabel.append("\nConnect to WiFi or create hotspot to get server address");
            return;
        }

        statusLabel.append(String.format("\nServer address: http://%s:%d", localIp, Config.SERVER_PORT));
    }

    private void setStatusText(String text) {
        TextView statusLabel = findViewById(R.id.statusLabel);
        statusLabel.setText(text);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopAudioCapture();
    }

    private void stopAudioCapture() {
        isRunning = false;
        AudioServer.Instance.stop();

        if (captureThread != null) {
            captureThread.interrupt();
            captureThread = null;
        }

        if (audioRecord != null) {
            audioRecord.stop();
            audioRecord.release();
            audioRecord = null;
        }

        if (wifiLock != null && wifiLock.isHeld()) {
            wifiLock.release();
        }

        if (captureIntent != null) {
            stopService(captureIntent);
        }

        if (notificationIntent != null) {
            stopService(notificationIntent);
        }

        setStatusText("Status: Stopped");
    }

    private void toggleDimView(boolean enable) {
        var window = getWindow();
        var layoutParams = window.getAttributes();
        var controller = WindowCompat.getInsetsController(window, window.getDecorView());
        WindowCompat.setDecorFitsSystemWindows(window, !enable);

        if (!enable) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            controller.show(WindowInsetsCompat.Type.systemBars());
            controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_BARS_BY_TOUCH);

            layoutParams.screenBrightness = originalBrightness;
            window.setAttributes(layoutParams);

            findViewById(R.id.main).setBackgroundColor(Color.WHITE);
            findViewById(R.id.dimView).setVisibility(View.INVISIBLE);
            return;
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);

        originalBrightness = layoutParams.screenBrightness;
        layoutParams.screenBrightness = 0.01f;
        window.setAttributes(layoutParams);

        findViewById(R.id.dimView).setVisibility(View.VISIBLE);
        findViewById(R.id.main).setBackgroundColor(Color.BLACK);
    }
}