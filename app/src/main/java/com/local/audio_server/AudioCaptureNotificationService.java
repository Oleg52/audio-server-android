package com.local.audio_server;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;

public class AudioCaptureNotificationService extends Service {
    private static final String CHANNEL_ID = "capture";

    @Override
    public void onCreate() {
        super.onCreate();

        var channel = new NotificationChannel(CHANNEL_ID, "Audio Capture", NotificationManager.IMPORTANCE_HIGH);
        var manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(channel);
    }

    @Override
    public int onStartCommand(Intent intents, int flags, int startId) {
        var mainActivityIntent = new Intent(this.getApplicationContext(), MainActivity.class);
        mainActivityIntent.setAction(Intent.ACTION_MAIN);
        mainActivityIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        mainActivityIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        var pendingIntent = PendingIntent.getActivity(this.getApplicationContext(), 0, mainActivityIntent, PendingIntent.FLAG_IMMUTABLE);

        var notification =
                new NotificationCompat.Builder(this, CHANNEL_ID)
                        .setContentTitle("Audio Capture")
                        .setContentText("Server Running")
                        .setSmallIcon(android.R.drawable.radiobutton_on_background)
                        .setAutoCancel(false)
                        .setContentIntent(pendingIntent)
                        .build();

        startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}