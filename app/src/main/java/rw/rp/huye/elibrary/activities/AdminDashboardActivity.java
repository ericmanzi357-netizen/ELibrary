package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.os.Bundle;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.repository.BookRepository;

public class AdminDashboardActivity extends AppCompatActivity {

    private Call<Map<String, Object>> statsCall;
    private boolean loadingStats;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        BookRepository repository = BookRepository.getInstance(this);
        if (!repository.isAdmin()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        TextView tvAdminGreeting = findViewById(R.id.tvAdminGreeting);
        ImageButton btnAdminLogout = findViewById(R.id.btnAdminLogout);
        ImageButton btnRefreshStats = findViewById(R.id.btnRefreshStats);
        TextView btnAddBook = findViewById(R.id.btnAddBook);
        TextView btnManageCategories = findViewById(R.id.btnManageCategories);
        TextView btnStudentManagement = findViewById(R.id.btnStudentManagement);
        TextView btnPostNotification = findViewById(R.id.btnPostNotification);
        TextView btnCirculationDesk = findViewById(R.id.btnCirculationDesk);

        findViewById(R.id.layoutWeeklyStats).setVisibility(android.view.View.GONE);
        findViewById(R.id.layoutCirculationStats).setVisibility(android.view.View.GONE);
        findViewById(R.id.layoutCategoryStats).setVisibility(android.view.View.GONE);
        btnRefreshStats.setOnClickListener(v -> loadStats());
        findViewById(R.id.cardPendingRequests).setOnClickListener(v ->
                startActivity(new Intent(this, LibrarianCirculationActivity.class)));
        findViewById(R.id.cardOverdueLoans).setOnClickListener(v ->
                startActivity(new Intent(this, LibrarianCirculationActivity.class)));
        findViewById(R.id.cardPendingSubmissions).setOnClickListener(v ->
                startActivity(new Intent(this, PendingSubmissionsActivity.class)));
        findViewById(R.id.tvStatActive).setOnClickListener(v ->
                startActivity(new Intent(this, LibrarianCirculationActivity.class)));

        String adminName = repository.getLoggedInUserName();
        if (tvAdminGreeting != null) {
            String greeting = rw.rp.huye.elibrary.fragments.HomeFragment.getTimeBasedGreetingPrefix();
            tvAdminGreeting.setText(String.format("%s%s", greeting, adminName));
        }

        btnAdminLogout.setOnClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Sign Out Admin Session")
                    .setMessage("Are you sure you want to log out of the RP Huye Administrator Portal?")
                    .setPositiveButton("Log Out", (dialog, which) -> {
                        BookRepository.getInstance(this).logout();
                        Toast.makeText(this, "Admin logged out successfully", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(AdminDashboardActivity.this, LoginActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });

        btnAddBook.setOnClickListener(v -> 
            startActivity(new Intent(AdminDashboardActivity.this, AdminBookManagementActivity.class))
        );

        btnManageCategories.setOnClickListener(v -> 
            startActivity(new Intent(AdminDashboardActivity.this, AdminCategoriesActivity.class))
        );

        btnStudentManagement.setOnClickListener(v -> 
            startActivity(new Intent(AdminDashboardActivity.this, AdminStudentsActivity.class))
        );

        btnPostNotification.setOnClickListener(v -> 
            startActivity(new Intent(AdminDashboardActivity.this, AdminAnnouncementActivity.class))
        );

        if (btnCirculationDesk != null) {
            btnCirculationDesk.setOnClickListener(v -> 
                startActivity(new Intent(AdminDashboardActivity.this, LibrarianCirculationActivity.class))
            );
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadStats();
    }

    private void loadStats() {
        if (loadingStats) return;
        loadingStats = true;
        ProgressBar progress = findViewById(R.id.progressDashboard);
        ImageButton refresh = findViewById(R.id.btnRefreshStats);
        TextView status = findViewById(R.id.tvDashboardStatus);
        progress.setVisibility(View.VISIBLE);
        refresh.setEnabled(false);
        status.setText("Updating library overview…");

        statsCall = RetrofitClient.getInstance().getApiService().getDashboardStats();
        statsCall.enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (isFinishing() || isDestroyed()) return;
                finishStatsRefresh();
                if (!response.isSuccessful() || response.body() == null) {
                    status.setText("Couldn’t refresh. Showing the last available totals.");
                    Toast.makeText(AdminDashboardActivity.this,
                            "Unable to refresh dashboard statistics (HTTP " + response.code() + ").",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                Map<String, Object> stats = response.body();
                setStat(R.id.tvStatBooks, stats, "totalBooks");
                setStat(R.id.tvStatUsers, stats, "totalUsers");
                setStat(R.id.tvStatCategories, stats, "totalCategories");
                setStat(R.id.tvStatActive, stats, "activeReads");
                setStat(R.id.tvStatCopies, stats, "totalPhysicalCopies");
                setStat(R.id.tvStatPending, stats, "pendingRequests");
                setStat(R.id.tvStatOverdue, stats, "overdueBooks");
                setStat(R.id.tvStatPendingSubmissions, stats, "pendingSubmissions");
                setStat(R.id.tvStatAvailableCopies, stats, "availableCopies");
                setStat(R.id.tvStatDigitalResources, stats, "digitalResources");
                setStat(R.id.tvStatReservations, stats, "waitingReservations");
                setFineStat(stats.get("unpaidFines"));
                renderWeeklyActivity(stats.get("weeklyCollections"));
                renderTopBorrowed(stats.get("topBorrowedBooks"));
                String updatedAt = new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date());
                status.setText("Live totals · updated " + updatedAt);
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                finishStatsRefresh();
                String message = error.getMessage() == null
                        ? "Unable to connect to the library service." : error.getMessage();
                status.setText("Couldn’t refresh. Check the server connection and retry.");
                Toast.makeText(AdminDashboardActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void finishStatsRefresh() {
        loadingStats = false;
        findViewById(R.id.progressDashboard).setVisibility(View.GONE);
        findViewById(R.id.btnRefreshStats).setEnabled(true);
    }

    private void setStat(int viewId, Map<String, Object> stats, String key) {
        Object value = stats.get(key);
        String text = "—";
        if (value instanceof Number) {
            text = String.format(Locale.getDefault(), "%,d", ((Number) value).longValue());
        } else if (value != null) {
            text = value.toString();
        }
        ((TextView) findViewById(viewId)).setText(text);
    }

    private void setFineStat(Object value) {
        TextView fineView = findViewById(R.id.tvStatUnpaidFines);
        if (value instanceof Number) {
            fineView.setText(String.format(Locale.getDefault(), "RWF %,.2f", ((Number) value).doubleValue()));
        } else {
            fineView.setText("—");
        }
    }

    private void renderWeeklyActivity(Object value) {
        LinearLayout container = findViewById(R.id.layoutWeeklyActivity);
        container.removeAllViews();
        List<Map<?, ?>> days = mapList(value);
        int maximum = 0;
        for (Map<?, ?> day : days) maximum = Math.max(maximum, number(day.get("collections")));
        if (days.isEmpty()) {
            addAnalyticsMessage(container, "No collection history is available yet.");
            return;
        }

        int barMaximum = Math.max(1, maximum);
        for (Map<?, ?> day : days) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);

            TextView label = new TextView(this);
            label.setText(stringValue(day.get("day")));
            label.setTextColor(getColor(R.color.text_secondary));
            label.setTextSize(12);
            row.addView(label, new LinearLayout.LayoutParams(dp(42), dp(32)));

            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(barMaximum);
            bar.setProgress(number(day.get("collections")));
            bar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.rp_blue)));
            bar.setContentDescription(stringValue(day.get("day")) + " collections");
            LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(0, dp(8), 1f);
            barParams.setMargins(dp(6), 0, dp(10), 0);
            row.addView(bar, barParams);

            TextView count = new TextView(this);
            count.setText(String.valueOf(number(day.get("collections"))));
            count.setTextColor(getColor(R.color.text_primary));
            count.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            count.setTextSize(12);
            row.addView(count, new LinearLayout.LayoutParams(dp(28), dp(32)));
            container.addView(row);
        }
    }

    private void renderTopBorrowed(Object value) {
        LinearLayout container = findViewById(R.id.layoutTopBorrowed);
        container.removeAllViews();
        List<Map<?, ?>> books = mapList(value);
        if (books.isEmpty()) {
            addAnalyticsMessage(container, "No physical collections were recorded in the last 30 days.");
            return;
        }

        for (int i = 0; i < books.size(); i++) {
            Map<?, ?> book = books.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(6), 0, dp(6));

            TextView title = new TextView(this);
            title.setText((i + 1) + ". " + stringValue(book.get("title")));
            title.setTextColor(getColor(R.color.text_primary));
            title.setTextSize(13);
            title.setMaxLines(2);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView count = new TextView(this);
            count.setText(String.format(Locale.getDefault(), "%d loans", number(book.get("collections"))));
            count.setTextColor(getColor(R.color.rp_blue));
            count.setTextSize(13);
            count.setGravity(Gravity.END);
            row.addView(count, new LinearLayout.LayoutParams(dp(38), LinearLayout.LayoutParams.WRAP_CONTENT));
            container.addView(row);
        }
    }

    private List<Map<?, ?>> mapList(Object value) {
        List<Map<?, ?>> result = new ArrayList<>();
        if (!(value instanceof List<?>)) return result;
        for (Object item : (List<?>) value) {
            if (item instanceof Map<?, ?>) result.add((Map<?, ?>) item);
        }
        return result;
    }

    private int number(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private String stringValue(Object value) {
        return value == null ? "" : value.toString();
    }

    private void addAnalyticsMessage(LinearLayout container, String message) {
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(getColor(R.color.text_secondary));
        text.setTextSize(13);
        text.setPadding(0, dp(6), 0, dp(6));
        container.addView(text);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (statsCall != null) statsCall.cancel();
        super.onDestroy();
    }
}