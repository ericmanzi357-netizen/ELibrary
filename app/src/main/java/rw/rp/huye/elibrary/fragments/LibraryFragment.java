package rw.rp.huye.elibrary.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.activities.BookDetailsActivity;
import rw.rp.huye.elibrary.adapters.BookAdapter;
import rw.rp.huye.elibrary.adapters.SubmissionNotificationAdapter;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookActivityHistory;
import rw.rp.huye.elibrary.repository.BookRepository;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LibraryFragment extends Fragment {

    private BookAdapter adapter;
    private List<Book> savedBooks;
    private List<Book> downloadedBooks;
    private List<Book> historyBooks;

    private TextView tabSaved, tabDownloaded, tabHistory, tabSubmissions;
    private TextView emptyView;
    private RecyclerView recyclerView;
    private SubmissionNotificationAdapter submissionAdapter;
    private int submissionCount = 0;
    private int selectedTabIndex = 0;

    public LibraryFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_library, container, false);

        recyclerView = view.findViewById(R.id.recyclerViewLibrary);
        tabSaved = view.findViewById(R.id.tabSaved);
        tabDownloaded = view.findViewById(R.id.tabDownloaded);
        tabHistory = view.findViewById(R.id.tabHistory);
        tabSubmissions = view.findViewById(R.id.tabSubmissions);
        emptyView = view.findViewById(R.id.tvLibraryEmpty);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        loadData();

        adapter = new BookAdapter(savedBooks, book -> {
            Intent intent = new Intent(getContext(), BookDetailsActivity.class);
            intent.putExtra("book", book);
            startActivity(intent);
        });

        recyclerView.setAdapter(adapter);
        refreshLibrary();

        tabSaved.setOnClickListener(v -> selectTab(0));
        tabDownloaded.setOnClickListener(v -> selectTab(1));
        tabHistory.setOnClickListener(v -> selectTab(2));
        tabSubmissions.setOnClickListener(v -> selectTab(3));

        submissionAdapter = new SubmissionNotificationAdapter();
        loadSubmissions();

        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefreshLibrary = view.findViewById(R.id.swipeRefreshLibrary);
        if (swipeRefreshLibrary != null) {
            swipeRefreshLibrary.setOnRefreshListener(() -> performFullLibraryRefresh(swipeRefreshLibrary));
        }

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadData();
        selectTab(selectedTabIndex);
        refreshLibrary();
        loadSubmissions();
    }

    private void performFullLibraryRefresh(androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe) {
        if (getContext() == null) {
            if (swipe != null) swipe.setRefreshing(false);
            return;
        }
        loadData();
        selectTab(selectedTabIndex);
        loadSubmissions();
        BookRepository.getInstance(getContext()).refreshBooks(new BookRepository.BooksCallback() {
            @Override
            public void onSuccess(List<Book> books) {
                if (isAdded()) {
                    loadData();
                    selectTab(selectedTabIndex);
                }
                if (swipe != null) swipe.setRefreshing(false);
            }

            @Override
            public void onError(String message) {
                if (swipe != null) swipe.setRefreshing(false);
            }
        });
    }

    private void refreshLibrary() {
        if (getContext() == null) return;
        BookRepository.getInstance(getContext()).refreshBooks(new BookRepository.BooksCallback() {
            @Override
            public void onSuccess(List<Book> books) {
                if (!isAdded()) return;
                loadData();
                selectTab(selectedTabIndex);
            }

            @Override
            public void onError(String message) {
                if (isAdded()) {
                    android.widget.Toast.makeText(getContext(), message, android.widget.Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void selectTab(int tabIndex) {
        this.selectedTabIndex = tabIndex;
        if (getContext() == null) return;

        resetTabs();
        switch (tabIndex) {
            case 0:
                recyclerView.setAdapter(adapter);
                tabSaved.setBackgroundResource(R.drawable.bg_button_primary);
                tabSaved.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
                adapter.setBooks(savedBooks);
                updateEmptyState(savedBooks);
                break;
            case 1:
                recyclerView.setAdapter(adapter);
                tabDownloaded.setBackgroundResource(R.drawable.bg_button_primary);
                tabDownloaded.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
                adapter.setBooks(downloadedBooks);
                updateEmptyState(downloadedBooks);
                break;
            case 2:
                recyclerView.setAdapter(adapter);
                tabHistory.setBackgroundResource(R.drawable.bg_button_primary);
                tabHistory.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
                adapter.setBooks(historyBooks);
                updateEmptyState(historyBooks);
                break;
            case 3:
                tabSubmissions.setBackgroundResource(R.drawable.bg_button_primary);
                tabSubmissions.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
                recyclerView.setAdapter(submissionAdapter);
                updateSubmissionEmptyState();
                break;
        }
    }

    private void updateEmptyState(List<Book> books) {
        if (emptyView == null || books == null) return;
        emptyView.setVisibility(books.isEmpty() ? View.VISIBLE : View.GONE);
        if (books.isEmpty()) {
            emptyView.setText(selectedTabIndex == 0 ? "Books you save will appear here."
                    : selectedTabIndex == 1 ? "Completed downloads will appear here."
                    : "Books you read will appear here.");
        }
    }

    private void resetTabs() {
        if (getContext() == null) return;

        tabSaved.setBackgroundResource(R.drawable.bg_edittext);
        tabSaved.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary));

        tabDownloaded.setBackgroundResource(R.drawable.bg_edittext);
        tabDownloaded.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary));

        tabHistory.setBackgroundResource(R.drawable.bg_edittext);
        tabHistory.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary));

        tabSubmissions.setBackgroundResource(R.drawable.bg_edittext);
        tabSubmissions.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary));
    }

    private void loadData() {
        if (getContext() == null) return;

        savedBooks = BookRepository.getInstance(getContext()).getBookmarkedBooks();
        List<Book> allBooks = BookRepository.getInstance(getContext()).getAllBooks();
        downloadedBooks = findBooks(allBooks, BookActivityHistory.getCompletedDownloadBookIds(getContext()));
        historyBooks = findBooks(allBooks, BookActivityHistory.getReadBookIds(getContext()));
        tabSaved.setText(String.format(Locale.getDefault(), "Saved (%d)", savedBooks.size()));
        tabDownloaded.setText(String.format(Locale.getDefault(), "Downloaded (%d)", downloadedBooks.size()));
        tabHistory.setText(String.format(Locale.getDefault(), "Recent Reading (%d)", historyBooks.size()));
    }

    private List<Book> findBooks(List<Book> books, List<String> ids) {
        List<Book> result = new ArrayList<>();
        for (String id : ids) {
            for (Book book : books) {
                if (id.equals(book.getId())) {
                    result.add(book);
                    break;
                }
            }
        }
        return result;
    }

    private void loadSubmissions() {
        if (getContext() == null) return;
        RetrofitClient.getInstance().getApiService().getMySubmissions()
                .enqueue(new Callback<List<BookResponse>>() {
                    @Override
                    public void onResponse(Call<List<BookResponse>> call,
                                           Response<List<BookResponse>> response) {
                        if (!isAdded()) return;
                        if (!response.isSuccessful() || response.body() == null) {
                            submissionCount = 0;
                            tabSubmissions.setText("Submissions");
                            updateSubmissionEmptyState();
                            return;
                        }
                        submissionCount = response.body().size();
                        tabSubmissions.setText(String.format(Locale.getDefault(),
                                "Submissions (%d)", submissionCount));
                        if (submissionAdapter != null) {
                            submissionAdapter.setSubmissions(response.body());
                        }
                        updateSubmissionEmptyState();
                    }

                    @Override
                    public void onFailure(Call<List<BookResponse>> call, Throwable error) {
                        if (!isAdded()) return;
                        submissionCount = 0;
                        tabSubmissions.setText("Submissions");
                        updateSubmissionEmptyState();
                    }
                });
    }

    private void updateSubmissionEmptyState() {
        if (emptyView == null) return;
        if (selectedTabIndex == 3) {
            emptyView.setText(submissionCount == 0
                    ? "You have not submitted any documents yet."
                    : "");
            emptyView.setVisibility(submissionCount == 0 ? View.VISIBLE : View.GONE);
        }
    }
}