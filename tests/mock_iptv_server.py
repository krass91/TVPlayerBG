"""Local mock IPTV provider used only for TVPlayerBG end-to-end tests.

Serves:
  /playlist.m3u                     M3U playlist with logos, groups and tvg-id
  /epg.xml                          XMLTV guide covering now + next programmes
  /player_api.php                   Xtream Codes player API (user/pass: test/test)
  /live/<user>/<pass>/<id>.m3u8     302 redirect to a public HLS test stream
  /portal.php                       MAG / Stalker portal JS API (handshake, profile, genres, channels, create_link)
  /logos/<id>.png                   generated channel logos

Run:  python tests/mock_iptv_server.py  (listens on 0.0.0.0:8088)
"""
from __future__ import annotations

import base64
import io
import json
import os
import sys
import urllib.parse
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from xml.sax.saxutils import escape as xml_escape

from PIL import Image, ImageDraw, ImageFont

PORT = int(os.environ.get("TVPBG_MOCK_PORT", "8088"))
HOST_BASE = f"http://10.0.2.2:{PORT}"  # Android emulator -> host loopback
ROOT = os.path.dirname(os.path.abspath(__file__))
FONT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app", "src", "main", "res", "font", "montserrat_bold.ttf")

STREAMS = {
    "live_news": "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
    "sport": "https://test-streams.mux.dev/test_001/stream.m3u8",
    "cinema": "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
    "music": "https://test-streams.mux.dev/pts_shift/master.m3u8",
    "kids": "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
    "docs": "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
    "general": "https://test-streams.mux.dev/test_001/stream.m3u8",
    "broken": f"{HOST_BASE}/dead.m3u8",
}

CHANNELS = [
    {"id": "news24", "num": 1, "name": "Новини 24", "group": "Новини", "genre": "1", "stream": "live_news", "color": (29, 78, 216), "color2": (14, 165, 233), "short": "24"},
    {"id": "bglive", "num": 2, "name": "BG Live", "group": "Новини", "genre": "1", "stream": "general", "color": (180, 30, 60), "color2": (251, 113, 133), "short": "BG"},
    {"id": "sportplus", "num": 3, "name": "Спорт Плюс", "group": "Спорт", "genre": "2", "stream": "sport", "color": (13, 148, 136), "color2": (74, 222, 128), "short": "SP"},
    {"id": "kinostar", "num": 4, "name": "Кино Стар", "group": "Филми", "genre": "3", "stream": "cinema", "color": (124, 58, 237), "color2": (236, 72, 153), "short": "KS"},
    {"id": "muzikatv", "num": 5, "name": "Музика ТВ", "group": "Музика", "genre": "4", "stream": "music", "color": (219, 39, 119), "color2": (251, 146, 60), "short": "MZ"},
    {"id": "kids", "num": 6, "name": "Детски Свят", "group": "Детски", "genre": "5", "stream": "kids", "color": (217, 119, 6), "color2": (250, 204, 21), "short": "KD"},
    {"id": "docs", "num": 7, "name": "Документален", "group": "Документални", "genre": "6", "stream": "docs", "color": (30, 64, 175), "color2": (96, 165, 250), "short": "DOC"},
    {"id": "test4k", "num": 8, "name": "Тест 4K", "group": "Общи", "genre": "7", "stream": "broken", "color": (71, 85, 105), "color2": (148, 163, 184), "short": "4K"},
]
GENRES = [
    {"id": "1", "title": "Новини"},
    {"id": "2", "title": "Спорт"},
    {"id": "3", "title": "Филми"},
    {"id": "4", "title": "Музика"},
    {"id": "5", "title": "Детски"},
    {"id": "6", "title": "Документални"},
    {"id": "7", "title": "Общи"},
]
PROGRAM_TITLES = {
    "Новини": ["Новините в 12", "Денят накратко", "Светът днес", "Вечерен информационен блок"],
    "Спорт": ["Спорт днес", "Футбол: дербито на кръга", "Баскетбол на живо", "Спортна седмица"],
    "Филми": ["Вечерен филм", "Кино класика", "Премиера на седмицата", "Нощен кино маратон"],
    "Музика": ["Хит микс", "Български ритми", "Музикални върхове", "Нощен микс"],
    "Детски": ["Анимации за малките", "Приказен свят", "Игри и учене", "Детско кино"],
    "Документални": ["Планетата Земя", "Истории от миналото", "Наука и технологии", "Дивата природа"],
    "Общи": ["Тестов сигнал", "Предаване на живо", "Развлекателна програма", "Денонощен ефир"],
}

