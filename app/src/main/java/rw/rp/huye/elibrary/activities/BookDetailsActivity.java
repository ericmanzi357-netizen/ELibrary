package rw.rp.huye.elibrary.activities;

import android.app.DownloadManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Environment;
import android.net.Uri;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.ApiEndpoint;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;
import rw.rp.huye.elibrary.repository.BookActivityHistory;
import rw.rp.huye.elibrary.utils.CoverImageLoader;

public class BookDetailsActivity extends AppCompatActivity {

    private final ExecutorService pdfExecutor = Executors.newSingleThreadExecutor();
    private Book currentBook;
    private AppCompatButton btnReadOnline;
    private AppCompatButton btnDownload;
    private boolean isBookmarked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_book_details);

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnBookmark = findViewById(R.id.btnBookmark);

        ImageView ivCover = findViewById(R.id.ivCover);
        TextView tvCategory = findViewById(R.id.tvCategory);
        TextView tvTitle = findViewById(R.id.tvTitle);
        TextView tvAuthor = findViewById(R.id.tvAuthor);
        TextView tvYear = findViewById(R.id.tvYear);
        TextView tvPages = findViewById(R.id.tvPages);
        TextView tvSize = findViewById(R.id.tvSize);
        TextView tvDescription = findViewById(R.id.tvDescription);

        btnReadOnline = findViewById(R.id.btnReadOnline);
        btnDownload = findViewById(R.id.btnDownload);

        currentBook = (Book) getIntent().getSerializableExtra("book");

        if (currentBook == null) {
            Toast.makeText(this, "No resource was selected.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvTitle.setText(currentBook.getTitle());
        tvAuthor.setText(String.format("by %s", currentBook.getAuthor()));
        tvCategory.setText(currentBook.getCategory().toUpperCase(Locale.ROOT));
        tvYear.setText(currentBook.getPublicationYear());
        tvPages.setText(currentBook.getPages());
        tvSize.setText(formatFileSize(currentBook.getPdfFileSize()));
        tvDescription.setText(currentBook.getDescription());

        CoverImageLoader.loadCover(ivCover, currentBook);
        btnDownload.setText("Download");
        isBookmarked = BookRepository.getInstance(this).isBookmarked(currentBook.getId());

        btnBack.setOnClickListener(v -> finish());

        boolean hasPdf = currentBook.hasPdf();
        btnReadOnline.setEnabled(hasPdf);
        btnDownload.setEnabled(hasPdf);

        if (!hasPdf) {
            btnReadOnline.setText("PDF Unavailable");
        }

        btnBookmark.setOnClickListener(v -> {
            if (currentBook == null) return;
            isBookmarked = !isBookmarked;
            BookRepository.getInstance(this).setBookmarked(currentBook.getId(), isBookmarked);
            Toast.makeText(this, isBookmarked ? "Book saved to My Library!" : "Removed from saved books", Toast.LENGTH_SHORT).show();
        });

        btnReadOnline.setOnClickListener(v -> checkAndOpenPdfInReader());

        btnDownload.setOnClickListener(v -> confirmAndDownloadPdf());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentBook != null && currentBook.hasPdf()) {
            int lastPage = BookActivityHistory.getLastReadPage(this, currentBook.getId());
            if (lastPage > 0) {
                btnReadOnline.setText(String.format(Locale.getDefault(), "Resume Reading (Page %d)", lastPage + 1));
            } else {
                btnReadOnline.setText("Read online");
            }
        }
    }

    private void checkAndOpenPdfInReader() {
        if (currentBook == null) return;
        String permission = currentBook.getAccessPermission() == null
                ? "DOWNLOADABLE" : currentBook.getAccessPermission().toUpperCase(Locale.ROOT);

        if ("DOWNLOAD_ONLY".equalsIgnoreCase(permission)) {
            new AlertDialog.Builder(this)
                    .setTitle("📥 Download Only Resource Policy")
                    .setMessage("This textbook is policy-marked as DOWNLOAD ONLY by the library.\n\nPlease download the PDF file to view it on your device.")
                    .setPositiveButton("Download PDF Now", (dialog, which) -> confirmAndDownloadPdf())
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        if ("RESTRICTED".equalsIgnoreCase(permission) && !BookRepository.getInstance(this).isAdmin()) {
            new AlertDialog.Builder(this)
                    .setTitle("🔒 Restricted Access")
                    .setMessage("This resource is policy-marked as RESTRICTED by RP Huye Library.\n\nLibrarian permission or special student authorization is required.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        openPdfInReader();
    }

    private void confirmAndDownloadPdf() {
        if (currentBook == null) return;
        String permission = currentBook.getAccessPermission() == null
                ? "DOWNLOADABLE" : currentBook.getAccessPermission().toUpperCase(Locale.ROOT);

        if ("READ_ONLY".equalsIgnoreCase(permission)) {
            new AlertDialog.Builder(this)
                    .setTitle("📄 Read Only Resource Policy")
                    .setMessage("This textbook is policy-marked as READ ONLY by the library.\n\nYou can read it online within the app, but downloading the PDF file to your local device is restricted.")
                    .setPositiveButton("Read Online Now", (dialog, which) -> openPdfInReader())
                    .setNegativeButton("Close", null)
                    .show();
            return;
        }

        if ("RESTRICTED".equalsIgnoreCase(permission) && !BookRepository.getInstance(this).isAdmin()) {
            new AlertDialog.Builder(this)
                    .setTitle("🔒 Restricted Access")
                    .setMessage("This resource is policy-marked as RESTRICTED by RP Huye Library.\n\nLibrarian permission or special student authorization is required to download this document.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        String fileSize = formatFileSize(currentBook.getPdfFileSize());
        if (fileSize.isEmpty()) fileSize = "Standard PDF";

        new AlertDialog.Builder(this)
                .setTitle("📥 Download Book PDF")
                .setMessage("Resource: " + currentBook.getTitle() + "\n" +
                        "Access Policy: " + permission + "\n" +
                        "File Size: " + fileSize + "\n\n" +
                        "Do you want to download this PDF file to your device's Downloads folder?")
                .setPositiveButton("Download PDF", (dialog, which) -> downloadPdf())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openPdfInReader() {
        btnReadOnline.setEnabled(false);
        Toast.makeText(this, "Loading PDF…", Toast.LENGTH_SHORT).show();
        pdfExecutor.execute(() -> {
            File temporary = null;
            try {
                retrofit2.Response<okhttp3.ResponseBody> response = RetrofitClient.getInstance()
                        .getFileApiService().getBookPdf(currentBook.getId(), "inline").execute();
                if (!response.isSuccessful() || response.body() == null) {
                    if (response.body() != null) response.body().close();
                    throw new IllegalStateException("Unable to open PDF (HTTP " + response.code() + ").");
                }
                try (okhttp3.ResponseBody body = response.body()) {
                    File directory = new File(getCacheDir(), "pdfs");
                    if (!directory.exists() && !directory.mkdirs()) {
                        throw new IllegalStateException("Unable to prepare PDF reader storage.");
                    }
                    temporary = File.createTempFile("book-", ".pdf", directory);
                    try (InputStream input = body.byteStream();
                         FileOutputStream output = new FileOutputStream(temporary)) {
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = input.read(buffer)) != -1) {
                            output.write(buffer, 0, count);
                        }
                    }
                    if (temporary.length() < 5) {
                        throw new IllegalStateException("The server returned an invalid PDF.");
                    }
                    try (java.io.RandomAccessFile file = new java.io.RandomAccessFile(temporary, "r")) {
                        byte[] signature = new byte[5];
                        file.readFully(signature);
                        if (!"%PDF-".equals(new String(signature, java.nio.charset.StandardCharsets.US_ASCII))) {
                            throw new IllegalStateException("The server returned an invalid PDF.");
                        }
                    }
                }

                File completedFile = temporary;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnReadOnline.setEnabled(true);
                    android.content.Intent intent = new android.content.Intent(this, PdfReaderActivity.class);
                    intent.putExtra("pdfPath", completedFile.getAbsolutePath());
                    intent.putExtra("bookTitle", currentBook.getTitle());
                    intent.putExtra("bookId", currentBook.getId());
                    BookActivityHistory.recordRead(this, currentBook.getId());
                    startActivity(intent);
                });
            } catch (Exception error) {
                if (temporary != null && temporary.exists()) temporary.delete();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnReadOnline.setEnabled(currentBook.hasPdf());
                    String message = error.getMessage() == null ? "Unable to open this PDF." : error.getMessage();
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void downloadPdf() {
        String token = BookRepository.getInstance(this).getAuthToken();
        if (token == null || token.isEmpty()) {
            Toast.makeText(this, "Please sign in again to download this PDF.", Toast.LENGTH_LONG).show();
            return;
        }
        String filename = currentBook.getId() + "-" + currentBook.getTitle()
                .replaceAll("[^A-Za-z0-9._-]+", "_");
        if (!filename.toLowerCase(Locale.ROOT).endsWith(".pdf")) filename += ".pdf";
        Uri uri = Uri.parse(ApiEndpoint.getBaseUrl(this) + "books/" + currentBook.getId() + "/pdf?mode=download");
        DownloadManager.Request request = new DownloadManager.Request(uri)
                .setTitle(currentBook.getTitle())
                .setDescription("Downloading PDF from E-Library")
                .setMimeType("application/pdf")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                .addRequestHeader("Authorization", "Bearer " + token);
        DownloadManager manager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) {
            Toast.makeText(this, "Download service is unavailable on this device.", Toast.LENGTH_LONG).show();
            return;
        }
        long downloadId = manager.enqueue(request);
        BookActivityHistory.recordDownload(this, downloadId, currentBook.getId());
        Toast.makeText(this, "PDF download started. Check your Downloads folder.", Toast.LENGTH_LONG).show();
    }

    private String formatFileSize(String value) {
        if (value == null || value.isEmpty()) return "";
        try {
            long bytes = Long.parseLong(value);
            return bytes >= 1024L * 1024L
                    ? String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
                    : String.format(Locale.getDefault(), "%d KB", bytes / 1024L);
        } catch (NumberFormatException ignored) {
            return value;
        }
    }

    @Override
    protected void onDestroy() {
        pdfExecutor.shutdownNow();
        super.onDestroy();
    }
}