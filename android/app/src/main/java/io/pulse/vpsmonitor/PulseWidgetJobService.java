package io.pulse.vpsmonitor;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class PulseWidgetJobService extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        if (!WidgetUpdater.hasAnyWidgets(this)) {
            return false;
        }
        WidgetUpdater.refreshNowAsync(this, () -> jobFinished(params, false));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
