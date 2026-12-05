package com.justjhoom.app;

import android.Manifest;
import android.database.Cursor;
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
        @Permission(alias = "notifications", strings = { "android.permission.POST_NOTIFICATIONS" })
    }
)
public class JJMediaPlugin extends Plugin {

    static JJMediaPlugin instance;

    @Override
    public void load() {
        instance = this;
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
