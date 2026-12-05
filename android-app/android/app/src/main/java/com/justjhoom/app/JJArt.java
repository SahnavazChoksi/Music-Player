package com.justjhoom.app;

import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Finds a cover for a song: first the picture inside the file, then an online search by title and artist
 * (iTunes Search, then Deezer). Covers are saved in the app's files so each song is looked up once.
 */
final class JJArt {

    private JJArt() {}

    static File dir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "art");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File file(Context ctx, long id) {
        return new File(dir(ctx), id + ".jpg");
    }

    /** Returns "embedded", "online", "cached" or null when nothing was found. */
    static String find(Context ctx, long id, String query, String title, String artist, boolean online) {
        File out = file(ctx, id);
        if (out.exists() && out.length() > 0) return "cached";
        if (embedded(ctx, id, out)) return "embedded";
        if (online && query != null && query.trim().length() > 1) {
            int fails = 0, tries = 0;
            String[] qs = (title != null && title.trim().length() > 2 && !title.trim().equalsIgnoreCase(query.trim()))
                ? new String[] { query, title }
                : new String[] { query };
            for (String q : qs) {
                tries += 2;
                try {
                    if (itunes(q, title, artist, out)) return "online";
                } catch (Exception e) {
                    fails++;
                }
                try {
                    if (deezer(q, title, artist, out)) return "online";
                } catch (Exception e) {
                    fails++;
                }
            }
            if (fails == tries) return "neterr";
        }
        return null;
    }

    private static boolean embedded(Context ctx, long id, File out) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
            r.setDataSource(ctx, uri);
            byte[] pic = r.getEmbeddedPicture();
            return pic != null && pic.length > 0 && save(pic, out);
        } catch (Exception e) {
            return false;
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {}
        }
    }

    private static boolean itunes(String query, String title, String artist, File out) throws Exception {
        String url = "https://itunes.apple.com/search?media=music&entity=song&limit=5&term=" + URLEncoder.encode(query, "UTF-8");
        JSONArray res = new JSONObject(new String(get(url, 200_000), "UTF-8")).optJSONArray("results");
        if (res == null) return false;
        for (int i = 0; i < res.length(); i++) {
            JSONObject o = res.getJSONObject(i);
            String art = o.optString("artworkUrl100", "");
            if (art.isEmpty() || !titleOk(title, o.optString("trackName", ""))) continue;
            if (!artistOk(artist, o.optString("artistName", ""))) continue;
            return save(get(art.replace("100x100bb", "600x600bb"), 3_000_000), out);
        }
        return false;
    }

    private static boolean deezer(String query, String title, String artist, File out) throws Exception {
        String url = "https://api.deezer.com/search?limit=5&q=" + URLEncoder.encode(query, "UTF-8");
        JSONArray res = new JSONObject(new String(get(url, 300_000), "UTF-8")).optJSONArray("data");
        if (res == null) return false;
        for (int i = 0; i < res.length(); i++) {
            JSONObject o = res.getJSONObject(i);
            JSONObject album = o.optJSONObject("album");
            if (album == null || !titleOk(title, o.optString("title", ""))) continue;
            JSONObject ar = o.optJSONObject("artist");
            if (!artistOk(artist, ar == null ? "" : ar.optString("name", ""))) continue;
            String art = album.optString("cover_xl", album.optString("cover_big", ""));
            if (art.isEmpty()) continue;
            return save(get(art, 3_000_000), out);
        }
        return false;
    }

    /** True when the found song shares a real word with ours, so a voice note never gets a random album cover. */
    static boolean matches(String ours, String theirs) {
        Set<String> a = words(ours);
        if (a.isEmpty()) return true;
        for (String w : words(theirs)) if (a.contains(w)) return true;
        return false;
    }

    /** Letters and digits only, lower case, accents removed: "Lil Tjay" -> "liltjay". */
    static String squash(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "");
    }

    /** Same song name, ignoring brackets like "(feat. X)" or "- Remastered" on their side. */
    static boolean titleOk(String ours, String theirs) {
        String a = squash(ours);
        if (a.isEmpty()) return false;
        String t = theirs == null ? "" : theirs.replaceAll("[\\(\\[].*?[\\)\\]]", " ").replaceAll("\\s+-\\s+.*$", "");
        String b = squash(t);
        if (b.isEmpty()) return false;
        if (a.equals(b)) return true;
        int min = Math.min(a.length(), b.length());
        return min >= 4 && (a.startsWith(b) || b.startsWith(a));
    }

    /** With a known singer, one of their names must be the same as one of ours ("Lil Tjay" is not "Lil Durk"). */
    static boolean artistOk(String ours, String theirs) {
        if (ours == null || ours.trim().isEmpty()) return true;
        String re = "\\s*(?:,|&|/|;|\\bfeat\\.?|\\bft\\.?|\\bfeaturing\\b|\\bwith\\b|\\bx\\b|\\band\\b)\\s*";
        for (String a : ours.split("(?i)" + re)) {
            String x = squash(a);
            if (x.length() < 2) continue;
            for (String b : (theirs == null ? "" : theirs).split("(?i)" + re)) {
                String y = squash(b);
                if (y.length() >= 2 && (x.equals(y) || (Math.min(x.length(), y.length()) >= 5 && (x.contains(y) || y.contains(x))))) return true;
            }
        }
        return false;
    }

    private static Set<String> words(String s) {
        Set<String> out = new HashSet<>();
        if (s == null) return out;
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        for (String w : n.split("[^\\p{L}\\p{N}]+")) if (w.length() >= 2 || w.matches("[0-9]")) out.add(w);
        return out;
    }

    private static byte[] get(String u, int max) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "JustJhoom/1.0 (Android music player)");
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > max) throw new Exception("too big");
            }
            return bo.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    /** Decodes, shrinks to at most 640 px and saves as JPEG. */
    static boolean save(byte[] data, File out) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (o.outWidth <= 0) return false;
            int s = 1;
            while (o.outWidth / (s * 2) >= 640) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            Bitmap bm = BitmapFactory.decodeByteArray(data, 0, data.length, o2);
            if (bm == null) return false;
            int w = bm.getWidth(), h = bm.getHeight();
            if (Math.max(w, h) > 640) {
                float k = 640f / Math.max(w, h);
                bm = Bitmap.createScaledBitmap(bm, Math.round(w * k), Math.round(h * k), true);
            }
            File tmp = new File(out.getPath() + ".tmp");
            try (FileOutputStream fo = new FileOutputStream(tmp)) {
                bm.compress(Bitmap.CompressFormat.JPEG, 88, fo);
            }
            return tmp.renameTo(out);
        } catch (Exception e) {
            return false;
        }
    }
}
