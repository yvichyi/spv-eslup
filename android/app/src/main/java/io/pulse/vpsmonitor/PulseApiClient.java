package io.pulse.vpsmonitor;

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

    public static final class Snapshot {
        public boolean ok;
        public double cpuPercent;
        public double load1m;
        public double memPercent;
        public double rxBps;
        public double txBps;
        public long uptimeSec;
        public double monthBytes;
        public double quotaBytes;
        public String timeStr;
    }

    private PulseApiClient() {}

    public static Snapshot fetchSnapshot() {
        Snapshot s = new Snapshot();
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        s.timeStr = sdf.format(new Date());

        try {
            String mRaw = fetchUrl(METRICS_URL);
            if (mRaw == null) {
                return s;
            }
            JSONObject m = new JSONObject(mRaw);
            JSONObject host = m.optJSONObject("host");
            JSONObject cpu = m.optJSONObject("cpu");
            JSONObject mem = m.optJSONObject("memory");
            JSONObject net = m.optJSONObject("network");

            s.cpuPercent = cpu != null ? cpu.optDouble("total_percent", 0) : 0;
            if (cpu != null) {
                JSONArray la = cpu.optJSONArray("load_avg");
                if (la != null && la.length() > 0) {
                    s.load1m = la.optDouble(0, 0);
                }
            }
            s.memPercent = mem != null ? mem.optDouble("percent", 0) : 0;
            s.rxBps = net != null ? net.optDouble("rx_bytes_per_sec", 0) : 0;
            s.txBps = net != null ? net.optDouble("tx_bytes_per_sec", 0) : 0;
            s.uptimeSec = host != null ? host.optLong("uptime_seconds", 0) : 0;
            s.ok = true;

            try {
                String uRaw = fetchUrl(USAGE_URL);
                if (uRaw != null) {
                    JSONObject u = new JSONObject(uRaw);
                    s.monthBytes = u.optDouble("rx_bytes", 0) + u.optDouble("tx_bytes", 0);
                    s.quotaBytes = u.optDouble("total_bytes", 0);
                }
            } catch (Exception ignored) {
            }
        } catch (Exception ignored) {
        }
        return s;
    }

    private static String fetchUrl(String urlStr) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(5000);
        conn.setReadTimeout(5000);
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

    public static String fmtBytes(double b) {
        String[] u = {"B", "K", "M", "G", "T", "P"};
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

    public static String fmtRate(double b) {
        return fmtBytes(b) + "/S";
    }

    public static String fmtUp(long s) {
        if (s <= 0) return "--";
        long d = s / 86400;
        long h = (s % 86400) / 3600;
        long m = (s % 3600) / 60;
        if (d > 0) return d + "D" + h + "H";
        if (h > 0) return h + "H" + m + "M";
        return m + "M";
    }
}