# Optional English demo data for English screenshots / tests: TVPBG_MOCK_LANG=en
EN_DEMO = os.environ.get("TVPBG_MOCK_LANG", "bg").lower().startswith("en")
if EN_DEMO:
    _EN_CHANNELS = {
        "news24": ("News 24", "News"),
        "bglive": ("BG Live", "News"),
        "sportplus": ("Sport Plus", "Sport"),
        "kinostar": ("Cinema Star", "Movies"),
        "muzikatv": ("Music TV", "Music"),
        "kids": ("Kids World", "Kids"),
        "docs": ("Documentary", "Documentaries"),
        "test4k": ("Test 4K", "General"),
    }
    for _ch in CHANNELS:
        _ch["name"], _ch["group"] = _EN_CHANNELS[_ch["id"]]
    GENRES = [
        {"id": "1", "title": "News"},
        {"id": "2", "title": "Sport"},
        {"id": "3", "title": "Movies"},
        {"id": "4", "title": "Music"},
        {"id": "5", "title": "Kids"},
        {"id": "6", "title": "Documentaries"},
        {"id": "7", "title": "General"},
    ]
    PROGRAM_TITLES = {
        "News": ["News at 12", "The Day in Brief", "World Today", "Evening News Roundup"],
        "Sport": ["Sports Today", "Football: The Derby", "Basketball Live", "Sports Week"],
        "Movies": ["Evening Movie", "Cinema Classics", "Premiere of the Week", "Late-Night Movie Marathon"],
        "Music": ["Hit Mix", "Bulgarian Beats", "Music Top 20", "Night Mix"],
        "Kids": ["Cartoons for Kids", "Fairy-Tale World", "Games & Learning", "Kids Cinema"],
        "Documentaries": ["Planet Earth", "Stories from the Past", "Science & Technology", "Wild Nature"],
        "General": ["Test Signal", "Live Broadcast", "Entertainment Show", "24/7 Broadcast"],
    }


def logo_bytes(ch: dict) -> bytes:
    w, h = 480, 270
    img = Image.new("RGB", (w, h), ch["color"])
    px = img.load()
    c1, c2 = ch["color"], ch["color2"]
    for y in range(h):
        for x in range(w):
            t = (x / w + y / h) / 2
            px[x, y] = tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))
    d = ImageDraw.Draw(img, "RGBA")
    d.ellipse((w * 0.55, -h * 0.35, w * 1.2, h * 0.75), fill=(255, 255, 255, 34))
    d.ellipse((-w * 0.15, h * 0.45, w * 0.45, h * 1.2), fill=(255, 255, 255, 26))
    try:
        f_big = ImageFont.truetype(FONT, 92)
        f_small = ImageFont.truetype(FONT, 30)
    except Exception:
        f_big = f_small = ImageFont.load_default()
    short = ch["short"]
    box = d.textbbox((0, 0), short, font=f_big)
    tw, th = box[2] - box[0], box[3] - box[1]
    d.text(((w - tw) / 2, (h - th) / 2 - 26), short, font=f_big, fill=(255, 255, 255, 255))
    # Channel name (Montserrat has no Cyrillic; draw the Latin id label underneath).
    label = ch["id"].upper()
    box2 = d.textbbox((0, 0), label, font=f_small)
    d.text(((w - (box2[2] - box2[0])) / 2, h * 0.72), label, font=f_small, fill=(255, 255, 255, 225))
    buf = io.BytesIO()
    img.save(buf, "PNG")
    return buf.getvalue()


LOGOS = {ch["id"]: logo_bytes(ch) for ch in CHANNELS}


