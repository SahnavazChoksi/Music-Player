package com.justjhoom.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Keeps JustJhoom alive while music plays with the screen off, and shows the media notification
 * with lock-screen and headset controls. Button presses are sent back to the web player.
 */
public class PlaybackService extends Service {

    private static final String CHANNEL = "jj_playback";
    private static final int NOTIF_ID = 1;
    private static PlaybackService inst;

    private MediaSession session;
    private PowerManager.WakeLock wakeLock;
    private Bitmap art;
    private Bitmap defaultArt;
    private String shownArt = "";
    static volatile String artFile = null;
    private String title = "JustJhoom";
    private String artist = "";
    private boolean playing = false;
    private long position = 0;
    private long duration = 0;

    static void update(Context ctx, String title, String artist, boolean playing, long pos, long dur) {
        if (inst != null) {
            inst.apply(title, artist, playing, pos, dur);
            return;
        }
        if (!playing) return;
        Intent i = new Intent(ctx, PlaybackService.class);
        i.putExtra("title", title);
        i.putExtra("artist", artist);
        i.putExtra("playing", true);
        i.putExtra("position", pos);
        i.putExtra("duration", dur);
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception ignored) {
            // Starting can be refused while the app is in the background; the next play from the app retries.
        }
    }

    static void stop() {
        if (inst != null) {
            inst.stopForeground(true);
            inst.stopSelf();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Now playing", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
        defaultArt = BitmapFactory.decodeResource(getResources(), R.drawable.jj_art);
        art = defaultArt;
        session = new MediaSession(this, "JustJhoom");
        session.setCallback(
            new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    JJMediaPlugin.emit("play", position);
                }

                @Override
                public void onPause() {
                    JJMediaPlugin.emit("pause", position);
                }

                @Override
                public void onSkipToNext() {
                    JJMediaPlugin.emit("next", position);
                }

                @Override
                public void onSkipToPrevious() {
                    JJMediaPlugin.emit("prev", position);
                }

                @Override
                public void onSeekTo(long pos) {
                    JJMediaPlugin.emit("seek", pos);
                }

                @Override
                public void onStop() {
                    JJMediaPlugin.emit("pause", position);
                }
            }
        );
        session.setActive(true);
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "JustJhoom:playback");
        wakeLock.setReferenceCounted(false);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null && intent.getAction().startsWith("jj.")) {
            JJMediaPlugin.emit(intent.getAction().substring(3), position);
            return START_NOT_STICKY;
        }
        if (intent != null) {
            apply(
                intent.getStringExtra("title"),
                intent.getStringExtra("artist"),
                intent.getBooleanExtra("playing", false),
                intent.getLongExtra("position", 0),
                intent.getLongExtra("duration", 0)
            );
        } else {
            apply(title, artist, playing, position, duration);
        }
        return START_NOT_STICKY;
    }

    private void apply(String t, String a, boolean p, long pos, long dur) {
        title = t != null ? t : "JustJhoom";
        artist = a != null ? a : "";
        playing = p;
        position = pos;
        duration = dur;
        String want = artFile == null ? "" : artFile;
        if (!want.equals(shownArt)) {
            shownArt = want;
            Bitmap bm = null;
            try {
                if (!want.isEmpty()) bm = BitmapFactory.decodeFile(want);
            } catch (Exception ignored) {}
            art = bm != null ? bm : defaultArt;
        }

        session.setMetadata(
            new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art)
                .build()
        );
        session.setPlaybackState(
            new PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY |
                    PlaybackState.ACTION_PAUSE |
                    PlaybackState.ACTION_PLAY_PAUSE |
                    PlaybackState.ACTION_SKIP_TO_NEXT |
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS |
                    PlaybackState.ACTION_SEEK_TO |
                    PlaybackState.ACTION_STOP
                )
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, position, playing ? 1f : 0f)
                .build()
        );

        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }
        if (playing) wakeLock.acquire(6 * 60 * 60 * 1000L);
        else if (wakeLock.isHeld()) wakeLock.release();
    }

    private PendingIntent action(String name, int code) {
        Intent i = new Intent(this, PlaybackService.class).setAction("jj." + name);
        return PendingIntent.getService(this, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification() {
        Intent open = getPackageManager().getLaunchIntentForPackage(getPackageName());
        PendingIntent content = PendingIntent.getActivity(this, 10, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat_jj)
            .setContentTitle(title)
            .setContentText(artist)
            .setLargeIcon(art)
            .setContentIntent(content)
            .setOngoing(playing)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(new Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_previous), "Previous", action("prev", 1)).build())
            .addAction(new Notification.Action.Builder(Icon.createWithResource(this, playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play), playing ? "Pause" : "Play", action(playing ? "pause" : "play", 2)).build())
            .addAction(new Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_next), "Next", action("next", 3)).build())
            .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        return b.build();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        if (session != null) session.release();
        inst = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
