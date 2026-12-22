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

    private static final int STYLE_CLAY = 0;
    private static final int STYLE_BRAUN = 1;
    private static final int STYLE_SONAR = 2;
    private static final int STYLE_PIXEL = 3;
    private static final int STYLE_PRINT = 4;

    private static final class WidgetTheme {
        final String code;
        final int style;
        final boolean isLight;
        final int chassis;
        final int tile;
        final int raised;
        final int mute;
        final int tickOff;
        final int t1;
        final int t2;
        final int div;
        final int inv;
        final int onInv;
        final int onInv2;
        final int onInvDiv;
        final int accent;
        final int warn;
        final int alert;
        final int stroke;
        final float strokeW;
        final float cardR;
        final float tileR;

        WidgetTheme(String code, int style, boolean isLight,
                    int chassis, int tile, int raised, int mute, int tickOff,
                    int t1, int t2, int div,
                    int inv, int onInv, int onInv2, int onInvDiv,
                    int accent, int warn, int alert,
                    int stroke, float strokeW, float cardR, float tileR) {
            this.code = code;
            this.style = style;
            this.isLight = isLight;
            this.chassis = chassis;
            this.tile = tile;
            this.raised = raised;
            this.mute = mute;
            this.tickOff = tickOff;
            this.t1 = t1;
            this.t2 = t2;
            this.div = div;
            this.inv = inv;
            this.onInv = onInv;
            this.onInv2 = onInv2;
            this.onInvDiv = onInvDiv;
            this.accent = accent;
            this.warn = warn;
            this.alert = alert;
            this.stroke = stroke;
            this.strokeW = strokeW;
            this.cardR = cardR;
            this.tileR = tileR;
        }
    }

    // 6 pure-design skins aligned with VPS Pulse v7 Web Dashboard
    private static final WidgetTheme[] THEMES = new WidgetTheme[]{
            // 0: MATTE (Dark Clay)
            new WidgetTheme("MATTE", STYLE_CLAY, false,
                    0xFF191919, 0xFF2B2B2D, 0xFF3A3A3D, 0xFF55555A, 0xFF5A5A5F,
                    0xFFFFFFFF, 0xFFA8A8AC, 0x1FFFFFFF,
                    0xFFFFFFFF, 0xFF191919, 0xFF5C5C61, 0x22191919,
                    0xFF12B5F5, 0xFFF8A808, 0xFFF02A3E,
                    0x00000000, 0f, 36f, 26f),
            // 1: LIGHT (Ceramic Clay)
            new WidgetTheme("LIGHT", STYLE_CLAY, true,
                    0xFFECECE8, 0xFFFFFFFF, 0xFFE5E5E0, 0xFFD2D2CC, 0xFFC2C2BC,
                    0xFF191919, 0xFF5C5C61, 0x1A191919,
                    0xFF191919, 0xFFFFFFFF, 0xFFA8A8AC, 0x26FFFFFF,
                    0xFF12B5F5, 0xFFE09C1F, 0xFFF02A3E,
                    0x00000000, 0f, 36f, 26f),
            // 2: BRAUN (SK-4 Bone Aluminum + Signal Orange)
            new WidgetTheme("BRAUN", STYLE_BRAUN, true,
                    0xFFEAE5DC, 0xFFF6F3ED, 0xFFDFDAD0, 0xFFC9C2B6, 0xFFC4BDB0,
                    0xFF1C1B19, 0xFF5B564D, 0x1F1C1B19,
                    0xFF1C1B19, 0xFFF6F3ED, 0xFFC4BDB0, 0x26F6F3ED,
                    0xFFE34A26, 0xFFC98B14, 0xFFE34A26,
                    0x2D1C1B19, 2f, 24f, 16f),
            // 3: SONAR (Aerospace Vector Cyan)
            new WidgetTheme("SONAR", STYLE_SONAR, false,
                    0xFF050B0B, 0xFF0B181A, 0xFF12282B, 0xFF1F4246, 0xFF1A3A3D,
                    0xFFE2FFF6, 0xFF79B5A8, 0x284AF0C4,
                    0xFF4AF0C4, 0xFF050B0B, 0xFF113331, 0x28050B0B,
                    0xFF4AF0C4, 0xFFFFB02E, 0xFFFF4766,
                    0x554AF0C4, 1.8f, 14f, 8f),
            // 4: PIXEL (16-bit Retro RPG)
            new WidgetTheme("PIXEL", STYLE_PIXEL, false,
                    0xFF161227, 0xFF241D3D, 0xFF312854, 0xFF4A3D78, 0xFF3E3366,
                    0xFFFFF8E7, 0xFFB9B0E6, 0x33605096,
                    0xFFFFD166, 0xFF161227, 0xFF514313, 0x26161227,
                    0xFF5BE37D, 0xFFFFD166, 0xFFFF5C77,
                    0xFF605096, 3.0f, 8f, 4f),
            // 5: PRINT (Broadsheet Newsprint + Vermilion)
            new WidgetTheme("PRINT", STYLE_PRINT, true,
                    0xFFE7E0D0, 0xFFF3EEE3, 0xFFE3DAC8, 0xFFC5BBA7, 0xFFC8BEAA,
                    0xFF141414, 0xFF5A5349, 0x26141414,
                    0xFF141414, 0xFFF3EEE3, 0xFFB9B0A0, 0x26F3EEE3,
                    0xFFC8231D, 0xFFC87A00, 0xFFC8231D,
                    0xFF141414, 2.0f, 10f, 4f),
    };

    private MatteWidgetRenderer() {}

    private static WidgetTheme themeAt(int idx) {
        if (idx < 0 || idx >= THEMES.length) return THEMES[0];
        return THEMES[idx];
    }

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
        return renderCard(ctx, s, isLight ? 1 : 0, isLive, syncing);
    }

    public static Bitmap renderCard(Context ctx, PulseApiClient.Snapshot s, int themeIdx, boolean isLive, boolean syncing) {
        ensureFonts(ctx);
        WidgetTheme th = themeAt(themeIdx);
        int W = 680;
        int H = 320;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // Outer chassis
        p.setColor(th.chassis);
        RectF chassisRect = new RectF(0, 0, W, H);
        c.drawRoundRect(chassisRect, th.cardR, th.cardR, p);

        // Tile rects (keep exact proportions matching widget_card.xml click zones!)
        RectF leftTile = new RectF(10, 10, 294, 310);
        RectF trTile = new RectF(302, 10, 670, 158);
        RectF brTile = new RectF(302, 166, 670, 310);

        p.setColor(th.tile);
        c.drawRoundRect(leftTile, th.tileR, th.tileR, p);
        p.setColor(th.inv);
        c.drawRoundRect(trTile, th.tileR, th.tileR, p);
        p.setColor(th.tile);
        c.drawRoundRect(brTile, th.tileR, th.tileR, p);

        if (th.strokeW > 0f) {
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(th.strokeW);
            sp.setColor(th.stroke);
            c.drawRoundRect(leftTile, th.tileR, th.tileR, sp);
            c.drawRoundRect(brTile, th.tileR, th.tileR, sp);
            if (th.style == STYLE_PIXEL) {
                sp.setColor(0xFFFFF8E7);
                c.drawRoundRect(trTile, th.tileR, th.tileR, sp);
            } else {
                c.drawRoundRect(trTile, th.tileR, th.tileR, sp);
            }
        }

        // --- LEFT HERO CONTENT ---
        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setTypeface(sMono);
        mono.setLetterSpacing(0.03f);

        mono.setTextSize(21f);
        mono.setColor(th.t1);
        c.drawText("CPU · " + s.cores + "C", 24f, 41f, mono);

        mono.setTextSize(18f);
        mono.setColor(th.t2);
        c.drawText(String.format(Locale.US, "LD %.2f", s.load1m), 24f, 67f, mono);

        // ICMP RTT readout row (cleanly below Load, zero collision with hero CPU%!)
        String rttTxt = "RTT " + PulseApiClient.fmtMs(s.rttMs);
        int rttCol = (s.lossPct >= 5.0 || (s.ok && s.rttMs < 0))
                ? th.alert
                : (s.lossPct >= 2.0 ? th.warn : th.t2);
        if (s.lossPct >= 1.0) {
            rttTxt += String.format(Locale.US, " · %.0f%%", s.lossPct);
        }
        mono.setTextSize(16.5f);
        mono.setColor(rttCol);
        c.drawText(rttTxt, 24f, 92f, mono);

        // Skin-specific dial top-right of hero tile
        drawDialByTheme(c, th, 234f, 70f, 44f, (float) s.cpuPercent);

        // Hero big numeral lockup
        int cp = (int) Math.max(0, Math.min(100, Math.round(s.cpuPercent)));
        String cpStr = (s.ok || s.cpuPercent > 0) ? String.valueOf(cp) : "--";
        Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        num.setTypeface(sAntonio);
        num.setColor(th.t1);
        float heroSize = cpStr.length() >= 3 ? 96f : 114f;
        num.setTextSize(heroSize);
        float numW = num.measureText(cpStr);
        float baseY = 288f;
        c.drawText(cpStr, 24f, baseY, num);

        Paint unit = new Paint(Paint.ANTI_ALIAS_FLAG);
        unit.setTypeface(sAntonio);
        unit.setColor(th.t1);
        unit.setTextSize(23f);
        float ux = 24f + numW + 8f;
        c.drawText("%", ux, baseY - 26f, unit);
        c.drawText("CPU", ux, baseY - 2f, unit);

        // Subtle skin label chip right above sparkline
        mono.setTextSize(13f);
        mono.setColor(th.t2);
        float codeW = mono.measureText(th.code);
        c.drawText(th.code, 278f - codeW, 224f, mono);

        // 7-bar CPU Spark bottom-right of hero
        drawCpuSpark(c, 200f, 236f, 78f, 52f, s.cpuHist,
                th.style == STYLE_CLAY ? th.t1 : th.accent, th.mute, th.style == STYLE_PIXEL || th.style == STYLE_SONAR || th.style == STYLE_PRINT ? 0f : 3f);

        // --- TOP-RIGHT INVERTED TILE CONTENT ---
        boolean offline = !s.ok && !syncing && "--:--".equals(s.timeStr);
        String modeLbl = syncing ? "SYNC" : (offline ? "OFFLINE" : (isLive ? "LIVE 15S" : "AUTO 1M"));
        int pillBg = offline ? th.warn : th.onInvDiv;
        int pillTx = offline ? 0xFF191919 : th.onInv;

        p.setColor(pillBg);
        float pillR = th.style == STYLE_PIXEL || th.style == STYLE_PRINT ? 4f : (th.style == STYLE_SONAR ? 6f : 15f);
        c.drawRoundRect(new RectF(316, 21, 450, 51), pillR, pillR, p);

        p.setColor(offline ? 0xFF191919 : (isLive ? th.alert : th.onInv));
        c.drawCircle(331f, 36f, 4.5f, p);

        mono.setTextSize(17f);
        mono.setColor(pillTx);
        c.drawText(modeLbl, 342f, 42f, mono);

        mono.setTextSize(18f);
        mono.setColor(th.onInv2);
        c.drawText(s.timeStr, 462f, 42f, mono);

        // Theme cycle button (cx=596, cy=36, r=16) - matches w_hit_theme!
        p.setColor(th.onInvDiv);
        c.drawCircle(596f, 36f, 16f, p);
        drawThemeGlyph(c, 596f, 36f, 7.5f, th.onInv);

        // Refresh button (cx=638, cy=36, r=16) - matches w_hit_refresh!
        p.setColor(th.onInv);
        c.drawCircle(638f, 36f, 16f, p);
        drawRefreshGlyph(c, 638f, 36f, 7.5f, th.inv);

        // RAM + Month numeral lockups
        float midBaseY = 120f;
        int mp = (int) Math.max(0, Math.min(100, Math.round(s.memPercent)));
        String mpStr = (s.ok || s.memPercent > 0) ? String.valueOf(mp) : "--";
        num.setColor(th.onInv);
        num.setTextSize(62f);
        float mpW = num.measureText(mpStr);
        c.drawText(mpStr, 316f, midBaseY, num);

        unit.setColor(th.onInv);
        unit.setTextSize(17f);
        c.drawText("%", 316f + mpW + 6f, midBaseY - 19f, unit);
        unit.setColor(th.onInv2);
        c.drawText("RAM", 316f + mpW + 6f, midBaseY - 1f, unit);

        String[] monParts = s.quotaBytes > 0 ? PulseApiClient.fmtBytesParts(s.monthBytes) : new String[]{"--", "GB"};
        num.setColor(th.onInv);
        num.setTextSize(monParts[0].length() >= 4 ? 54f : 62f);
        float monW = num.measureText(monParts[0]);
        float monX = 486f;
        c.drawText(monParts[0], monX, midBaseY, num);

        unit.setColor(th.onInv);
        unit.setTextSize(17f);
        c.drawText(monParts[1], monX + monW + 6f, midBaseY - 19f, unit);
        unit.setColor(th.onInv2);
        c.drawText("MO", monX + monW + 6f, midBaseY - 1f, unit);

        // 18-segment RAM strip
        float segR = (th.style == STYLE_PIXEL || th.style == STYLE_SONAR || th.style == STYLE_PRINT) ? 1f : 4f;
        drawSegmentStrip(c, 316f, 135f, 338f, 8f, 18, mp / 100f, th.onInv, th.onInvDiv, segR);

        // --- BOTTOM-RIGHT NETWORK PLATE CONTENT ---
        String rxStr = PulseApiClient.fmtRate(s.rxBps);
        String txStr = PulseApiClient.fmtRate(s.txBps);

        drawArrow(c, 322f, 191f, true, th.accent);
        mono.setTextSize(19f);
        mono.setColor(th.t1);
        c.drawText(rxStr, 334f, 198f, mono);

        float rxEnd = 334f + mono.measureText(rxStr);
        float txArrowX = Math.max(428f, rxEnd + 16f);
        drawArrow(c, txArrowX, 191f, false, th.t2);
        mono.setColor(th.t2);
        c.drawText(txStr, txArrowX + 12f, 198f, mono);

        String upText = "UP " + PulseApiClient.fmtUp(s.uptimeSec);
        mono.setTextSize(17f);
        mono.setColor(th.t2);
        float upW = mono.measureText(upText);
        c.drawText(upText, 654f - upW, 198f, mono);

        float barR = (th.style == STYLE_PIXEL || th.style == STYLE_SONAR || th.style == STYLE_PRINT) ? 0f : 2.5f;
        drawNetHistoryChart(c, 316f, 212f, 338f, 82f, s.rxHist, s.txHist, th.accent, th.mute, th.raised, th.div, barR);

        return bmp;
    }

    public static Bitmap renderDial(Context ctx, PulseApiClient.Snapshot s, boolean isLight, boolean isLive, boolean syncing) {
        return renderDial(ctx, s, isLight ? 1 : 0, isLive, syncing);
    }

    public static Bitmap renderDial(Context ctx, PulseApiClient.Snapshot s, int themeIdx, boolean isLive, boolean syncing) {
        ensureFonts(ctx);
        WidgetTheme th = themeAt(themeIdx);
        int W = 400;
        int H = 400;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(th.chassis);
        float outerR = th.cardR + 6f;
        float innerR = th.tileR + 6f;
        c.drawRoundRect(new RectF(0, 0, W, H), outerR, outerR, p);

        RectF inner = new RectF(10, 10, W - 10, H - 10);
        p.setColor(th.tile);
        c.drawRoundRect(inner, innerR, innerR, p);
        if (th.strokeW > 0f) {
            Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(th.strokeW);
            sp.setColor(th.stroke);
            c.drawRoundRect(inner, innerR, innerR, sp);
        }

        Paint mono = new Paint(Paint.ANTI_ALIAS_FLAG);
        mono.setTypeface(sMono);
        mono.setLetterSpacing(0.03f);

        mono.setTextSize(22f);
        mono.setColor(th.t1);
        c.drawText("PULSE · " + th.code, 26f, 48f, mono);

        mono.setTextSize(19f);
        mono.setColor(th.t2);
        String sub = syncing ? "SYNC..." : ((s.ok ? s.timeStr : "OFF") + (isLive ? " LIVE" : " AUTO"));
        c.drawText(sub, 26f, 75f, mono);

        // Top-right refresh button - matches wd_hit_refresh!
        p.setColor(th.inv);
        c.drawCircle(348f, 48f, 22f, p);
        drawRefreshGlyph(c, 348f, 48f, 9.5f, th.onInv);

        // Center-right skin-specific dial
        drawDialByTheme(c, th, 276f, 182f, 80f, (float) s.cpuPercent);

        // Bottom-left giant CPU%
        int cp = (int) Math.max(0, Math.min(100, Math.round(s.cpuPercent)));
        String cpStr = (s.ok || s.cpuPercent > 0) ? String.valueOf(cp) : "--";
        Paint num = new Paint(Paint.ANTI_ALIAS_FLAG);
        num.setTypeface(sAntonio);
        num.setColor(th.t1);
        num.setTextSize(cpStr.length() >= 3 ? 108f : 134f);
        float numW = num.measureText(cpStr);
        float baseY = 364f;
        c.drawText(cpStr, 26f, baseY, num);

        Paint unit = new Paint(Paint.ANTI_ALIAS_FLAG);
        unit.setTypeface(sAntonio);
        unit.setColor(th.t1);
        unit.setTextSize(25f);
        float ux = 26f + numW + 8f;
        c.drawText("%", ux, baseY - 28f, unit);
        c.drawText("CPU", ux, baseY - 2f, unit);

        // Bottom-right RAM + ICMP RTT + RX
        int mp = (int) Math.max(0, Math.min(100, Math.round(s.memPercent)));
        String ramTxt = "RAM " + ((s.ok || s.memPercent > 0) ? mp + "%" : "--");
        mono.setTextSize(21f);
        mono.setColor(th.t1);
        float ramW = mono.measureText(ramTxt);
        c.drawText(ramTxt, 374f - ramW, 294f, mono);

        float segR = (th.style == STYLE_PIXEL || th.style == STYLE_SONAR || th.style == STYLE_PRINT) ? 1f : 4f;
        drawSegmentStrip(c, 248f, 306f, 126f, 8f, 8, mp / 100f, th.accent, th.mute, segR);

        String rttTxt = "RTT " + PulseApiClient.fmtMs(s.rttMs);
        int rttCol = (s.lossPct >= 5.0 || (s.ok && s.rttMs < 0))
                ? th.alert
                : (s.lossPct >= 2.0 ? th.warn : th.t2);
        mono.setTextSize(17.5f);
        mono.setColor(rttCol);
        float rttW = mono.measureText(rttTxt);
        c.drawText(rttTxt, 374f - rttW, 336f, mono);

        String rxTxt = PulseApiClient.fmtRate(s.rxBps);
        mono.setTextSize(19.5f);
        mono.setColor(th.accent);
        float rxW = mono.measureText(rxTxt);
        drawArrow(c, 374f - rxW - 14f, 358f, true, th.accent);
        c.drawText(rxTxt, 374f - rxW, 365f, mono);

        return bmp;
    }

    private static void drawDialByTheme(Canvas c, WidgetTheme th, float cx, float cy, float R, float percent) {
        if (th.style == STYLE_CLAY) {
            drawClayDial(c, cx, cy, R, percent, th.t1, th.tickOff, th.isLight);
        } else if (th.style == STYLE_SONAR) {
            drawSonarDial(c, cx, cy, R, percent, th);
        } else if (th.style == STYLE_BRAUN) {
            drawBraunDial(c, cx, cy, R, percent, th);
        } else if (th.style == STYLE_PIXEL) {
            drawPixelDial(c, cx, cy, R, percent, th);
        } else {
            drawPrintDial(c, cx, cy, R, percent, th);
        }
    }

    private static void drawSonarDial(Canvas c, float cx, float cy, float R, float percent, WidgetTheme th) {
        float pct = Math.max(0f, Math.min(100f, percent));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(0x554AF0C4);
        c.drawCircle(cx, cy, R, p);
        c.drawCircle(cx, cy, R * 0.62f, p);
        c.drawLine(cx - R, cy, cx + R, cy, p);
        c.drawLine(cx, cy - R, cx, cy + R, p);

        int segs = 24;
        int lit = Math.round(pct / 100f * segs);
        float arcR = R * 0.80f;
        p.setStrokeWidth(Math.max(4f, R * 0.11f));
        p.setStrokeCap(Paint.Cap.BUTT);
        RectF oval = new RectF(cx - arcR, cy - arcR, cx + arcR, cy + arcR);
        int activeCol = pct >= 80f ? th.alert : (pct >= 60f ? th.warn : th.accent);
        for (int i = 0; i < segs; i++) {
            float startDeg = -90f + i * (360f / segs) + 2f;
            float sweepDeg = (360f / segs) - 4f;
            p.setColor(i < lit ? activeCol : 0x264AF0C4);
            c.drawArc(oval, startDeg, sweepDeg, false, p);
        }
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(th.chassis);
        c.drawCircle(cx, cy, R * 0.34f, fill);
        fill.setColor(activeCol);
        c.drawCircle(cx, cy, Math.max(4f, R * 0.10f), fill);
    }

    private static void drawBraunDial(Canvas c, float cx, float cy, float R, float percent, WidgetTheme th) {
        float pct = Math.max(0f, Math.min(100f, percent));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Clean anodized platter base + flat matte vinyl center
        p.setColor(0xFFD6D0C5);
        c.drawCircle(cx, cy, R, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setColor(th.t1);
        c.drawCircle(cx, cy, R, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(th.t1);
        c.drawCircle(cx, cy, R * 0.80f, p);

        // Iconic Bauhaus split cream/orange center label
        float lr = R * 0.44f;
        RectF lOval = new RectF(cx - lr, cy - lr, cx + lr, cy + lr);
        p.setColor(0xFFF6F3ED);
        c.drawArc(lOval, 180f, 180f, true, p);
        p.setColor(th.accent);
        c.drawArc(lOval, 0f, 180f, true, p);

        // Orange cue sweep arc + pointer
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(3f, R * 0.08f));
        p.setColor(th.accent);
        float aR = R * 0.90f;
        c.drawArc(new RectF(cx - aR, cy - aR, cx + aR, cy + aR), -90f, pct * 3.6f, false, p);

        double ptrAng = (pct / 100.0) * Math.PI * 2.0 - Math.PI / 2.0;
        p.setStrokeWidth(Math.max(2.5f, R * 0.055f));
        p.setColor(0xFFF6F3ED);
        c.drawLine(
                (float) (cx + Math.cos(ptrAng) * (R * 0.14f)),
                (float) (cy + Math.sin(ptrAng) * (R * 0.14f)),
                (float) (cx + Math.cos(ptrAng) * (R * 0.72f)),
                (float) (cy + Math.sin(ptrAng) * (R * 0.72f)),
                p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(th.t1);
        c.drawCircle(cx, cy, Math.max(3f, R * 0.07f), p);
    }

    private static void drawPixelDial(Canvas c, float cx, float cy, float R, float percent, WidgetTheme th) {
        float pct = Math.max(0f, Math.min(100f, percent));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Retro square pixel gauge box
        RectF box = new RectF(cx - R * 0.88f, cy - R * 0.88f, cx + R * 0.88f, cy + R * 0.88f);
        p.setColor(0xFF0F0C1E);
        c.drawRect(box, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0xFFFFF8E7);
        c.drawRect(box, p);

        // 5 stacked retro blocks
        int blocks = 5;
        int lit = Math.max(1, Math.round(pct / 100f * blocks));
        p.setStyle(Paint.Style.FILL);
        float bw = box.width() - 16f;
        float gap = 4f;
        float bh = (box.height() - 16f - gap * (blocks - 1)) / blocks;
        for (int i = 0; i < blocks; i++) {
            float top = box.bottom - 8f - (i + 1) * bh - i * gap;
            int col = i >= 4 ? th.alert : (i >= 3 ? th.warn : th.accent);
            p.setColor(i < lit ? col : 0xFF282046);
            c.drawRect(new RectF(box.left + 8f, top, box.left + 8f + bw, top + bh), p);
        }
    }

    private static void drawPrintDial(Canvas c, float cx, float cy, float R, float percent, WidgetTheme th) {
        float pct = Math.max(0f, Math.min(100f, percent));
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float baseY = cy + R * 0.42f;
        float r = R * 0.90f;
        RectF oval = new RectF(cx - r, baseY - r, cx + r, baseY + r);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(th.t1);
        c.drawArc(oval, 180f, 180f, false, p);
        c.drawLine(cx - r - 4f, baseY, cx + r + 4f, baseY, p);

        for (int i = 0; i <= 10; i++) {
            double ang = Math.PI + (i / 10.0) * Math.PI;
            float rIn = r * (i % 5 == 0 ? 0.72f : 0.84f);
            p.setStrokeWidth(i % 5 == 0 ? 2.2f : 1.3f);
            p.setColor(i >= 8 ? th.accent : th.t1);
            c.drawLine(
                    (float) (cx + Math.cos(ang) * rIn), (float) (baseY + Math.sin(ang) * rIn),
                    (float) (cx + Math.cos(ang) * r), (float) (baseY + Math.sin(ang) * r),
                    p);
        }

        double nAng = Math.PI + (pct / 100.0) * Math.PI;
        p.setStrokeWidth(3.0f);
        p.setColor(th.accent);
        c.drawLine(cx, baseY, (float) (cx + Math.cos(nAng) * (r * 0.88f)), (float) (baseY + Math.sin(nAng) * (r * 0.88f)), p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(th.t1);
        c.drawCircle(cx, baseY, Math.max(4.5f, R * 0.11f), p);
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

    private static void drawCpuSpark(Canvas c, float x, float y, float w, float h, float[] hist, int onCol, int muteCol, float radius) {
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
            c.drawRoundRect(new RectF(bx, y + h - bh, bx + bw, y + h), radius, radius, p);
        }
    }

    private static void drawSegmentStrip(Canvas c, float x, float y, float w, float h, int n, float ratio, int onCol, int offCol, float radius) {
        float gap = 4f;
        float sw = (w - gap * (n - 1)) / n;
        int lit = Math.round(Math.max(0f, Math.min(1f, ratio)) * n);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < n; i++) {
            p.setColor(i < lit ? onCol : offCol);
            float sx = x + i * (sw + gap);
            c.drawRoundRect(new RectF(sx, y, sx + sw, y + h), radius, radius, p);
        }
    }

    private static void drawNetHistoryChart(Canvas c, float x, float y, float w, float h,
                                            float[] rxHist, float[] txHist, int accent, int muteCol, int stubCol, int divCol, float radius) {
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

            bp.setColor(hr > 1f ? accent : stubCol);
            float rh = Math.max(3f, hr);
            c.drawRoundRect(new RectF(bx, y + h - rh, bx + barW, y + h), radius, radius, bp);

            bp.setColor(ht > 1f ? muteCol : stubCol);
            float th = Math.max(3f, ht);
            c.drawRoundRect(new RectF(bx + barW + gap, y + h - th, bx + barW * 2 + gap, y + h), radius, radius, bp);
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