def epg_xml() -> bytes:
    now = datetime.now(timezone.utc).replace(second=0, microsecond=0)
    base = now - timedelta(hours=2)
    out = ['<?xml version="1.0" encoding="UTF-8"?><tv generator-info-name="TVPlayerBG test">']
    for ch in CHANNELS:
        out.append(f'<channel id="{ch["id"]}.bg"><display-name lang="bg">{ch["id"]}</display-name></channel>')
    for ci, ch in enumerate(CHANNELS):
        titles = PROGRAM_TITLES[ch["group"]]
        t = base + timedelta(minutes=30 * ci)
        for i in range(12):
            start = t + timedelta(minutes=60 * i)
            stop = start + timedelta(minutes=60)
            title = titles[i % len(titles)]
            if EN_DEMO:
                desc = f"{title} on {ch['name']}. Schedule from the TVPlayerBG demo EPG."
            else:
                desc = f"{title} по {ch['name']}. Програма от тестовия EPG гид на TVPlayerBG."
            out.append(
                f'<programme start="{start.strftime("%Y%m%d%H%M%S")} +0000" stop="{stop.strftime("%Y%m%d%H%M%S")} +0000" channel="{ch["id"]}.bg">'
                f'<title lang="bg">{xml_escape(title)}</title><desc lang="bg">{xml_escape(desc)}</desc></programme>'
            )
    out.append("</tv>")
    return "\n".join(out).encode("utf-8")


def epg_entries(stream_id: str, limit: int = 8) -> list[dict]:
    ch = next((c for c in CHANNELS if str(c["num"]) == str(stream_id) or c["id"] == str(stream_id)), None)
    titles = PROGRAM_TITLES[ch["group"]] if ch else PROGRAM_TITLES["Общи"]
    now = datetime.now(timezone.utc).replace(second=0, microsecond=0)
    base = now - timedelta(minutes=30)
    entries = []
    for i in range(limit):
        start = base + timedelta(minutes=60 * i)
        stop = start + timedelta(minutes=60)
        title = titles[i % len(titles)]
        entries.append({
            "id": str(i + 1),
            "epg_id": ch["id"] if ch else "test",
            "title": base64.b64encode(title.encode()).decode(),
            "lang": "bg",
            "start": start.strftime("%Y-%m-%d %H:%M:%S"),
            "end": stop.strftime("%Y-%m-%d %H:%M:%S"),
            "stop": stop.strftime("%Y-%m-%d %H:%M:%S"),
            "description": base64.b64encode((f"{title} — demo EPG description." if EN_DEMO else f"{title} — тестово EPG описание.").encode()).decode(),
            "channel_id": ch["id"] if ch else "test",
            "start_timestamp": str(int(start.timestamp())),
            "stop_timestamp": str(int(stop.timestamp())),
            "has_archive": 0,
        })
    return entries


def m3u() -> bytes:
    lines = [f'#EXTM3U x-tvg-url="{HOST_BASE}/epg.xml"']
    for ch in CHANNELS:
        lines.append(
            f'#EXTINF:-1 tvg-id="{ch["id"]}.bg" tvg-name="{ch["id"]}" tvg-logo="{HOST_BASE}/logos/{ch["id"]}.png" '
            f'group-title="{ch["group"]}" tvg-chno="{ch["num"]}",{ch["name"]}'
        )
        lines.append(STREAMS[ch["stream"]])
    return ("\n".join(lines) + "\n").encode("utf-8")


def xtream_categories() -> list[dict]:
    counts = {}
    for ch in CHANNELS:
        counts[ch["group"]] = counts.get(ch["group"], 0) + 1
    return [{"category_id": g["id"], "category_name": g["title"], "parent_id": 0} for g in GENRES]


