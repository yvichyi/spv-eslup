package io.pulse.vpsmonitor;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Locale;

public final class MatteWidgetRenderer {
    private static Typeface sAntonio;
    private static Typeface sMono;

    private MatteWidgetRenderer() {}

    private static synchronized void ensureFonts(Context ctx) {
        if (sAntonio == null) {
            try {
                sAntonio = Typeface.createFromAsset(ctx.getAssets(), "fonts/antonio700.ttf");
            } catch (Exception e) {
                sAntonio = Typeface.DEFAULT_BOLD;
            }
        }
        if (sMono == null) {
            try {
                sMono = Typeface.createFromAsset(ctx.getAssets(), "fonts/dmmono.ttf");
            } catch (Exception e) {
                sMono = Typeface.MONOSPACE;
            }
        }
    }

    public static Bitmap renderCard(Context ctx, PulseApiClient.Snapshot s, boolean isLight, boolean isLive, boolean syncing) {
        ensureFonts(ctx);
        int W = 680;
        int H = 320;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        // Palette
        int chassisCol = isLight ? 0xFFECECE8 : 0xFF191919;
        int tileCol    = isLight ? 0xFFFFFFFF : 0xFF2B2B2D;
        int raisedCol  = isLight ? 0xFFE5E5E0 : 0xFF3A3A3D;
        int muteCol    = isLight ? 0xFFD2D2CC : 0xFF55555A;
        int tickOffCol = isLight ? 0xFFC2C2BC : 0xFF5A5A5F;
        int t1         = isLight ? 0xFF191919 : 0xFFFFFFFF;
        int t2         = isLight ? 0xFF5C5C61 : 0xFFA8A8AC;
        int divCol     = isLight ? 0x1A191919 : 0x1FFFFFFF;

        int invCol     = isLight ? 0xFF191919 : 0xFFFFFFFF;
        int onInv      = isLight ? 0xFFFFFFFF : 0xFF191919;
        int onInv2     = isLight ? 0xFFA8A8AC : 0xFF5C5C61;
        int onInvDiv   = isLight ? 0x26FFFFFF : 0x22191919;

        int cyan       = 0xFF12B5F5;
        int amber      = 0xFFF8A808;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Outer chassis
        p.setColor(chassisCol);
        c.drawRoundRect(new RectF(0, 0, W, H), 36f, 36f, p);

        // Tile 1: Left Hero Plate (10..294, 10..310)
        p.setColor(tileCol);
        c.drawRoundRect(new RectF(10, 10, 294, 310), 26f, 26f, p);

        // Tile 2: Top-Right Inverted Plate (302..670, 10..158)
        p.setColor(invCol);
        c.drawRoundRect(new RectF(302, 10, 670, 158), 26f, 26f, p);

        // Tile 3: Bottom-Right Network Plate (302..670, 166..310)
        p.setColor(tileCol);
        c.drawRoundRect(new RectF(302, 166, 670, 310), 26f, 26f, p);

        // --- LEFT HERO CONTENT ---
        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setTypeface(sMono);
        mono.setLetterSpacing(0.03f);

        mono.setTextSize(22f);
        mono.setColor(t1);
        c.drawText("CPU · " + s.cores + "C", 24f, 42f, mono);

        mono.setTextSize(19f);
        mono.setColor(t2);
        c.drawText(String.format(Locale.US, "LD %.2f", s.load1m), 24f, 68f, mono);

        // Sculpted Clay Dial top-right of hero tile
        drawClayDial(c, 234f, 70f, 44f, (float) s.cpuPercent, t1, tickOffCol, isLight);

        // Hero big numeral lockup
        int cp = (int) Math.max(0, Math.min(100, Math.round(s.cpuPercent)));
        String cpStr = (s.ok || s.cpuPercent > 0) ? String.valueOf(cp) : "--";
        Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        num.setTypeface(sAntonio);
        num.setColor(t1);
        float heroSize = cpStr.length() >= 3 ? 96f : 114f;
        num.setTextSize(heroSize);
        float numW = num.measureText(cpStr);
        float baseY = 288f;
        c.drawText(cpStr, 24f, baseY, num);

        // Stacked unit (% / CPU)
        Paint unit = new Paint(Paint.ANTI_ALIAS_FLAG);
        unit.setTypeface(sAntonio);
        unit.setColor(t1);
        unit.setTextSize(23f);
        float ux = 24f + numW + 8f;
        c.drawText("%", ux, baseY - 26f, unit);
        c.drawText("CPU", ux, baseY - 2f, unit);

        // 7-bar monochrome CPU Spark bottom-right of hero
        drawCpuSpark(c, 200f, 236f, 78f, 52f, s.cpuHist, t1, muteCol);

        // --- TOP-RIGHT INVERTED TILE CONTENT ---
        boolean offline = !s.ok && !syncing && "--:--".equals(s.timeStr);
        String modeLbl = syncing ? "SYNC" : (offline ? "OFFLINE" : (isLive ? "LIVE 15S" : "AUTO 1M"));
        int pillBg = offline ? amber : onInvDiv;
        int pillTx = offline ? 0xFF191919 : onInv;

        p.setColor(pillBg);
        c.drawRoundRect(new RectF(316, 21, 450, 51), 15f, 15f, p);

        // Mode indicator dot
        p.setColor(offline ? 0xFF191919 : (isLive ? 0xFFF02A3E : onInv));
        c.drawCircle(331f, 36f, 4.5f, p);

        mono.setTextSize(17f);
        mono.setColor(pillTx);
        c.drawText(modeLbl, 342f, 42f, mono);

        mono.setTextSize(18f);
        mono.setColor(onInv2);
        c.drawText(s.timeStr, 460f, 42f, mono);

        // Theme Round Key (cx=596, cy=36, r=16)
        p.setColor(onInvDiv);
        c.drawCircle(596f, 36f, 16f, p);
        drawThemeGlyph(c, 596f, 36f, 7.5f, onInv);

        // Refresh Round Key (cx=638, cy=36, r=16)
        p.setColor(onInv);
        c.drawCircle(638f, 36f, 16f, p);
        drawRefreshGlyph(c, 638f, 36f, 7.5f, invCol);

        // RAM + Month numeral lockups in inverted tile
        float midBaseY = 120f;
        int mp = (int) Math.max(0, Math.min(100, Math.round(s.memPercent)));
        String mpStr = (s.ok || s.memPercent > 0) ? String.valueOf(mp) : "--";
        num.setColor(onInv);
        num.setTextSize(62f);
        float mpW = num.measureText(mpStr);
        c.drawText(mpStr, 316f, midBaseY, num);

        unit.setColor(onInv);
        unit.setTextSize(17f);
        c.drawText("%", 316f + mpW + 6f, midBaseY - 19f, unit);
        unit.setColor(onInv2);
        c.drawText("RAM", 316f + mpW + 6f, midBaseY - 1f, unit);

        // Month Traffic
        String[] monParts = s.quotaBytes > 0 ? PulseApiClient.fmtBytesParts(s.monthBytes) : new String[]{"--", "GB"};
        num.setColor(onInv);
        num.setTextSize(monParts[0].length() >= 4 ? 54f : 62f);
        float monW = num.measureText(monParts[0]);
        float monX = 486f;
        c.drawText(monParts[0], monX, midBaseY, num);

        unit.setColor(onInv);
        unit.setTextSize(17f);
        c.drawText(monParts[1], monX + monW + 6f, midBaseY - 19f, unit);
        unit.setColor(onInv2);
        c.drawText("MO", monX + monW + 6f, midBaseY - 1f, unit);

        // 18-segment Cell Strip at bottom of inverted tile
        drawSegmentStrip(c, 316f, 135f, 338f, 8f, 18, mp / 100f, onInv, onInvDiv);

        // --- BOTTOM-RIGHT NETWORK PLATE CONTENT ---
        String rxStr = PulseApiClient.fmtRate(s.rxBps);
        String txStr = PulseApiClient.fmtRate(s.txBps);

        drawArrow(c, 322f, 191f, true, cyan);
        mono.setTextSize(19f);
        mono.setColor(t1);
        c.drawText(rxStr, 334f, 198f, mono);

        float rxEnd = 334f + mono.measureText(rxStr);
        float txArrowX = Math.max(428f, rxEnd + 16f);
        drawArrow(c, txArrowX, 191f, false, t2);
        mono.setColor(t2);
        c.drawText(txStr, txArrowX + 12f, 198f, mono);

        // Uptime right-aligned
        String upText = "UP " + PulseApiClient.fmtUp(s.uptimeSec);
        mono.setTextSize(17f);
        mono.setColor(t2);
        float upW = mono.measureText(upText);
        c.drawText(upText, 654f - upW, 198f, mono);

        // 14-bar Network History Chart
        drawNetHistoryChart(c, 316f, 212f, 338f, 82f, s.rxHist, s.txHist, cyan, muteCol, raisedCol, divCol);

        return bmp;
    }

