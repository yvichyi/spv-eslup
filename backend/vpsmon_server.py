#!/usr/bin/env python3
"""VPS Pulse compatible monitoring server (stdlib only). Reads /proc, serves /api/ping, /api/metrics, /api/processes."""
import json, os, socket, sys, threading, time, hmac, platform
from collections import deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

CONF = os.environ.get("VPSMON_CONF", "/etc/vpsmon/config.json")
conf = {"token": "", "port": 9109, "bind": "0.0.0.0"}
try:
    conf.update(json.load(open(CONF)))
except Exception as e:
    print("config load failed:", e, file=sys.stderr)
TOKEN = conf["token"]
HIST_LEN = 300
NCPU = os.cpu_count() or 1
PAGE = os.sysconf("SC_PAGE_SIZE")
CLK = os.sysconf("SC_CLK_TCK")

def rd(p):
    with open(p) as f:
        return f.read()

def cpu_times():
    out = []
    for l in rd("/proc/stat").splitlines():
        if l.startswith("cpu"):
            p = l.split()
            out.append((p[0], [int(x) for x in p[1:]]))
    return out

def pct(prev, cur):
    d = [c - p for p, c in zip(prev, cur)]
    tot = sum(d[:8]) or 1  # user nice system idle iowait irq softirq steal
    g = lambda i: d[i] if i < len(d) else 0
    user = g(0) + g(1); sysp = g(2) + g(5) + g(6)
    idle = g(3) + g(4)
    return dict(total=100.0 * (tot - idle) / tot, user=100.0 * user / tot, system=100.0 * sysp / tot,
                iowait=100.0 * g(4) / tot, steal=100.0 * g(7) / tot)

def net_stats():
    r = {}
    for l in rd("/proc/net/dev").splitlines()[2:]:
        n, v = l.split(":", 1)
        n = n.strip(); f = v.split()
        if n == "lo" or n.startswith(("docker", "veth", "br-")):
            continue
        r[n] = (int(f[0]), int(f[8]))
    return r

def primary_iface(names):
    try:
        for l in rd("/proc/net/route").splitlines()[1:]:
            f = l.split()
            if f[1] == "00000000" and f[0] in names:
                return f[0]
    except Exception:
        pass
    return sorted(names)[0] if names else "eth0"

_users = {}
def uname(uid):
    if uid not in _users:
        try:
            import pwd; _users[uid] = pwd.getpwuid(uid).pw_name
        except Exception:
            _users[uid] = str(uid)
    return _users[uid]

def proc_snapshot():
    r = {}
    for d in os.listdir("/proc"):
        if not d.isdigit():
            continue
        try:
            s = rd("/proc/%s/stat" % d)
            rp = s.rindex(")")
            name = s[s.index("(") + 1:rp]
            f = s[rp + 2:].split()
            ticks = int(f[11]) + int(f[12])
            rss = int(f[21]) * PAGE
            uid = os.stat("/proc/%s" % d).st_uid
            r[int(d)] = (name, ticks, rss, uid)
        except Exception:
            continue
    return r

state = {}
lock = threading.Lock()
hist = {k: deque(maxlen=HIST_LEN) for k in ("ts", "cpu", "mem", "rx", "tx")}

def mem_info():
    m = {}
    for l in rd("/proc/meminfo").splitlines():
        k, v = l.split(":", 1); m[k] = int(v.split()[0]) * 1024
    return m

def sampler():
    prev_cpu = dict(cpu_times()); prev_net = net_stats(); prev_proc = proc_snapshot()
    pt = time.time(); procs = []
    while True:
        time.sleep(1.0)
        now = time.time(); dt = max(now - pt, 0.001); pt = now
        cur = cpu_times(); cd = dict(cur)
        total = pct(prev_cpu["cpu"], cd["cpu"])
        cores = [pct(prev_cpu[n], cd[n])["total"] for n, _ in cur if n != "cpu"]
        prev_cpu = cd
        nn = net_stats(); ifs = []
        for n, (rx, tx) in nn.items():
            p = prev_net.get(n, (rx, tx))
            ifs.append(dict(name=n, rx_bytes_per_sec=max(rx - p[0], 0) / dt, tx_bytes_per_sec=max(tx - p[1], 0) / dt,
                            rx_total_bytes=rx, tx_total_bytes=tx))
        prev_net = nn
        prim = primary_iface(list(nn))
        pi = next((i for i in ifs if i["name"] == prim), dict(rx_bytes_per_sec=0.0, tx_bytes_per_sec=0.0, rx_total_bytes=0, tx_total_bytes=0))
        mi = mem_info()
        total_m = mi.get("MemTotal", 0); avail = mi.get("MemAvailable", mi.get("MemFree", 0))
        used = total_m - avail
        cp = mi.get("Cached", 0) + mi.get("SReclaimable", 0)
        st = mi.get("SwapTotal", 0); su = st - mi.get("SwapFree", 0)
        mem = dict(total_bytes=total_m, used_bytes=used, available_bytes=avail, buffers_bytes=mi.get("Buffers", 0),
                   cached_bytes=cp, percent=100.0 * used / total_m if total_m else 0.0,
                   swap_total_bytes=st, swap_used_bytes=su, swap_percent=100.0 * su / st if st else 0.0)
        cur_proc = proc_snapshot()
        plist = []
        for pid, (name, ticks, rss, uid) in cur_proc.items():
            pp = prev_proc.get(pid)
            dtk = (ticks - pp[1]) if pp else 0
            cpu_p = 100.0 * dtk / CLK / dt
            plist.append(dict(pid=pid, user=uname(uid), name=name, cpu_percent=round(cpu_p, 2),
                              memory_percent=round(100.0 * rss / total_m, 2) if total_m else 0.0, rss_bytes=rss))
        prev_proc = cur_proc
        with lock:
            procs = plist
            state.update(cpu=dict(total_percent=total["total"], user_percent=total["user"], system_percent=total["system"],
                                  iowait_percent=total["iowait"], steal_percent=total["steal"], per_core=cores,
                                  load_avg=list(os.getloadavg())),
                         memory=mem,
                         network=dict(primary_interface=prim, rx_bytes_per_sec=pi["rx_bytes_per_sec"], tx_bytes_per_sec=pi["tx_bytes_per_sec"],
                                      rx_total_bytes=pi["rx_total_bytes"], tx_total_bytes=pi["tx_total_bytes"], interfaces=ifs),
                         processes=procs)
            hist["ts"].append(int(now * 1000)); hist["cpu"].append(round(total["total"], 2))
            hist["mem"].append(round(mem["percent"], 2)); hist["rx"].append(round(pi["rx_bytes_per_sec"], 1))
            hist["tx"].append(round(pi["tx_bytes_per_sec"], 1))

