package com.videodownloader;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.URLUtil;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(9, 13, 22);
    private static final int CARD = Color.rgb(18, 27, 43);
    private static final int BLUE = Color.rgb(33, 150, 243);
    private static final int WHITE = Color.rgb(245, 248, 255);
    private static final int MUTED = Color.rgb(166, 180, 201);
    private EditText urlInput;
    private TextView status;
    private static final String API_BASE_URL = "https://YOUR-RENDER-SERVICE.onrender.com";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        readIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIncomingIntent(intent);
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(34), dp(24), dp(24));
        root.setGravity(Gravity.TOP);
        scroll.addView(root);

        TextView badge = text("VIDEO DOWNLOADER", 12, BLUE, true);
        badge.setGravity(Gravity.CENTER);
        root.addView(badge, matchWrap());

        TextView title = text("منزّل الفيديو", 30, WHITE, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = matchWrap();
        titleParams.topMargin = dp(12);
        root.addView(title, titleParams);

        TextView subtitle = text("حمّل الفيديوهات المباشرة بسهولة", 15, MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = matchWrap();
        subParams.topMargin = dp(8);
        root.addView(subtitle, subParams);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(20), dp(18), dp(18));
        card.setBackgroundColor(CARD);
        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.topMargin = dp(34);
        root.addView(card, cardParams);

        TextView label = text("رابط الفيديو", 16, WHITE, true);
        card.addView(label, matchWrap());

        urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setTextColor(WHITE);
        urlInput.setHintTextColor(MUTED);
        urlInput.setHint("https://example.com/video.mp4");
        urlInput.setTextSize(14);
        urlInput.setPadding(dp(12), dp(12), dp(12), dp(12));
        urlInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));
        urlInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        urlInput.setSelectAllOnFocus(false);
        LinearLayout.LayoutParams inputParams = matchWrap();
        inputParams.topMargin = dp(12);
        card.addView(urlInput, inputParams);

        Button paste = button("لصق الرابط");
        LinearLayout.LayoutParams pasteParams = matchWrap();
        pasteParams.topMargin = dp(12);
        card.addView(paste, pasteParams);
        paste.setOnClickListener(v -> pasteLink());

        Button download = button("تنزيل الفيديو");
        LinearLayout.LayoutParams downloadParams = matchWrap();
        downloadParams.topMargin = dp(10);
        card.addView(download, downloadParams);
        download.setOnClickListener(v -> startDownload());

        status = text("سيتم حفظ الملفات في مجلد Downloads", 13, MUTED, false);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(20);
        root.addView(status, statusParams);

        TextView note = text("الإصدار الأول يدعم روابط ملفات الفيديو المباشرة. دعم منصات التواصل يحتاج معالجة منفصلة، وقد لا تعمل الروابط الخاصة أو المحمية.", 13, MUTED, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteParams = matchWrap();
        noteParams.topMargin = dp(28);
        root.addView(note, noteParams);

        setContentView(scroll);
    }

    private void pasteLink() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && clipboard.hasPrimaryClip()) {
            ClipData clip = clipboard.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence value = clip.getItemAt(0).coerceToText(this);
                if (value != null) urlInput.setText(value.toString().trim());
            }
        }
    }

    private void startDownload() {
        String link = urlInput.getText().toString().trim();
        Uri uri = Uri.parse(link);
        String scheme = uri.getScheme();
        if (!URLUtil.isValidUrl(link) || scheme == null ||
                !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            showStatus("يرجى إدخال رابط صحيح يبدأ بـ http أو https", true);
            return;
        }

        if (isInstagramUrl(uri)) {
            extractInstagramAndDownload(link);
            return;
        }

        try {
            DownloadManager.Request request = new DownloadManager.Request(uri);
            request.setTitle("تنزيل فيديو");
            request.setDescription("جارٍ تنزيل الملف...");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                    URLUtil.guessFileName(link, null, "video/mp4"));

            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Download service unavailable");
            manager.enqueue(request);
            showStatus("بدأ التنزيل. تحقق من مجلد Downloads.", false);
            hideKeyboard();
        } catch (Exception e) {
            showStatus("تعذّر بدء التنزيل. تحقق من الرابط وحاول مجدداً.", true);
        }
    }

    private boolean isInstagramUrl(Uri uri) {
        String host = uri.getHost();
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.US);
        return host.equals("instagram.com") || host.equals("www.instagram.com") ||
                host.equals("instagr.am") || host.equals("www.instagr.am");
    }

    private void extractInstagramAndDownload(String link) {
        if (API_BASE_URL.contains("YOUR-RENDER-SERVICE")) {
            showStatus("محرك Instagram لم يُنشر بعد. نحتاج إعداد الخادم أولاً.", true);
            return;
        }
        showStatus("جارٍ تحليل رابط Instagram...", false);
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                URL api = new URL(API_BASE_URL + "/extract");
                connection = (HttpURLConnection) api.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(30000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                JSONObject payload = new JSONObject();
                payload.put("url", link);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(payload.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                int code = connection.getResponseCode();
                BufferedReader reader = new BufferedReader(new InputStreamReader(
                        code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream(),
                        java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) response.append(line);
                JSONObject result = new JSONObject(response.toString());
                if (code < 200 || code >= 300) {
                    String detail = result.optString("detail", "تعذّر تحليل رابط Instagram.");
                    runOnUiThread(() -> showStatus(detail, true));
                    return;
                }
                String videoUrl = result.optString("url", "");
                String filename = result.optString("filename", "instagram_video");
                if (videoUrl.isEmpty()) throw new IllegalStateException("No video URL");
                runOnUiThread(() -> enqueueVideo(videoUrl, filename));
            } catch (Exception e) {
                runOnUiThread(() -> showStatus("فشل الاتصال بمحرك Instagram. تحقق من نشر الخادم والإنترنت.", true));
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void enqueueVideo(String videoUrl, String title) {
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(videoUrl));
            request.setTitle(title);
            request.setDescription("جارٍ تنزيل فيديو Instagram...");
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,
                    "instagram_" + System.currentTimeMillis() + ".mp4");
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Download service unavailable");
            manager.enqueue(request);
            showStatus("تم استخراج الفيديو وبدأ التنزيل.", false);
            hideKeyboard();
        } catch (Exception e) {
            showStatus("تم استخراج الرابط لكن تعذّر بدء التنزيل.", true);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    private void readIncomingIntent(Intent intent) {
        if (intent == null) return;
        String value = null;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            value = intent.getStringExtra(Intent.EXTRA_TEXT);
        } else if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            value = intent.getData().toString();
        }
        if (value != null && urlInput != null) urlInput.setText(value.trim());
    }

    private void showStatus(String message, boolean error) {
        status.setText(message);
        status.setTextColor(error ? Color.rgb(255, 130, 130) : BLUE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
        } catch (Exception ignored) { }
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setAllCaps(false);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));
        return b;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
