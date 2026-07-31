package com.local.audio_server;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

public final class BlackScreenActivity extends Activity {
    private float originalBrightness;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        var controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.hide(WindowInsetsCompat.Type.systemBars());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);

        var layoutParams = getWindow().getAttributes();
        originalBrightness = layoutParams.screenBrightness;
        layoutParams.screenBrightness = 0.01f;
        getWindow().setAttributes(layoutParams);

        View view = new View(this);
        view.setBackgroundColor(Color.BLACK);
        view.setOnClickListener(v -> {
            finish();
        });

        setContentView(view);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        var layoutParams = getWindow().getAttributes();
        layoutParams.screenBrightness = originalBrightness;
        getWindow().setAttributes(layoutParams);
    }
}
