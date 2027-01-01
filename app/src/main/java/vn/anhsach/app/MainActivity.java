package vn.anhsach.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQ_PERM = 1, REQ_TRASH = 2, REQ_MOVE = 3;
    private final List<Uri> pendingCopies = new ArrayList<>(); // bản sao app vừa tạo (để rollback nếu huỷ)
    private final List<Uri> pendingOrigs = new ArrayList<>();  // bản gốc chờ xoá sau khi sao chép
    private String pendingFolder = "";
    private static final String OUT_FOLDER = "AnhSach";
    private static final String ALL = "Tất cả ảnh", ALLVID = "Tất cả video", EDITED = "Ảnh từ app chỉnh sửa / AI";
    private static final String[] EDITOR_FOLDERS = {
            "snapseed", "picsart", "lightroom", "photoshop", "adobe", "canva", "capcut", "meitu", "remini",
            "facetune", "vsco", "photoroom", "pixlr", "b612", "snow", "beautyplus", "foodie", "faceapp",
            "chatgpt", "gemini", "midjourney", "polish", "inshot", "edited", "airbrush", "ulike", "wink"};

    private static final class Photo {
        final Uri uri;
        final String folder;
        final boolean video;
        Photo(Uri uri, String folder, boolean video) { this.uri = uri; this.folder = folder; this.video = video; }
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final ExecutorService thumbs = Executors.newFixedThreadPool(3);
    private final LruCache<Uri, Bitmap> cache = new LruCache<Uri, Bitmap>(48 * 1024) {
        @Override protected int sizeOf(Uri k, Bitmap b) { return b.getByteCount() / 1024; }
    };
    private final List<Photo> all = new ArrayList<>();
    private final List<Photo> shown = new ArrayList<>();
    private final Set<Uri> selected = new LinkedHashSet<>();
    private final List<String> folders = new ArrayList<>();
    private final Grid grid = new Grid();
    private ArrayAdapter<String> folderAdapter;
    private Spinner spinner;
    private TextView status;
    private Button cleanBtn, trashBtn, moveBtn, avatarBtn;
    private boolean busy;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        requestAccess();
        if (state == null) handleShare(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handleShare(i);
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        thumbs.shutdownNow();
        super.onDestroy();
    }

    // ------------------------------------------------------------ giao diện
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        spinner = new Spinner(this);
        folderAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, folders);
        spinner.setAdapter(folderAdapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int i, long id) {
                selected.clear();
                applyFilter();
            }
            @Override public void onNothingSelected(AdapterView<?> a) {}
        });
        root.addView(spinner, new LinearLayout.LayoutParams(-1, dp(52)));

        LinearLayout tools = new LinearLayout(this);
        tools.addView(button("Chọn hết", v -> {
            if (busy) return;
            if (selected.size() == shown.size()) selected.clear();
            else for (Photo p : shown) selected.add(p.uri);
            refresh();
        }), new LinearLayout.LayoutParams(0, -2, 1));
        avatarBtn = button("Avatar tròn", v -> makeAvatars());
        tools.addView(avatarBtn, new LinearLayout.LayoutParams(0, -2, 1));
        tools.addView(button("Bộ nhớ đệm app", v -> showCacheHelp()), new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(tools);

        GridView gv = new GridView(this);
        gv.setNumColumns(3);
        gv.setHorizontalSpacing(dp(2));
        gv.setVerticalSpacing(dp(2));
        gv.setAdapter(grid);
        gv.setOnItemClickListener((a, v, i, id) -> {
            if (busy) return;
            Uri u = shown.get(i).uri;
            if (!selected.remove(u)) selected.add(u);
            refresh();
        });
        gv.setOnItemLongClickListener((a, v, i, id) -> {
            if (!busy) preview(shown.get(i));
            return true;
        });
        root.addView(gv, new LinearLayout.LayoutParams(-1, 0, 1));

        status = new TextView(this);
        status.setPadding(dp(16), dp(8), dp(16), dp(4));
        root.addView(status);

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(dp(8), 0, dp(8), dp(8));
        cleanBtn = button("Làm sạch", v -> clean(new ArrayList<>(selected), true));
        moveBtn = button("Chuyển thư mục", v -> moveToFolder());
        trashBtn = button("Vào thùng rác", v -> trash(new ArrayList<>(selected)));
        actions.addView(cleanBtn, new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(moveBtn, new LinearLayout.LayoutParams(0, -2, 1));
        actions.addView(trashBtn, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(actions);
        setContentView(root);
        refresh();
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private void refresh() {
        boolean on = !busy && !selected.isEmpty();
        cleanBtn.setEnabled(on);
        trashBtn.setEnabled(on);
        moveBtn.setEnabled(on);
        avatarBtn.setEnabled(on);
        if (!busy) {
            status.setText(shown.isEmpty() ? "Không có mục nào để hiển thị"
                    : "Đã chọn " + selected.size() + " / " + shown.size() + " mục");
        }
        grid.notifyDataSetChanged();
    }

    private final class Grid extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View old, ViewGroup parent) {
            FrameLayout f = (FrameLayout) old;
            if (f == null) {
                f = new FrameLayout(MainActivity.this);
                ImageView iv = new ImageView(MainActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                f.addView(iv, new FrameLayout.LayoutParams(-1, -1));
                TextView mark = new TextView(MainActivity.this);
                mark.setText("✓");
                mark.setTextSize(36);
                mark.setTextColor(Color.WHITE);
                mark.setGravity(Gravity.CENTER);
                mark.setBackgroundColor(0x990F766E);
                f.addView(mark, new FrameLayout.LayoutParams(-1, -1));
                TextView play = new TextView(MainActivity.this);
                play.setText("▶ video");
                play.setTextSize(11);
                play.setTextColor(Color.WHITE);
                play.setBackgroundColor(0x99000000);
                play.setPadding(dp(6), dp(2), dp(6), dp(2));
                f.addView(play, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START));
            }
            f.setLayoutParams(new GridView.LayoutParams(-1, Math.max(dp(80), parent.getWidth() / 3)));
            Photo item = shown.get(i);
            Uri u = item.uri;
            boolean sel = selected.contains(u);
            f.getChildAt(1).setVisibility(sel ? View.VISIBLE : View.GONE);
            f.getChildAt(2).setVisibility(item.video ? View.VISIBLE : View.GONE);
            f.setContentDescription("Ảnh " + (i + 1) + (sel ? ", đã chọn" : ""));
            ImageView iv = (ImageView) f.getChildAt(0);
            iv.setTag(u);
            Bitmap b = cache.get(u);
            iv.setImageBitmap(b);
            if (b == null) thumbs.execute(() -> {
                if (iv.getTag() != u) return;
                try {
                    Bitmap t = getContentResolver().loadThumbnail(u, new Size(320, 320), null);
                    cache.put(u, t);
                    runOnUiThread(() -> { if (iv.getTag() == u) iv.setImageBitmap(t); });
                } catch (IOException | RuntimeException ignored) {
                    // ảnh hỏng hoặc vừa bị xóa: để ô trống
                }
            });
            return f;
        }
    }

    // ------------------------------------------------------------ quyền và danh sách ảnh
    private boolean granted(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }

    private boolean canReadImages() {
        if (Build.VERSION.SDK_INT < 33) return granted(Manifest.permission.READ_EXTERNAL_STORAGE);
        return granted(Manifest.permission.READ_MEDIA_IMAGES) || (Build.VERSION.SDK_INT >= 34
                && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED));
    }

    private boolean canReadVideos() {
        if (Build.VERSION.SDK_INT < 33) return granted(Manifest.permission.READ_EXTERNAL_STORAGE);
        return granted(Manifest.permission.READ_MEDIA_VIDEO) || (Build.VERSION.SDK_INT >= 34
                && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED));
    }

    private boolean canRead() { return canReadImages() || canReadVideos(); }

    private void requestAccess() {
        if (canRead()) { load(); return; }
        List<String> p = new ArrayList<>();
        if (Build.VERSION.SDK_INT < 33) {
            p.add(Manifest.permission.READ_EXTERNAL_STORAGE);
        } else {
            p.add(Manifest.permission.READ_MEDIA_IMAGES);
            p.add(Manifest.permission.READ_MEDIA_VIDEO);
        }
        if (Build.VERSION.SDK_INT >= 34) p.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED);
        p.add(Manifest.permission.ACCESS_MEDIA_LOCATION);
        requestPermissions(p.toArray(new String[0]), REQ_PERM);
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req != REQ_PERM) return;
        if (canRead()) load();
        else new AlertDialog.Builder(this)
                .setTitle("Cần quyền xem ảnh")
                .setMessage("Ứng dụng cần quyền Ảnh để hiện danh sách. Bạn cũng có thể mở ảnh ở ứng dụng khác "
                        + "rồi chia sẻ sang Ảnh Sạch.")
                .setPositiveButton("Mở cài đặt", (d, w) -> startActivity(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))))
                .setNegativeButton("Để sau", null).show();
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (!busy && canRead()) load();
    }

    private void load() {
        worker.execute(() -> {
            List<Photo> list = new ArrayList<>();
            Map<String, Integer> count = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            Uri base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            String[] cols = {MediaStore.Images.Media._ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
            if (canReadImages()) {
                try (Cursor c = getContentResolver().query(base, cols, null, null,
                        MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                    while (c != null && c.moveToNext()) {
                        String f = c.isNull(1) ? "(Không tên)" : c.getString(1);
                        list.add(new Photo(ContentUris.withAppendedId(base, c.getLong(0)), f, false));
                        count.merge(f, 1, Integer::sum);
                    }
                }
            }
            Uri vbase = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            String[] vcols = {MediaStore.Video.Media._ID, MediaStore.Video.Media.BUCKET_DISPLAY_NAME};
            if (canReadVideos()) {
                try (Cursor c = getContentResolver().query(vbase, vcols, null, null,
                        MediaStore.Video.Media.DATE_ADDED + " DESC")) {
                    while (c != null && c.moveToNext()) {
                        String f = c.isNull(1) ? "(Không tên)" : c.getString(1);
                        list.add(new Photo(ContentUris.withAppendedId(vbase, c.getLong(0)), f, true));
                        count.merge(f, 1, Integer::sum);
                    }
                }
            }
            runOnUiThread(() -> {
                String current = (String) spinner.getSelectedItem();
                all.clear();
                all.addAll(list);
                folders.clear();
                folders.add(ALL);
                folders.add(ALLVID);
                folders.add(EDITED);
                folders.addAll(count.keySet());
                folderAdapter.notifyDataSetChanged();
                int at = current == null ? 0 : Math.max(0, folders.indexOf(current));
                spinner.setSelection(at);
                applyFilter();
            });
        });
    }

    private void applyFilter() {
        String f = (String) spinner.getSelectedItem();
        shown.clear();
        Set<Uri> alive = new LinkedHashSet<>();
        for (Photo p : all) {
            boolean match;
            if (f == null || f.equals(ALL)) match = !p.video;      // "Tất cả ảnh"
            else if (f.equals(ALLVID)) match = p.video;            // "Tất cả video"
            else if (f.equals(EDITED)) match = !p.video && isEditorFolder(p.folder);
            else match = p.folder.equalsIgnoreCase(f);             // thư mục: cả ảnh lẫn video
            if (match) {
                shown.add(p);
                alive.add(p.uri);
            }
        }
        selected.retainAll(alive);
        refresh();
    }

    private static boolean isEditorFolder(String f) {
        String s = f.toLowerCase(Locale.ROOT);
        for (String k : EDITOR_FOLDERS) if (s.contains(k)) return true;
        return false;
    }

    // ------------------------------------------------------------ làm sạch
    @SuppressWarnings("deprecation")
    private void handleShare(Intent i) {
        if (i == null || i.getAction() == null) return;
        List<Uri> uris = new ArrayList<>();
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) uris.add(u);
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) {
            List<Uri> l = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (l != null) uris.addAll(l);
        }
        // chỉ nhận content:// để ứng dụng khác không trỏ vào tệp riêng của app
        uris.removeIf(u -> u == null || !ContentResolver.SCHEME_CONTENT.equals(u.getScheme()));
        if (!uris.isEmpty()) clean(uris, false);
    }

    private void clean(List<Uri> uris, boolean canTrash) {
        if (busy) {
            Toast.makeText(this, "Đang xử lý, vui lòng chờ", Toast.LENGTH_SHORT).show();
            return;
        }
        busy = true;
        refresh();
        worker.execute(() -> {
            Map<String, Integer> found = new TreeMap<>();
            ArrayList<Uri> outputs = new ArrayList<>();
            ArrayList<Uri> done = new ArrayList<>();
            int failed = 0;
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            for (int i = 0; i < uris.size(); i++) {
                int n = i + 1;
                runOnUiThread(() -> status.setText("Đang làm sạch " + n + " / " + uris.size() + "…"));
                Uri u = uris.get(i);
                try {
                    String type = getContentResolver().getType(u);
                    boolean isVideo = type != null && type.startsWith("video/");
                    if (isVideo) {
                        outputs.add(cleanVideo(u, String.format(Locale.US, "VID_%s_%03d.mp4", stamp, n)));
                        found.merge("Siêu dữ liệu video (vị trí, thiết bị)", 1, Integer::sum);
                    } else {
                        ImageCleaner.Result r = process(u);
                        outputs.add(save(r, String.format(Locale.US, "IMG_%s_%03d.%s", stamp, n, r.ext)));
                        for (String s : r.found) found.merge(s, 1, Integer::sum);
                    }
                    done.add(u);
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    failed++;
                }
            }
            int bad = failed;
            runOnUiThread(() -> {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                selected.clear();
                refresh();
                if (canRead()) load();
                showSummary(outputs, done, found, bad, canTrash);
            });
        });
    }

    private ImageCleaner.Result process(Uri uri) throws IOException {
        byte[] in = read(uri);
        if (in.length > 3 && in[0] == 'G' && in[1] == 'I' && in[2] == 'F') throw new IOException("Chưa hỗ trợ GIF");
        ImageCleaner.Result r = null;
        try {
            r = ImageCleaner.clean(in);
        } catch (IOException ignored) {
            // cấu trúc lạ: thử giải mã lại bên dưới
        }
        if (r != null) return r;
        Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), uri),
                (d, info, src) -> d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE));
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        boolean ok = b.compress(b.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 95, o);
        b.recycle();
        if (!ok) throw new IOException("Không nén lại được");
        r = ImageCleaner.clean(o.toByteArray());
        if (r == null) throw new IOException("Không làm sạch được");
        r.found.clear();
        r.found.add("Siêu dữ liệu (ảnh được tạo lại)");
        return r;
    }

    private byte[] read(Uri uri) throws IOException {
        ContentResolver cr = getContentResolver();
        InputStream s = null;
        if (MediaStore.AUTHORITY.equals(uri.getAuthority()) && granted(Manifest.permission.ACCESS_MEDIA_LOCATION)) {
            try {
                s = cr.openInputStream(MediaStore.setRequireOriginal(uri));
            } catch (IOException | RuntimeException ignored) {
                // không lấy được bản gốc: đọc bản Android đã ẩn GPS
            }
        }
        if (s == null) s = cr.openInputStream(uri);
        if (s == null) throw new FileNotFoundException(uri.toString());
        try (InputStream in = s) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
            return o.toByteArray();
        }
    }

    private Uri save(ImageCleaner.Result r, String name) throws IOException {
        ContentResolver cr = getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        v.put(MediaStore.Images.Media.MIME_TYPE, r.mime);
        v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + OUT_FOLDER);
        v.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri u = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("Không tạo được tệp");
        try {
            try (OutputStream o = cr.openOutputStream(u)) {
                if (o == null) throw new IOException("Không ghi được tệp");
                o.write(r.data);
            }
            ContentValues fin = new ContentValues();
            fin.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(u, fin, null, null);
            return u;
        } catch (IOException | RuntimeException e) {
            cr.delete(u, null, null);
            throw e;
        }
    }

    // ------------------------------------------------------------ avatar tròn (chỉnh zoom/kéo)
    private void makeAvatars() {
        if (busy || selected.isEmpty()) return;
        final List<Uri> imgs = new ArrayList<>();
        ContentResolver cr = getContentResolver();
        for (Uri u : selected) {
            String t = cr.getType(u);
            if (t != null && t.startsWith("image/")) imgs.add(u);
        }
        if (imgs.isEmpty()) { Toast.makeText(this, "Hãy chọn ít nhất 1 ảnh (không phải video)", Toast.LENGTH_SHORT).show(); return; }
        busy = true; refresh();
        editAvatarAt(imgs, 0, new int[]{0}, new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()));
    }

    private void editAvatarAt(List<Uri> imgs, int index, int[] saved, String stamp) {
        if (index >= imgs.size()) {
            busy = false;
            selected.clear();
            if (canRead()) load(); else refresh();
            if (!isFinishing() && !isDestroyed() && saved[0] > 0)
                Toast.makeText(this, "Đã lưu " + saved[0] + " avatar vào Pictures/" + OUT_FOLDER, Toast.LENGTH_LONG).show();
            return;
        }
        final Uri u = imgs.get(index);
        final ContentResolver cr = getContentResolver();
        worker.execute(() -> {
            Bitmap b = null;
            try {
                b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(cr, u), (d, info, s) -> {
                    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int mx = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                    if (mx > 2048) d.setTargetSampleSize(Math.max(1, mx / 2048));
                });
            } catch (Exception | OutOfMemoryError e) { b = null; }
            final Bitmap bmp = b;
            runOnUiThread(() -> {
                if (bmp == null) { editAvatarAt(imgs, index + 1, saved, stamp); return; }
                showAvatarEditor(imgs, index, saved, stamp, bmp);
            });
        });
    }

    private void showAvatarEditor(List<Uri> imgs, int index, int[] saved, String stamp, Bitmap bmp) {
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF101010);

        AvatarCropView crop = new AvatarCropView(this);
        crop.setBitmap(bmp);
        box.addView(crop, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView hint = new TextView(this);
        hint.setText("Ảnh " + (index + 1) + "/" + imgs.size() + " · chụm để phóng to, kéo để di chuyển");
        hint.setTextColor(0xFFCCCCCC);
        hint.setTextSize(13);
        hint.setPadding(dp(16), dp(10), dp(16), dp(6));
        hint.setGravity(Gravity.CENTER);
        box.addView(hint);

        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(8), 0, dp(8), dp(12));
        Button cancel = button("Đóng", v -> {
            dlg.dismiss();
            busy = false;
            selected.clear();
            if (canRead()) load(); else refresh();
        });
        Button skip = button("Bỏ qua", v -> { dlg.dismiss(); editAvatarAt(imgs, index + 1, saved, stamp); });
        Button save = button("Lưu avatar", v -> {
            byte[] png;
            try { png = crop.exportPng(640); }
            catch (RuntimeException | OutOfMemoryError e) { Toast.makeText(this, "Lỗi tạo avatar", Toast.LENGTH_SHORT).show(); return; }
            dlg.dismiss();
            worker.execute(() -> {
                boolean ok = true;
                try { saveAvatar(getContentResolver(), png, String.format(Locale.US, "AVA_%s_%03d.png", stamp, index + 1)); }
                catch (Exception e) { ok = false; }
                final boolean okF = ok;
                runOnUiThread(() -> {
                    if (okF) saved[0]++;
                    else Toast.makeText(this, "Không lưu được avatar này", Toast.LENGTH_SHORT).show();
                    editAvatarAt(imgs, index + 1, saved, stamp);
                });
            });
        });
        row.addView(cancel, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(skip, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(save, new LinearLayout.LayoutParams(0, -2, 1.4f));
        box.addView(row);

        dlg.setContentView(box);
        dlg.setCancelable(false);
        dlg.show();
    }

    private void saveAvatar(ContentResolver cr, byte[] png, String name) throws IOException {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
        v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + OUT_FOLDER);
        v.put(MediaStore.Images.Media.IS_PENDING, 1);
        Uri u = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        if (u == null) throw new IOException("Không tạo được tệp");
        try {
            try (OutputStream o = cr.openOutputStream(u)) {
                if (o == null) throw new IOException("Không ghi được tệp");
                o.write(png);
            }
            ContentValues fin = new ContentValues();
            fin.put(MediaStore.Images.Media.IS_PENDING, 0);
            cr.update(u, fin, null, null);
        } catch (IOException | RuntimeException e) {
            cr.delete(u, null, null);
            throw e;
        }
    }

    private Uri cleanVideo(Uri uri, String name) throws IOException {
        ContentResolver cr = getContentResolver();
        ParcelFileDescriptor inPfd = null;
        if (MediaStore.AUTHORITY.equals(uri.getAuthority()) && granted(Manifest.permission.ACCESS_MEDIA_LOCATION)) {
            try {
                inPfd = cr.openFileDescriptor(MediaStore.setRequireOriginal(uri), "r");
            } catch (IOException | RuntimeException ignored) {
                // không lấy được bản gốc: dùng bản Android đã ẩn GPS
            }
        }
        if (inPfd == null) inPfd = cr.openFileDescriptor(uri, "r");
        if (inPfd == null) throw new FileNotFoundException(uri.toString());

        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/" + OUT_FOLDER);
            v.put(MediaStore.Video.Media.IS_PENDING, 1);
            Uri out = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (out == null) throw new IOException("Không tạo được tệp video");
            try {
                try (ParcelFileDescriptor outPfd = cr.openFileDescriptor(out, "rw")) {
                    if (outPfd == null) throw new IOException("Không ghi được tệp video");
                    VideoCleaner.remux(inPfd.getFileDescriptor(), outPfd.getFileDescriptor());
                }
                ContentValues fin = new ContentValues();
                fin.put(MediaStore.Video.Media.IS_PENDING, 0);
                cr.update(out, fin, null, null);
                return out;
            } catch (IOException | RuntimeException e) {
                cr.delete(out, null, null);
                throw e;
            }
        } finally {
            try { inPfd.close(); } catch (IOException ignored) {}
        }
    }

    private void showSummary(ArrayList<Uri> outputs, List<Uri> originals, Map<String, Integer> found,
                             int failed, boolean canTrash) {
        StringBuilder m = new StringBuilder();
        m.append("Đã lưu ").append(outputs.size()).append(" tệp sạch (ảnh → Pictures/").append(OUT_FOLDER)
                .append(", video → Movies/").append(OUT_FOLDER).append(").\n");
        if (failed > 0) m.append(failed).append(" tệp không xử lý được, bản gốc còn nguyên.\n");
        if (!outputs.isEmpty()) {
            m.append(found.isEmpty() ? "\nKhông tìm thấy dữ liệu ẩn nào." : "\nĐã xóa:");
            for (Map.Entry<String, Integer> e : found.entrySet())
                m.append("\n• ").append(e.getKey()).append(" (").append(e.getValue()).append(" tệp)");
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle("Kết quả").setMessage(m)
                .setNegativeButton("Đóng", null);
        if (!outputs.isEmpty()) b.setPositiveButton("Chia sẻ", (d, w) -> share(outputs));
        if (canTrash && !originals.isEmpty()) b.setNeutralButton("Bỏ ảnh gốc", (d, w) -> trash(originals));
        b.show();
    }

    private void share(ArrayList<Uri> uris) {
        Intent i = new Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, "Chia sẻ tệp sạch"));
    }

    // ------------------------------------------------------------ xem phóng to
    private void preview(Photo p) {
        if (p.video) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(p.uri, "video/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            } catch (RuntimeException e) {
                Toast.makeText(this, "Không mở được video", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ZoomImageView iv = new ZoomImageView(this);
        iv.setBackgroundColor(Color.BLACK);
        iv.setOnTap(dlg::dismiss);
        dlg.setContentView(iv);
        dlg.show();
        thumbs.execute(() -> {
            try {
                Bitmap b = getContentResolver().loadThumbnail(p.uri, new Size(2048, 2048), null);
                runOnUiThread(() -> iv.setImageBitmap(b));
            } catch (IOException | RuntimeException e) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Không mở được ảnh", Toast.LENGTH_SHORT).show();
                    dlg.dismiss();
                });
            }
        });
    }

    // ------------------------------------------------------------ chuyển thư mục
    private void moveToFolder() {
        if (busy || selected.isEmpty()) return;
        // Danh sách thư mục có sẵn (bỏ các mục ảo) + lựa chọn tạo mới
        final List<String> albums = new ArrayList<>();
        for (String f : folders)
            if (!f.equals(ALL) && !f.equals(ALLVID) && !f.equals(EDITED) && !albums.contains(f)) albums.add(f);
        final String[] items = new String[albums.size() + 1];
        items[0] = "➕ Thư mục mới…";
        for (int i = 0; i < albums.size(); i++) items[i + 1] = albums.get(i);
        new AlertDialog.Builder(this)
                .setTitle("Chuyển vào thư mục")
                .setItems(items, (d, which) -> {
                    if (which == 0) askNewFolder();
                    else startMoveRequest(items[which]);
                })
                .setNegativeButton("Hủy", null).show();
    }

    private void askNewFolder() {
        final android.widget.EditText in = new android.widget.EditText(this);
        in.setHint("Tên thư mục, VD: RiengTu");
        in.setText("RiengTu");
        new AlertDialog.Builder(this)
                .setTitle("Thư mục mới")
                .setMessage("Ảnh sẽ vào Pictures/<tên>, video vào Movies/<tên>. "
                        + "Bản gốc được di chuyển (không tạo thêm bản sao).")
                .setView(in)
                .setPositiveButton("Chuyển", (d, w) -> {
                    String name = in.getText().toString().trim().replaceAll("[\\\\/:*?\"<>|]", "");
                    if (name.isEmpty()) { Toast.makeText(this, "Tên không hợp lệ", Toast.LENGTH_SHORT).show(); return; }
                    startMoveRequest(name);
                })
                .setNegativeButton("Hủy", null).show();
    }

    private void startMoveRequest(String folder) {
        if (busy || selected.isEmpty()) return;
        busy = true; refresh();
        pendingFolder = folder;
        final List<Uri> uris = new ArrayList<>(selected);
        worker.execute(() -> {
            ContentResolver cr = getContentResolver();
            List<Uri> copies = new ArrayList<>();
            List<Uri> origs = new ArrayList<>();
            int fail = 0;
            for (Uri u : uris) {
                try {
                    Uri copy = copyToFolder(cr, u, folder);
                    copies.add(copy);
                    origs.add(u);
                } catch (Exception e) { fail++; }
            }
            final int failF = fail;
            runOnUiThread(() -> {
                pendingCopies.clear(); pendingCopies.addAll(copies);
                pendingOrigs.clear(); pendingOrigs.addAll(origs);
                if (copies.isEmpty()) {
                    busy = false; refresh();
                    Toast.makeText(this, "Không chuyển được mục nào", Toast.LENGTH_LONG).show();
                    return;
                }
                // Xin xoá bản gốc để hoàn tất "di chuyển"
                try {
                    PendingIntent p = MediaStore.createDeleteRequest(cr, origs);
                    startIntentSenderForResult(p.getIntentSender(), REQ_MOVE, null, 0, 0, 0);
                } catch (android.content.IntentSender.SendIntentException | RuntimeException e) {
                    busy = false; refresh();
                    Toast.makeText(this, "Đã tạo bản ở thư mục mới, nhưng không xoá được bản gốc.", Toast.LENGTH_LONG).show();
                }
                if (failF > 0) Toast.makeText(this, failF + " mục không sao chép được", Toast.LENGTH_SHORT).show();
            });
        });
    }

    /** Sao chép nguyên bản (giữ metadata) sang Pictures/Movies + <folder>. Trả về Uri bản mới. */
    private Uri copyToFolder(ContentResolver cr, Uri src, String folder) throws IOException {
        String type = cr.getType(src);
        boolean vid = type != null && type.startsWith("video/");
        if (type == null) type = vid ? "video/*" : "image/*";
        String name = displayName(cr, src, vid);
        Uri collection = vid ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, type);
        v.put(MediaStore.MediaColumns.RELATIVE_PATH,
                (vid ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES) + "/" + folder);
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri dst = cr.insert(collection, v);
        if (dst == null) throw new IOException("Không tạo được tệp đích");
        try {
            Uri from = src;
            if (MediaStore.AUTHORITY.equals(src.getAuthority())
                    && granted(Manifest.permission.ACCESS_MEDIA_LOCATION)) {
                try { from = MediaStore.setRequireOriginal(src); } catch (RuntimeException ignored) {}
            }
            try (InputStream in = cr.openInputStream(from);
                 OutputStream out = cr.openOutputStream(dst)) {
                if (in == null || out == null) throw new IOException("Không đọc/ghi được");
                byte[] buf = new byte[1 << 16];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            ContentValues fin = new ContentValues();
            fin.put(MediaStore.MediaColumns.IS_PENDING, 0);
            cr.update(dst, fin, null, null);
            return dst;
        } catch (IOException | RuntimeException e) {
            try { cr.delete(dst, null, null); } catch (RuntimeException ignored) {}
            throw e;
        }
    }

    private String displayName(ContentResolver cr, Uri u, boolean vid) {
        try (Cursor c = cr.query(u, new String[]{MediaStore.MediaColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) return c.getString(0);
        } catch (RuntimeException ignored) {}
        return (vid ? "VID_" : "IMG_") + System.currentTimeMillis() + (vid ? ".mp4" : ".jpg");
    }

    private void finishMoveOk() {
        pendingCopies.clear(); pendingOrigs.clear();
        busy = false;
        selected.clear();
        if (canRead()) load(); else refresh();
        if (!isFinishing() && !isDestroyed())
            Toast.makeText(this, "Đã chuyển vào " + pendingFolder, Toast.LENGTH_LONG).show();
    }

    private void rollbackMove() {
        // Người dùng huỷ xoá bản gốc -> gỡ các bản sao vừa tạo để không trùng
        final List<Uri> copies = new ArrayList<>(pendingCopies);
        pendingCopies.clear(); pendingOrigs.clear();
        worker.execute(() -> {
            ContentResolver cr = getContentResolver();
            for (Uri u : copies) { try { cr.delete(u, null, null); } catch (RuntimeException ignored) {} }
            runOnUiThread(() -> {
                busy = false;
                if (canRead()) load(); else refresh();
                Toast.makeText(this, "Đã huỷ chuyển thư mục", Toast.LENGTH_SHORT).show();
            });
        });
    }

    // ------------------------------------------------------------ dọn ảnh thừa
    private void trash(Collection<Uri> uris) {
        if (uris.isEmpty()) return;
        try {
            // Android tự hiện hộp xác nhận; ảnh nằm trong thùng rác nên còn khôi phục được
            PendingIntent p = MediaStore.createTrashRequest(getContentResolver(), uris, true);
            startIntentSenderForResult(p.getIntentSender(), REQ_TRASH, null, 0, 0, 0);
        } catch (android.content.IntentSender.SendIntentException | RuntimeException e) {
            Toast.makeText(this, "Không chuyển được, hãy chọn ít ảnh hơn", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_TRASH && res == RESULT_OK) {
            selected.clear();
            load();
        } else if (req == REQ_MOVE) {
            if (res == RESULT_OK) finishMoveOk();
            else rollbackMove();
        }
    }

    private void showCacheHelp() {
        new AlertDialog.Builder(this)
                .setTitle("Bộ nhớ đệm của app chỉnh ảnh")
                .setMessage("Android không cho ứng dụng này xóa dữ liệu của ứng dụng khác. Ở màn hình tiếp theo, "
                        + "chọn app chỉnh ảnh → Bộ nhớ → Xóa bộ nhớ đệm.\n\nĐừng chọn \"Xóa dữ liệu\" "
                        + "nếu còn dự án chưa xuất.")
                .setPositiveButton("Mở danh sách app", (d, w) ->
                        startActivity(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)))
                .setNegativeButton("Hủy", null).show();
    }
}
