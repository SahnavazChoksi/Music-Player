package com.justjhoom.app;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.media.MediaScannerConnection;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Collections;
import android.content.Intent;
import android.database.Cursor;
import android.util.Base64;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/** Finds every audio file on the phone and drives the playback notification. */
@CapacitorPlugin(
    name = "JJMedia",
    permissions = {
        @Permission(alias = "audio", strings = { "android.permission.READ_MEDIA_AUDIO" }),
        @Permission(alias = "storage", strings = { Manifest.permission.READ_EXTERNAL_STORAGE }),
        @Permission(alias = "notifications", strings = { "android.permission.POST_NOTIFICATIONS" }),
        @Permission(alias = "write", strings = { Manifest.permission.WRITE_EXTERNAL_STORAGE })
    }
)
public class JJMediaPlugin extends Plugin {

    static JJMediaPlugin instance;

    @Override
    public void load() {
        instance = this;
        writeLauncher = getActivity().registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), res -> {
            PluginCall c = pendingWrite;
            pendingWrite = null;
            if (c == null) return;
            if (res.getResultCode() == Activity.RESULT_OK) {
                if (c.getArray("ids") != null) artPool.execute(() -> doDelete(c, false));
                else artPool.execute(() -> doWrite(c, false));
            }
            else {
                JSObject r = new JSObject();
                r.put("saved", false);
                r.put("denied", true);
                r.put("deleted", false);
                c.resolve(r);
            }
        });
    }

    private String audioAlias() {
        return Build.VERSION.SDK_INT >= 33 ? "audio" : "storage";
    }

    @PluginMethod
    public void scan(PluginCall call) {
        if (getPermissionState(audioAlias()) != PermissionState.GRANTED) {
            requestPermissionForAlias(audioAlias(), call, "audioPermCallback");
            return;
        }
        doScan(call);
    }

    @PermissionCallback
    private void audioPermCallback(PluginCall call) {
        if (getPermissionState(audioAlias()) == PermissionState.GRANTED) {
            doScan(call);
        } else {
            JSObject r = new JSObject();
            r.put("granted", false);
            r.put("tracks", new JSArray());
            call.resolve(r);
        }
    }

    private void doScan(final PluginCall call) {
        new Thread(() -> {
            JSArray list = new JSArray();
            Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
            String folderCol = Build.VERSION.SDK_INT >= 29 ? MediaStore.Audio.Media.RELATIVE_PATH : MediaStore.Audio.Media.DATA;
            String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DISPLAY_NAME,
                folderCol
            };
            try (
                Cursor c = getContext()
                    .getContentResolver()
                    .query(collection, projection, MediaStore.Audio.Media.SIZE + " > 0", null, MediaStore.Audio.Media.DATE_ADDED + " DESC")
            ) {
                if (c != null) {
                    while (c.moveToNext()) {
                        JSObject o = new JSObject();
                        o.put("id", c.getLong(0));
                        o.put("title", c.getString(1));
                        o.put("artist", c.getString(2));
                        o.put("album", c.getString(3));
                        o.put("duration", c.getLong(4));
                        o.put("size", c.getLong(5));
                        o.put("mime", c.getString(6));
                        o.put("added", c.getLong(7));
                        o.put("name", c.getString(8));
                        o.put("folder", c.getString(9));
                        list.put(o);
                    }
                }
            } catch (Exception e) {
                call.reject("Could not read the music on this phone: " + e.getMessage());
                return;
            }
            JSObject r = new JSObject();
            r.put("granted", true);
            r.put("tracks", list);
            call.resolve(r);
        }).start();
    }

    /** Reads a whole number sent from the page, whether it arrives as an int, a long, a double or text. */
    private static long num(PluginCall call, String key) {
        Object v = call.getData().opt(key);
        if (v instanceof Number) return ((Number) v).longValue();
        if (v instanceof String) {
            try {
                return Long.parseLong(((String) v).trim());
            } catch (NumberFormatException ignored) {}
        }
        return -1L;
    }

    private static final ExecutorService artPool = Executors.newSingleThreadExecutor();

    /** Finds a cover for one song. Resolves {src} (an app address) or {src: null}. */
    @PluginMethod
    public void cover(final PluginCall call) {
        final long id = num(call, "id");
        final String query = call.getString("query", "");
        final String title = call.getString("title", "");
        final String artist = call.getString("artist", "");
        final boolean online = Boolean.TRUE.equals(call.getBoolean("online", true));
        final boolean force = Boolean.TRUE.equals(call.getBoolean("force", false));
        artPool.execute(() -> {
            if (force && id >= 0) JJArt.file(getContext(), id).delete();
            JSObject r = new JSObject();
            String how = id < 0 ? null : JJArt.find(getContext(), id, query, title, artist, online);
            if ("neterr".equals(how)) {
                r.put("src", null);
                r.put("how", "neterr");
            } else if (how != null) {
                File f = JJArt.file(getContext(), id);
                r.put("src", "/jjart/" + id + "?v=" + f.lastModified());
                r.put("how", how);
            } else {
                r.put("src", null);
            }
            call.resolve(r);
        });
    }

    private ActivityResultLauncher<IntentSenderRequest> writeLauncher;
    private PluginCall pendingWrite;

    private void askToWrite(PluginCall call, PendingIntent pi) {
        pendingWrite = call;
        getActivity().runOnUiThread(() -> writeLauncher.launch(new IntentSenderRequest.Builder(pi.getIntentSender()).build()));
    }

    /**
     * Writes the song name, singer and cover into the file itself and renames it to "Singer - Song",
     * after Android's own "Allow JustJhoom to modify this audio file?" prompt.
     */
    @PluginMethod
    public void saveToFile(PluginCall call) {
        long id = num(call, "id");
        if (id < 0) {
            call.reject("No such song");
            return;
        }
        Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
        if (Build.VERSION.SDK_INT >= 30) {
            int granted = getContext().checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(), android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if (granted != PackageManager.PERMISSION_GRANTED) {
                askToWrite(call, MediaStore.createWriteRequest(getContext().getContentResolver(), Collections.singletonList(uri)));
                return;
            }
        } else if (Build.VERSION.SDK_INT < 29 && getPermissionState("write") != PermissionState.GRANTED) {
            requestPermissionForAlias("write", call, "writePermCallback");
            return;
        }
        artPool.execute(() -> doWrite(call, true));
    }

    @PermissionCallback
    private void writePermCallback(PluginCall call) {
        if (getPermissionState("write") == PermissionState.GRANTED) artPool.execute(() -> doWrite(call, false));
        else {
            JSObject r = new JSObject();
            r.put("saved", false);
            r.put("denied", true);
            call.resolve(r);
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        try (InputStream i = in; ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = i.read(buf)) > 0) o.write(buf, 0, n);
            return o.toByteArray();
        }
    }

    private static String cleanFileName(String s) {
        String n = s.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", " ").replaceAll("\\s+", " ").trim();
        if (n.length() > 120) n = n.substring(0, 120).trim();
        return n;
    }

    private void doWrite(PluginCall call, boolean mayAsk) {
        if (call.getArray("items") != null) {
            doWriteAll(call);
            return;
        }
        try {
            if (Boolean.TRUE.equals(call.getBoolean("restore", false))) {
                call.resolve(restoreOne(num(call, "id")));
                return;
            }
            call.resolve(writeOne(num(call, "id"), call.getString("title", "").trim(), call.getString("artist", "").trim(), Boolean.TRUE.equals(call.getBoolean("rename", true)), call.getString("fileName", null)));
        } catch (SecurityException se) {
            if (mayAsk && Build.VERSION.SDK_INT >= 29 && se instanceof RecoverableSecurityException) {
                askToWrite(call, ((RecoverableSecurityException) se).getUserAction().getActionIntent());
                return;
            }
            call.reject("Android did not allow changing this file");
        } catch (Exception e) {
            call.reject("Could not change the file: " + e.getMessage());
        }
    }

    /** Puts back the file name and tag (song name, singer, cover) the file had before JustJhoom changed it. */
    private JSObject restoreOne(long id) throws Exception {
        File keep = new File(getContext().getFilesDir(), "orig");
        File keepName = new File(keep, id + ".name"), keepTag = new File(keep, id + ".tag");
        JSObject r = new JSObject();
        if (!keepName.exists()) {
            r.put("restored", false);
            r.put("noBackup", true);
            return r;
        }
        ContentResolver cr = getContext().getContentResolver();
        Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
        if (keepTag.exists()) {
            byte[] cur = readAll(cr.openInputStream(uri));
            byte[] tag = readAll(new FileInputStream(keepTag));
            int start = JJTag.tagLength(cur);
            if (cur.length - start <= 0) throw new Exception("no audio");
            ByteArrayOutputStream o = new ByteArrayOutputStream(tag.length + cur.length);
            o.write(tag, 0, tag.length);
            o.write(cur, start, cur.length - start);
            byte[] back = o.toByteArray();
            try (OutputStream os = cr.openOutputStream(uri, "wt")) {
                os.write(back);
            } catch (SecurityException se) {
                throw se;
            } catch (Exception e) {
                try (OutputStream os = cr.openOutputStream(uri, "wt")) {
                    os.write(cur);
                } catch (Exception ignored) {}
                throw e;
            }
        }
        String name = new String(readAll(new FileInputStream(keepName)), "UTF-8");
        JSObject w = writeOne(id, "", "", true, name);
        keepName.delete();
        keepTag.delete();
        r.put("restored", true);
        r.put("name", w.optString("name", name));
        return r;
    }

    /** Saves many edited songs into their files, after one Android prompt for all of them. */
    @PluginMethod
    public void saveAllToFiles(PluginCall call) {
        JSArray items = call.getArray("items");
        if (items == null || items.length() == 0) {
            call.reject("Nothing to save");
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            java.util.ArrayList<Uri> need = new java.util.ArrayList<>();
            for (int i = 0; i < items.length(); i++) {
                long id = items.optJSONObject(i) == null ? -1 : items.optJSONObject(i).optLong("id", -1);
                if (id < 0) continue;
                Uri u = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                if (getContext().checkUriPermission(u, android.os.Process.myPid(), android.os.Process.myUid(), android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != PackageManager.PERMISSION_GRANTED) need.add(u);
            }
            if (!need.isEmpty()) {
                askToWrite(call, MediaStore.createWriteRequest(getContext().getContentResolver(), need));
                return;
            }
        } else if (Build.VERSION.SDK_INT < 29 && getPermissionState("write") != PermissionState.GRANTED) {
            requestPermissionForAlias("write", call, "writePermCallback");
            return;
        }
        artPool.execute(() -> doWriteAll(call));
    }

    private void doWriteAll(PluginCall call) {
        JSArray items = call.getArray("items");
        int ok = 0, failed = 0;
        JSArray done = new JSArray();
        for (int i = 0; i < items.length(); i++) {
            org.json.JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            try {
                JSObject r = writeOne(it.optLong("id", -1), it.optString("title", "").trim(), it.optString("artist", "").trim(), true);
                r.put("id", it.optLong("id", -1));
                done.put(r);
                ok++;
            } catch (Exception e) {
                failed++;
            }
        }
        JSObject r = new JSObject();
        r.put("saved", ok);
        r.put("failed", failed);
        r.put("results", done);
        call.resolve(r);
    }

    private JSObject writeOne(long id, String title, String artist, boolean rename) throws Exception {
        return writeOne(id, title, artist, rename, null);
    }

    private JSObject writeOne(long id, String title, String artist, boolean rename, String fileName) throws Exception {
        ContentResolver cr = getContext().getContentResolver();
        Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
        String name = null, mime = null, path = null, oldTitle = null, oldArtist = null;
        try (Cursor c = cr.query(uri, new String[] { MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST }, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                name = c.getString(0);
                mime = c.getString(1);
                path = c.getString(2);
                oldTitle = c.getString(3);
                oldArtist = c.getString(4);
            }
        } catch (Exception ignored) {}
        if (name == null) throw new Exception("Could not find the song on the phone");
        // Keep the original file name and tag the first time a song is changed, so Undo can put them back.
        File keep = new File(getContext().getFilesDir(), "orig");
        keep.mkdirs();
        File keepName = new File(keep, id + ".name");
        if (fileName == null && !keepName.exists()) {
            try (FileOutputStream fo = new FileOutputStream(keepName)) {
                fo.write(name.getBytes("UTF-8"));
            }
        }
        int dot = name.lastIndexOf('.');
        String ext = dot > 0 ? name.substring(dot) : "";
        boolean mp3 = ".mp3".equalsIgnoreCase(ext) || "audio/mpeg".equals(mime);
        boolean tagged = false, renamed = false;
        String newName = name;
        {
            if (mp3 && fileName == null) {
                byte[] orig = readAll(cr.openInputStream(uri));
                File keepTag = new File(keep, id + ".tag");
                if (fileName == null && !keepTag.exists()) {
                    try (FileOutputStream fo = new FileOutputStream(keepTag)) {
                        fo.write(orig, 0, JJTag.tagLength(orig));
                    }
                }
                File art = JJArt.file(getContext(), id);
                byte[] cover = art.exists() && art.length() > 0 ? readAll(new FileInputStream(art)) : null;
                byte[] fresh = JJTag.write(orig, title, artist, cover);
                try (OutputStream os = cr.openOutputStream(uri, "wt")) {
                    os.write(fresh);
                } catch (SecurityException se) {
                    throw se;
                } catch (Exception e) {
                    try (OutputStream os = cr.openOutputStream(uri, "wt")) {
                        os.write(orig);
                    } catch (Exception ignored) {}
                    throw e;
                }
                tagged = true;
            }
            if (rename && (!title.isEmpty() || fileName != null)) {
                String base = fileName != null ? cleanFileName(fileName) : cleanFileName(artist.isEmpty() ? title : artist + " - " + title);
                String want = fileName != null ? base : base + ext;
                if (!base.isEmpty() && !want.equals(name)) {
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Audio.Media.DISPLAY_NAME, want);
                        try {
                            renamed = cr.update(uri, v, null, null) > 0;
                        } catch (SecurityException se) {
                            throw se;
                        } catch (Exception ignored) {}
                    } else if (path != null) {
                        File f = new File(path);
                        File g = new File(f.getParentFile(), want);
                        if (!g.exists() && f.renameTo(g)) {
                            renamed = true;
                            path = g.getPath();
                            MediaScannerConnection.scanFile(getContext(), new String[] { f.getPath(), g.getPath() }, null, null);
                        }
                    }
                    if (renamed) newName = want;
                }
            }
            if (path != null && Build.VERSION.SDK_INT < 30) MediaScannerConnection.scanFile(getContext(), new String[] { path }, null, null);
        }
        JSObject r = new JSObject();
        r.put("saved", tagged || renamed);
        r.put("tagged", tagged);
        r.put("renamed", renamed);
        r.put("mp3", mp3);
        r.put("name", newName);
        r.put("oldName", name);
        r.put("oldTitle", oldTitle);
        r.put("oldArtist", oldArtist == null || "<unknown>".equals(oldArtist) ? "" : oldArtist);
        return r;
    }

    /** Deletes songs from the phone, after Android's own "Allow JustJhoom to delete...?" prompt. */
    @PluginMethod
    public void deleteSongs(PluginCall call) {
        JSArray ids = call.getArray("ids");
        if (ids == null || ids.length() == 0) {
            call.reject("Nothing to delete");
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            java.util.ArrayList<Uri> list = new java.util.ArrayList<>();
            for (int i = 0; i < ids.length(); i++) {
                long id = ids.optLong(i, -1);
                if (id >= 0) list.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id));
            }
            pendingDeleteViaSystem = true;
            askToWrite(call, MediaStore.createDeleteRequest(getContext().getContentResolver(), list));
            return;
        }
        if (Build.VERSION.SDK_INT < 29 && getPermissionState("write") != PermissionState.GRANTED) {
            requestPermissionForAlias("write", call, "deletePermCallback");
            return;
        }
        artPool.execute(() -> doDelete(call, true));
    }

    private boolean pendingDeleteViaSystem = false;

    @PermissionCallback
    private void deletePermCallback(PluginCall call) {
        if (getPermissionState("write") == PermissionState.GRANTED) artPool.execute(() -> doDelete(call, false));
        else {
            JSObject r = new JSObject();
            r.put("deleted", false);
            r.put("denied", true);
            call.resolve(r);
        }
    }

    private void doDelete(PluginCall call, boolean mayAsk) {
        JSObject r = new JSObject();
        if (pendingDeleteViaSystem) {
            // Android 11 and later delete the files themselves once the person taps Allow.
            pendingDeleteViaSystem = false;
            r.put("deleted", true);
            call.resolve(r);
            return;
        }
        JSArray ids = call.getArray("ids");
        ContentResolver cr = getContext().getContentResolver();
        int n = 0;
        try {
            for (int i = 0; i < ids.length(); i++) {
                long id = ids.optLong(i, -1);
                if (id < 0) continue;
                Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
                String path = null;
                try (Cursor c = cr.query(uri, new String[] { MediaStore.Audio.Media.DATA }, null, null, null)) {
                    if (c != null && c.moveToFirst()) path = c.getString(0);
                } catch (Exception ignored) {}
                if (cr.delete(uri, null, null) > 0) n++;
                if (Build.VERSION.SDK_INT < 29 && path != null) new File(path).delete();
                JJArt.file(getContext(), id).delete();
            }
        } catch (SecurityException se) {
            if (mayAsk && Build.VERSION.SDK_INT >= 29 && se instanceof RecoverableSecurityException) {
                askToWrite(call, ((RecoverableSecurityException) se).getUserAction().getActionIntent());
                return;
            }
            call.reject("Android did not allow deleting this song");
            return;
        }
        r.put("deleted", n > 0);
        r.put("count", n);
        call.resolve(r);
    }

    /** Forgets a song's cover. */
    @PluginMethod
    public void removeCover(PluginCall call) {
        long id = num(call, "id");
        if (id >= 0) JJArt.file(getContext(), id).delete();
        call.resolve();
    }

    /** Saves a cover the person picked from their photos. */
    @PluginMethod
    public void setCover(final PluginCall call) {
        final long id = num(call, "id");
        final String data = call.getString("data", "");
        artPool.execute(() -> {
            try {
                String b64 = data.contains(",") ? data.substring(data.indexOf(',') + 1) : data;
                File f = JJArt.file(getContext(), id);
                if (id < 0 || !JJArt.save(Base64.decode(b64, Base64.DEFAULT), f)) throw new Exception("bad picture");
                JSObject r = new JSObject();
                r.put("src", "/jjart/" + id + "?v=" + f.lastModified());
                call.resolve(r);
            } catch (Exception e) {
                call.reject("Could not save the cover: " + e.getMessage());
            }
        });
    }

    private File writeCard(String b64) throws Exception {
        if (b64.contains(",")) b64 = b64.substring(b64.indexOf(',') + 1);
        byte[] png = Base64.decode(b64, Base64.DEFAULT);
        File dir = new File(getContext().getCacheDir(), "share");
        dir.mkdirs();
        File f = new File(dir, "JustJhoom-card.png");
        try (FileOutputStream fo = new FileOutputStream(f)) {
            fo.write(png);
        }
        return f;
    }

    /** Opens the share sheet with a song card (Instagram Stories, WhatsApp and so on). */
    @PluginMethod
    public void shareImage(PluginCall call) {
        try {
            File f = writeCard(call.getString("data", ""));
            Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", f);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("image/png");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            String text = call.getString("text", "");
            if (!text.isEmpty()) send.putExtra(Intent.EXTRA_TEXT, text);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, "Share song card");
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            getActivity().startActivity(chooser);
            call.resolve();
        } catch (Exception e) {
            call.reject("Could not share: " + e.getMessage());
        }
    }

    /** Saves a song card to the phone's Pictures/JustJhoom folder. */
    @PluginMethod
    public void saveImage(PluginCall call) {
        if (Build.VERSION.SDK_INT < 29) {
            call.reject("old-android");
            return;
        }
        try {
            String b64 = call.getString("data", "");
            if (b64.contains(",")) b64 = b64.substring(b64.indexOf(',') + 1);
            byte[] png = Base64.decode(b64, Base64.DEFAULT);
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "JustJhoom-" + System.currentTimeMillis() + ".png");
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/JustJhoom");
            Uri uri = getContext().getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new Exception("no place to save");
            try (OutputStream os = getContext().getContentResolver().openOutputStream(uri)) {
                os.write(png);
            }
            call.resolve();
        } catch (Exception e) {
            call.reject("Could not save: " + e.getMessage());
        }
    }

    @PluginMethod
    public void requestNotifications(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33 && getPermissionState("notifications") != PermissionState.GRANTED) {
            requestPermissionForAlias("notifications", call, "notifPermCallback");
            return;
        }
        call.resolve();
    }

    @PermissionCallback
    private void notifPermCallback(PluginCall call) {
        call.resolve();
    }

    @PluginMethod
    public void setNowPlaying(PluginCall call) {
        long artId = num(call, "artId");
        File af = artId >= 0 ? JJArt.file(getContext(), artId) : null;
        PlaybackService.artFile = af != null && af.exists() ? af.getAbsolutePath() : null;
        PlaybackService.update(
            getContext(),
            call.getString("title", "JustJhoom"),
            call.getString("artist", ""),
            Boolean.TRUE.equals(call.getBoolean("playing", false)),
            (long) (call.getDouble("position", 0.0) * 1000),
            (long) (call.getDouble("duration", 0.0) * 1000)
        );
        call.resolve();
    }

    @PluginMethod
    public void stopPlayback(PluginCall call) {
        PlaybackService.stop();
        call.resolve();
    }

    /** Called by the playback service when a notification, lock-screen or headset button is pressed. */
    static void emit(String action, long positionMs) {
        if (instance == null) return;
        JSObject data = new JSObject();
        data.put("action", action);
        data.put("position", positionMs / 1000.0);
        instance.notifyListeners("mediaAction", data, false);
    }
}
