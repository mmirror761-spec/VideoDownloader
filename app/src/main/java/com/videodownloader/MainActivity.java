package com.videodownloader;

import android.app.Activity;
import android.content.ContentValues;
import android.os.Build;
import android.provider.MediaStore;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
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

        downloadWithLocalEngine(link);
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

    private void downloadWithLocalEngine(String link) {
        showStatus("جارٍ تحليل الرابط والتنزيل على الهاتف...", false);
        executor.execute(() -> {
            try {
                if (!Python.isStarted()) {
                    Python.start(new AndroidPlatform(getApplicationContext()));
                }
                String outputDir = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "temp").getAbsolutePath();
                String result = Python.getInstance().getModule("downloader")
                        .callAttr("download_video", link, outputDir).toString();
                JSONObject json = new JSONObject(result);
                if (!json.optBoolean("ok")) {
                    String error = json.optString("error", "تعذّر تنزيل الفيديو.");
                    runOnUiThread(() -> showStatus(error, true));
                    return;
                }
                File downloaded = new File(json.getString("path"));
                String title = json.optString("title", "video");
                runOnUiThread(() -> {
                    try {
                        saveToDownloads(downloaded, title);
                    } catch (Exception e) {
                        showStatus("تم تنزيل الملف مؤقتاً لكن تعذّر نقله إلى Downloads.", true);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> showStatus("تعذّر تشغيل محرك التنزيل الداخلي. سنراجع سجل البناء.", true));
            }
        });
    }

    private void saveToDownloads(File source, String title) throws Exception {
        String safeName = title.replaceAll("[\\\\/:*?\\"<>|]", "_").trim();
        if (safeName.isEmpty()) safeName = "video";
        String displayName = safeName + (safeName.toLowerCase().endsWith(".mp4") ? "" : ".mp4");

        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
        values.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        }

        Uri collection = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ? MediaStore.Downloads.EXTERNAL_CONTENT_URI
                : MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        Uri destination = getContentResolver().insert(collection, values);
        if (destination == null) throw new IllegalStateException("Could not create Downloads entry");

        try (FileInputStream input = new FileInputStream(source);
             OutputStream output = getContentResolver().openOutputStream(destination)) {
            if (output == null) throw new IllegalStateException("Could not open destination");
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        } catch (Exception e) {
            getContentResolver().delete(destination, null, null);
            throw e;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            getContentResolver().update(destination, done, null, null);
        }
        showStatus("تم حفظ الفيديو في مجلد Downloads.", false);
        hideKeyboard();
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
