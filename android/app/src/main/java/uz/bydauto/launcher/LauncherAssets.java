package uz.bydauto.launcher;

import android.content.res.AssetManager;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Collections;

final class LauncherAssets extends WebViewClient {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String PREFIX = "/launcher/";
    static final String HOME_URL = "https://" + HOST + PREFIX + "index.html";
    private static final String TILES = "tiles/";
    private final AssetManager assets;
    private final OfflineTiles offlineTiles;

    LauncherAssets(AssetManager assets, OfflineTiles offlineTiles) {
        this.assets = assets;
        this.offlineTiles = offlineTiles;
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        return !request.isForMainFrame() || !HOME_URL.equals(uri.buildUpon().fragment(null).build().toString());
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        String path = uri.getPath();
        if ("GET".equals(request.getMethod()) && "https".equals(uri.getScheme())
                && HOST.equals(uri.getAuthority()) && path != null && path.startsWith(PREFIX)) {
            String file = path.substring(PREFIX.length());
            if (file.startsWith(TILES)) {
                byte[] tile = offlineTiles.read(file.substring(TILES.length()));
                // Stored tiles are WebP and enlarged ones PNG; the image decoder checks the bytes itself.
                return tile == null ? notFound()
                        : new WebResourceResponse("image/webp", null, new ByteArrayInputStream(tile));
            }
            String type = switch (file) {
                case "index.html" -> "text/html";
                case "launcher.css" -> "text/css";
                case "launcher.js", "assistant.js", "config.js" -> "text/javascript";
                case "assets/atlas.jpg" -> "image/jpeg";
                case "assets/symbols.woff2", "assets/type.woff2" -> "font/woff2";
                default -> null;
            };
            if (type != null) {
                try {
                    return new WebResourceResponse(type, type.startsWith("text/") ? "UTF-8" : null, assets.open("launcher/" + file));
                } catch (IOException ignored) {
                    // Fall through to an offline response.
                }
            }
        }
        if ("GET".equals(request.getMethod()) && "https".equals(uri.getScheme()) && isAllowedMapTileHost(uri.getAuthority())) {
            // Allow live map tiles through WebView's native HTTPS stack and cache.
            return null;
        }
        return notFound();
    }

    private static WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    private static boolean isAllowedMapTileHost(String authority) {
        if (authority == null) return false;
        return authority.equals("core-renderer-tiles.maps.yandex.net");
    }
}
