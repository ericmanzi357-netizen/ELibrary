package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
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
import java.util.Calendar;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.BookRequest;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.CategoryResponse;
import rw.rp.huye.elibrary.api.PdfUploadUtils;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.repository.BookRepository;

public class SubmitDocumentActivity extends AppCompatActivity {

    private Spinner spinnerDocType;
    private EditText etDocTitle;
    private Spinner spinnerCategory;
    private EditText etDocDescription;
    private TextView btnSelectPdf;

    private Uri selectedPdfUri = null;
    private ActivityResultLauncher<Intent> pdfPickerLauncher;
    private AppCompatButton btnSubmit;
    private final List<String> categories = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_submit_document);

        ImageButton btnBack = findViewById(R.id.btnBack);
        spinnerDocType = findViewById(R.id.spinnerDocType);
        etDocTitle = findViewById(R.id.etDocTitle);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        etDocDescription = findViewById(R.id.etDocDescription);
        btnSelectPdf = findViewById(R.id.btnSelectPdf);
        btnSubmit = findViewById(R.id.btnSubmitForApproval);
        btnSubmit.setEnabled(false);

        BookRepository repo = BookRepository.getInstance(this);
        String role = repo.getUserRole();
        String year = repo.getAcademicYear();

        String[] docTypes;
        if ("ROLE_STAFF".equalsIgnoreCase(role)) {
            docTypes = new String[]{"TEXTBOOK", "LECTURE_NOTE"};
        } else if ("ROLE_STUDENT".equalsIgnoreCase(role)) {
            if ("Y3".equalsIgnoreCase(year)) {
                docTypes = new String[]{"FINAL_YEAR_PROJECT"};
            } else if ("Y4".equalsIgnoreCase(year)) {
                docTypes = new String[]{"CAPSTONE_PROJECT"};
            } else {
                Toast.makeText(this, "Document submission is restricted to Y3 (Final Year Project), Y4 (Capstone Project), and Academic Staff (Textbook & Lecture Notes).", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
        } else if ("ROLE_LIBRARIAN".equalsIgnoreCase(role)) {
            docTypes = new String[]{"TEXTBOOK", "LECTURE_NOTE", "FINAL_YEAR_PROJECT", "CAPSTONE_PROJECT"};
        } else {
            Toast.makeText(this, "Document submission is restricted to eligible accounts.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        ArrayAdapter<String> docAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, docTypes);
        spinnerDocType.setAdapter(docAdapter);

        pdfPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        selectedPdfUri = result.getData().getData();
                        rememberPdfPermission(result.getData());
                        btnSelectPdf.setText("📄 PDF Selected for Upload");
                        Toast.makeText(this, "Document PDF attached!", Toast.LENGTH_SHORT).show();
                    }
                }
        );

        btnBack.setOnClickListener(v -> finish());
        loadCategories();

        btnSelectPdf.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("application/pdf");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            pdfPickerLauncher.launch(intent);
        });

        btnSubmit.setOnClickListener(v -> attemptSubmitDocument());
    }

    private void attemptSubmitDocument() {
        String title = etDocTitle.getText().toString().trim();
        String docType = spinnerDocType.getSelectedItem().toString();
        if (spinnerCategory.getSelectedItem() == null) {
            Toast.makeText(this, "No library categories are available.", Toast.LENGTH_LONG).show();
            return;
        }
        String category = spinnerCategory.getSelectedItem().toString();
        String description = etDocDescription.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            etDocTitle.setError("Document title is required");
            etDocTitle.requestFocus();
            return;
        }

        String role = BookRepository.getInstance(this).getUserRole();
        if (!"ROLE_STUDENT".equalsIgnoreCase(role) && !"ROLE_STAFF".equalsIgnoreCase(role)) {
            Toast.makeText(this, "Only student and staff accounts may submit documents.", Toast.LENGTH_LONG).show();
            return;
        }
        if (selectedPdfUri == null) {
            Toast.makeText(this, "Select a PDF before submitting.", Toast.LENGTH_LONG).show();
            return;
        }
        String author = BookRepository.getInstance(this).getLoggedInUserName();
        String year = String.valueOf(Calendar.getInstance().get(Calendar.YEAR));
        BookRequest request = new BookRequest(title, author, category, year, null, null,
                description, "DOWNLOADABLE", "ALL", docType, "PENDING_APPROVAL");
        String submitLabel = btnSubmit.getText().toString();
        try {
            String filename = selectedPdfUri.getLastPathSegment();
            if (TextUtils.isEmpty(filename)) filename = "submission.pdf";
            btnSubmit.setEnabled(false);
            btnSubmit.setText("Uploading PDF…");
            RetrofitClient.getInstance().getFileApiService()
                    .submitDocument(PdfUploadUtils.metadata(request),
                            PdfUploadUtils.pdfPart(getContentResolver(), selectedPdfUri, filename))
                    .enqueue(new retrofit2.Callback<BookResponse>() {
                        @Override
                        public void onResponse(retrofit2.Call<BookResponse> call,
                                               retrofit2.Response<BookResponse> response) {
                            btnSubmit.setEnabled(true);
                            btnSubmit.setText(submitLabel);
                            if (!response.isSuccessful() || response.body() == null) {
                                Toast.makeText(SubmitDocumentActivity.this,
                                        "Submission failed (HTTP " + response.code() + ").", Toast.LENGTH_LONG).show();
                                return;
                            }
                            Toast.makeText(SubmitDocumentActivity.this,
                                    "Document submitted for librarian approval.", Toast.LENGTH_LONG).show();
                            finish();
                        }

                        @Override
                        public void onFailure(retrofit2.Call<BookResponse> call, Throwable error) {
                            btnSubmit.setEnabled(true);
                            btnSubmit.setText(submitLabel);
                            String message = error.getMessage() == null
                                    ? "Unable to connect to the library service." : error.getMessage();
                            Toast.makeText(SubmitDocumentActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
        } catch (Exception error) {
            btnSubmit.setEnabled(true);
            btnSubmit.setText(submitLabel);
            String message = error.getMessage() == null ? "Unable to read the selected PDF." : error.getMessage();
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        }
    }

    private void loadCategories() {
        RetrofitClient.getInstance().getApiService().getCategories()
                .enqueue(new retrofit2.Callback<List<CategoryResponse>>() {
                    @Override
                    public void onResponse(retrofit2.Call<List<CategoryResponse>> call,
                                           retrofit2.Response<List<CategoryResponse>> response) {
                        if (!response.isSuccessful() || response.body() == null) {
                            Toast.makeText(SubmitDocumentActivity.this,
                                    "Unable to load categories (HTTP " + response.code() + ").", Toast.LENGTH_LONG).show();
                            return;
                        }
                        categories.clear();
                        for (CategoryResponse category : response.body()) {
                            if (category != null && !TextUtils.isEmpty(category.getName())) {
                                categories.add(category.getName());
                            }
                        }
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(SubmitDocumentActivity.this,
                                android.R.layout.simple_spinner_item, categories);
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                        spinnerCategory.setAdapter(adapter);
                        btnSubmit.setEnabled(!categories.isEmpty());
                        if (categories.isEmpty()) {
                            Toast.makeText(SubmitDocumentActivity.this,
                                    "No library categories are available.", Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure(retrofit2.Call<List<CategoryResponse>> call, Throwable error) {
                        Toast.makeText(SubmitDocumentActivity.this,
                                error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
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