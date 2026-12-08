package io.pulse.vpsmonitor;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.widget.RemoteViews;

public class PulseDialWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "io.pulse.vpsmonitor.REFRESH_DIAL_WIDGET";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        triggerFetch(context, appWidgetIds, false);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && ACTION_REFRESH.equals(intent.getAction())) {
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, PulseDialWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                triggerFetch(context, ids, true);
            }
        }
    }

    private void triggerFetch(final Context context, final int[] appWidgetIds, boolean showLoading) {
        final AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        if (showLoading) {
            for (int id : appWidgetIds) {
                RemoteViews rv = buildBaseViews(context);
                rv.setTextViewText(R.id.wd_lbl, "SYNC...");
                mgr.partiallyUpdateAppWidget(id, rv);
            }
        }

        final PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                PulseApiClient.Snapshot s = PulseApiClient.fetchSnapshot();
                RemoteViews rv = buildBaseViews(context);
                if (s.ok) {
                    int cp = (int) Math.max(0, Math.min(100, Math.round(s.cpuPercent)));
                    int mp = (int) Math.max(0, Math.min(100, Math.round(s.memPercent)));
                    rv.setTextViewText(R.id.wd_lbl, "PULSE · " + s.timeStr);
                    rv.setTextViewText(R.id.wd_cpu, cp + "%");
                    rv.setTextViewText(R.id.wd_mem, mp + "%");
                    rv.setImageViewBitmap(R.id.wd_dial_img, renderDialBitmap((float) s.cpuPercent));
                } else {
                    rv.setTextViewText(R.id.wd_lbl, "OFFLINE");
                    rv.setImageViewBitmap(R.id.wd_dial_img, renderDialBitmap(0f));
                }
                for (int id : appWidgetIds) {
                    mgr.updateAppWidget(id, rv);
                }
            } finally {
                pr.finish();
            }
        }).start();
    }

    private RemoteViews buildBaseViews(Context context) {
        RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_dial);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(context, 101, openIntent, flags);
        rv.setOnClickPendingIntent(R.id.wd_root, openPi);

        Intent refIntent = new Intent(context, PulseDialWidgetProvider.class);
        refIntent.setAction(ACTION_REFRESH);
        PendingIntent refPi = PendingIntent.getBroadcast(context, 102, refIntent, flags);
        rv.setOnClickPendingIntent(R.id.wd_refresh, refPi);
        return rv;
    }

    private static Bitmap renderDialBitmap(float percent) {
        int size = 320;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float cx = size / 2f;
        float cy = size / 2f;
        float pct = Math.max(0f, Math.min(100f, percent));

        // 60 outer round-capped ticks
        int ticks = 60;
        int lit = Math.round(pct / 100f * ticks);
        Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        float rInner = size * 0.42f;
        float rOuter = size * 0.468f;
        for (int i = 0; i < ticks; i++) {
            double ang = (i / (double) ticks) * Math.PI * 2.0 - Math.PI / 2.0;
            boolean big = (i % 5 == 0);
            boolean card = (i % 15 == 0);
            float rr = card ? rOuter + 5f : (big ? rOuter + 2.5f : rOuter);
            tickPaint.setStrokeWidth(card ? 5f : (big ? 4f : 2.8f));
            tickPaint.setColor(i < lit ? 0xFFFFFFFF : 0xFF5A5A5F);
            float x1 = (float) (cx + Math.cos(ang) * rInner);
            float y1 = (float) (cy + Math.sin(ang) * rInner);
            float x2 = (float) (cx + Math.cos(ang) * rr);
            float y2 = (float) (cy + Math.sin(ang) * rr);
            c.drawLine(x1, y1, x2, y2, tickPaint);
        }

        // Soft bottom-right contact shadow
        float skirtR = size * 0.35f;
        Paint shPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int layer = 0; layer < 4; layer++) {
            shPaint.setColor((0x1E - layer * 5) << 24);
            c.drawCircle(cx + 10f + layer * 2f, cy + 14f + layer * 2.5f, skirtR + layer * 3.5f, shPaint);
        }

        // Matte clay skirt
        Paint skirtPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        skirtPaint.setShader(new LinearGradient(
                cx - skirtR, cy - skirtR, cx + skirtR, cy + skirtR,
                new int[]{0xFFE83245, 0xFFC01D31, 0xFF7C0D1D},
                new float[]{0f, 0.56f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, skirtR, skirtPaint);

        // Cap occlusion + matte domed face
        float capR = skirtR * 0.80f;
        Paint occlPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        occlPaint.setColor(0x994E0611);
        c.drawCircle(cx + 3f, cy + 4f, capR, occlPaint);

        Paint capPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        capPaint.setShader(new RadialGradient(
                cx - capR * 0.36f, cy - capR * 0.44f, capR * 1.45f,
                new int[]{0xFFFF6A70, 0xFFF02A3E, 0xFF9E1426},
                new float[]{0f, 0.52f, 1f},
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, capR, capPaint);

        // Pressed ring groove
        float grooveR = capR * 0.68f;
        Paint grooveLip = new Paint(Paint.ANTI_ALIAS_FLAG);
        grooveLip.setStyle(Paint.Style.STROKE);
        grooveLip.setStrokeWidth(3.5f);
        grooveLip.setColor(0x66FF8A8C);
        c.drawCircle(cx + 1.5f, cy + 2f, grooveR, grooveLip);

        Paint groovePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        groovePaint.setStyle(Paint.Style.STROKE);
        groovePaint.setStrokeWidth(3.5f);
        groovePaint.setColor(0xFF7A0C1C);
        c.drawCircle(cx, cy, grooveR, groovePaint);

        // Off-white inlaid pointer
        double ptrAng = (pct / 100.0) * Math.PI * 2.0 - Math.PI / 2.0;
        Paint ptrPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ptrPaint.setColor(0xFFF6EFEF);
        ptrPaint.setStrokeCap(Paint.Cap.ROUND);
        ptrPaint.setStrokeWidth(8.5f);
        float px1 = (float) (cx + Math.cos(ptrAng) * (capR * 0.54f));
        float py1 = (float) (cy + Math.sin(ptrAng) * (capR * 0.54f));
        float px2 = (float) (cx + Math.cos(ptrAng) * (capR * 0.84f));
        float py2 = (float) (cy + Math.sin(ptrAng) * (capR * 0.84f));
        c.drawLine(px1, py1, px2, py2, ptrPaint);

        return bmp;
    }
}