    public static Bitmap renderDial(Context ctx, PulseApiClient.Snapshot s, boolean isLight, boolean isLive, boolean syncing) {
        ensureFonts(ctx);
        int W = 400;
        int H = 400;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        int chassisCol = isLight ? 0xFFECECE8 : 0xFF191919;
        int tileCol    = isLight ? 0xFFFFFFFF : 0xFF2B2B2D;
        int muteCol    = isLight ? 0xFFD2D2CC : 0xFF55555A;
        int tickOffCol = isLight ? 0xFFC2C2BC : 0xFF5A5A5F;
        int t1         = isLight ? 0xFF191919 : 0xFFFFFFFF;
        int t2         = isLight ? 0xFF5C5C61 : 0xFFA8A8AC;
        int invCol     = isLight ? 0xFF191919 : 0xFFFFFFFF;
        int onInv      = isLight ? 0xFFFFFFFF : 0xFF191919;
        int cyan       = 0xFF12B5F5;

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(chassisCol);
        c.drawRoundRect(new RectF(0, 0, W, H), 44f, 44f, p);

        p.setColor(tileCol);
        c.drawRoundRect(new RectF(10, 10, W - 10, H - 10), 34f, 34f, p);

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setTypeface(sMono);
        mono.setLetterSpacing(0.03f);

        mono.setTextSize(24f);
        mono.setColor(t1);
        c.drawText("PULSE", 26f, 48f, mono);

        mono.setTextSize(20f);
        mono.setColor(t2);
        String sub = syncing ? "SYNC..." : ((s.ok ? s.timeStr : "OFF") + (isLive ? " LIVE" : " AUTO"));
        c.drawText(sub, 26f, 76f, mono);

        // Top-right refresh Round Key
        p.setColor(invCol);
        c.drawCircle(348f, 48f, 22f, p);
        drawRefreshGlyph(c, 348f, 48f, 9.5f, onInv);

        // Sculpted Clay Dial center-right
        drawClayDial(c, 278f, 178f, 80f, (float) s.cpuPercent, t1, tickOffCol, isLight);

        // Bottom-left giant CPU%
        int cp = (int) Math.max(0, Math.min(100, Math.round(s.cpuPercent)));
        String cpStr = (s.ok || s.cpuPercent > 0) ? String.valueOf(cp) : "--";
        Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        num.setTypeface(sAntonio);
        num.setColor(t1);
        num.setTextSize(cpStr.length() >= 3 ? 110f : 136f);
        float numW = num.measureText(cpStr);
        float baseY = 364f;
        c.drawText(cpStr, 26f, baseY, num);

        Paint unit = new Paint(Paint.ANTI_ALIAS_FLAG);
        unit.setTypeface(sAntonio);
        unit.setColor(t1);
        unit.setTextSize(25f);
        float ux = 26f + numW + 8f;
        c.drawText("%", ux, baseY - 28f, unit);
        c.drawText("CPU", ux, baseY - 2f, unit);

        // Bottom-right RAM + RX rate
        int mp = (int) Math.max(0, Math.min(100, Math.round(s.memPercent)));
        String ramTxt = "RAM " + ((s.ok || s.memPercent > 0) ? mp + "%" : "--");
        mono.setTextSize(23f);
        mono.setColor(t1);
        float ramW = mono.measureText(ramTxt);
        c.drawText(ramTxt, 374f - ramW, 310f, mono);

        // Mini cyan RAM strip
        drawSegmentStrip(c, 250f, 322f, 124f, 8f, 8, mp / 100f, cyan, muteCol);

        // Net RX
        String rxTxt = PulseApiClient.fmtRate(s.rxBps);
        mono.setTextSize(21f);
        mono.setColor(cyan);
        float rxW = mono.measureText(rxTxt);
        drawArrow(c, 374f - rxW - 14f, 355f, true, cyan);
        c.drawText(rxTxt, 374f - rxW, 362f, mono);

        return bmp;
    }

