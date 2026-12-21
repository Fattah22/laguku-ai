package id.laguku.ai;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** LaguKu AI — pembuat musik AI memakai API sunoapi.org (apibox.erweima.ai).
 *  API key dimasukkan pengguna sendiri, disimpan terenkripsi AndroidKeyStore. */
public class MainActivity extends Activity {
    static final String BASE = "https://apibox.erweima.ai";
    static final String VERSION = "0.1.1";
    static final String UPDATE_API = "https://api.github.com/repos/Fattah22/laguku-ai/releases/latest";
    // Tema gelap modern ala Suno: hitam, permukaan abu gelap, aksen gradasi ungu-pink-oranye
    static final int TEAL = Color.rgb(38, 38, 48), GOLD = Color.rgb(255, 90, 165),
            BG = Color.rgb(10, 10, 14), CARD = Color.rgb(24, 24, 32), TXT = Color.WHITE,
            MUT = Color.rgb(160, 160, 175), PINK = Color.rgb(255, 90, 165),
            PURPLE = Color.rgb(139, 92, 246), ORANGE = Color.rgb(255, 140, 66);

    EditText keyIn, titleIn, styleIn, lyricsIn;
    Spinner modelSp;
    CheckBox instrCb;
    TextView statusTv, creditTv;
    LinearLayout tracksBox;
    Button genBtn, updateBtn, bottomPlayBtn, bottomDlBtn;
    TextView bottomTitleTv; String bottomUrl, bottomTitle; Button activePlayBtn;
    String updateUrl, updateTag;
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final Handler ui = new Handler(Looper.getMainLooper());
    MediaPlayer player; String playingUrl;
    volatile boolean polling;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Kerangka ala Suno: konten scroll + bottom player tetap di bawah
        FrameLayout frame = new FrameLayout(this); frame.setBackgroundColor(BG);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(BG);
        LinearLayout root = col(18); root.setPadding(dp(18), dp(18), dp(18), dp(110)); sv.addView(root);
        frame.addView(sv, new FrameLayout.LayoutParams(-1, -1));

        // Header: logo + nama + pill versi/kredit
        LinearLayout head = row(); head.setGravity(Gravity.CENTER_VERTICAL);
        TextView logo = tv("\u266A", 30, PINK, true);
        logo.setBackground(gradient(PURPLE, PINK)); logo.setGravity(Gravity.CENTER);
        logo.setPadding(dp(10), dp(2), dp(10), dp(6));
        head.addView(logo);
        LinearLayout ht = col(0); ht.setPadding(dp(12), 0, 0, 0);
        ht.addView(tv("LaguKu AI", 26, TXT, true));
        ht.addView(tv("Create music with AI \u00B7 v" + VERSION, 13, MUT, false));
        head.addView(ht, weight());
        root.addView(head);
        root.addView(tv("Buat lagu apa saja: dangdut koplo, horek cek sound Jawa Timur, pop, lo-fi. Tanpa render di HP.", 14, MUT, false));

        updateBtn = btn("\u21BB Cek Pembaruan Online", CARD, PINK);
        updateBtn.setOnClickListener(v -> checkUpdate(true));
        root.addView(updateBtn);

