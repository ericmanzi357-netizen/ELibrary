package rw.rp.huye.elibrary.activities;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.api.UserResponse;

public class AdminStudentsActivity extends AppCompatActivity {

    private LinearLayout layoutStudentContainer;
    private TextView tvAccountCount;
    private final List<UserResponse> accountList = new ArrayList<>();
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_students);

        ImageButton btnBack = findViewById(R.id.btnBack);
        EditText etSearchStudent = findViewById(R.id.etSearchStudent);
        layoutStudentContainer = findViewById(R.id.layoutStudentContainer);
        tvAccountCount = findViewById(R.id.tvAccountCount);

        btnBack.setOnClickListener(v -> finish());
        etSearchStudent.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s.toString();
                renderAccounts();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        loadAccounts();
    }

    private void loadAccounts() {
        RetrofitClient.getInstance().getApiService().getUsers().enqueue(new Callback<List<UserResponse>>() {
            @Override
            public void onResponse(Call<List<UserResponse>> call, Response<List<UserResponse>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    showMessage("Unable to load accounts (HTTP " + response.code() + ").");
                    return;
                }
                accountList.clear();
                accountList.addAll(response.body());
                renderAccounts();
            }

            @Override
            public void onFailure(Call<List<UserResponse>> call, Throwable error) {
                showMessage(error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage());
            }
        });
    }

    private void renderAccounts() {
        layoutStudentContainer.removeAllViews();
        if (tvAccountCount != null) {
            tvAccountCount.setText(String.format(Locale.getDefault(), "Library accounts (%d)", accountList.size()));
        }
        String query = currentQuery.toLowerCase(Locale.ROOT).trim();
        LayoutInflater inflater = LayoutInflater.from(this);
        int displayed = 0;
        for (UserResponse user : accountList) {
            String name = safe(user.getFullName());
            String studentId = safe(user.getStudentId());
            String department = safe(user.getDepartment());
            String role = safe(user.getPrimaryRole());
            if (!query.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(query)
                    && !studentId.toLowerCase(Locale.ROOT).contains(query)
                    && !safe(user.getEmail()).toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }

            View card = inflater.inflate(R.layout.item_book_card, layoutStudentContainer, false);
            ((TextView) card.findViewById(R.id.tvTitle)).setText(name);
            ((TextView) card.findViewById(R.id.tvAuthorYear)).setText(studentId + " • " + department);
            ((TextView) card.findViewById(R.id.tvCategoryTag)).setText(role.replace("ROLE_", ""));
            TextView action = card.findViewById(R.id.tvFileSize);
            String status = safe(user.getAccountStatus());
            boolean isLibrarian = "ROLE_LIBRARIAN".equalsIgnoreCase(role);
            action.setText(isLibrarian ? "Protected account" :
                    ("ACTIVE".equalsIgnoreCase(status) ? "Deactivate" : "Activate"));
            if (!isLibrarian) action.setOnClickListener(v -> confirmStatusChange(user));
            layoutStudentContainer.addView(card);
            displayed++;
        }
        if (displayed == 0) {
            TextView emptyState = new TextView(this);
            emptyState.setText(accountList.isEmpty()
                    ? "No library accounts are stored in the database."
                    : "No accounts match your search.");
            emptyState.setTextColor(getColor(R.color.text_secondary));
            emptyState.setPadding(12, 16, 12, 16);
            layoutStudentContainer.addView(emptyState);
        }
    }

    private void confirmStatusChange(UserResponse user) {
        boolean activate = !"ACTIVE".equalsIgnoreCase(user.getAccountStatus());
        String nextStatus = activate ? "ACTIVE" : "DEACTIVATED";
        new AlertDialog.Builder(this)
                .setTitle(activate ? "Activate account" : "Deactivate account")
                .setMessage("Change account status for " + safe(user.getFullName()) + "?")
                .setPositiveButton("Confirm", (dialog, which) ->
                        RetrofitClient.getInstance().getApiService().updateUserStatus(user.getId(), nextStatus)
                                .enqueue(new Callback<UserResponse>() {
                                    @Override
                                    public void onResponse(Call<UserResponse> call, Response<UserResponse> response) {
                                        if (!response.isSuccessful() || response.body() == null) {
                                            showMessage("Unable to update account (HTTP " + response.code() + ").");
                                            return;
                                        }
                                        showMessage("Account status updated.");
                                        loadAccounts();
                                    }

                                    @Override
                                    public void onFailure(Call<UserResponse> call, Throwable error) {
                                        showMessage(error.getMessage() == null
                                                ? "Unable to connect to the library service." : error.getMessage());
                                    }
                                }))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
