package io.pulse.vpsmonitor;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import javax.net.ssl.HttpsURLConnection;

public final class PulseApiClient {
    public static final String BASE_URL =
            "https://23.238.13.133:8443/pulse/bd9e67b8612a886a3b9fc1f490f284c988dafda3/";
    public static final String INDEX_URL = BASE_URL + "index.html";
    public static final String METRICS_URL = BASE_URL + "api/metrics";
    public static final String USAGE_URL = BASE_URL + "api/usage";
    public static final String LATENCY_URL = BASE_URL + "api/latency";

    private static final String CACHE_PREFS = "pulse_api_cache";
    private static final String KEY_METRICS_JSON = "metrics_json";
    private static final String KEY_USAGE_JSON = "usage_json";
    private static final String KEY_LATENCY_JSON = "latency_json";
    private static final String KEY_TIME_STR = "time_str";

    public static final class Snapshot {
        public boolean ok;
        public int cores = 1;
        public double cpuPercent;
        public double cpuUser;
        public double cpuSys;
        public double cpuIo;
        public double load1m;
        public double memPercent;
        public double memAvailBytes;
        public double swapPercent;
        public double rxBps;
        public double txBps;
        public double rttMs = -1;
        public double lossPct;
        public long uptimeSec;
        public double monthBytes;
        public double quotaBytes;
        public String timeStr = "--:--";
        public float[] cpuHist = new float[0];
        public float[] rxHist = new float[0];
        public float[] txHist = new float[0];
    }

    private PulseApiClient() {}

    public static Snapshot getCachedSnapshot(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
        String mRaw = sp.getString(KEY_METRICS_JSON, null);
        String uRaw = sp.getString(KEY_USAGE_JSON, null);
        String lRaw = sp.getString(KEY_LATENCY_JSON, null);
        String tStr = sp.getString(KEY_TIME_STR, "--:--");
        return parse(mRaw, uRaw, lRaw, tStr, mRaw != null);
    }

