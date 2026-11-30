package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.adapters.AdminBookAdapter;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;
import rw.rp.huye.elibrary.utils.SearchEngine;

public class AdminBookManagementActivity extends AppCompatActivity {

    private AdminBookAdapter adapter;
    private List<Book> allBooks;
    private AutoCompleteTextView etSearchBook;
    private TextView tvBookCountHeader;
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_book_management);

        ImageButton btnBack = findViewById(R.id.btnBack);
        AppCompatButton btnAddNewBook = findViewById(R.id.btnAddNewBook);
        etSearchBook = findViewById(R.id.etSearchBook);
        tvBookCountHeader = findViewById(R.id.tvBookCountHeader);
        RecyclerView recyclerView = findViewById(R.id.recyclerViewAdminBooks);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        allBooks = BookRepository.getInstance(this).getAllBooks();
        adapter = new AdminBookAdapter(allBooks, new AdminBookAdapter.OnAdminBookActionListener() {
            @Override
            public void onEditBook(Book book) {
                Intent intent = new Intent(AdminBookManagementActivity.this, AdminAddBookActivity.class);
                intent.putExtra("edit_book", book);
                startActivity(intent);
            }

            @Override
            public void onDeleteBook(Book book) {
                confirmDeleteBook(book);
            }
        });
        recyclerView.setAdapter(adapter);

        btnBack.setOnClickListener(v -> finish());

        btnAddNewBook.setOnClickListener(v -> {
            Intent intent = new Intent(AdminBookManagementActivity.this, AdminAddBookActivity.class);
            startActivity(intent);
        });

        if (etSearchBook != null) {
            updateSuggestions();
            etSearchBook.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentQuery = s.toString();
                    applyFilter();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
            etSearchBook.setOnItemClickListener((parent, view, position, id) -> {
                currentQuery = (String) parent.getItemAtPosition(position);
                applyFilter();
            });
        }

        updateHeaderCount(allBooks.size());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshBooks();
    }

    private void updateSuggestions() {
        if (etSearchBook == null || allBooks == null) return;
        List<String> suggestions = SearchEngine.generateAutoCompleteSuggestions(allBooks);
        ArrayAdapter<String> autoAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, suggestions);
        etSearchBook.setAdapter(autoAdapter);
    }

    private void refreshBooks() {
        BookRepository.getInstance(this).refreshBooks(new BookRepository.BooksCallback() {
            @Override
            public void onSuccess(List<Book> books) {
                allBooks = books;
                updateSuggestions();
                applyFilter();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminBookManagementActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyFilter() {
        List<Book> filtered = new ArrayList<>();
        if (allBooks != null) {
            for (Book b : allBooks) {
                if (SearchEngine.matches(b, currentQuery)) {
                    filtered.add(b);
                }
            }
        }
        adapter.setBooks(filtered);
        updateHeaderCount(filtered.size());
    }

    private void updateHeaderCount(int count) {
        if (tvBookCountHeader != null) {
            tvBookCountHeader.setText(String.format(Locale.getDefault(), "Textbooks Inventory (%d Total)", count));
        }
    }

    private void confirmDeleteBook(Book book) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Textbook")
                .setMessage("Are you sure you want to permanently delete '" + book.getTitle() + "' from the RP Huye E-Library catalog?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    rw.rp.huye.elibrary.api.RetrofitClient.getInstance().getApiService()
                            .deleteBook(book.getId()).enqueue(new retrofit2.Callback<Void>() {
                                @Override
                                public void onResponse(retrofit2.Call<Void> call, retrofit2.Response<Void> response) {
                                    if (!response.isSuccessful()) {
                                        Toast.makeText(AdminBookManagementActivity.this,
                                                "Unable to delete book (HTTP " + response.code() + ").",
                                                Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                    BookRepository.getInstance(AdminBookManagementActivity.this).deleteBook(book.getId());
                                    allBooks = BookRepository.getInstance(AdminBookManagementActivity.this).getAllBooks();
                                    updateSuggestions();
                                    applyFilter();
                                    Toast.makeText(AdminBookManagementActivity.this,
                                            "Book deleted.", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onFailure(retrofit2.Call<Void> call, Throwable error) {
                                    String message = error.getMessage() == null
                                            ? "Unable to connect to the library service." : error.getMessage();
                                    Toast.makeText(AdminBookManagementActivity.this, message, Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}