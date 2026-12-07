package com.mannerpark.goyo;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/** 고요 화면(assets/index.html)을 그대로 띄우는 껍데기. */
public class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/index.html";
    private WebView web;
    private boolean playing;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF0F1216);
        // 상태 표시줄·내비게이션 바에 화면이 가리지 않게 여백을 준다
        frame.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets s = in.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(s.left, s.top, s.right, s.bottom);
            } else {
                v.setPadding(0, in.getSystemWindowInsetTop(), 0, in.getSystemWindowInsetBottom());
            }
            return in;
        });
        web = new WebView(this);
        web.setBackgroundColor(0xFF15181D);
        WebSettings ws = web.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.getUrl().toString().startsWith("file:///android_asset/");
            }
        });
        web.addJavascriptInterface(new Bridge(), "GoyoApp");
        frame.addView(web, new FrameLayout.LayoutParams(-1, -1));
        setContentView(frame);
        web.loadUrl(HOME);
    }

    private class Bridge {
        /** 화면에서 소리가 켜지고 꺼질 때 부른다. */
        @JavascriptInterface
        public void playing(final boolean on) {
            runOnUiThread(() -> setPlaying(on));
        }

        /** 잠자리 알림 시각(0~23시). -1이면 알림을 끈다. */
        @JavascriptInterface
        public void remind(final int hour) {
            runOnUiThread(() -> setRemind(hour));
        }

        /** 다음 알림에 띄울 문구(오늘 밤의 한 걸음). 비어 있으면 기본 문구를 쓴다. */
        @JavascriptInterface
        public void note(String text) {
            getSharedPreferences(ReminderReceiver.PREF, 0).edit()
                    .putString("note", text == null ? "" : text).apply();
        }

        /** 무료로 쓸 수 있는 남은 밤 수. 알림 문구에 쓴다. */
        @JavascriptInterface
        public void left(int nights) {
            getSharedPreferences(ReminderReceiver.PREF, 0).edit().putInt("left", nights).apply();
        }
    }

    private void setRemind(int hour) {
        getSharedPreferences(ReminderReceiver.PREF, 0).edit().putInt("hour", hour).apply();
        if (hour < 0) {
            ReminderReceiver.cancel(this);
            return;
        }
        // 본인이 "알려 주세요"를 누른 바로 이 자리에서만 허용을 묻는다
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        ReminderReceiver.schedule(this, hour);
    }

    private void setPlaying(boolean on) {
        if (on == playing) return;
        playing = on;
        Intent i = new Intent(this, SoundService.class);
        if (on) {
            startForegroundService(i);
        } else {
            stopService(i);
        }
    }

    @Override
    public void onBackPressed() {
        // 뒤로 가기를 눌러도 소리가 끊기지 않게 앱을 뒤로만 보낸다
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        stopService(new Intent(this, SoundService.class));
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
