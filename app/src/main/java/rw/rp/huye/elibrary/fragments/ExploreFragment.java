package rw.rp.huye.elibrary.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.activities.BookDetailsActivity;
import rw.rp.huye.elibrary.adapters.BookAdapter;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;
import rw.rp.huye.elibrary.utils.SearchEngine;

public class ExploreFragment extends Fragment {

    private BookAdapter adapter;
    private List<Book> allBooks;
    private AutoCompleteTextView etSearch;

    private TextView chipAll, chipElectrical, chipEnergy, chipMath, chipCivil;
    private View layoutEmptyState;
    private androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefresh;
    private String selectedCategory = "All";
    private String currentQuery = "";

    public ExploreFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_explore, container, false);

        RecyclerView recyclerView = view.findViewById(R.id.recyclerViewBooks);
        etSearch = view.findViewById(R.id.etSearchExplore);
        layoutEmptyState = view.findViewById(R.id.layoutEmptyState);
        swipeRefresh = view.findViewById(R.id.swipeRefreshExplore);

        chipAll = view.findViewById(R.id.chipAll);
        chipElectrical = view.findViewById(R.id.chipElectrical);
        chipEnergy = view.findViewById(R.id.chipEnergy);
        chipMath = view.findViewById(R.id.chipMath);
        chipCivil = view.findViewById(R.id.chipCivil);

        if (swipeRefresh != null) {
            swipeRefresh.setOnRefreshListener(this::refreshBooks);
        }

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));

        allBooks = getBooks();
        adapter = new BookAdapter(allBooks, book -> {
            Intent intent = new Intent(getContext(), BookDetailsActivity.class);
            intent.putExtra("book", book);
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);

        if (etSearch != null) {
            updateSuggestions();
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentQuery = s.toString();
                    applyFilters();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
            etSearch.setOnItemClickListener((parent, view1, position, id) -> {
                String selection = (String) parent.getItemAtPosition(position);
                currentQuery = selection;
                applyFilters();
            });
        }

        if (chipAll != null) chipAll.setOnClickListener(v -> selectCategory("All"));
        if (chipElectrical != null) chipElectrical.setOnClickListener(v -> selectCategory("Electrical"));
        if (chipEnergy != null) chipEnergy.setOnClickListener(v -> selectCategory("Energy"));
        if (chipMath != null) chipMath.setOnClickListener(v -> selectCategory("Mathematics"));
        if (chipCivil != null) chipCivil.setOnClickListener(v -> selectCategory("Civil"));

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        allBooks = getBooks();
        updateSuggestions();
        applyFilters();
        refreshBooks();
    }

    private void updateSuggestions() {
        if (getContext() == null || etSearch == null || allBooks == null) return;
        List<String> suggestions = SearchEngine.generateAutoCompleteSuggestions(allBooks);
        ArrayAdapter<String> autoAdapter = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_dropdown_item_1line, suggestions);
        etSearch.setAdapter(autoAdapter);
    }

    private void refreshBooks() {
        if (getContext() == null) return;
        BookRepository.getInstance(getContext()).refreshBooks(new BookRepository.BooksCallback() {
            @Override
            public void onSuccess(List<Book> books) {
                if (!isAdded()) return;
                allBooks = books;
                updateSuggestions();
                applyFilters();
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                android.widget.Toast.makeText(getContext(), message, android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private List<Book> getBooks() {
        if (getContext() != null) {
            return BookRepository.getInstance(getContext()).getAllBooks();
        }
        return new ArrayList<>();
    }

    private void selectCategory(String category) {
        this.selectedCategory = category;
        updateChipStyles();
        applyFilters();
    }

    private void updateChipStyles() {
        if (getContext() == null) return;

        resetChipStyle(chipAll);
        resetChipStyle(chipElectrical);
        resetChipStyle(chipEnergy);
        resetChipStyle(chipMath);
        resetChipStyle(chipCivil);

        TextView targetChip;
        if ("Electrical".equalsIgnoreCase(selectedCategory)) {
            targetChip = chipElectrical;
        } else if ("Energy".equalsIgnoreCase(selectedCategory)) {
            targetChip = chipEnergy;
        } else if ("Mathematics".equalsIgnoreCase(selectedCategory)) {
            targetChip = chipMath;
        } else if ("Civil".equalsIgnoreCase(selectedCategory)) {
            targetChip = chipCivil;
        } else {
            targetChip = chipAll;
        }

        if (targetChip != null) {
            targetChip.setBackgroundResource(R.drawable.bg_button_primary);
            targetChip.setTextColor(ContextCompat.getColor(getContext(), R.color.white));
        }
    }

    private void resetChipStyle(TextView chip) {
        if (chip == null || getContext() == null) return;
        chip.setBackgroundResource(R.drawable.bg_edittext);
        chip.setTextColor(ContextCompat.getColor(getContext(), R.color.text_primary));
    }

    private void applyFilters() {
        List<Book> filtered = new ArrayList<>();
        if (allBooks == null) return;

        for (Book book : allBooks) {
            boolean matchesCategory = "All".equalsIgnoreCase(selectedCategory) ||
                    (book.getCategory() != null && book.getCategory().equalsIgnoreCase(selectedCategory));

            boolean matchesQuery = SearchEngine.matches(book, currentQuery);

            if (matchesCategory && matchesQuery) {
                filtered.add(book);
            }
        }
        adapter.setBooks(filtered);
        if (layoutEmptyState != null) {
            layoutEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }
}