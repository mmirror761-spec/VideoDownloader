import json
import os
from yt_dlp import YoutubeDL

SUPPORTED_HOSTS = {
    "instagram.com", "www.instagram.com", "instagr.am", "www.instagr.am",
    "facebook.com", "www.facebook.com", "m.facebook.com", "fb.watch",
    "x.com", "www.x.com", "twitter.com", "www.twitter.com",
    "reddit.com", "www.reddit.com", "v.redd.it",
    "youtube.com", "www.youtube.com", "youtu.be",
}

def download_video(url, output_dir):
    from urllib.parse import urlparse
    parsed = urlparse(url.strip())
    host = (parsed.hostname or "").lower()
    if parsed.scheme not in ("http", "https") or host not in SUPPORTED_HOSTS:
        return json.dumps({"ok": False, "error": "هذا الموقع غير مدعوم حالياً."}, ensure_ascii=False)

    os.makedirs(output_dir, exist_ok=True)
    options = {
        "outtmpl": os.path.join(output_dir, "%(title).80s-%(id)s.%(ext)s"),
        "format": "best[ext=mp4]/best",
        "merge_output_format": "mp4",
        "noplaylist": True,
        "quiet": True,
        "no_warnings": True,
        "retries": 2,
        "extractor_retries": 2,
        "socket_timeout": 25,
    }
    try:
        with YoutubeDL(options) as ydl:
            info = ydl.extract_info(url.strip(), download=True)
            filename = ydl.prepare_filename(info)
            if not os.path.exists(filename):
                base, _ = os.path.splitext(filename)
                candidates = [base + ".mp4", base + ".mkv", base + ".webm"]
                filename = next((p for p in candidates if os.path.exists(p)), filename)
            if not os.path.exists(filename):
                return json.dumps({"ok": False, "error": "اكتمل التحليل لكن لم يتم العثور على الملف."}, ensure_ascii=False)
            return json.dumps({"ok": True, "path": filename, "title": info.get("title") or "video"}, ensure_ascii=False)
    except Exception:
        return json.dumps({"ok": False, "error": "تعذّر تنزيل الفيديو. قد يكون الرابط خاصاً أو محمياً أو غير مدعوم."}, ensure_ascii=False)
