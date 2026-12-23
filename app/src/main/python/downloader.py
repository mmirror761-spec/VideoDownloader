import json
import os
import re
from urllib.parse import urlparse, urlunparse
from urllib.request import Request, urlopen

from yt_dlp import YoutubeDL

SNAPCHAT_HOSTS = {
    "snapchat.com", "www.snapchat.com", "story.snapchat.com",
}
OTHER_SUPPORTED_HOSTS = {
    "instagram.com", "www.instagram.com", "instagr.am", "www.instagr.am",
    "facebook.com", "www.facebook.com", "m.facebook.com", "fb.watch",
    "x.com", "www.x.com", "twitter.com", "www.twitter.com",
    "reddit.com", "www.reddit.com", "v.redd.it",
    "youtube.com", "www.youtube.com", "youtu.be",
}
SUPPORTED_HOSTS = SNAPCHAT_HOSTS | OTHER_SUPPORTED_HOSTS


def _resolve_snapchat_url(url):
    """Follow public Snapchat share redirects, then normalize Spotlight profile URLs."""
    request = Request(
        url,
        headers={"User-Agent": "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"},
    )
    with urlopen(request, timeout=20) as response:
        final_url = response.geturl()

    parsed = urlparse(final_url)
    host = (parsed.hostname or "").lower()
    if host not in SNAPCHAT_HOSTS:
        raise ValueError("رابط المشاركة لم يتحول إلى صفحة Snapchat عامة.")

    # yt-dlp's Snapchat Spotlight extractor recognizes /spotlight/<id>.
    # Public profile video links can be /@name/spotlight/<id>.
    match = re.search(r"/@[^/]+/spotlight/([A-Za-z0-9_-]+)", parsed.path)
    if match:
        parsed = parsed._replace(path="/spotlight/" + match.group(1))

    # Old public story share URLs may redirect to the supported Spotlight URL.
    normalized = urlunparse(parsed)
    if "/spotlight/" not in parsed.path:
        raise ValueError(
            "هذا رابط ملف شخصي أو قصة وليس رابط Spotlight لفيديو محدد. "
            "افتح الفيديو من الحساب العام ثم انسخ رابط الفيديو نفسه."
        )
    return normalized


def download_video(url, output_dir):
    url = (url or "").strip()
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()

    if parsed.scheme not in ("http", "https") or host not in SUPPORTED_HOSTS:
        return json.dumps({"ok": False, "error": "هذا الموقع غير مدعوم حالياً."}, ensure_ascii=False)

    try:
        if host in SNAPCHAT_HOSTS:
            url = _resolve_snapchat_url(url)

        os.makedirs(output_dir, exist_ok=True)
        options = {
            "outtmpl": os.path.join(output_dir, "%(title).80s-%(id)s.%(ext)s"),
            "format": "best[ext=mp4]/best",
            "merge_output_format": "mp4",
            "noplaylist": True,
            "quiet": True,
            "no_warnings": True,
            "retries": 3,
            "extractor_retries": 3,
            "socket_timeout": 30,
            "http_headers": {
                "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36",
                "Referer": "https://www.snapchat.com/",
            },
        }

        with YoutubeDL(options) as ydl:
            info = ydl.extract_info(url, download=True)
            filename = ydl.prepare_filename(info)
            if not os.path.exists(filename):
                base, _ = os.path.splitext(filename)
                candidates = [base + ".mp4", base + ".mkv", base + ".webm"]
                filename = next((p for p in candidates if os.path.exists(p)), filename)

            if not os.path.exists(filename):
                return json.dumps({
                    "ok": False,
                    "error": "تم تحليل الرابط لكن لم يُعثر على ملف الفيديو الناتج."
                }, ensure_ascii=False)

            return json.dumps({
                "ok": True,
                "path": filename,
                "title": info.get("title") or "video"
            }, ensure_ascii=False)

    except Exception as exc:
        detail = str(exc).strip().replace("\\n", " ")
        if len(detail) > 240:
            detail = detail[:240] + "..."
        message = "تعذّر تنزيل فيديو Snapchat. تأكد أن الرابط عام وغير منتهي، ثم جرّب رابط Spotlight المباشر."
        if detail:
            message += " التفاصيل: " + detail
        return json.dumps({"ok": False, "error": message}, ensure_ascii=False)