    public static Snapshot fetchAndCache(Context ctx) {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        String nowStr = sdf.format(new Date());

        String mRaw = null;
        String uRaw = null;
        String lRaw = null;
        try {
            mRaw = fetchUrl(METRICS_URL, 5000);
        } catch (Exception ignored) {
        }
        if (mRaw != null) {
            try {
                uRaw = fetchUrl(USAGE_URL, 4000);
            } catch (Exception ignored) {
            }
            try {
                lRaw = fetchUrl(LATENCY_URL, 3500);
            } catch (Exception ignored) {
            }
        }

        SharedPreferences sp = ctx.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE);
        if (mRaw != null) {
            SharedPreferences.Editor ed = sp.edit();
            ed.putString(KEY_METRICS_JSON, mRaw);
            ed.putString(KEY_TIME_STR, nowStr);
            if (uRaw != null) {
                ed.putString(KEY_USAGE_JSON, uRaw);
            }
            if (lRaw != null) {
                ed.putString(KEY_LATENCY_JSON, lRaw);
            }
            ed.apply();
            return parse(
                    mRaw,
                    uRaw != null ? uRaw : sp.getString(KEY_USAGE_JSON, null),
                    lRaw != null ? lRaw : sp.getString(KEY_LATENCY_JSON, null),
                    nowStr,
                    true);
        } else {
            Snapshot cached = getCachedSnapshot(ctx);
            cached.ok = false;
            return cached;
        }
    }

    private static Snapshot parse(String mRaw, String uRaw, String lRaw, String timeStr, boolean ok) {
        Snapshot s = new Snapshot();
        s.timeStr = timeStr != null ? timeStr : "--:--";
        s.ok = ok;
        if (mRaw != null) {
            try {
                JSONObject m = new JSONObject(mRaw);
                JSONObject host = m.optJSONObject("host");
                JSONObject cpu = m.optJSONObject("cpu");
                JSONObject mem = m.optJSONObject("memory");
                JSONObject net = m.optJSONObject("network");
                JSONObject hist = m.optJSONObject("history");

                if (host != null) {
                    s.cores = Math.max(1, host.optInt("cpu_cores", 1));
                    s.uptimeSec = host.optLong("uptime_seconds", 0);
                }
                if (cpu != null) {
                    s.cpuPercent = cpu.optDouble("total_percent", 0);
                    s.cpuUser = cpu.optDouble("user_percent", 0);
                    s.cpuSys = cpu.optDouble("system_percent", 0);
                    s.cpuIo = cpu.optDouble("iowait_percent", 0);
                    JSONArray la = cpu.optJSONArray("load_avg");
                    if (la != null && la.length() > 0) {
                        s.load1m = la.optDouble(0, 0);
                    }
                }
                if (mem != null) {
                    s.memPercent = mem.optDouble("percent", 0);
                    s.memAvailBytes = mem.optDouble("available_bytes", 0);
                    s.swapPercent = mem.optDouble("swap_percent", 0);
                }
                if (net != null) {
                    s.rxBps = net.optDouble("rx_bytes_per_sec", 0);
                    s.txBps = net.optDouble("tx_bytes_per_sec", 0);
                }
                if (hist != null) {
                    s.cpuHist = toFloatArray(hist.optJSONArray("cpu"));
                    s.rxHist = toFloatArray(hist.optJSONArray("net_rx_bps"));
                    s.txHist = toFloatArray(hist.optJSONArray("net_tx_bps"));
                }
            } catch (Exception ignored) {
                s.ok = false;
            }
        }
        if (uRaw != null) {
            try {
                JSONObject u = new JSONObject(uRaw);
                s.monthBytes = u.optDouble("rx_bytes", 0) + u.optDouble("tx_bytes", 0);
                s.quotaBytes = u.optDouble("total_bytes", 0);
            } catch (Exception ignored) {
            }
        }
        if (lRaw != null) {
            try {
                JSONObject lo = new JSONObject(lRaw);
                JSONArray targets = lo.optJSONArray("targets");
                if (targets != null && targets.length() > 0) {
                    JSONObject t0 = targets.optJSONObject(0);
                    if (t0 != null) {
                        JSONObject latest = t0.optJSONObject("latest");
                        if (latest != null && !latest.isNull("rtt_ms")) {
                            s.rttMs = latest.optDouble("rtt_ms", -1);
                        }
                        JSONObject stats = t0.optJSONObject("stats");
                        if (stats != null) {
                            JSONObject s24 = stats.optJSONObject("24h");
                            if (s24 != null) {
                                s.lossPct = s24.optDouble("loss_pct", 0);
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return s;
    }

    private static float[] toFloatArray(JSONArray arr) {
        if (arr == null) return new float[0];
        int len = arr.length();
        float[] out = new float[len];
        for (int i = 0; i < len; i++) {
            out[i] = (float) arr.optDouble(i, 0);
        }
        return out;
    }

    private static String fetchUrl(String urlStr, int timeoutMs) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs);
        conn.setRequestProperty("Cache-Control", "no-store");
        try {
            if (conn.getResponseCode() != 200) {
                return null;
            }
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    public static String[] fmtBytesParts(double b) {
        String[] u = {"B", "KB", "MB", "GB", "TB", "PB"};
        int i = 0;
        while (b >= 1024.0 && i < u.length - 1) {
            b /= 1024.0;
            i++;
        }
        String n = (i == 0 || b >= 100.0)
                ? String.format(Locale.US, "%.0f", b)
                : String.format(Locale.US, "%.1f", b);
        return new String[]{n, u[i]};
    }

    public static String fmtRate(double b) {
        String[] u = {"B/S", "K/S", "M/S", "G/S"};
        int i = 0;
        while (b >= 1024.0 && i < u.length - 1) {
            b /= 1024.0;
            i++;
        }
        if (i == 0 || b >= 100.0) {
            return String.format(Locale.US, "%.0f%s", b, u[i]);
        }
        return String.format(Locale.US, "%.1f%s", b, u[i]);
    }

    public static String fmtUp(long s) {
        if (s <= 0) return "--";
        long d = s / 86400;
        long h = (s % 86400) / 3600;
        long m = (s % 3600) / 60;
        if (d > 0) return d + "D " + h + "H";
        if (h > 0) return h + "H " + m + "M";
        return m + "M";
    }

    public static String fmtMs(double ms) {
        if (ms < 0) return "--";
        return Math.round(ms) + "ms";
    }
}
