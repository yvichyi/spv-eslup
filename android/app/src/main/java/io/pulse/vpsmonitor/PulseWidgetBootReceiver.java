package io.pulse.vpsmonitor;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class PulseWidgetBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!WidgetUpdater.hasAnyWidgets(context)) {
            return;
        }
        final PendingResult pr = goAsync();
        WidgetUpdater.ensureLiveServiceOrFallback(context);
        WidgetUpdater.refreshNowAsync(context, pr::finish);
    }
}
