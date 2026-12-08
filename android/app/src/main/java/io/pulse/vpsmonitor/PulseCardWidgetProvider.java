package io.pulse.vpsmonitor;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

public class PulseCardWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "io.pulse.vpsmonitor.REFRESH_CARD_WIDGET";
    public static final String ACTION_TOGGLE_THEME = "io.pulse.vpsmonitor.TOGGLE_CARD_THEME";
    public static final String ACTION_TOGGLE_MODE = "io.pulse.vpsmonitor.TOGGLE_CARD_MODE";

    @Override
    public void onEnabled(Context context) {
        WidgetUpdater.ensureLiveServiceOrFallback(context);
    }

    @Override
    public void onDisabled(Context context) {
        WidgetUpdater.scheduleNextTick(context);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        WidgetUpdater.renderAll(context, PulseApiClient.getCachedSnapshot(context), false);
        final PendingResult pr = goAsync();
        WidgetUpdater.refreshNowAsync(context, pr::finish);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null) return;
        String act = intent.getAction();

        if (ACTION_TOGGLE_THEME.equals(act)) {
            int wid = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (wid != -1) {
                WidgetUpdater.toggleCardLight(context, wid);
            }
            WidgetUpdater.renderAll(context, PulseApiClient.getCachedSnapshot(context), false);
        } else if (ACTION_TOGGLE_MODE.equals(act)) {
            boolean next = !WidgetUpdater.isLiveMode(context);
            WidgetUpdater.setLiveMode(context, next);
            WidgetUpdater.renderAll(context, PulseApiClient.getCachedSnapshot(context), false);
            WidgetUpdater.ensureLiveServiceOrFallback(context);
        } else if (ACTION_REFRESH.equals(act) || WidgetUpdater.ACTION_ALARM_TICK.equals(act)) {
            if (ACTION_REFRESH.equals(act)) {
                WidgetUpdater.renderAll(context, PulseApiClient.getCachedSnapshot(context), true);
            }
            final PendingResult pr = goAsync();
            WidgetUpdater.refreshNowAsync(context, pr::finish);
        }
    }
}
