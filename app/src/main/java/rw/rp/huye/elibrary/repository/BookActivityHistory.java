package rw.rp.huye.elibrary.repository;

import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class BookActivityHistory {

    private static final String PREFERENCES = "book_activity_history";
    private static final String KEY_READ = "read_";
    private static final String KEY_DOWNLOADS = "downloads_";
    private static final int MAX_ENTRIES = 50;

    private BookActivityHistory() {
    }

    public static void recordRead(Context context, String bookId) {
        if (TextUtils.isEmpty(bookId)) return;
        List<String> ids = split(context, KEY_READ);
        ids.remove(bookId);
        ids.add(0, bookId);
        save(context, KEY_READ, ids);
    }

    public static List<String> getReadBookIds(Context context) {
        return split(context, KEY_READ);
    }

    public static void savePageProgress(Context context, String bookId, int page, int totalPages) {
        if (TextUtils.isEmpty(bookId) || page < 0) return;
        recordRead(context, bookId);
        String userId = BookRepository.getInstance(context).getUserId();
        String key = "progress_" + (TextUtils.isEmpty(userId) ? "guest" : userId) + "_" + bookId;
        context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putString(key, page + ":" + totalPages)
                .apply();
    }

    public static int getLastReadPage(Context context, String bookId) {
        if (TextUtils.isEmpty(bookId)) return 0;
        String userId = BookRepository.getInstance(context).getUserId();
        String key = "progress_" + (TextUtils.isEmpty(userId) ? "guest" : userId) + "_" + bookId;
        String value = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(key, "");
        if (!TextUtils.isEmpty(value)) {
            String[] parts = value.split(":", 2);
            try {
                return Integer.parseInt(parts[0]);
            } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    public static String getProgressSummary(Context context, String bookId) {
        if (TextUtils.isEmpty(bookId)) return null;
        String userId = BookRepository.getInstance(context).getUserId();
        String key = "progress_" + (TextUtils.isEmpty(userId) ? "guest" : userId) + "_" + bookId;
        String value = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(key, "");
        if (!TextUtils.isEmpty(value)) {
            String[] parts = value.split(":", 2);
            if (parts.length == 2) {
                try {
                    int page = Integer.parseInt(parts[0]) + 1;
                    int total = Integer.parseInt(parts[1]);
                    if (total > 0) {
                        int percent = Math.min(100, (int) ((page / (float) total) * 100));
                        return "📖 Progress: Page " + page + " of " + total + " (" + percent + "% read)";
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        return null;
    }

    public static void recordDownload(Context context, long downloadId, String bookId) {
        if (downloadId < 0 || TextUtils.isEmpty(bookId)) return;
        List<String> entries = split(context, KEY_DOWNLOADS);
        entries.add(0, downloadId + ":" + bookId);
        save(context, KEY_DOWNLOADS, entries);
    }

    public static List<String> getCompletedDownloadBookIds(Context context) {
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) return new ArrayList<>();

        Set<String> bookIds = new LinkedHashSet<>();
        for (String entry : split(context, KEY_DOWNLOADS)) {
            String[] parts = entry.split(":", 2);
            if (parts.length != 2) continue;
            try {
                long downloadId = Long.parseLong(parts[0]);
                DownloadManager.Query query = new DownloadManager.Query().setFilterById(downloadId);
                try (Cursor cursor = manager.query(query)) {
                    if (cursor != null && cursor.moveToFirst()
                            && cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            == DownloadManager.STATUS_SUCCESSFUL) {
                        bookIds.add(parts[1]);
                    }
                }
            } catch (NumberFormatException ignored) {
                // Skip malformed entries without hiding other completed downloads.
            }
        }
        return new ArrayList<>(bookIds);
    }

    private static List<String> split(Context context, String keyPrefix) {
        String userId = BookRepository.getInstance(context).getUserId();
        String key = keyPrefix + (TextUtils.isEmpty(userId) ? "guest" : userId);
        String value = context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getString(key, "");
        List<String> result = new ArrayList<>();
        if (!TextUtils.isEmpty(value)) {
            for (String entry : value.split(";")) {
                if (!TextUtils.isEmpty(entry)) result.add(entry);
            }
        }
        return result;
    }

    private static void save(Context context, String keyPrefix, List<String> entries) {
        String userId = BookRepository.getInstance(context).getUserId();
        String key = keyPrefix + (TextUtils.isEmpty(userId) ? "guest" : userId);
        if (entries.size() > MAX_ENTRIES) {
            entries = new ArrayList<>(entries.subList(0, MAX_ENTRIES));
        }
        context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit()
                .putString(key, android.text.TextUtils.join(";", entries))
                .apply();
    }
}