def xtream_streams() -> list[dict]:
    genre_by_title = {g["title"]: g["id"] for g in GENRES}
    out = []
    for ch in CHANNELS:
        out.append({
            "num": ch["num"],
            "name": ch["name"],
            "stream_type": "live",
            "stream_id": ch["num"],
            "stream_icon": f"{HOST_BASE}/logos/{ch['id']}.png",
            "epg_channel_id": f"{ch['id']}.bg",
            "added": "1700000000",
            "category_id": genre_by_title[ch["group"]],
            "custom_sid": "",
            "tv_archive": 1,
            "direct_source": "",
            "tv_archive_duration": 3,
        })
    return out


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        sys.stdout.write("[mock] " + fmt % args + "\n")
        sys.stdout.flush()

    def send_bytes(self, data: bytes, content_type="application/json; charset=utf-8", status=200, extra=None):
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Access-Control-Allow-Origin", "*")
        if extra:
            for k, v in extra.items():
                self.send_header(k, v)
        self.end_headers()
        self.wfile.write(data)

    def send_json(self, obj, status=200):
        self.send_bytes(json.dumps(obj, ensure_ascii=False).encode("utf-8"), status=status)

    def do_HEAD(self):
        self.send_bytes(b"", "text/plain", 200)

    def do_GET(self):
        self.handle_any("GET")

    def do_POST(self):
        self.handle_any("POST")

    def handle_any(self, method: str):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path
        query = dict(urllib.parse.parse_qsl(parsed.query, keep_blank_values=True))
        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length).decode("utf-8", "replace") if length else ""
        if method == "POST" and body:
            query.update(dict(urllib.parse.parse_qsl(body, keep_blank_values=True)))

        if path == "/playlist.m3u" or path == "/playlist.m3u8":
            return self.send_bytes(m3u(), "application/vnd.apple.mpegurl; charset=utf-8")
        if path == "/epg.xml" or path == "/epg.xml.gz" or path == "/xmltv.php":
            return self.send_bytes(epg_xml(), "application/xml; charset=utf-8")
        if path.startswith("/logos/"):
            cid = path.rsplit("/", 1)[-1].rsplit(".", 1)[0]
            if cid in LOGOS:
                return self.send_bytes(LOGOS[cid], "image/png")
            return self.send_bytes(b"", "text/plain", 404)
        if path == "/dead.m3u8":
            return self.send_bytes(b"not found", "text/plain", 404)

        # ---- Xtream Codes API
        if path in ("/player_api.php", "/get.php"):
            user = query.get("username", "")
            pw = query.get("password", "")
            if user != "test" or pw != "test":
                return self.send_json({"user_info": {"auth": 0, "status": "Disabled"}})
            action = query.get("action", "")
            if path == "/get.php":
                # M3U download from Xtream (not used by the app, provided for completeness).
                return self.send_bytes(m3u(), "application/vnd.apple.mpegurl")
            if action == "get_live_categories":
                return self.send_json(xtream_categories())
            if action == "get_live_streams":
                return self.send_json(xtream_streams())
            if action == "get_short_epg":
                return self.send_json({"epg_listings": epg_entries(query.get("stream_id", "1"), int(query.get("limit", "8") or 8))})
            info = {
                "user_info": {
                    "username": "test", "password": "test", "message": "TVPlayerBG test account",
                    "auth": 1, "status": "Active", "exp_date": "1893456000", "is_trial": "0",
                    "active_cons": "1", "created_at": "1700000000", "max_connections": "2",
                },
                "server_info": {"url": "10.0.2.2", "port": str(PORT), "https_port": str(PORT), "server_protocol": "http", "timezone": "Europe/Sofia"},
            }
            return self.send_json(info)
        if path.startswith("/live/") and path.endswith(".m3u8"):
            # /live/<user>/<pass>/<stream_id>.m3u8
            parts = path.strip("/").split("/")
            if len(parts) >= 4 and parts[1] == "test" and parts[2] == "test":
                sid = parts[3].rsplit(".", 1)[0]
                ch = next((c for c in CHANNELS if str(c["num"]) == sid), None)
                if ch:
                    return self.send_bytes(b"", "text/plain", 302, {"Location": STREAMS[ch["stream"]]})
            return self.send_bytes(b"bad stream", "text/plain", 404)

        if path.startswith("/timeshift/") and (path.endswith(".ts") or path.endswith(".m3u8")):
            # Xtream catch-up / archive: /timeshift/<user>/<pass>/<minutes>/<yyyy-MM-dd:HH-mm>/<stream_id>.ts|.m3u8
            # Serves the same test HLS stream as live so archive playback can be exercised in tests.
            parts = path.strip("/").split("/")
            if len(parts) >= 6 and parts[1] == "test" and parts[2] == "test":
                sid = parts[5].rsplit(".", 1)[0]
                ch = next((c for c in CHANNELS if str(c["num"]) == sid), None)
                if ch:
                    return self.send_bytes(b"", "text/plain", 302, {"Location": STREAMS[ch["stream"]]})
            return self.send_bytes(b"bad archive", "text/plain", 404)

        # ---- MAG / Stalker portal API
        if path in ("/portal.php", "/server/load.php", "/stalker_portal/c/portal.php", "/c/portal.php"):
            return self.portal(query)

        return self.send_bytes(b"not found", "text/plain", 404)

    def portal(self, q: dict):
        typ = q.get("type", "")
        action = q.get("action", "")
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Set-Cookie", "mac=00%3A1A%3A79%3A00%3A00%3A01; path=/; HttpOnly")
        body = b"{}"
        if typ == "stb" and action == "handshake":
            body = json.dumps({"js": {"token": "tvplayerbg-test-token", "random": "1234567890"}}).encode()
        elif typ == "stb" and action == "get_profile":
            body = json.dumps({"js": {"id": "1001", "name": "TVPlayerBG Test", "status": "0", "blocked": "0", "end_date": "2030-01-01 00:00:00", "tariff_plan": "test", "mac": "00:1A:79:00:00:01"}}).encode()
        elif typ == "account_info" and action == "get_main_info":
            body = json.dumps({"js": {"id": "1001", "end_date": "2030-01-01 00:00:00"}}).encode()
        elif typ == "itv" and action == "get_genres":
            body = json.dumps({"js": {"data": GENRES}}).encode()
        elif typ == "itv" and action == "get_all_channels":
            data = []
            for ch in CHANNELS:
                data.append({
                    "id": str(100 + ch["num"]),
                    "name": ch["name"],
                    "number": str(ch["num"]),
                    "cmd": f"ffmpeg http://{HOST_BASE.split('//')[1]}/ch/{100 + ch['num']}_",
                    "logo": f"{HOST_BASE}/logos/{ch['id']}.png",
                    "tv_genre_id": ch["genre"],
                    "xmltv_id": f"{ch['id']}.bg",
                    "tvg_name": ch["id"],
                    "enable_tv_archive": 1,
                    "tv_archive_duration": 72,
                })
            body = json.dumps({"js": {"data": data, "total_items": len(data)}}).encode()
        elif typ == "itv" and action == "get_ordered_list":
            genre = q.get("genre", "*")
            data = []
            for ch in CHANNELS:
                if genre not in ("*", "", ch["genre"]):
                    continue
                data.append({
                    "id": str(100 + ch["num"]), "name": ch["name"], "number": str(ch["num"]),
                    "cmd": f"ffmpeg http://{HOST_BASE.split('//')[1]}/ch/{100 + ch['num']}_",
                    "logo": f"{HOST_BASE}/logos/{ch['id']}.png", "tv_genre_id": ch["genre"], "xmltv_id": f"{ch['id']}.bg",
                })
            body = json.dumps({"js": {"data": data, "total_items": len(data)}}).encode()
        elif typ == "itv" and action == "create_link":
            cmd = q.get("cmd", "")
            cid = cmd.rsplit("/", 1)[-1].rstrip("_") if cmd else ""
            ch = next((c for c in CHANNELS if str(100 + c["num"]) == cid), None)
            if ch:
                body = json.dumps({"js": {"cmd": f"ffmpeg {STREAMS[ch['stream']]}"}}).encode()
            else:
                body = json.dumps({"js": {"cmd": ""}}).encode()
        elif typ == "itv" and action == "get_short_epg":
            body = json.dumps({"js": {"data": epg_entries(q.get("ch_id", "101"))}}).encode()
        elif typ == "epg" and action in ("get_simple_data_table", "get_epg_info"):
            body = json.dumps({"js": {"data": []}}).encode()
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


def main():
    port = PORT
    if len(sys.argv) > 1:
        port = int(sys.argv[1])
    server = ThreadingHTTPServer(("0.0.0.0", port), Handler)
    print(f"TVPlayerBG mock provider on http://0.0.0.0:{port} (emulator: {HOST_BASE})")
    server.serve_forever()


if __name__ == "__main__":
    main()
