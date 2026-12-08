package io.pulse.vpsmonitor;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

import java.util.Locale;

public class PulseCardWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "io.pulse.vpsmonitor.REFRESH_CARD_WIDGET";
    public static final String ACTION_TOGGLE_THEME = "io.pulse.vpsmonitor.TOGGLE_CARD_THEME";
    private static final String PREFS = "pulse_widget_prefs";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        triggerFetch(context, appWidgetIds, false);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;
        String act = intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, PulseCardWidgetProvider.class));
        if (ids == null || ids.length == 0) return;

        if (ACTION_TOGGLE_THEME.equals(act)) {
            int wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (wid != -1) {
                boolean cur = sp.getBoolean("light_" + wid, false);
                sp.edit().putBoolean("light_" + wid, !cur).apply();
            } else {
                for (int id : ids) {
                    boolean cur = sp.getBoolean("light_" + id, false);
                    sp.edit().putBoolean("light_" + id, !cur).apply();
                }
            }
            triggerFetch(context, ids, false);
        } else if (ACTION_REFRESH.equals(act)) {
            triggerFetch(context, ids, true);
        }
    }

    private void triggerFetch(final Context context, final int[] appWidgetIds, boolean showSpin) {
        final AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        if (showSpin) {
            for (int id : appWidgetIds) {
                RemoteViews rv = buildBaseViews(context, id);
                rv.setTextViewText(R.id.w_time, "同步中");
                mgr.partiallyUpdateAppWidget(id, rv);
            }
        }

        final PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                PulseApiClient.Snapshot s = PulseApiClient.fetchSnapshot();
                for (int id : appWidgetIds) {
                    RemoteViews rv = buildBaseViews(context, id);
                    if (s.ok) {
                        rv.setTextViewText(R.id.w_cpu, Math.round(s.cpuPercent) + "%");
                        rv.setTextViewText(R.id.w_load, String.format(Locale.US, "LOAD %.2f", s.load1m));
                        int mp = (int) Math.max(0, Math.min(100, Math.round(s.memPercent)));
                        rv.setTextViewText(R.id.w_mem, mp + "%");
                        rv.setProgressBar(R.id.w_mem_bar, 100, mp, false);
                        rv.setTextViewText(R.id.w_net, "↓ " + PulseApiClient.fmtRate(s.rxBps)
                                + " · ↑ " + PulseApiClient.fmtRate(s.txBps));
                        rv.setTextViewText(R.id.w_up, "UP " + PulseApiClient.fmtUp(s.uptimeSec));
                        rv.setTextViewText(R.id.w_time, s.timeStr);

                        if (s.quotaBytes > 0) {
                            rv.setTextViewText(R.id.w_mon, PulseApiClient.fmtBytes(s.monthBytes));
                            double pct = s.monthBytes / s.quotaBytes * 100.0;
                            String pctStr = pct < 1.0
                                    ? String.format(Locale.US, "%.2f%%", pct)
                                    : String.format(Locale.US, "%.1f%%", pct);
                            rv.setTextViewText(R.id.w_quota, pctStr + " · " + PulseApiClient.fmtBytes(s.quotaBytes));
                        }
                    } else {
                        rv.setTextViewText(R.id.w_time, "离线");
                    }
                    mgr.updateAppWidget(id, rv);
                }
            } finally {
                pr.finish();
            }
        }).start();
    }

    private RemoteViews buildBaseViews(Context context, int appWidgetId) {
        boolean isLight = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean("light_" + appWidgetId, false);
        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_card);

        // Apply Matte Sculpt Dark or Light theme
        rv.setInt(R.id.w_root, "setBackgroundResource",
                isLight ? R.drawable.widget_card_light : R.drawable.widget_card_dark);
        int t1 = isLight ? 0xFF191919 : 0xFFFFFFFF;
        int t2 = isLight ? 0xFF5C5C61 : 0xFFA8A8AC;
        int div = isLight ? 0x1A191919 : 0x1FFFFFFF;

        rv.setTextColor(R.id.w_title, t1);
        rv.setTextColor(R.id.w_time, t2);
        rv.setTextColor(R.id.w_cpu_lbl, t2);
        rv.setTextColor(R.id.w_cpu, t1);
        rv.setTextColor(R.id.w_load, t2);
        rv.setTextColor(R.id.w_mem_lbl, t2);
        rv.setTextColor(R.id.w_mem, t1);
        rv.setTextColor(R.id.w_mon_lbl, t2);
        rv.setTextColor(R.id.w_mon, t1);
        rv.setTextColor(R.id.w_quota, t2);
        rv.setTextColor(R.id.w_up, t2);
        rv.setInt(R.id.w_div, "setBackgroundColor", div);

        rv.setInt(R.id.w_refresh, "setBackgroundResource",
                isLight ? R.drawable.widget_pill_dark : R.drawable.widget_pill_inv);
        rv.setTextColor(R.id.w_refresh, isLight ? 0xFFFFFFFF : 0xFF191919);

        rv.setInt(R.id.w_theme, "setBackgroundResource",
                isLight ? R.drawable.widget_pill_inv : R.drawable.widget_pill_dark);
        rv.setTextColor(R.id.w_theme, t1);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(context, 200 + appWidgetId, openIntent, flags);
        rv.setOnClickPendingIntent(R.id.w_root, openPi);

        Intent refIntent = new Intent(context, PulseCardWidgetProvider.class);
        refIntent.setAction(ACTION_REFRESH);
        PendingIntent refPi = PendingIntent.getBroadcast(context, 300 + appWidgetId, refIntent, flags);
        rv.setOnClickPendingIntent(R.id.w_refresh, refPi);

        Intent themeIntent = new Intent(context, PulseCardWidgetProvider.class);
        themeIntent.setAction(ACTION_TOGGLE_THEME);
        themeIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent themePi = PendingIntent.getBroadcast(context, 400 + appWidgetId, themeIntent, flags);
        rv.setOnClickPendingIntent(R.id.w_theme, themePi);

        return rv;
    }
}
