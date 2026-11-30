package rw.rp.huye.elibrary.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.activities.AdminAnnouncementActivity;
import rw.rp.huye.elibrary.activities.AdminBookManagementActivity;
import rw.rp.huye.elibrary.activities.AdminCategoriesActivity;
import rw.rp.huye.elibrary.activities.AdminStudentsActivity;
import rw.rp.huye.elibrary.activities.BookDetailsActivity;
import rw.rp.huye.elibrary.activities.PendingSubmissionsActivity;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;
import rw.rp.huye.elibrary.utils.CoverImageLoader;

public class HomeFragment extends Fragment {

    public HomeFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        TextView tvGreeting = view.findViewById(R.id.tvGreeting);
        View btnAiAssistantBanner = view.findViewById(R.id.btnAiAssistantBanner);
        View cardFeatured = view.findViewById(R.id.cardFeatured);
        View cardRecentlyAdded = view.findViewById(R.id.cardRecentlyAdded);
        View tvSeeAllFeatured = view.findViewById(R.id.tvSeeAllFeatured);
        View tvSeeAllRecent = view.findViewById(R.id.tvSeeAllRecent);
        View btnFilter = view.findViewById(R.id.btnFilter);

        View layoutLibrarianPortal = view.findViewById(R.id.layoutLibrarianPortal);

        if (btnAiAssistantBanner != null) {
            btnAiAssistantBanner.setOnClickListener(v -> {
                if (getContext() != null) {
                    startActivity(new Intent(getContext(), rw.rp.huye.elibrary.activities.AiAssistantActivity.class));
                }
            });
        }

        BookRepository repository = getContext() == null ? null : BookRepository.getInstance(getContext());
        if (tvGreeting != null && repository != null) {
            String userName = repository.getLoggedInUserName();
            String greeting = getTimeBasedGreetingPrefix();
            tvGreeting.setText(String.format("%s%s", greeting, userName));
        }

        ImageView ivUserAvatar = view.findViewById(R.id.ivUserAvatar);
        if (ivUserAvatar != null && repository != null) {
            String profileUri = repository.getProfileImageUri();
            if (!android.text.TextUtils.isEmpty(profileUri)) {
                com.bumptech.glide.Glide.with(this)
                        .load(android.net.Uri.parse(profileUri))
                        .placeholder(R.drawable.rp_huye_college_logo)
                        .error(R.drawable.rp_huye_college_logo)
                        .into(ivUserAvatar);
            }
        }

        if (repository != null && repository.isAdmin()) {
            if (layoutLibrarianPortal != null) {
                layoutLibrarianPortal.setVisibility(View.VISIBLE);
                setupLibrarianPortal(view);
                loadLibrarianStats(view);
            }
        }

        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefreshHome = view.findViewById(R.id.swipeRefreshHome);
        if (swipeRefreshHome != null) {
            swipeRefreshHome.setOnRefreshListener(() -> performFullHomeRefresh(view, swipeRefreshHome));
        }

        if (repository != null) {
            showResources(view, repository.getAllBooks(), cardFeatured, cardRecentlyAdded);
            repository.refreshBooks(new BookRepository.BooksCallback() {
                @Override
                public void onSuccess(List<Book> books) {
                    if (isAdded()) showResources(view, books, cardFeatured, cardRecentlyAdded);
                }

                @Override
                public void onError(String message) {
                    if (isAdded() && booksAreEmpty()) {
                        android.widget.Toast.makeText(getContext(), message, android.widget.Toast.LENGTH_SHORT).show();
                    }
                }

                private boolean booksAreEmpty() {
                    return repository.getAllBooks().isEmpty();
                }
            });
        }

        View.OnClickListener goToExplore = v -> {
            if (getActivity() != null) {
                BottomNavigationView nav = getActivity().findViewById(R.id.bottom_navigation);
                if (nav != null) {
                    nav.setSelectedItemId(R.id.nav_explore);
                }
            }
        };

        if (tvSeeAllFeatured != null) tvSeeAllFeatured.setOnClickListener(goToExplore);
        if (tvSeeAllRecent != null) tvSeeAllRecent.setOnClickListener(goToExplore);
        if (btnFilter != null) btnFilter.setOnClickListener(goToExplore);

