package rw.rp.huye.elibrary.api;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;

import rw.rp.huye.elibrary.BuildConfig;

public final class ApiEndpoint {

    private static final String PREFERENCES = "api_endpoint";
    private static final String KEY_BASE_URL = "base_url";

    private ApiEndpoint() {
    }

    public static String getBaseUrl(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(KEY_BASE_URL, BuildConfig.API_BASE_URL);
    }

    public static void saveBaseUrl(Context context, String baseUrl) {
        context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BASE_URL, baseUrl)
                .apply();
    }

    public static String normalizeBaseUrl(String value) {
        String baseUrl = value == null ? "" : value.trim();
        if (TextUtils.isEmpty(baseUrl)) {
            throw new IllegalArgumentException("Enter a server host or URL.");
        }
        if (!baseUrl.matches("(?i)^https?://.*")) {
            baseUrl = "http://" + baseUrl;
        }

        Uri uri = Uri.parse(baseUrl);
        String scheme = uri.getScheme();
        if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                || TextUtils.isEmpty(uri.getHost())
                || !TextUtils.isEmpty(uri.getQuery())
                || !TextUtils.isEmpty(uri.getFragment())
                || !TextUtils.isEmpty(uri.getUserInfo())
                || (uri.getPort() != -1 && (uri.getPort() < 1 || uri.getPort() > 65535))) {
            throw new IllegalArgumentException("Enter a valid HTTP or HTTPS API URL.");
        }

        String path = uri.getPath();
        if (TextUtils.isEmpty(path) || "/".equals(path)) {
            path = "/api/";
        } else if (!path.endsWith("/")) {
            path += "/";
        }

        return uri.buildUpon().encodedPath(path).build().toString();
    }
}
