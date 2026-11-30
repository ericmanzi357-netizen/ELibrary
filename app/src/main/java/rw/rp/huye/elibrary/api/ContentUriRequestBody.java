package rw.rp.huye.elibrary.api;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okio.BufferedSink;

public final class ContentUriRequestBody extends RequestBody {

    private static final long MAX_PDF_BYTES = 100L * 1024L * 1024L;

    private final ContentResolver resolver;
    private final Uri uri;
    private final long size;

    public ContentUriRequestBody(ContentResolver resolver, Uri uri) throws IOException {
        this.resolver = resolver;
        this.uri = uri;
        this.size = getSize(resolver, uri);
        if (size > MAX_PDF_BYTES) {
            throw new IOException("PDF must not exceed 100 MB.");
        }
    }

    private static long getSize(ContentResolver resolver, Uri uri) throws IOException {
        try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    long size = cursor.getLong(sizeColumn);
                    if (size > 0) return size;
                }
            }
        } catch (RuntimeException error) {
            throw new IOException("Unable to read the selected PDF details.", error);
        }
        return -1;
    }

    @Override
    public MediaType contentType() {
        return MediaType.get("application/pdf");
    }

    @Override
    public long contentLength() {
        return size;
    }

    @Override
    public void writeTo(BufferedSink sink) throws IOException {
        InputStream input = resolver.openInputStream(uri);
        if (input == null) {
            throw new IOException("The selected PDF could not be opened.");
        }
        try (InputStream stream = input) {
            byte[] buffer = new byte[8192];
            long total = 0;
            int count;
            while ((count = stream.read(buffer)) != -1) {
                total += count;
                if (total > MAX_PDF_BYTES) {
                    throw new IOException("PDF must not exceed 100 MB.");
                }
                sink.write(buffer, 0, count);
            }
            if (total == 0) {
                throw new IOException("The selected PDF is empty.");
            }
        }
    }
}
