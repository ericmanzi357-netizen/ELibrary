package rw.rp.huye.elibrary.api;

import android.content.ContentResolver;
import android.net.Uri;

import com.google.gson.Gson;

import java.io.IOException;

import okhttp3.MultipartBody;
import okhttp3.MediaType;
import okhttp3.RequestBody;

public final class PdfUploadUtils {

    private PdfUploadUtils() {
    }

    public static RequestBody metadata(Object value) {
        return RequestBody.create(MediaType.get("application/json; charset=utf-8"), new Gson().toJson(value));
    }

    public static MultipartBody.Part pdfPart(ContentResolver resolver, Uri uri, String filename) throws IOException {
        ContentUriRequestBody body = new ContentUriRequestBody(resolver, uri);
        return MultipartBody.Part.createFormData("pdf", filename, body);
    }
}
