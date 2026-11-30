package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import java.io.IOException;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;

public class PendingSubmissionsActivity extends AppCompatActivity {

    private LinearLayout submissionsContainer;
    private TextView statusView;
    private ProgressBar progress;
    private Call<List<BookResponse>> submissionsCall;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pending_submissions);

        if (!BookRepository.getInstance(this).isAdmin()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        submissionsContainer = findViewById(R.id.layoutPendingSubmissions);
        statusView = findViewById(R.id.tvSubmissionStatus);
        progress = findViewById(R.id.progressSubmissions);
        ImageButton back = findViewById(R.id.btnBack);
        back.setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadSubmissions();
    }

    private void loadSubmissions() {
        if (loading) return;
        loading = true;
        progress.setVisibility(android.view.View.VISIBLE);
        statusView.setText("Loading pending submissions…");
        submissionsCall = RetrofitClient.getInstance().getApiService().getPendingBookApprovals();
        submissionsCall.enqueue(new Callback<List<BookResponse>>() {
            @Override
            public void onResponse(Call<List<BookResponse>> call, Response<List<BookResponse>> response) {
                if (isFinishing() || isDestroyed()) return;
                finishLoading();
                if (!response.isSuccessful() || response.body() == null) {
                    statusView.setText("Couldn’t load submissions. Pull the screen again to retry.");
                    Toast.makeText(PendingSubmissionsActivity.this,
                            errorMessage(response), Toast.LENGTH_LONG).show();
                    return;
                }
                render(response.body());
            }

            @Override
            public void onFailure(Call<List<BookResponse>> call, Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                finishLoading();
                statusView.setText("Couldn’t connect. Check the server and reopen this screen.");
                Toast.makeText(PendingSubmissionsActivity.this,
                        error.getMessage() == null
                                ? "Unable to connect to the library service." : error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void finishLoading() {
        loading = false;
        progress.setVisibility(android.view.View.GONE);
    }

    private void render(List<BookResponse> submissions) {
        submissionsContainer.removeAllViews();
        if (submissions.isEmpty()) {
            statusView.setText("All caught up · no documents are waiting for review.");
            return;
        }
        statusView.setText(submissions.size() + " document"
                + (submissions.size() == 1 ? "" : "s") + " waiting for review.");
        for (BookResponse response : submissions) {
            if (response == null) continue;
            Book book = response.toBook();
            submissionsContainer.addView(createSubmissionCard(book));
        }
    }

    private LinearLayout createSubmissionCard(Book book) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);

        TextView title = new TextView(this);
        title.setText(book.getTitle());
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(title);

        TextView details = new TextView(this);
        details.setText(book.getAuthor() + " · " + book.getCategory()
                + " · " + book.getPublicationYear() + " · " + book.getPages() + " pages");
        details.setTextColor(getColor(R.color.text_secondary));
        details.setTextSize(13);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(6);
        card.addView(details, detailParams);

        String description = book.getDescription();
        if (!TextUtils.isEmpty(description)) {
            TextView summary = new TextView(this);
            summary.setText(description);
            summary.setTextColor(getColor(R.color.text_primary));
            summary.setTextSize(13);
            summary.setMaxLines(3);
            summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            summaryParams.topMargin = dp(8);
            card.addView(summary, summaryParams);
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(10);
        card.addView(actions, actionsParams);

        AppCompatButton read = new AppCompatButton(this);
        read.setText("Review PDF");
        read.setOnClickListener(v -> {
            Intent intent = new Intent(this, BookDetailsActivity.class);
            intent.putExtra("book", book);
            startActivity(intent);
        });
        actions.addView(read);

        AppCompatButton reject = new AppCompatButton(this);
        reject.setText("Reject");
        reject.setOnClickListener(v -> confirmReject(book));
        LinearLayout.LayoutParams rejectParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rejectParams.setMargins(dp(6), 0, dp(6), 0);
        actions.addView(reject, rejectParams);

        AppCompatButton approve = new AppCompatButton(this);
        approve.setText("Approve");
        approve.setOnClickListener(v -> updateSubmission(book, true));
        actions.addView(approve);
        return card;
    }

    private void confirmReject(Book book) {
        new AlertDialog.Builder(this)
                .setTitle("Reject submission?")
                .setMessage("Reject \"" + book.getTitle() + "\"? It will not be published in the library.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reject", (dialog, which) -> updateSubmission(book, false))
                .show();
    }

    private void updateSubmission(Book book, boolean approve) {
        Call<String> call = approve
                ? RetrofitClient.getInstance().getApiService().approveBookSubmission(book.getId())
                : RetrofitClient.getInstance().getApiService().rejectBookSubmission(book.getId());
        call.enqueue(new Callback<String>() {
            @Override
            public void onResponse(Call<String> action, Response<String> response) {
                if (isFinishing() || isDestroyed()) return;
                if (!response.isSuccessful()) {
                    Toast.makeText(PendingSubmissionsActivity.this,
                            errorMessage(response), Toast.LENGTH_LONG).show();
                    return;
                }
                Toast.makeText(PendingSubmissionsActivity.this,
                        approve ? "Document approved and published." : "Document submission rejected.",
                        Toast.LENGTH_SHORT).show();
                loadSubmissions();
            }

            @Override
            public void onFailure(Call<String> action, Throwable error) {
                if (isFinishing() || isDestroyed()) return;
                Toast.makeText(PendingSubmissionsActivity.this,
                        error.getMessage() == null
                                ? "Unable to connect to the library service." : error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() != null) return response.errorBody().string();
        } catch (IOException error) {
            return "The review action failed. Please try again.";
        }
        return "The review request failed (HTTP " + response.code() + ").";
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (submissionsCall != null) submissionsCall.cancel();
        super.onDestroy();
    }
}
