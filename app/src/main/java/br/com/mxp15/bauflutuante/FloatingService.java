package br.com.mxp15.bauflutuante;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import java.net.HttpURLConnection;
import java.net.URL;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingService extends Service {
    private static final String CHANNEL_ID = "bau_flutuante";
    private WindowManager wm;
    private View moon;
    private View trash;
    private View panel;
    private WindowManager.LayoutParams moonParams;
    private float downX, downY;
    private int startX, startY;
    private boolean moved = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotification();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        showMoon();
    }

    private void createNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Baú Flutuante", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
        Notification notification;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification = new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("Baú Flutuante")
                    .setContentText("A lua flutuante está ativa")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setOngoing(true)
                    .build();
        } else {
            notification = new Notification.Builder(this)
                    .setContentTitle("Baú Flutuante")
                    .setContentText("A lua flutuante está ativa")
                    .setSmallIcon(android.R.drawable.ic_menu_view)
                    .setOngoing(true)
                    .build();
        }
        startForeground(1, notification);
    }

    private WindowManager.LayoutParams params(int width, int height, int gravity) {
        int type = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        return new WindowManager.LayoutParams(width, height, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private void showMoon() {
        TextView view = new TextView(this);
        view.setText("🌝");
        view.setTextSize(35);
        view.setGravity(Gravity.CENTER);
        view.setBackground(shape(0xFFF4D66D, 100));
        moon = view;

        moonParams = params(dp(65), dp(65), Gravity.TOP | Gravity.START);
        moonParams.x = dp(25);
        moonParams.y = dp(180);
        wm.addView(moon, moonParams);

        moon.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    downX = event.getRawX();
                    downY = event.getRawY();
                    startX = moonParams.x;
                    startY = moonParams.y;
                    moved = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downX;
                    float dy = event.getRawY() - downY;
                    if (Math.abs(dx) + Math.abs(dy) > dp(5)) {
                        moved = true;
                        showTrash();
                    }
                    moonParams.x = Math.max(0, Math.min(getResources().getDisplayMetrics().widthPixels - dp(65), startX + (int) dx));
                    moonParams.y = Math.max(0, Math.min(getResources().getDisplayMetrics().heightPixels - dp(65), startY + (int) dy));
                    wm.updateViewLayout(moon, moonParams);
                    return true;
                case MotionEvent.ACTION_UP:
                    boolean droppedInTrash = moved && isOverTrash(event.getRawX(), event.getRawY());
                    hideTrash();
                    if (droppedInTrash) {
                        removeMoon();
                    } else if (!moved) {
                        showPanel();
                    }
                    return true;
            }
            return true;
        });
    }

    private void showTrash() {
        if (trash != null) return;
        TextView t = new TextView(this);
        t.setText("🗑️");
        t.setTextSize(38);
        t.setGravity(Gravity.CENTER);
        t.setBackground(shape(0xFFA71928, dp(20)));
        trash = t;
        WindowManager.LayoutParams p = params(dp(110), dp(75), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.y = dp(25);
        wm.addView(trash, p);
    }

    private boolean isOverTrash(float x, float y) {
        if (trash == null) return false;
        int[] pos = new int[2];
        trash.getLocationOnScreen(pos);
        return x >= pos[0] && x <= pos[0] + trash.getWidth()
                && y >= pos[1] && y <= pos[1] + trash.getHeight();
    }

    private void hideTrash() {
        if (trash != null) {
            wm.removeView(trash);
            trash = null;
        }
    }

    private void removeMoon() {
        if (moon != null) {
            wm.removeView(moon);
            moon = null;
        }
        hidePanel();
        stopSelf();
    }

    private void showPanel() {
        if (panel != null) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(22), dp(80), dp(22), dp(22));
        box.setBackgroundColor(0xFF171717);

        WindowManager.LayoutParams p = params(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT, Gravity.TOP | Gravity.START);
        p.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        panel = box;
        wm.addView(panel, p);

        Button close = new Button(this);
        close.setText("FECHAR");
        close.setOnClickListener(v -> hidePanel());
        box.addView(close);

        TextView heading = new TextView(this);
        heading.setText("BAÚ DO TESOURO");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(24);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(20), 0, dp(12));
        box.addView(heading);

        TextView total = new TextView(this);
        total.setTextColor(Color.WHITE);
        total.setTextSize(16);
        total.setGravity(Gravity.CENTER);
        total.setPadding(0, dp(12), 0, dp(18));
        total.setText("Toque em ABRIR BAÚ para consultar a API.");
        box.addView(total);

        Button openChest = new Button(this);
        openChest.setText("ABRIR BAÚ");
        openChest.setTextColor(Color.WHITE);
        openChest.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFC41428));
        openChest.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra("open_treasure", true);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                android.widget.Toast.makeText(
                    this,
                    "Não foi possível abrir o baú dentro do aplicativo.",
                    android.widget.Toast.LENGTH_LONG
                ).show();
            }
        });
        box.addView(openChest);
    }

    private void checkBackend(TextView status, Button button) {
        button.setEnabled(false);
        button.setText("VERIFICANDO...");
        status.setText("Consultando o servidor seguro...");
        new Thread(() -> {
            String message;
            HttpURLConnection connection = null;
            try {
                URL url = new URL("https://bau-flutuante.vercel.app/api/treasure-box/status");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);
                int code = connection.getResponseCode();
                if (code == 200) {
                    message = "API online. Integração com a plataforma ainda pendente.";
                } else {
                    message = "Servidor respondeu com erro HTTP " + code + ".";
                }
            } catch (Exception e) {
                message = "Não foi possível conectar à API. Verifique sua internet.";
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String result = message;
            new Handler(Looper.getMainLooper()).post(() -> {
                status.setText(result);
                button.setEnabled(true);
                button.setText("ABRIR BAÚ");
            });
        }).start();
    }

    private void hidePanel() {
        if (panel != null) {
            wm.removeView(panel);
            panel = null;
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onDestroy() {
        hideTrash();
        hidePanel();
        if (moon != null) {
            wm.removeView(moon);
            moon = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