        return view;
    }

    private void setupLibrarianPortal(View root) {
        View btnRefresh = root.findViewById(R.id.btnRefreshLibrarianStats);
        View btnAddBook = root.findViewById(R.id.btnLibAddBook);
        View btnCategories = root.findViewById(R.id.btnLibCategories);
        View btnStudents = root.findViewById(R.id.btnLibStudents);
        View btnAnnouncements = root.findViewById(R.id.btnLibAnnouncements);
        View cardSubmissions = root.findViewById(R.id.cardLibSubmissions);

        if (btnRefresh != null) btnRefresh.setOnClickListener(v -> loadLibrarianStats(root));
        if (btnAddBook != null) btnAddBook.setOnClickListener(v -> startActivity(new Intent(getContext(), AdminBookManagementActivity.class)));
        if (btnCategories != null) btnCategories.setOnClickListener(v -> startActivity(new Intent(getContext(), AdminCategoriesActivity.class)));
        if (btnStudents != null) btnStudents.setOnClickListener(v -> startActivity(new Intent(getContext(), AdminStudentsActivity.class)));
        if (btnAnnouncements != null) btnAnnouncements.setOnClickListener(v -> startActivity(new Intent(getContext(), AdminAnnouncementActivity.class)));
        if (cardSubmissions != null) cardSubmissions.setOnClickListener(v -> startActivity(new Intent(getContext(), PendingSubmissionsActivity.class)));
    }

    private void loadLibrarianStats(View root) {
        TextView tvStatus = root.findViewById(R.id.tvLibrarianStatus);
        if (tvStatus != null) tvStatus.setText("Updating operational metrics…");

        RetrofitClient.getInstance().getApiService().getDashboardStats().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (!isAdded() || !response.isSuccessful() || response.body() == null) {
                    if (tvStatus != null) tvStatus.setText("Operational metrics loaded.");
                    return;
                }
                Map<String, Object> stats = response.body();
                setStat(root, R.id.tvLibTotalBooks, stats, "totalBooks");
                setStat(root, R.id.tvLibActiveReads, stats, "activeReads");
                setStat(root, R.id.tvLibPendingSubmissions, stats, "pendingSubmissions");
                if (tvStatus != null) tvStatus.setText("Live operational metrics");
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                if (isAdded() && tvStatus != null) {
                    tvStatus.setText("Unable to update live metrics.");
                }
            }
        });
    }

    private void performFullHomeRefresh(View root, androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe) {
        if (getContext() == null || root == null) return;
        BookRepository repo = BookRepository.getInstance(getContext());

        TextView tvGreeting = root.findViewById(R.id.tvGreeting);
        if (tvGreeting != null) {
            String userName = repo.getLoggedInUserName();
            String greeting = getTimeBasedGreetingPrefix();
            tvGreeting.setText(String.format("%s%s", greeting, userName));
        }

        ImageView ivUserAvatar = root.findViewById(R.id.ivUserAvatar);
        if (ivUserAvatar != null) {
            String profileUri = repo.getProfileImageUri();
            if (!android.text.TextUtils.isEmpty(profileUri)) {
                com.bumptech.glide.Glide.with(this)
                        .load(android.net.Uri.parse(profileUri))
                        .placeholder(R.drawable.rp_huye_college_logo)
                        .error(R.drawable.rp_huye_college_logo)
                        .into(ivUserAvatar);
            }
        }

        if (repo.isAdmin()) {
            loadLibrarianStats(root);
        }

        View cardFeatured = root.findViewById(R.id.cardFeatured);
        View cardRecentlyAdded = root.findViewById(R.id.cardRecentlyAdded);
        repo.refreshBooks(new BookRepository.BooksCallback() {
            @Override
            public void onSuccess(List<Book> books) {
                if (isAdded()) showResources(root, books, cardFeatured, cardRecentlyAdded);
                if (swipe != null) swipe.setRefreshing(false);
            }

            @Override
            public void onError(String message) {
                if (swipe != null) swipe.setRefreshing(false);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getView() != null) {
            performFullHomeRefresh(getView(), null);
        }
    }

    private void setStat(View root, int viewId, Map<String, Object> stats, String key) {
        TextView textView = root.findViewById(viewId);
        if (textView == null) return;
        Object value = stats.get(key);
        String text = "0";
        if (value instanceof Number) {
            text = String.format(Locale.getDefault(), "%,d", ((Number) value).longValue());
        } else if (value != null) {
            text = value.toString();
        }
        textView.setText(text);
    }

    private void openBookDetails(Book book) {
        if (getContext() != null) {
            Intent intent = new Intent(getContext(), BookDetailsActivity.class);
            intent.putExtra("book", book);
            startActivity(intent);
        }
    }

    private void showResources(View root, List<Book> books, View featuredCard, View recentCard) {
        boolean hasBooks = books != null && !books.isEmpty();
        if (featuredCard != null) featuredCard.setVisibility(hasBooks ? View.VISIBLE : View.GONE);
        if (recentCard != null) recentCard.setVisibility(books != null && books.size() > 1 ? View.VISIBLE : View.GONE);
        if (!hasBooks) return;

        Book featured = books.get(0);
        TextView tvFeaturedTitle = root.findViewById(R.id.tvFeaturedTitleText);
        TextView tvFeaturedSubtitle = root.findViewById(R.id.tvFeaturedSubtitle);
        ImageView ivFeaturedCover = root.findViewById(R.id.ivFeaturedBookCover);

        if (tvFeaturedTitle != null) tvFeaturedTitle.setText(featured.getTitle());
        if (tvFeaturedSubtitle != null) tvFeaturedSubtitle.setText(featured.getAuthor());
        if (ivFeaturedCover != null) CoverImageLoader.loadCover(ivFeaturedCover, featured);
        if (featuredCard != null) featuredCard.setOnClickListener(v -> openBookDetails(featured));

        if (books.size() > 1) {
            Book recent = books.get(1);
            TextView tvRecentTitle = root.findViewById(R.id.tvRecentBookTitle);
            TextView tvRecentAuthor = root.findViewById(R.id.tvRecentAuthor);
            ImageView ivRecentCover = root.findViewById(R.id.ivRecentBookCover);

            if (tvRecentTitle != null) tvRecentTitle.setText(recent.getTitle());
            if (tvRecentAuthor != null) tvRecentAuthor.setText(recent.getAuthor());
            if (ivRecentCover != null) CoverImageLoader.loadCover(ivRecentCover, recent);
            if (recentCard != null) recentCard.setOnClickListener(v -> openBookDetails(recent));
        }
    }

    public static String getTimeBasedGreetingPrefix() {
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (hour >= 4 && hour < 12) {
            return "Good morning, ";
        } else if (hour >= 12 && hour < 17) {
            return "Good afternoon, ";
        } else {
            return "Good evening, ";
        }
    }
}