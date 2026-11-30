package rw.rp.huye.elibrary.activities;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.text.TextUtils;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.repository.BookActivityHistory;

public class PdfReaderActivity extends AppCompatActivity {

    private final ExecutorService renderExecutor = Executors.newSingleThreadExecutor();
    private ImageView ivPdfPage;
    private TextView tvPageProgress;
    private TextView btnPrevPage;
    private TextView btnNextPage;
    private ParcelFileDescriptor fileDescriptor;
    private PdfRenderer renderer;
    private Bitmap displayedBitmap;
    private String pdfPath;
    private String bookId;
    private int currentPage = 0;
    private int totalPages = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf_reader);

        ImageButton btnBack = findViewById(R.id.btnBack);
        ImageButton btnBookmark = findViewById(R.id.btnBookmark);
        TextView tvHeaderBookTitle = findViewById(R.id.tvHeaderBookTitle);
        tvPageProgress = findViewById(R.id.tvPageProgress);
        btnPrevPage = findViewById(R.id.btnPrevPage);
        btnNextPage = findViewById(R.id.btnNextPage);
        ivPdfPage = findViewById(R.id.ivPdfPage);

        bookId = getIntent().getStringExtra("bookId");
        tvHeaderBookTitle.setText(getIntent().getStringExtra("bookTitle"));
        btnPrevPage.setEnabled(false);
        btnNextPage.setEnabled(false);

        btnBack.setOnClickListener(v -> finishAndSaveProgress());
        btnBookmark.setOnClickListener(v -> Toast.makeText(this,
                String.format(Locale.getDefault(), "Page %d bookmarked!", currentPage + 1),
                Toast.LENGTH_SHORT).show());
        btnPrevPage.setOnClickListener(v -> changePage(-1));
        btnNextPage.setOnClickListener(v -> changePage(1));

        String path = getIntent().getStringExtra("pdfPath");
        if (path == null || !new File(path).isFile()) {
            Toast.makeText(this, "The cached PDF is unavailable.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        pdfPath = path;
        openDocument(path);
    }

    private void openDocument(String path) {
        renderExecutor.execute(() -> {
            try {
                fileDescriptor = ParcelFileDescriptor.open(new File(path), ParcelFileDescriptor.MODE_READ_ONLY);
                renderer = new PdfRenderer(fileDescriptor);
                totalPages = renderer.getPageCount();
                if (totalPages == 0) throw new IOException("This PDF has no pages.");

                int savedPage = 0;
                if (!TextUtils.isEmpty(bookId)) {
                    savedPage = BookActivityHistory.getLastReadPage(this, bookId);
                    if (savedPage < 0 || savedPage >= totalPages) savedPage = 0;
                }
                currentPage = savedPage;

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    btnPrevPage.setEnabled(currentPage > 0);
                    btnNextPage.setEnabled(currentPage < totalPages - 1);
                    updatePageProgress();
                    renderPage();
                    if (currentPage > 0) {
                        Toast.makeText(this, String.format(Locale.getDefault(),
                                "Resumed reading at Page %d", currentPage + 1), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (IOException | RuntimeException error) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Unable to open this PDF.", Toast.LENGTH_LONG).show();
                    finish();
                });
            }
        });
    }

    private void changePage(int difference) {
        int nextPage = currentPage + difference;
        if (nextPage < 0 || nextPage >= totalPages) return;
        currentPage = nextPage;
        updatePageProgress();
        btnPrevPage.setEnabled(currentPage > 0);
        btnNextPage.setEnabled(currentPage < totalPages - 1);
        renderPage();
        saveCurrentProgress();
    }

    private void saveCurrentProgress() {
        if (!TextUtils.isEmpty(bookId) && totalPages > 0) {
            BookActivityHistory.savePageProgress(this, bookId, currentPage, totalPages);
        }
    }

    private void finishAndSaveProgress() {
        saveCurrentProgress();
        Toast.makeText(this, String.format(Locale.getDefault(),
                "Reading progress saved at Page %d of %d", currentPage + 1, totalPages), Toast.LENGTH_SHORT).show();
        finish();
    }

    private void renderPage() {
        if (renderer == null || currentPage < 0 || currentPage >= totalPages) return;
        int requestedPage = currentPage;
        int targetWidth = Math.max(1000, Math.min(1800, ivPdfPage.getWidth()));
        renderExecutor.execute(() -> {
            Bitmap bitmap;
            try (PdfRenderer.Page page = renderer.openPage(requestedPage)) {
                int width = targetWidth;
                int height = Math.max(1, (int) (width * (page.getHeight() / (float) page.getWidth())));
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                bitmap.eraseColor(Color.WHITE);
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            } catch (RuntimeException error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "Unable to render this PDF page.", Toast.LENGTH_LONG).show();
                    }
                });
                return;
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    bitmap.recycle();
                    return;
                }
                Bitmap previous = displayedBitmap;
                displayedBitmap = bitmap;
                ivPdfPage.setImageBitmap(bitmap);
                if (previous != null && !previous.isRecycled()) previous.recycle();
            });
        });
    }

    private void updatePageProgress() {
        tvPageProgress.setText(String.format(Locale.getDefault(), "Page %d of %d", currentPage + 1, totalPages));
    }

    @Override
    protected void onDestroy() {
        saveCurrentProgress();
        renderExecutor.execute(() -> {
            if (renderer != null) {
                renderer.close();
                renderer = null;
            }
            if (fileDescriptor != null) {
                try {
                    fileDescriptor.close();
                } catch (IOException ignored) {
                }
                fileDescriptor = null;
            }
            if (pdfPath != null) new File(pdfPath).delete();
        });
        renderExecutor.shutdown();
        super.onDestroy();
    }
}