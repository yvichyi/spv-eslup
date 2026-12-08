package io.pulse.vpsmonitor;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

public class PulseLiveService extends Service {
    public static final String ACTION_STOP_LIVE = "io.pulse.vpsmonitor.STOP_LIVE";
    private static final String CHANNEL_ID = "pulse_live";
    private static final int NOTIF_ID = 9109;
    private static final long LIVE_INTERVAL_MS = 15_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean screenRegistered = false;

    private final Runnable tickTask = new Runnable() {
        @Override
        public void run() {
            if (!WidgetUpdater.isLiveMode(PulseLiveService.this) || !WidgetUpdater.hasAnyWidgets(PulseLiveService.this)) {
                stopSelf();
                return;
            }
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            boolean awake = pm == null || pm.isInteractive();
            if (awake) {
                WidgetUpdater.refreshNowAsync(PulseLiveService.this, null);
                handler.postDelayed(this, LIVE_INTERVAL_MS);
            }
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String act = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(act)) {
                handler.removeCallbacks(tickTask);
            } else if (Intent.ACTION_SCREEN_ON.equals(act) || Intent.ACTION_USER_PRESENT.equals(act)) {
                handler.removeCallbacks(tickTask);
                handler.post(tickTask);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel();
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        } else {
            startForeground(NOTIF_ID, n);
        }

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, filter);
        screenRegistered = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP_LIVE.equals(intent.getAction())) {
            WidgetUpdater.setLiveMode(this, false);
            WidgetUpdater.renderAll(this, PulseApiClient.getCachedSnapshot(this), false);
            WidgetUpdater.scheduleNextTick(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        handler.removeCallbacks(tickTask);
        handler.post(tickTask);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tickTask);
        if (screenRegistered) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {
            }
            screenRegistered = false;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, "桌面小组件实时刷新", NotificationManager.IMPORTANCE_MIN);
                ch.setDescription("仅在亮屏时每 15 秒刷新桌面监控组件，锁屏自动休眠");
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private Notification buildNotification() {
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 801, openIntent, piFlags);

        Intent stopIntent = new Intent(this, PulseLiveService.class);
        stopIntent.setAction(ACTION_STOP_LIVE);
        PendingIntent stopPi = PendingIntent.getService(this, 802, stopIntent, piFlags);

        Notification.Action stopAction = new Notification.Action.Builder(
                null, "切回 1 分钟自动", stopPi).build();

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.widget_red_dot)
                .setContentTitle("VPS Pulse 实时桌面同步")
                .setContentText("亮屏每 15 秒刷新，锁屏自动暂停")
                .setOngoing(true)
                .setContentIntent(openPi)
                .addAction(stopAction);
        return b.build();
    }
}