REAL_FS = {"ext2", "ext3", "ext4", "xfs", "btrfs", "zfs", "vfat", "ntfs", "f2fs", "reiserfs", "jfs", "exfat", "overlay"}
def disks():
    seen = set(); out = []
    try:
        lines = rd("/proc/mounts").splitlines()
    except Exception:
        return out
    for l in lines:
        dev, mnt, fs = l.split()[:3]
        if fs not in REAL_FS or dev in seen or mnt.startswith(("/var/lib/docker", "/snap", "/run")):
            continue
        try:
            v = os.statvfs(mnt)
        except Exception:
            continue
        total = v.f_blocks * v.f_frsize
        if not total:
            continue
        free = v.f_bavail * v.f_frsize
        used = (v.f_blocks - v.f_bfree) * v.f_frsize
        seen.add(dev)
        out.append(dict(device=dev, mount=mnt, fstype=fs, total_bytes=total, used_bytes=used, free_bytes=free,
                        percent=round(100.0 * used / (used + free), 2) if used + free else 0.0))
    return out

def host():
    cm = ""
    try:
        for l in rd("/proc/cpuinfo").splitlines():
            if l.startswith("model name"):
                cm = l.split(":", 1)[1].strip(); break
    except Exception:
        pass
    os_name = "Linux"
    try:
        for l in rd("/etc/os-release").splitlines():
            if l.startswith("PRETTY_NAME="):
                os_name = l.split("=", 1)[1].strip().strip('"')
    except Exception:
        pass
    return dict(hostname=socket.gethostname(), os=os_name, kernel=platform.release(), arch=platform.machine(),
                cpu_model=cm, cpu_cores=NCPU, uptime_seconds=int(float(rd("/proc/uptime").split()[0])))

def top(sort, limit):
    with lock:
        pl = list(state.get("processes", []))
    key = "memory_percent" if sort == "mem" else "cpu_percent"
    pl.sort(key=lambda p: (p[key], p["rss_bytes"]), reverse=True)
    return pl[:limit]

def metrics():
    with lock:
        s = dict(state)
        h = dict(timestamps=list(hist["ts"]), cpu=list(hist["cpu"]), memory=list(hist["mem"]),
                 net_rx_bps=list(hist["rx"]), net_tx_bps=list(hist["tx"]))
    return dict(timestamp_ms=int(time.time() * 1000), host=host(), cpu=s["cpu"], memory=s["memory"], disks=disks(),
                network=s["network"], processes=top("cpu", 10), history=h)

class H(BaseHTTPRequestHandler):
    server_version = "vpsmon/1.0"
    def log_message(self, *a):
        pass
    def send(self, code, obj):
        b = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(b)
    def do_GET(self):
        u = urlparse(self.path)
        auth = self.headers.get("Authorization", "")
        ok = auth.startswith("Bearer ") and bool(TOKEN) and hmac.compare_digest(auth[7:].strip().encode(), TOKEN.encode())
        if not ok:
            return self.send(401, {"error": "unauthorized"})
        try:
            if u.path == "/api/ping":
                return self.send(200, {"ok": True, "hostname": socket.gethostname(), "timestamp_ms": int(time.time() * 1000)})
            if u.path == "/api/metrics":
                return self.send(200, metrics())
            if u.path == "/api/processes":
                q = parse_qs(u.query)
                sort = "mem" if q.get("sort", ["cpu"])[0] == "mem" else "cpu"
                try:
                    lim = max(1, min(int(q.get("limit", ["25"])[0]), 200))
                except ValueError:
                    lim = 25
                return self.send(200, top(sort, lim))
        except Exception as e:
            return self.send(500, {"error": str(e)})
        self.send(404, {"error": "not found"})

if __name__ == "__main__":
    if not TOKEN:
        sys.exit("no token configured")
    threading.Thread(target=sampler, daemon=True).start()
    time.sleep(1.3)
    ThreadingHTTPServer.daemon_threads = True
    ThreadingHTTPServer((conf["bind"], int(conf["port"])), H).serve_forever()
