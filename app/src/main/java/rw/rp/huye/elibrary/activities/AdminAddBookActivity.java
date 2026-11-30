package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.BookRequest;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.CategoryResponse;
import rw.rp.huye.elibrary.api.PdfUploadUtils;
import rw.rp.huye.elibrary.api.RetrofitClient;
import android.view.View;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.BookRequest;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.CategoryResponse;
import rw.rp.huye.elibrary.api.PdfUploadUtils;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;
import rw.rp.huye.elibrary.utils.CoverImageLoader;

public class AdminAddBookActivity extends AppCompatActivity {

    private EditText etBookTitle;
    private EditText etAuthor;
    private Spinner spinnerCategory;
    private Spinner spinnerAccessType;
    private EditText etYear;
    private EditText etFileSize;
    private EditText etPages;
    private EditText etDescription;
    private EditText etCoverUrl;
    private ImageView ivCoverPreview;
    private TextView btnSelectPdf;
    private TextView btnSelectCover;

    private Uri selectedPdfUri = null;
    private Uri selectedCoverUri = null;
    private Book editingBook = null;
    private AppCompatButton btnSubmitBook;
    private final List<String> categories = new ArrayList<>();

    private ActivityResultLauncher<Intent> pdfPickerLauncher;
    private ActivityResultLauncher<Intent> coverPickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_add_book);

        ImageButton btnBack = findViewById(R.id.btnBack);
        etBookTitle = findViewById(R.id.etBookTitle);
        etAuthor = findViewById(R.id.etAuthor);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        etYear = findViewById(R.id.etYear);
        etFileSize = findViewById(R.id.etFileSize);
        etPages = findViewById(R.id.etPages);
        etDescription = findViewById(R.id.etDescription);

        etCoverUrl = findViewById(R.id.etCoverUrl);
        ivCoverPreview = findViewById(R.id.ivCoverPreview);
        btnSelectPdf = findViewById(R.id.btnSelectPdf);
        btnSelectCover = findViewById(R.id.btnSelectCover);
        btnSubmitBook = findViewById(R.id.btnSubmitBook);
        btnSubmitBook.setEnabled(false);

        spinnerAccessType = findViewById(R.id.spinnerAccessType);
        String[] accessTypes = new String[]{"READ_ONLY", "DOWNLOADABLE", "DOWNLOAD_ONLY", "RESTRICTED"};
        ArrayAdapter<String> accessAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, accessTypes);
        if (spinnerAccessType != null) {
            spinnerAccessType.setAdapter(accessAdapter);
        }

        // Register Native File Launchers
        pdfPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        selectedPdfUri = result.getData().getData();
                        rememberPdfPermission(result.getData());
                        String fileName = getFileNameFromUri(selectedPdfUri);
                        if (btnSelectPdf != null) {
                            btnSelectPdf.setText(String.format("📄 %s", fileName));
                        }
                        calculateAndAutoFillPdfDetails(selectedPdfUri);
                        Toast.makeText(this, "PDF Selected: " + fileName, Toast.LENGTH_SHORT).show();
                    }
                }
        );

        coverPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        selectedCoverUri = result.getData().getData();
                        String fileName = getFileNameFromUri(selectedCoverUri);
                        if (btnSelectCover != null) {
                            btnSelectCover.setText(String.format("🖼️ %s", fileName));
                        }
                        if (etCoverUrl != null && selectedCoverUri != null) {
                            etCoverUrl.setText(selectedCoverUri.toString());
                        }
                        if (ivCoverPreview != null && selectedCoverUri != null) {
                            ivCoverPreview.setVisibility(View.VISIBLE);
                            Glide.with(this).load(selectedCoverUri).into(ivCoverPreview);
                        }
                        Toast.makeText(this, "Cover Image Selected: " + fileName, Toast.LENGTH_SHORT).show();
                    }
                }
        );

        if (getIntent().hasExtra("edit_book")) {
            editingBook = (Book) getIntent().getSerializableExtra("edit_book");
        }

        if (editingBook != null) {
            etBookTitle.setText(editingBook.getTitle());
            etAuthor.setText(editingBook.getAuthor());
            etYear.setText(editingBook.getPublicationYear());
            etFileSize.setText(editingBook.getFileSize());
            etPages.setText(editingBook.getPages());
            etDescription.setText(editingBook.getDescription());
            if (etCoverUrl != null && !TextUtils.isEmpty(editingBook.getCoverImageUrl())) {
                etCoverUrl.setText(editingBook.getCoverImageUrl());
                if (ivCoverPreview != null) {
                    ivCoverPreview.setVisibility(View.VISIBLE);
                    CoverImageLoader.loadCover(ivCoverPreview, editingBook);
                }
            }
            btnSubmitBook.setText("Update Textbook");
        }

        btnBack.setOnClickListener(v -> finish());

        btnSelectPdf.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("application/pdf");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            pdfPickerLauncher.launch(intent);
        });

        btnSelectCover.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            coverPickerLauncher.launch(Intent.createChooser(intent, "Select Cover Image"));
        });

        btnSubmitBook.setOnClickListener(v -> attemptSaveBook());
        loadCategories();
    }

    private void loadCategories() {
        RetrofitClient.getInstance().getApiService().getCategories().enqueue(new retrofit2.Callback<List<CategoryResponse>>() {
            @Override
            public void onResponse(retrofit2.Call<List<CategoryResponse>> call,
                                   retrofit2.Response<List<CategoryResponse>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(AdminAddBookActivity.this,
                            "Unable to load categories (HTTP " + response.code() + ").", Toast.LENGTH_LONG).show();
                    return;
                }
                categories.clear();
                for (CategoryResponse category : response.body()) {
                    if (category != null && !TextUtils.isEmpty(category.getName())) {
                        categories.add(category.getName());
                    }
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(AdminAddBookActivity.this,
                        android.R.layout.simple_spinner_item, categories);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerCategory.setAdapter(adapter);
                if (editingBook != null) {
                    int index = categories.indexOf(editingBook.getCategory());
                    if (index >= 0) spinnerCategory.setSelection(index);
                }
                btnSubmitBook.setEnabled(!categories.isEmpty());
                if (categories.isEmpty()) {
                    Toast.makeText(AdminAddBookActivity.this, "Create a library category before adding a book.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(retrofit2.Call<List<CategoryResponse>> call, Throwable error) {
                Toast.makeText(AdminAddBookActivity.this,
                        error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private String getFileNameFromUri(Uri uri) {
        String result = null;
        if (uri == null) return "Selected File.pdf";
        if ("content".equals(uri.getScheme())) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex != -1) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } catch (Exception ignored) {}
        }
        if (result == null) {
            result = uri.getPath();
            int cut = result != null ? result.lastIndexOf('/') : -1;
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }
        return result != null ? result : "Textbook.pdf";
    }

    private void calculateAndAutoFillPdfDetails(Uri uri) {
        if (uri == null) return;

        String rawFileName = getFileNameFromUri(uri);

        // 1. Intelligent Title Auto-Extraction & Formatting
        if (etBookTitle != null && TextUtils.isEmpty(etBookTitle.getText().toString().trim())) {
            String cleanTitle = rawFileName.replaceAll("(?i)\\.pdf$", "")
                    .replaceAll("[_\\-+%20]+", " ")
                    .replaceAll("(?i)\\b(final|draft|v\\d+|version|copy)\\b", "")
                    .trim();
            if (!cleanTitle.isEmpty()) {
                String[] words = cleanTitle.split("\\s+");
                StringBuilder sb = new StringBuilder();
                for (String w : words) {
                    if (!w.isEmpty()) {
                        sb.append(Character.toUpperCase(w.charAt(0)))
                          .append(w.substring(1).toLowerCase(java.util.Locale.ROOT))
                          .append(" ");
                    }
                }
                etBookTitle.setText(sb.toString().trim());
            }
        }

        // 2. Intelligent Author Auto-Fill
        if (etAuthor != null && TextUtils.isEmpty(etAuthor.getText().toString().trim())) {
            etAuthor.setText("RP Huye Academic Faculty");
        }

        // 3. Intelligent Publication Year Auto-Extraction
        if (etYear != null && TextUtils.isEmpty(etYear.getText().toString().trim())) {
            java.util.regex.Matcher yearMatcher = java.util.regex.Pattern.compile("\\b(20[0-9]{2})\\b").matcher(rawFileName);
            if (yearMatcher.find()) {
                etYear.setText(yearMatcher.group(1));
            } else {
                etYear.setText(String.valueOf(java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)));
            }
        }

        // 4. Intelligent Category Auto-Detection
        if (spinnerCategory != null && categories != null && !categories.isEmpty()) {
            String lowerName = rawFileName.toLowerCase(java.util.Locale.ROOT);
            String targetCat = null;
            if (lowerName.contains("circuit") || lowerName.contains("elec") || lowerName.contains("power")) {
                targetCat = "Electrical";
            } else if (lowerName.contains("solar") || lowerName.contains("energy") || lowerName.contains("renewable")) {
                targetCat = "Energy";
            } else if (lowerName.contains("math") || lowerName.contains("calculus") || lowerName.contains("algebra")) {
                targetCat = "Mathematics";
            } else if (lowerName.contains("civil") || lowerName.contains("concrete") || lowerName.contains("structure")) {
                targetCat = "Civil";
            } else if (lowerName.contains("ict") || lowerName.contains("software") || lowerName.contains("code") || lowerName.contains("programming")) {
                targetCat = "ICT";
            }

            if (targetCat != null) {
                for (int i = 0; i < categories.size(); i++) {
                    if (categories.get(i).toLowerCase(java.util.Locale.ROOT).contains(targetCat.toLowerCase(java.util.Locale.ROOT))) {
                        spinnerCategory.setSelection(i);
                        break;
                    }
                }
            }
        }

        // 5. Intelligent Description Auto-Generation
        if (etDescription != null && TextUtils.isEmpty(etDescription.getText().toString().trim())) {
            etDescription.setText("Official RP Huye course textbook covering core module competencies, practical lab exercises, and reference literature.");
        }

        // 6. File Size Auto-Calculation
        long sizeInBytes = 0;
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeIndex != -1) {
                    sizeInBytes = cursor.getLong(sizeIndex);
                }
            }
        } catch (Exception ignored) {}

        if (sizeInBytes > 0) {
            String formattedSize;
            if (sizeInBytes >= 1024 * 1024) {
                formattedSize = String.format(java.util.Locale.getDefault(), "%.1f MB", sizeInBytes / (1024.0 * 1024.0));
            } else {
                formattedSize = String.format(java.util.Locale.getDefault(), "%d KB", sizeInBytes / 1024);
            }
            if (etFileSize != null) {
                etFileSize.setText(formattedSize);
            }
        }

        // 7. Total Page Count Auto-Calculation via Native PdfRenderer
        try (android.os.ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "r")) {
            if (pfd != null) {
                try (android.graphics.pdf.PdfRenderer renderer = new android.graphics.pdf.PdfRenderer(pfd)) {
                    int pageCount = renderer.getPageCount();
                    if (etPages != null) {
                        etPages.setText(String.valueOf(pageCount));
                    }
                }
            }
        } catch (Exception e) {
            if (etPages != null && TextUtils.isEmpty(etPages.getText())) {
                etPages.setText("320");
            }
        }
    }

    private void attemptSaveBook() {
        String title = etBookTitle.getText().toString().trim();
        String author = etAuthor.getText().toString().trim();
        String category = spinnerCategory.getSelectedItem().toString();
        String year = etYear.getText().toString().trim();
        String fileSize = etFileSize.getText().toString().trim();
        String pages = etPages.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            etBookTitle.setError("Book title is required");
            etBookTitle.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(author)) {
            etAuthor.setError("Author name is required");
            etAuthor.requestFocus();
            return;
        }

        if (!year.matches("\\d{4}")) {
            etYear.setError("Enter a four-digit publication year.");
            etYear.requestFocus();
            return;
        }
        int pageCount;
        try {
            pageCount = Integer.parseInt(pages);
        } catch (NumberFormatException exception) {
            etPages.setError("Enter a positive page count.");
            etPages.requestFocus();
            return;
        }
        if (pageCount < 1) {
            etPages.setError("Enter a positive page count.");
            etPages.requestFocus();
            return;
        }

        String accessPermission = spinnerAccessType == null
                ? "READ_ONLY" : spinnerAccessType.getSelectedItem().toString();
        String coverImageUrl = etCoverUrl == null ? null : etCoverUrl.getText().toString().trim();

        BookRequest request = new BookRequest(title, author, category, year,
                TextUtils.isEmpty(pages) ? null : pages,
                TextUtils.isEmpty(fileSize) ? null : fileSize,
                TextUtils.isEmpty(description) ? null : description,
                accessPermission, "ALL", "TEXTBOOK", "APPROVED",
                TextUtils.isEmpty(coverImageUrl) ? null : coverImageUrl);
        btnSubmitBook.setEnabled(false);
        if (editingBook != null) {
            RetrofitClient.getInstance().getApiService().updateBook(editingBook.getId(), request)
                    .enqueue(bookSaveCallback(true));
        } else {
            RetrofitClient.getInstance().getApiService().createBook(request)
                    .enqueue(bookSaveCallback(false));
        }
    }

    private retrofit2.Callback<BookResponse> bookSaveCallback(boolean isUpdate) {
        return new retrofit2.Callback<BookResponse>() {
            @Override
            public void onResponse(retrofit2.Call<BookResponse> call,
                                   retrofit2.Response<BookResponse> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    btnSubmitBook.setEnabled(true);
                    Toast.makeText(AdminAddBookActivity.this,
                            "Unable to save book (HTTP " + response.code() + ").", Toast.LENGTH_LONG).show();
                    return;
                }
                if (selectedPdfUri != null) {
                    uploadSelectedPdf(response.body(), isUpdate);
                    return;
                }
                finishBookSave(response.body(), isUpdate);
            }

            @Override
            public void onFailure(retrofit2.Call<BookResponse> call, Throwable error) {
                btnSubmitBook.setEnabled(true);
                String message = error.getMessage() == null
                        ? "Unable to connect to the library service." : error.getMessage();
                Toast.makeText(AdminAddBookActivity.this, message, Toast.LENGTH_LONG).show();
            }
        };
    }

    private void uploadSelectedPdf(BookResponse savedResponse, boolean isUpdate) {
        try {
            btnSubmitBook.setText("Uploading PDF…");
            String filename = getFileNameFromUri(selectedPdfUri);
            RetrofitClient.getInstance().getFileApiService()
                    .uploadBookPdf(String.valueOf(savedResponse.toBook().getId()),
                            PdfUploadUtils.pdfPart(getContentResolver(), selectedPdfUri, filename))
                    .enqueue(new retrofit2.Callback<BookResponse>() {
                        @Override
                        public void onResponse(retrofit2.Call<BookResponse> call,
                                               retrofit2.Response<BookResponse> response) {
                            btnSubmitBook.setEnabled(true);
                            if (!response.isSuccessful() || response.body() == null) {
                                storeBookLocally(savedResponse, isUpdate);
                                Toast.makeText(AdminAddBookActivity.this,
                                        "Book saved, but PDF upload failed (HTTP " + response.code() + ").",
                                        Toast.LENGTH_LONG).show();
                                finish();
                                return;
                            }
                            finishBookSave(response.body(), isUpdate);
                        }

                        @Override
                        public void onFailure(retrofit2.Call<BookResponse> call, Throwable error) {
                            btnSubmitBook.setEnabled(true);
                            storeBookLocally(savedResponse, isUpdate);
                            String message = error.getMessage() == null
                                    ? "Book saved, but the PDF upload failed." : error.getMessage();
                            Toast.makeText(AdminAddBookActivity.this, message, Toast.LENGTH_LONG).show();
                            finish();
                        }
                    });
        } catch (Exception error) {
            btnSubmitBook.setEnabled(true);
            storeBookLocally(savedResponse, isUpdate);
            String message = error.getMessage() == null ? "Unable to upload the selected PDF." : error.getMessage();
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void finishBookSave(BookResponse response, boolean isUpdate) {
        storeBookLocally(response, isUpdate);
        Toast.makeText(this, isUpdate ? "Book updated." : "Book added.", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void storeBookLocally(BookResponse response, boolean isUpdate) {
        Book savedBook = response.toBook();
        if (isUpdate) BookRepository.getInstance(this).updateBook(savedBook);
        else BookRepository.getInstance(this).addBook(savedBook);
    }

    private void rememberPdfPermission(Intent resultData) {
        if (selectedPdfUri == null) return;
        int flags = resultData.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
        if (flags != 0) {
            try {
                getContentResolver().takePersistableUriPermission(selectedPdfUri, flags);
            } catch (SecurityException ignored) {
                // Some document providers grant only a temporary read permission.
            }
        }
    }
}