        // Kartu Create ala Suno
        LinearLayout createCard = col(16); createCard.setBackground(round(CARD));
        LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(-1, -2); ccp.topMargin = dp(10);
        createCard.addView(tv("Create", 20, TXT, true));
        createCard.addView(label("Judul lagu"));
        titleIn = input("Judul lagu (maks 80 karakter)", true); createCard.addView(titleIn);
        createCard.addView(label("Style of Music"));
        styleIn = input("Gaya musik, contoh: dangdut koplo ambyar duet, kendang, suling", false);
        styleIn.setMinLines(2); createCard.addView(styleIn);
        LinearLayout chips = row();
        String[][] presets = {
            {"Horek Cek Sound", "DJ cek sound horek Jawa Timur, bass rendah empuk horeg, jedag-jedug, dangdut koplo ambyar duet pria wanita, kendang ketipung, suling, intro chant cek sound"},
            {"Koplo Ambyar", "dangdut koplo ambyar duet pria wanita, kendang koplo, suling, keyboard, gitar dangdut, hook mudah dinyanyikan"},
            {"Pop Galau", "Indonesian pop ballad, emotional female vocal, piano, strings"},
            {"Lo-fi Santai", "chill lo-fi beat, soft vocals, mellow piano"}};
        for (String[] pr : presets) {
            Button c = btn(pr[0], Color.rgb(38, 38, 48), TXT); c.setTextSize(12);
            c.setBackground(pill());
            c.setOnClickListener(v -> { styleIn.setText(pr[1]); toast("Style: " + pr[0]); });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
            cp.setMargins(dp(3), dp(6), dp(3), dp(6)); chips.addView(c, cp);
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false); hs.addView(chips); createCard.addView(hs);
        createCard.addView(label("Lyrics"));
        lyricsIn = input("[Verse]\nTulis lirikmu di sini\u2026 (boleh kosong, AI yang buatkan)", false);
        lyricsIn.setMinLines(6); lyricsIn.setGravity(Gravity.TOP); createCard.addView(lyricsIn);
        LinearLayout or = row(); or.setGravity(Gravity.CENTER_VERTICAL);
        instrCb = new CheckBox(this); instrCb.setText("Instrumental");
        instrCb.setTextColor(TXT); or.addView(instrCb, weight());
        modelSp = new Spinner(this);
        modelSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"V6", "V6_1", "V6_MINI", "V6_WILD", "V6_1_WILD"}));
        modelSp.setBackground(pill());
        or.addView(modelSp, weight()); createCard.addView(or);
        genBtn = btn("\u2726 Create \u00B7 Buat Lagu (2 variasi)", PINK, Color.WHITE); genBtn.setTextSize(18);
        genBtn.setTypeface(Typeface.DEFAULT_BOLD);
        genBtn.setBackground(gradient(PURPLE, ORANGE));
        genBtn.setPadding(dp(12), dp(14), dp(12), dp(14));
        genBtn.setOnClickListener(v -> generate()); createCard.addView(genBtn);
        statusTv = tv("", 15, MUT, false); createCard.addView(statusTv);
        root.addView(createCard, ccp);

        // API key (di bawah, sekunder)
        root.addView(label("API Key sunoapi.org (milikmu sendiri)"));
        keyIn = input("Tempel API key dari sunoapi.org/api-key", true);
        keyIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        String saved = loadKey(); if (saved != null) keyIn.setText(saved);
        root.addView(keyIn);
        LinearLayout kr = row();
        Button saveKey = btn("Simpan Key", TEAL, PINK);
        saveKey.setOnClickListener(v -> { saveKey(keyIn.getText().toString().trim()); toast("API key tersimpan aman di HP ini"); checkCredit(); });
        Button credit = btn("Cek Kredit", CARD, TXT);
        credit.setOnClickListener(v -> checkCredit());
        kr.addView(saveKey, weight()); kr.addView(credit, weight()); root.addView(kr);
        creditTv = tv("", 14, PINK, false); root.addView(creditTv);

        root.addView(tv("Your Songs \u00B7 Hasil lagu", 20, TXT, true));
        tracksBox = col(0); root.addView(tracksBox);

        // Bottom player tetap
        LinearLayout bottom = row(); bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(Color.rgb(18, 18, 24));
        bottom.setPadding(dp(14), dp(10), dp(14), dp(10));
        TextView cover = tv("\u266A", 22, Color.WHITE, true); cover.setGravity(Gravity.CENTER);
        cover.setBackground(gradient(PINK, ORANGE)); cover.setPadding(dp(12), dp(8), dp(12), dp(10));
        bottom.addView(cover);
        bottomTitleTv = tv("Belum ada lagu diputar", 15, TXT, true);
        bottomTitleTv.setSingleLine(true); bottomTitleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout bt = col(0); bt.setPadding(dp(12), 0, dp(6), 0); bt.addView(bottomTitleTv);
        bt.addView(tv("LaguKu AI", 12, MUT, false));
        bottom.addView(bt, weight());
        bottomPlayBtn = btn("\u25B6", PINK, Color.WHITE); bottomPlayBtn.setTextSize(18);
        bottomPlayBtn.setBackground(gradient(PURPLE, PINK));
        bottomPlayBtn.setOnClickListener(v -> { if (bottomUrl != null) togglePlay(bottomUrl, bottomPlayBtn); else toast("Buat lagu dulu, lalu putar"); });
        bottom.addView(bottomPlayBtn);
        bottomDlBtn = btn("\u2B07", CARD, TXT); bottomDlBtn.setTextSize(16);
        bottomDlBtn.setOnClickListener(v -> { if (bottomUrl != null) download(bottomUrl, bottomTitle); else toast("Belum ada lagu"); });
        bottom.addView(bottomDlBtn);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        frame.addView(bottom, blp);

        String last = prefs().getString("lastTask", null);
        if (last != null && saved != null) { status("Memuat hasil terakhir\u2026"); poll(last, false); }
        setContentView(frame);
        checkUpdate(false); // pembaruan online otomatis tiap aplikasi dibuka
    }

    // ---------- Pembaruan online dari GitHub Fattah22/laguku-ai ----------
    void checkUpdate(boolean manual) {
        if (updateUrl != null) { downloadUpdate(); return; }
        if (manual) updateBtn.setText("Mengecek pembaruan…");
        io.execute(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(UPDATE_API).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "LaguKuAI/" + VERSION);
                c.setConnectTimeout(20000); c.setReadTimeout(20000);
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                    String l; while ((l = br.readLine()) != null) sb.append(l);
                }
                JSONObject r = new JSONObject(sb.toString());
                String tag = r.optString("tag_name", "").replaceFirst("^v", "");
                JSONArray assets = r.optJSONArray("assets");
                String apk = null;
                if (assets != null) for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name").endsWith(".apk")) apk = a.optString("browser_download_url");
                }
                final String fTag = tag, fApk = apk;
                ui.post(() -> {
                    if (fApk != null && newer(fTag, VERSION)) {
                        updateUrl = fApk; updateTag = fTag;
                        updateBtn.setText("⬆ Ada versi baru " + fTag + " — ketuk untuk perbarui online");
                        updateBtn.setBackground(gradient(PURPLE, ORANGE)); updateBtn.setTextColor(Color.WHITE);
                        toast("Ada pembaruan LaguKu AI versi " + fTag);
                    } else {
                        updateBtn.setText("🔄 Cek Pembaruan Online (versi " + VERSION + " terbaru)");
                        if (manual) toast("Sudah versi terbaru (" + VERSION + ")");
                    }
                });
            } catch (Exception e) {
                ui.post(() -> {
                    updateBtn.setText("🔄 Cek Pembaruan Online");
                    if (manual) toast("Cek pembaruan gagal: " + e.getMessage());
                });
            }
        });
    }

    boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int xi = i < x.length ? Integer.parseInt(x[i].replaceAll("\\D.*", "").isEmpty() ? "0" : x[i].replaceAll("\\D.*", "")) : 0;
            int yi = i < y.length ? Integer.parseInt(y[i].replaceAll("\\D.*", "").isEmpty() ? "0" : y[i].replaceAll("\\D.*", "")) : 0;
            if (xi != yi) return xi > yi;
        }
        return false;
    }

    void downloadUpdate() {
        updateBtn.setText("Mengunduh versi " + updateTag + "… lihat notifikasi unduhan");
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(updateUrl));
        req.setTitle("LaguKu AI " + updateTag);
        req.setMimeType("application/vnd.android.package-archive");
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "LaguKu-AI-" + updateTag + ".apk");
        DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        long id = dm.enqueue(req);
        io.execute(() -> {
            for (int i = 0; i < 120; i++) {
                try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
                android.database.Cursor cur = dm.query(new DownloadManager.Query().setFilterById(id));
                if (cur != null && cur.moveToFirst()) {
                    int st = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    cur.close();
                    if (st == DownloadManager.STATUS_SUCCESSFUL) {
                        Uri uri = dm.getUriForDownloadedFile(id);
                        ui.post(() -> {
                            updateBtn.setText("📦 Ketuk notifikasi unduhan / file APK untuk memasang versi " + updateTag);
                            try {
                                android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_VIEW);
                                it.setDataAndType(uri, "application/vnd.android.package-archive");
                                it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                        | android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(it);
                            } catch (Exception e) { toast("Buka file LaguKu-AI-" + updateTag + ".apk di folder Download untuk memasang"); }
                        });
                        return;
                    }
                    if (st == DownloadManager.STATUS_FAILED) {
                        ui.post(() -> updateBtn.setText("Unduh pembaruan gagal, ketuk untuk coba lagi"));
                        updateUrl = updateUrl; return;
                    }
                }
            }
        });
    }

    // ---------- API ----------
    void generate() {
        String key = keyIn.getText().toString().trim();
        if (key.isEmpty()) { toast("Isi API key dulu"); return; }
        saveKey(key);
        String title = titleIn.getText().toString().trim();
        String style = styleIn.getText().toString().trim();
        String lyrics = lyricsIn.getText().toString().trim();
        if (style.isEmpty() && lyrics.isEmpty()) { toast("Isi gaya musik atau lirik dulu"); return; }
        genBtn.setEnabled(false); status("Mengirim permintaan lagu… (memakai kredit API-mu)");
        io.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("customMode", true);
                body.put("instrumental", instrCb.isChecked());
                body.put("model", modelSp.getSelectedItem().toString());
                body.put("callBackUrl", "https://example.com/callback");
                if (!title.isEmpty()) body.put("title", title.length() > 80 ? title.substring(0, 80) : title);
                if (!style.isEmpty()) body.put("style", style);
                if (!lyrics.isEmpty() && !instrCb.isChecked()) body.put("lyrics", lyrics);
                JSONObject r = http("POST", "/api/v1/generate", key, body.toString());
                if (r.optInt("code") != 200) throw new Exception(r.optString("msg", r.toString()));
                String taskId = r.getJSONObject("data").getString("taskId");
                prefs().edit().putString("lastTask", taskId).apply();
                ui.post(() -> { status("Lagu sedang dibuat… biasanya 1–3 menit. Jangan tutup aplikasi."); poll(taskId, true); });
            } catch (Exception e) {
                ui.post(() -> { genBtn.setEnabled(true); status("Gagal: " + e.getMessage()); });
            }
        });
    }

    void poll(String taskId, boolean fresh) {
        if (polling) return; polling = true;
        io.execute(() -> {
            long deadline = System.currentTimeMillis() + 10 * 60 * 1000;
            try {
                while (System.currentTimeMillis() < deadline) {
                    JSONObject r = http("GET", "/api/v1/generate/record-info?taskId=" +
                            URLEncoder.encode(taskId, "UTF-8"), keyIn.getText().toString().trim(), null);
                    JSONObject data = r.optJSONObject("data");
                    if (data != null) {
                        String st = data.optString("status", "");
                        JSONArray arr = data.optJSONObject("response") != null
                                ? data.getJSONObject("response").optJSONArray("sunoData") : null;
                        List<JSONObject> tracks = new ArrayList<>();
                        if (arr != null) for (int i = 0; i < arr.length(); i++) {
                            JSONObject t = arr.getJSONObject(i);
                            if (!t.optString("audioUrl").isEmpty()) tracks.add(t);
                        }
                        if (!tracks.isEmpty()) ui.post(() -> showTracks(tracks));
                        if ("SUCCESS".equals(st)) {
                            ui.post(() -> { status("✅ Lagu selesai! Putar atau unduh MP3-nya."); genBtn.setEnabled(true); checkCredit(); });
                            return;
                        }
                        if (st.contains("FAILED") || st.contains("ERROR")) {
                            String msg = data.optString("errorMessage", st);
                            ui.post(() -> { status("Gagal dibuat: " + msg); genBtn.setEnabled(true); });
                            return;
                        }
                        ui.post(() -> status("Status: " + st + " … menunggu lagu jadi"));
                    }
                    Thread.sleep(8000);
                }
                ui.post(() -> { status("Lama sekali. Buka lagi aplikasi nanti, hasil terakhir dimuat otomatis."); genBtn.setEnabled(true); });
            } catch (Exception e) {
                ui.post(() -> { if (fresh) status("Gagal cek status: " + e.getMessage()); genBtn.setEnabled(true); });
            } finally { polling = false; }
        });
    }

    void checkCredit() {
        String key = keyIn.getText().toString().trim();
        if (key.isEmpty()) { creditTv.setText("Isi API key dulu untuk cek kredit."); return; }
        io.execute(() -> {
            try {
                JSONObject r = http("GET", "/api/v1/generate/credit", key, null);
                Object d = r.opt("data");
                ui.post(() -> creditTv.setText("Kredit tersisa: " + d));
            } catch (Exception e) {
                ui.post(() -> creditTv.setText("Cek kredit gagal: " + e.getMessage()));
            }
        });
    }

    JSONObject http(String method, String path, String key, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setRequestMethod(method); c.setConnectTimeout(30000); c.setReadTimeout(60000);
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("Content-Type", "application/json");
        if (body != null) {
            c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
        }
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        StringBuilder sb = new StringBuilder();
        if (in != null) try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String l; while ((l = br.readLine()) != null) sb.append(l);
        }
        if (sb.length() == 0) throw new Exception("HTTP " + code + " tanpa isi");
        return new JSONObject(sb.toString());
    }

    // ---------- Hasil / putar / unduh ----------
    void showTracks(List<JSONObject> tracks) {
        tracksBox.removeAllViews();
        int[][] grads = {{PURPLE, PINK}, {PINK, ORANGE}, {Color.rgb(59,130,246), PURPLE}, {ORANGE, Color.rgb(245,197,66)}};
        int i = 1;
        for (JSONObject t : tracks) {
            final String url = t.optString("audioUrl");
            final String title = t.optString("title", "Lagu " + i);
            double dur = t.optDouble("duration", 0);
            LinearLayout card = row(); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(round(CARD)); card.setPadding(dp(12), dp(12), dp(12), dp(12));
            TextView cover = tv("\u266A", 26, Color.WHITE, true); cover.setGravity(Gravity.CENTER);
            int[] g = grads[(i - 1) % grads.length];
            cover.setBackground(gradient(g[0], g[1])); cover.setPadding(dp(16), dp(14), dp(16), dp(16));
            card.addView(cover);
            LinearLayout info = col(0); info.setPadding(dp(12), 0, dp(6), 0);
            info.addView(tv(title, 16, TXT, true));
            info.addView(tv("Variasi " + i + (dur > 0 ? " \u00B7 " + (int) dur + " detik" : "") + " \u00B7 LaguKu AI", 13, MUT, false));
            card.addView(info, weight());
            Button play = btn("\u25B6", PINK, Color.WHITE); play.setTextSize(16);
            play.setBackground(gradient(PURPLE, PINK));
            play.setOnClickListener(v -> { setBottom(url, title); togglePlay(url, play); });
            card.addView(play);
            Button dl = btn("\u2B07", TEAL, TXT); dl.setTextSize(15);
            dl.setOnClickListener(v -> download(url, title));
            card.addView(dl);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(10); tracksBox.addView(card, lp);
            if (i == 1 && bottomUrl == null) setBottom(url, title);
            i++;
        }
    }

    void setBottom(String url, String title) {
        bottomUrl = url; bottomTitle = title;
        if (bottomTitleTv != null) bottomTitleTv.setText(title);
    }

    void togglePlay(String url, Button b) {
        try {
            if (player != null && url.equals(playingUrl)) {
                if (player.isPlaying()) { player.pause(); b.setText("\u25B6"); if (bottomPlayBtn != null) bottomPlayBtn.setText("\u25B6"); }
                else { player.start(); b.setText("\u23F8"); if (bottomPlayBtn != null) bottomPlayBtn.setText("\u23F8"); }
                return;
            }
            if (activePlayBtn != null && activePlayBtn != b) activePlayBtn.setText("\u25B6");
            activePlayBtn = b;
            if (player != null) player.release();
            player = new MediaPlayer(); playingUrl = url;
            b.setText("\u2026");
            player.setDataSource(url);
            player.setOnPreparedListener(mp -> { mp.start(); b.setText("\u23F8"); if (bottomPlayBtn != null) bottomPlayBtn.setText("\u23F8"); });
            player.setOnCompletionListener(mp -> { b.setText("\u25B6"); if (bottomPlayBtn != null) bottomPlayBtn.setText("\u25B6"); });
            player.setOnErrorListener((mp, w, e) -> { b.setText("\u25B6"); toast("Gagal memutar, coba unduh saja"); return true; });
            player.prepareAsync();
        } catch (Exception e) { toast("Gagal memutar: " + e.getMessage()); }
    }

    void download(String url, String title) {
        String name = title.replaceAll("[^A-Za-z0-9 _-]", "").trim();
        if (name.isEmpty()) name = "laguku-ai";
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
        req.setTitle(name); req.setMimeType("audio/mpeg");
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name + ".mp3");
        ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(req);
        toast("Mengunduh ke folder Download HP…");
    }

    // ---------- Simpan key terenkripsi ----------
    SharedPreferences prefs() { return getSharedPreferences("laguku", MODE_PRIVATE); }
    SecretKey aesKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias("laguku")) return (SecretKey) ks.getKey("laguku", null);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder("laguku", KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    void saveKey(String key) {
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, aesKey());
            prefs().edit()
                .putString("k", Base64.encodeToString(c.doFinal(key.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP))
                .putString("iv", Base64.encodeToString(c.getIV(), Base64.NO_WRAP)).apply();
        } catch (Exception ignored) {}
    }
    String loadKey() {
        try {
            String k = prefs().getString("k", null), iv = prefs().getString("iv", null);
            if (k == null) return null;
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, aesKey(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new String(c.doFinal(Base64.decode(k, Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception e) { return null; }
    }

    // ---------- UI helpers ----------
    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
    LinearLayout col(int pad) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(pad), dp(pad), dp(pad), dp(pad)); return l;
    }
    LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMargins(dp(3), dp(6), dp(3), dp(6)); return p;
    }
    TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(4), 0, dp(4)); return t;
    }
    TextView label(String s) { return tv(s, 14, MUT, true); }
    EditText input(String hint, boolean single) {
        EditText e = new EditText(this); e.setHint(hint); e.setTextColor(TXT);
        e.setHintTextColor(MUT); e.setBackground(bordered()); e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setSingleLine(single); return e;
    }
    Button btn(String s, int bg, int fg) {
        Button b = new Button(this); b.setText(s); b.setTextColor(fg); b.setBackground(round(bg));
        b.setAllCaps(false); return b;
    }
    GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(16)); return g;
    }
    GradientDrawable gradient(int a, int b) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{a, b});
        g.setCornerRadius(dp(16)); return g;
    }
    GradientDrawable pill() {
        GradientDrawable g = new GradientDrawable(); g.setColor(Color.rgb(38, 38, 48));
        g.setCornerRadius(dp(999)); g.setStroke(dp(1), Color.rgb(70, 70, 85)); return g;
    }
    GradientDrawable bordered() {
        GradientDrawable g = new GradientDrawable(); g.setColor(Color.rgb(16, 16, 22));
        g.setCornerRadius(dp(14)); g.setStroke(dp(1), Color.rgb(55, 55, 70)); return g;
    }
    void status(String s) { statusTv.setText(s); }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onDestroy() {
        if (player != null) player.release();
        super.onDestroy();
    }
}
