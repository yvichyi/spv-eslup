package io.pulse.vpsmonitor;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

public class PulseDialWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "io.pulse.vpsmonitor.REFRESH_DIAL_WIDGET";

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
        if (intent != null && ACTION_REFRESH.equals(intent.getAction())) {
            WidgetUpdater.renderAll(context, PulseApiClient.getCachedSnapshot(context), true);
            final PendingResult pr = goAsync();
            WidgetUpdater.refreshNowAsync(context, pr::finish);
        }
    }
}
