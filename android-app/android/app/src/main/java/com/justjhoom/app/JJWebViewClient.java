package com.justjhoom.app;

import android.content.ContentUris;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import com.getcapacitor.Bridge;
import com.getcapacitor.BridgeWebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Serves songs found by MediaStore at /jjmedia/{id} on the app's own origin, with HTTP range support,
 * so the web player can stream and seek them and the visualizer can read them.
 */
public class JJWebViewClient extends BridgeWebViewClient {

    private final Context context;

    public JJWebViewClient(Bridge bridge) {
        super(bridge);
        this.context = bridge.getContext();
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        Uri url = request.getUrl();
        String path = url.getPath();
        if (path != null && path.startsWith("/jjmedia/")) {
            return serve(path.substring("/jjmedia/".length()), request.getRequestHeaders());
        }
        if (path != null && path.startsWith("/jjart/")) {
            try {
                long id = Long.parseLong(path.substring("/jjart/".length()).replaceAll("[^0-9]", ""));
                java.io.File f = JJArt.file(context, id);
                if (!f.exists()) return notFound();
                Map<String, String> h = new HashMap<>();
                h.put("Cache-Control", "max-age=31536000");
                h.put("Content-Length", String.valueOf(f.length()));
                return new WebResourceResponse("image/jpeg", null, 200, "OK", h, new java.io.FileInputStream(f));
            } catch (Exception e) {
                return notFound();
            }
        }
        return super.shouldInterceptRequest(view, request);
    }

    private WebResourceResponse serve(String idPart, Map<String, String> reqHeaders) {
        try {
            long id = Long.parseLong(idPart.replaceAll("[^0-9]", ""));
            Uri uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id);
            AssetFileDescriptor afd = context.getContentResolver().openAssetFileDescriptor(uri, "r");
            if (afd == null) return notFound();
            long size = afd.getLength();
            if (size < 0) size = afd.getParcelFileDescriptor().getStatSize();
            InputStream in = afd.createInputStream();
            String mime = context.getContentResolver().getType(uri);
            if (mime == null) mime = "audio/mpeg";

            Map<String, String> h = new HashMap<>();
            h.put("Accept-Ranges", "bytes");
            h.put("Cache-Control", "no-cache");

            String range = reqHeaders.get("Range");
            if (range == null) range = reqHeaders.get("range");
            if (range != null && range.startsWith("bytes=") && size > 0) {
                String[] parts = range.substring(6).split("-", -1);
                long start = parts[0].isEmpty() ? 0 : Long.parseLong(parts[0].trim());
                long end = (parts.length > 1 && !parts[1].trim().isEmpty()) ? Long.parseLong(parts[1].trim()) : size - 1;
                if (end >= size) end = size - 1;
                if (start >= size) {
                    in.close();
                    h.put("Content-Range", "bytes */" + size);
                    return new WebResourceResponse(mime, null, 416, "Range Not Satisfiable", h, new ByteArrayInputStream(new byte[0]));
                }
                long toSkip = start;
                while (toSkip > 0) {
                    long s = in.skip(toSkip);
                    if (s <= 0) break;
                    toSkip -= s;
                }
                long len = end - start + 1;
                h.put("Content-Range", "bytes " + start + "-" + end + "/" + size);
                h.put("Content-Length", String.valueOf(len));
                return new WebResourceResponse(mime, null, 206, "Partial Content", h, new Bounded(in, len));
            }
            if (size > 0) h.put("Content-Length", String.valueOf(size));
            return new WebResourceResponse(mime, null, 200, "OK", h, in);
        } catch (Exception e) {
            return notFound();
        }
    }

    private WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<>(), new ByteArrayInputStream(new byte[0]));
    }

    /** Stops reading after a fixed number of bytes. */
    private static class Bounded extends InputStream {
        private final InputStream in;
        private long left;

        Bounded(InputStream in, long left) {
            this.in = in;
            this.left = left;
        }

        @Override
        public int read() throws IOException {
            if (left <= 0) return -1;
            int b = in.read();
            if (b >= 0) left--;
            return b;
        }

        @Override
        public int read(byte[] buf, int off, int len) throws IOException {
            if (left <= 0) return -1;
            int n = in.read(buf, off, (int) Math.min(len, left));
            if (n > 0) left -= n;
            return n;
        }

        @Override
        public void close() throws IOException {
            in.close();
        }
    }
}