    private static void drawClayDial(Canvas c, float cx, float cy, float R, float percent, int tickOn, int tickOff, boolean isLight) {
        float pct = Math.max(0f, Math.min(100f, percent));
        int ticks = 60;
        int lit = Math.round(pct / 100f * ticks);

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setStrokeCap(Paint.Cap.ROUND);
        float r1 = R * 0.86f;
        float r2 = R * 0.96f;
        for (int i = 0; i < ticks; i++) {
            double ang = (i / (double) ticks) * Math.PI * 2.0 - Math.PI / 2.0;
            boolean big = (i % 5 == 0);
            boolean card = (i % 15 == 0);
            float rr = card ? r2 + R * 0.04f : (big ? r2 + R * 0.02f : r2);
            tp.setStrokeWidth(Math.max(1.6f, R * (card ? 0.044f : (big ? 0.036f : 0.025f))));
            tp.setColor(i < lit ? tickOn : tickOff);
            c.drawLine(
                    (float) (cx + Math.cos(ang) * r1), (float) (cy + Math.sin(ang) * r1),
                    (float) (cx + Math.cos(ang) * rr), (float) (cy + Math.sin(ang) * rr),
                    tp);
        }

        float skirtR = R * 0.72f;
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        int baseAlpha = isLight ? 0x0E : 0x1D;
        for (int l = 0; l < 4; l++) {
            sh.setColor((baseAlpha - l * 3) << 24);
            c.drawCircle(cx + R * 0.06f + l * 1.4f, cy + R * 0.09f + l * 1.8f, skirtR + l * 2.2f, sh);
        }

        Paint sk = new Paint(Paint.ANTI_ALIAS_FLAG);
        sk.setShader(new LinearGradient(
                cx - skirtR, cy - skirtR, cx + skirtR, cy + skirtR,
                new int[]{0xFFE83245, 0xFFC01D31, 0xFF7C0D1D},
                new float[]{0f, 0.56f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, skirtR, sk);

        float capR = skirtR * 0.80f;
        Paint occl = new Paint(Paint.ANTI_ALIAS_FLAG);
        occl.setColor(0x884E0611);
        c.drawCircle(cx + 1.5f, cy + 2f, capR, occl);

        Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
        cap.setShader(new RadialGradient(
                cx - capR * 0.36f, cy - capR * 0.44f, capR * 1.45f,
                new int[]{0xFFFF6A70, 0xFFF02A3E, 0xFF9E1426},
                new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, capR, cap);

        float gr = capR * 0.68f;
        Paint glip = new Paint(Paint.ANTI_ALIAS_FLAG);
        glip.setStyle(Paint.Style.STROKE);
        glip.setStrokeWidth(Math.max(1.5f, R * 0.025f));
        glip.setColor(0x66FF8A8C);
        c.drawCircle(cx + 1f, cy + 1.2f, gr, glip);

        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setStyle(Paint.Style.STROKE);
        gp.setStrokeWidth(Math.max(1.5f, R * 0.025f));
        gp.setColor(0xFF7A0C1C);
        c.drawCircle(cx, cy, gr, gp);

        double ptrAng = (pct / 100.0) * Math.PI * 2.0 - Math.PI / 2.0;
        Paint ptr = new Paint(Paint.ANTI_ALIAS_FLAG);
        ptr.setColor(0xFFF6EFEF);
        ptr.setStrokeCap(Paint.Cap.ROUND);
        ptr.setStrokeWidth(Math.max(2.6f, R * 0.06f));
        c.drawLine(
                (float) (cx + Math.cos(ptrAng) * (capR * 0.52f)),
                (float) (cy + Math.sin(ptrAng) * (capR * 0.52f)),
                (float) (cx + Math.cos(ptrAng) * (capR * 0.85f)),
                (float) (cy + Math.sin(ptrAng) * (capR * 0.85f)),
                ptr);
    }

    private static void drawCpuSpark(Canvas c, float x, float y, float w, float h, float[] hist, int onCol, int muteCol) {
        int B = 7;
        float gap = 4f;
        float bw = (w - gap * (B - 1)) / B;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int start = Math.max(0, hist.length - 64);
        int avail = hist.length - start;
        for (int i = 0; i < B; i++) {
            float val = 0f;
            if (avail > 0) {
                int s0 = start + (int) Math.floor(i * (avail / (float) B));
                int s1 = start + Math.max(s0 - start + 1, (int) Math.floor((i + 1) * (avail / (float) B)));
                float sum = 0f;
                int cnt = 0;
                for (int j = s0; j < s1 && j < hist.length; j++) {
                    sum += hist[j];
                    cnt++;
                }
                val = cnt > 0 ? sum / cnt : 0f;
            }
            float bh = val < 0.5f ? 5f : Math.max(6f, Math.min(100f, val) / 100f * h);
            p.setColor(val < 0.5f ? muteCol : onCol);
            p.setAlpha(val < 0.5f ? 255 : (int) (95 + (i / (float) (B - 1)) * 160));
            float bx = x + i * (bw + gap);
            c.drawRoundRect(new RectF(bx, y + h - bh, bx + bw, y + h), 3f, 3f, p);
        }
    }

    private static void drawSegmentStrip(Canvas c, float x, float y, float w, float h, int n, float ratio, int onCol, int offCol) {
        float gap = 4f;
        float sw = (w - gap * (n - 1)) / n;
        int lit = Math.round(Math.max(0f, Math.min(1f, ratio)) * n);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < n; i++) {
            p.setColor(i < lit ? onCol : offCol);
            float sx = x + i * (sw + gap);
            c.drawRoundRect(new RectF(sx, y, sx + sw, y + h), h / 2f, h / 2f, p);
        }
    }

    private static void drawNetHistoryChart(Canvas c, float x, float y, float w, float h,
                                            float[] rxHist, float[] txHist, int cyan, int muteCol, int stubCol, int divCol) {
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setColor(divCol);
        gp.setStrokeWidth(1.2f);
        c.drawLine(x, y, x + w, y, gp);
        c.drawLine(x, y + h * 0.5f, x + w, y + h * 0.5f, gp);
        c.drawLine(x, y + h, x + w, y + h, gp);

        int N = 14;
        int nAll = Math.max(rxHist.length, txHist.length);
        if (nAll == 0) return;
        int start = Math.max(0, nAll - 120);
        int span = nAll - start;

        float[] br = new float[N];
        float[] bt = new float[N];
        float mx = 1f;
        for (int i = 0; i < N; i++) {
            int s0 = start + (int) Math.floor(i * (span / (float) N));
            int s1 = start + Math.max(s0 - start + 1, (int) Math.floor((i + 1) * (span / (float) N)));
            float mr = 0f, mt = 0f;
            for (int j = s0; j < s1; j++) {
                if (j < rxHist.length) mr = Math.max(mr, rxHist[j]);
                if (j < txHist.length) mt = Math.max(mt, txHist[j]);
            }
            br[i] = mr;
            bt[i] = mt;
            mx = Math.max(mx, Math.max(mr, mt));
        }
        float top = mx * 1.15f;
        float slot = w / N;
        float bw = slot * 0.64f;
        float gap = 2f;
        float barW = (bw - gap) / 2f;

        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < N; i++) {
            float bx = x + i * slot + (slot - bw) / 2f;
            float hr = br[i] / top * (h - 4f);
            float ht = bt[i] / top * (h - 4f);

            bp.setColor(hr > 1f ? cyan : stubCol);
            float rh = Math.max(3f, hr);
            c.drawRoundRect(new RectF(bx, y + h - rh, bx + barW, y + h), 2.5f, 2.5f, bp);

            bp.setColor(ht > 1f ? muteCol : stubCol);
            float th = Math.max(3f, ht);
            c.drawRoundRect(new RectF(bx + barW + gap, y + h - th, bx + barW * 2 + gap, y + h), 2.5f, 2.5f, bp);
        }
    }

    private static void drawRefreshGlyph(Canvas c, float cx, float cy, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(2.0f, r * 0.28f));
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), -45f, 285f, false, p);

        Path arrow = new Path();
        float ax = cx + r * 0.72f;
        float ay = cy - r * 0.72f;
        float s = r * 0.45f;
        arrow.moveTo(ax, ay + s);
        arrow.lineTo(ax, ay - s * 0.3f);
        arrow.lineTo(ax - s * 1.2f, ay - s * 0.3f);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(1f);
        c.drawPath(arrow, p);
    }

    private static void drawThemeGlyph(Canvas c, float cx, float cy, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.FILL);
        c.drawArc(new RectF(cx - r, cy - r, cx + r, cy + r), 90f, 180f, true, p);
    }

    private static void drawArrow(Canvas c, float cx, float cy, boolean down, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        if (down) {
            c.drawLine(cx, cy - 5.5f, cx, cy + 5.5f, p);
            c.drawLine(cx - 4f, cy + 1.5f, cx, cy + 5.5f, p);
            c.drawLine(cx + 4f, cy + 1.5f, cx, cy + 5.5f, p);
        } else {
            c.drawLine(cx, cy - 5.5f, cx, cy + 5.5f, p);
            c.drawLine(cx - 4f, cy - 1.5f, cx, cy - 5.5f, p);
            c.drawLine(cx + 4f, cy - 1.5f, cx, cy - 5.5f, p);
        }
    }
}
