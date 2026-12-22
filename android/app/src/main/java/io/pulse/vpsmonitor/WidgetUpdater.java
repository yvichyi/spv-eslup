package io.pulse.vpsmonitor;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.RemoteViews;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class WidgetUpdater {
    public static final String ACTION_ALARM_TICK = "io.pulse.vpsmonitor.ALARM_TICK";
    private static final String PREFS = "pulse_widget_prefs";
    private static final String KEY_LIVE_MODE = "live_mode";
    private static final String KEY_WIDGET_THEME = "widget_theme_idx";
    public static final int THEME_COUNT = 6;
    private static final int JOB_ID = 9109;
    private static final int ALARM_REQ = 9110;

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();

    private WidgetUpdater() {}

    public static boolean isLiveMode(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_LIVE_MODE, false);
    }

    public static void setLiveMode(Context ctx, boolean live) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_LIVE_MODE, live).apply();
    }

    public static int getWidgetTheme(Context ctx, int fallbackCardId) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (sp.contains(KEY_WIDGET_THEME)) {
            int idx = sp.getInt(KEY_WIDGET_THEME, 0);
            if (idx < 0 || idx >= THEME_COUNT) return 0;
            return idx;
        }
        if (fallbackCardId != -1 && sp.getBoolean("light_" + fallbackCardId, false)) {
            return 1;
        }
        return 0;
    }

    public static int cycleWidgetTheme(Context ctx, int sourceWidgetId) {
        int next = (getWidgetTheme(ctx, sourceWidgetId) + 1) % THEME_COUNT;
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_WIDGET_THEME, next)
                .apply();
        return next;
    }

    public static boolean isCardLight(Context ctx, int appWidgetId) {
        return getWidgetTheme(ctx, appWidgetId) == 1;
    }

    public static void toggleCardLight(Context ctx, int appWidgetId) {
        cycleWidgetTheme(ctx, appWidgetId);
    }

    public static boolean hasAnyWidgets(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] cIds = mgr.getAppWidgetIds(new ComponentName(ctx, PulseCardWidgetProvider.class));
        int[] dIds = mgr.getAppWidgetIds(new ComponentName(ctx, PulseDialWidgetProvider.class));
        return (cIds != null && cIds.length > 0) || (dIds != null && dIds.length > 0);
    }

    public static void renderAll(Context ctx, PulseApiClient.Snapshot s, boolean syncing) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        boolean live = isLiveMode(ctx);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

        int[] cardIds = mgr.getAppWidgetIds(new ComponentName(ctx, PulseCardWidgetProvider.class));
        int firstCardId = (cardIds != null && cardIds.length > 0) ? cardIds[0] : -1;
        int themeIdx = getWidgetTheme(ctx, firstCardId);
        if (cardIds != null && cardIds.length > 0) {
            Bitmap cardBmp = MatteWidgetRenderer.renderCard(ctx, s, themeIdx, live, syncing);
            for (int id : cardIds) {
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_card);
                rv.setImageViewBitmap(R.id.w_canvas, cardBmp);

                Intent openIntent = new Intent(ctx, MainActivity.class);
                openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent openPi = PendingIntent.getActivity(ctx, 200 + id, openIntent, piFlags);
                rv.setOnClickPendingIntent(R.id.w_hit_body_l, openPi);
                rv.setOnClickPendingIntent(R.id.w_hit_body_r, openPi);

                Intent modeIntent = new Intent(ctx, PulseCardWidgetProvider.class);
                modeIntent.setAction(PulseCardWidgetProvider.ACTION_TOGGLE_MODE);
                PendingIntent modePi = PendingIntent.getBroadcast(ctx, 300 + id, modeIntent, piFlags);
                rv.setOnClickPendingIntent(R.id.w_hit_mode, modePi);

                Intent themeIntent = new Intent(ctx, PulseCardWidgetProvider.class);
                themeIntent.setAction(PulseCardWidgetProvider.ACTION_TOGGLE_THEME);
                themeIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                PendingIntent themePi = PendingIntent.getBroadcast(ctx, 400 + id, themeIntent, piFlags);
                rv.setOnClickPendingIntent(R.id.w_hit_theme, themePi);

                Intent refIntent = new Intent(ctx, PulseCardWidgetProvider.class);
                refIntent.setAction(PulseCardWidgetProvider.ACTION_REFRESH);
                PendingIntent refPi = PendingIntent.getBroadcast(ctx, 500 + id, refIntent, piFlags);
                rv.setOnClickPendingIntent(R.id.w_hit_refresh, refPi);

                mgr.updateAppWidget(id, rv);
            }
        }

        int[] dialIds = mgr.getAppWidgetIds(new ComponentName(ctx, PulseDialWidgetProvider.class));
        if (dialIds != null && dialIds.length > 0) {
            Bitmap dialBmp = MatteWidgetRenderer.renderDial(ctx, s, themeIdx, live, syncing);
            for (int id : dialIds) {
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_dial);
                rv.setImageViewBitmap(R.id.wd_canvas, dialBmp);

                Intent openIntent = new Intent(ctx, MainActivity.class);
                openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent openPi = PendingIntent.getActivity(ctx, 600 + id, openIntent, piFlags);
                rv.setOnClickPendingIntent(R.id.wd_hit_open_top, openPi);
                rv.setOnClickPendingIntent(R.id.wd_hit_open_main, openPi);

                Intent refIntent = new Intent(ctx, PulseDialWidgetProvider.class);
                refIntent.setAction(PulseDialWidgetProvider.ACTION_REFRESH);
                PendingIntent refPi = PendingIntent.getBroadcast(ctx, 700 + id, refIntent, piFlags);
                rv.setOnClickPendingIntent(R.id.wd_hit_refresh, refPi);

                mgr.updateAppWidget(id, rv);
            }
        }
    }

    public static void refreshNowAsync(final Context ctx, final Runnable onDone) {
        final Context appCtx = ctx.getApplicationContext();
        EXEC.execute(() -> {
            try {
                PulseApiClient.Snapshot snap = PulseApiClient.fetchAndCache(appCtx);
                renderAll(appCtx, snap, false);
                scheduleNextTick(appCtx);
            } finally {
                if (onDone != null) {
                    onDone.run();
                }
            }
        });
    }

    public static void ensureLiveServiceOrFallback(Context ctx) {
        Context appCtx = ctx.getApplicationContext();
        if (!hasAnyWidgets(appCtx)) {
            stopLiveService(appCtx);
            return;
        }
        if (isLiveMode(appCtx)) {
            Intent svc = new Intent(appCtx, PulseLiveService.class);
            try {
                if (Build.VERSION.SDK_INT >= 26) {
                    appCtx.startForegroundService(svc);
                } else {
                    appCtx.startService(svc);
                }
            } catch (Throwable t) {
                // Background FGS restricted by OS; fall back cleanly to AUTO scheduler
                setLiveMode(appCtx, false);
                scheduleNextTick(appCtx);
            }
        } else {
            stopLiveService(appCtx);
            scheduleNextTick(appCtx);
        }
    }

    public static void stopLiveService(Context ctx) {
        try {
            ctx.getApplicationContext().stopService(new Intent(ctx.getApplicationContext(), PulseLiveService.class));
        } catch (Throwable ignored) {
        }
    }

    public static void scheduleNextTick(Context ctx) {
        Context appCtx = ctx.getApplicationContext();
        AlarmManager am = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
        JobScheduler js = (JobScheduler) appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE);

        Intent alarmIntent = new Intent(appCtx, PulseCardWidgetProvider.class);
        alarmIntent.setAction(ACTION_ALARM_TICK);
        PendingIntent alarmPi = PendingIntent.getBroadcast(
                appCtx, ALARM_REQ, alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (!hasAnyWidgets(appCtx)) {
            if (am != null) am.cancel(alarmPi);
            if (js != null) js.cancel(JOB_ID);
            stopLiveService(appCtx);
            return;
        }

        if (isLiveMode(appCtx)) {
            // Live service handles 15s loop while interactive
            if (am != null) am.cancel(alarmPi);
            if (js != null) js.cancel(JOB_ID);
            return;
        }

        PowerManager pm = (PowerManager) appCtx.getSystemService(Context.POWER_SERVICE);
        boolean interactive = pm == null || pm.isInteractive();
        long delayMs = interactive ? 45_000L : 600_000L;

        if (am != null) {
            am.cancel(alarmPi);
            if (interactive) {
                am.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + delayMs, alarmPi);
            }
        }

        if (js != null) {
            js.cancel(JOB_ID);
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(appCtx, PulseWidgetJobService.class))
                    .setMinimumLatency(delayMs)
                    .setOverrideDeadline(interactive ? 90_000L : 900_000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build();
            js.schedule(job);
        }
    }
}
