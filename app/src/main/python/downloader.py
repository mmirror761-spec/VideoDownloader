import json
import os
import re
from urllib.parse import urlparse

from yt_dlp import YoutubeDL

SNAPCHAT_HOSTS = {"snapchat.com", "www.snapchat.com", "story.snapchat.com"}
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
    parts = [part for part in (parsed.path or "/").split("/") if part]

    # A direct Spotlight video.
    if parts and parts[0] == "spotlight" and len(parts) >= 2:
        return "spotlight"

    # Snapchat public profile/story share links can use /add/<username>/<snap-id>.
    # A one-segment /add/<username> URL is only a profile link, not a video.
    if parts and parts[0] == "add":
        if len(parts) >= 3:
            return "public_story_share"
        raise ValueError(
            "هذا رابط الحساب العام فقط. افتح القصة العامة المطلوبة وانسخ رابط القصة أو السنابة نفسها."
        )

    # Newer public profile routes.
    if parts and parts[0].startswith("@"):
        if len(parts) >= 3 and parts[1] in ("spotlight", "highlight"):
            return "public_profile_video"
        if len(parts) == 1:
            raise ValueError("هذا رابط الحساب العام فقط، وليس رابط فيديو محدداً.")
        return "public_profile_content"

    # Short share links are followed by yt-dlp itself.
    if parts and parts[0] == "t" and len(parts) >= 2:
        return "share_redirect"

    # Legacy public story permalinks.
    if parts and parts[0] in ("o", "story") and len(parts) >= 2:
        return "legacy_story"

    raise ValueError(
        "صيغة رابط Snapchat غير معروفة. انسخ رابط Spotlight أو القصة العامة المحددة."
    )


def download_video(url, output_dir):
    url = (url or "").strip()
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()

    if parsed.scheme not in ("http", "https") or host not in SUPPORTED_HOSTS:
        return json.dumps({"ok": False, "error": "هذا الموقع غير مدعوم حالياً."}, ensure_ascii=False)

    try:
        snapchat_kind = None
        if host in SNAPCHAT_HOSTS:
            snapchat_kind = _validate_snapchat_link(url)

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
            "socket_timeout": 40,
            "http_headers": {
                "User-Agent": (
                    "Mozilla/5.0 (Linux; Android 13; Pixel 7) "
                    "AppleWebKit/537.36 (KHTML, like Gecko) "
                    "Chrome/131.0.0.0 Mobile Safari/537.36"
                ),
                "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
                "Accept-Language": "en-US,en;q=0.9",
                "Referer": "https://www.snapchat.com/",
                "Sec-Fetch-Dest": "document",
                "Sec-Fetch-Mode": "navigate",
                "Sec-Fetch-Site": "same-origin",
                "Upgrade-Insecure-Requests": "1",
            },
        }

        with YoutubeDL(options) as ydl:
            info = ydl.extract_info(url, download=True)
            filename = ydl.prepare_filename(info)
            if not os.path.exists(filename):
                base, _ = os.path.splitext(filename)
                candidates = [base + ".mp4", base + ".mkv", base + ".webm", base + ".irzxsoy"]
                filename = next((p for p in candidates if os.path.exists(p)), filename)

            if not os.path.exists(filename):
                return json.dumps({
                    "ok": False,
                    "error": "تم تحليل الصفحة لكن لم يتم العثور على ملف فيديو قابل للحفظ."
                }, ensure_ascii=False)

            return json.dumps({
                "ok": True,
                "path": filename,
                "title": info.get("title") or "video"
            }, ensure_ascii=False)

    except Exception as exc:
        detail = str(exc).strip().replace("\\n", " ")
        if len(detail) > 220:
            detail = detail[:220] + "..."
        if host in SNAPCHAT_HOSTS:
            kind = locals().get("snapchat_kind")
            if kind == "public_story_share":
                message = "تعذّر استخراج السنابة من رابط القصة العامة. قد تكون القصة منتهية أو أن Snapchat منع طلب الاستخراج."
            elif kind == "spotlight":
                message = "تعذّر استخراج فيديو Spotlight. الصفحة تفتح في المتصفح لكن Snapchat رفض طلب محرك التنزيل."
            else:
                message = "تعذّر تنزيل محتوى Snapchat العام."
        else:
            message = "تعذّر تنزيل الفيديو. قد يكون الرابط خاصاً أو محمياً أو غير مدعوم."
        if detail:
            message += " التفاصيل: " + detail
        return json.dumps({"ok": False, "error": message}, ensure_ascii=False)
