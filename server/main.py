import os
from urllib.parse import urlparse

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, HttpUrl
from yt_dlp import YoutubeDL
from yt_dlp.utils import DownloadError

app = FastAPI(title="VideoDownloader API")

ALLOWED_HOSTS = {"instagram.com", "www.instagram.com", "instagr.am", "www.instagr.am"}

class DownloadRequest(BaseModel):
    url: HttpUrl

@app.get("/health")
def health():
    return {"status": "ok"}

@app.post("/extract")
def extract_video(request: DownloadRequest):
    url = str(request.url)
    parsed = urlparse(url)
    host = (parsed.hostname or "").lower()

    if parsed.scheme not in {"http", "https"} or host not in ALLOWED_HOSTS:
        raise HTTPException(status_code=400, detail="Only public Instagram links are supported.")

    options = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "skip_download": True,
        "format": "best[ext=mp4]/best",
        "extractor_retries": 2,
        "socket_timeout": 20,
    }

    try:
        with YoutubeDL(options) as ydl:
            info = ydl.extract_info(url, download=False)
            if not info:
                raise HTTPException(status_code=422, detail="No video was found at this link.")

            if info.get("_type") == "playlist" and info.get("entries"):
                info = next((entry for entry in info["entries"] if entry), None)
            if not info:
                raise HTTPException(status_code=422, detail="No downloadable video was found.")

            video_url = info.get("url")
            if not video_url and info.get("requested_formats"):
                video_url = info["requested_formats"][0].get("url")
            if not video_url:
                raise HTTPException(status_code=422, detail="Instagram did not provide a downloadable video.")

            return {
                "url": video_url,
                "filename": info.get("title") or "instagram_video",
                "ext": info.get("ext") or "mp4",
            }
    except HTTPException:
        raise
    except DownloadError as exc:
        raise HTTPException(status_code=422, detail="Could not extract this Instagram video. It may be private, restricted, or unsupported.") from exc
    except Exception as exc:
        raise HTTPException(status_code=502, detail="Instagram extraction failed. Please try again later.") from exc
