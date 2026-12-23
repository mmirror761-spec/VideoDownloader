import json
import os
from urllib.parse import urlparse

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


def _validate_snapchat_link(url):
    parsed = urlparse(url)
    path = parsed.path or "/"

    # The public Snapchat Spotlight extractor handles this URL directly.
    if path.startswith("/spotlight/"):
        return True

    # Short share links should be passed unchanged to yt-dlp, which follows
    # the site's redirect itself. Do not pre-resolve with urllib: Snapchat
    # currently responds with HTTP 308, which caused the previous failure.
    if path.startswith("/t/"):
        return True

    # A profile URL (/add/<username>) is not a video permalink.
    if path.startswith("/add/") or path.rstrip("/") == "/add":
        raise ValueError(
            "هذا رابط ملف شخصي وليس رابط فيديو. افتح Spotlight أو القصة العامة "
            "المطلوبة، ثم اختر مشاركة > نسخ الرابط للفيديو نفسه."
        )

    # Public story permalinks may be attempted through yt-dlp's generic
    # webpage extractor, but only if they point to an individual story.
    if "/story/" in path or "/highlight/" in path:
        return True

    raise ValueError(
        "الرابط ليس رابط فيديو Snapchat معروفاً. استخدم رابط Spotlight أو رابط مشاركة لفيديو/قصة عامة محددة."
    )


def download_video(url, output_dir):
    url = (url or "").strip()
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()

    if parsed.scheme not in ("http", "https") or host not in SUPPORTED_HOSTS:
        return json.dumps({"ok": False, "error": "هذا الموقع غير مدعوم حالياً."}, ensure_ascii=False)

    try:
        if host in SNAPCHAT_HOSTS:
            _validate_snapchat_link(url)

        os.makedirs(output_dir, exist_ok=True)
        options = {
            "outtmpl": os.path.join(output_dir, "%(id)s.%(ext)s"),
            "format": "best[ext=mp4]/best",
            "merge_output_format": "mp4",
            "noplaylist": True,
            "quiet": True,
            "no_warnings": True,
            "retries": 3,
            "extractor_retries": 3,
            "fragment_retries": 3,
            "socket_timeout": 35,
            "http_headers": {
                "User-Agent": "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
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
                    "error": "لم يتم العثور على ملف الفيديو بعد التحليل. قد يكون المحتوى منتهياً أو غير متاح للعامة."
                }, ensure_ascii=False)

            return json.dumps({
                "ok": True,
                "path": filename,
                "title": info.get("title") or "video"
            }, ensure_ascii=False)

    except Exception as exc:
        detail = str(exc).strip().replace("\\n", " ")
        if len(detail) > 180:
            detail = detail[:180] + "..."
        if host in SNAPCHAT_HOSTS:
            message = "تعذّر تنزيل فيديو Snapchat. تأكد أن الفيديو عام وأن الرابط لفيديو محدد وليس لصفحة الحساب."
        else:
            message = "تعذّر تنزيل الفيديو. قد يكون الرابط خاصاً أو محمياً أو غير مدعوم."
        if detail:
            message += " التفاصيل: " + detail
        return json.dumps({"ok": False, "error": message}, ensure_ascii=False)
