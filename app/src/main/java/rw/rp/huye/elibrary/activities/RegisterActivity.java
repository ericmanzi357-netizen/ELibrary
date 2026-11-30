package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.InputFilter;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;

import java.util.Objects;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.AuthResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.api.SignupRequest;
import rw.rp.huye.elibrary.repository.BookRepository;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    public static final String EXTRA_REGISTRATION_ROLE = "registration_role";

    private TextView tabStudent;
    private TextView tabStaff;
    private EditText etFullName;
    private EditText etStudentId;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etConfirmPassword;
    private CheckBox cbTerms;
    private Spinner spinnerAcademicYear;
    private TextView lblAcademicYear;
    private TextView tvPasswordStrengthLabel;
    private android.widget.ProgressBar progressPasswordStrength;
    private AppCompatButton btnCreateAccount;

    private boolean isStudentSelected;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        ImageButton btnBack = findViewById(R.id.btnBack);
        tabStudent = findViewById(R.id.tabStudent);
        tabStaff = findViewById(R.id.tabStaff);
        etFullName = findViewById(R.id.etFullName);
        etStudentId = findViewById(R.id.etStudentId);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        tvPasswordStrengthLabel = findViewById(R.id.tvPasswordStrengthLabel);
        progressPasswordStrength = findViewById(R.id.progressPasswordStrength);
        cbTerms = findViewById(R.id.cbTerms);
        spinnerAcademicYear = findViewById(R.id.spinnerAcademicYear);
        lblAcademicYear = findViewById(R.id.lblAcademicYear);
        btnCreateAccount = findViewById(R.id.btnCreateAccount);
        TextView tvSignInLink = findViewById(R.id.tvSignInLink);
        TextView lblStudentId = findViewById(R.id.lblStudentId);
        String role = getIntent().getStringExtra(EXTRA_REGISTRATION_ROLE);
        isStudentSelected = !"ROLE_STAFF".equals(role);

        if (etPassword != null) {
            etPassword.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    calculatePasswordStrength(s.toString());
                }

                @Override
                public void afterTextChanged(android.text.Editable s) {}
            });
        }

        etStudentId.setFilters(new InputFilter[]{
                new InputFilter.LengthFilter(isStudentSelected ? 9 : 50)
        });
        ArrayAdapter<String> yearAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, new String[]{"Y1", "Y2", "Y3", "Y4", "Short Course"});
        yearAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerAcademicYear.setAdapter(yearAdapter);
        findViewById(R.id.layoutTabs).setVisibility(View.GONE);
        lblStudentId.setText(isStudentSelected ? "Registration number" : "Staff ID");
        etStudentId.setHint(isStudentSelected ? "Format: 24rp11536" : "Enter your staff ID");
        selectRole(isStudentSelected);
        btnBack.setOnClickListener(v -> finish());
        tvSignInLink.setOnClickListener(v -> finish());

        btnCreateAccount.setOnClickListener(v -> attemptRegister());
    }

    private void selectRole(boolean isStudent) {
        this.isStudentSelected = isStudent;
        spinnerAcademicYear.setVisibility(isStudent ? View.VISIBLE : View.GONE);
        lblAcademicYear.setVisibility(isStudent ? View.VISIBLE : View.GONE);
        if (isStudent) {
            if (tabStudent != null) {
                tabStudent.setBackgroundResource(R.drawable.bg_tab_selected);
                tabStudent.setTextColor(ContextCompat.getColor(this, R.color.rp_navy));
            }
            if (tabStaff != null) {
                tabStaff.setBackground(null);
                tabStaff.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            }
        } else {
            if (tabStaff != null) {
                tabStaff.setBackgroundResource(R.drawable.bg_tab_selected);
                tabStaff.setTextColor(ContextCompat.getColor(this, R.color.rp_navy));
            }
            if (tabStudent != null) {
                tabStudent.setBackground(null);
                tabStudent.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            }
        }
    }

    private void attemptRegister() {
        String fullName = etFullName.getText().toString().trim();
        String studentId = etStudentId.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirmPassword = etConfirmPassword.getText().toString();

        if (TextUtils.isEmpty(fullName)) {
            etFullName.setError("Full name is required");
            etFullName.requestFocus();
            return;
        }
        if (fullName.length() > 100) {
            etFullName.setError("Full name must be 100 characters or fewer");
            etFullName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(studentId)) {
            etStudentId.setError(isStudentSelected
                    ? "Enter the registration number shown on your college records"
                    : "Staff ID is required");
            etStudentId.requestFocus();
            return;
        }
        if (isStudentSelected && !studentId.matches("(?i)^[0-9]{2}rp[0-9]{5}$")) {
            etStudentId.setError("Use the format 24rp11536 (2 digits, RP, then 5 digits)");
            etStudentId.requestFocus();
            return;
        }
        if (studentId.length() > 50) {
            etStudentId.setError("ID must be 50 characters or fewer");
            etStudentId.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email) || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid college email address");
            etEmail.requestFocus();
            return;
        }
        if (email.length() > 100) {
            etEmail.setError("Email address must be 100 characters or fewer");
            etEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password) || password.length() < 8 || password.length() > 12) {
            etPassword.setError("Password must be 8 to 12 characters");
            etPassword.requestFocus();
            return;
        }

        if (!Objects.equals(password, confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus();
            return;
        }

        if (!cbTerms.isChecked()) {
            Toast.makeText(this, "Please agree to the Terms of Use", Toast.LENGTH_SHORT).show();
            return;
        }

        String role = isStudentSelected ? "ROLE_STUDENT" : "ROLE_STAFF";
        String year = isStudentSelected ? spinnerAcademicYear.getSelectedItem().toString() : "N/A";
        btnCreateAccount.setEnabled(false);
        RetrofitClient.getInstance().getApiService().register(
                new SignupRequest(fullName, studentId, email, password, role, year)
        ).enqueue(new Callback<AuthResponse>() {
            @Override
            public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                btnCreateAccount.setEnabled(true);
                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(RegisterActivity.this, errorMessage(response), Toast.LENGTH_LONG).show();
                    return;
                }
                AuthResponse session = response.body();
                BookRepository.getInstance(RegisterActivity.this).setSession(session);
                Class<?> destination = MainActivity.class;
                startActivity(new Intent(RegisterActivity.this, destination));
                finish();
            }

            @Override
            public void onFailure(Call<AuthResponse> call, Throwable error) {
                btnCreateAccount.setEnabled(true);
                String message = error.getMessage() == null
                        ? "Unable to connect to the library service." : error.getMessage();
                Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() != null) return response.errorBody().string();
        } catch (java.io.IOException ignored) {
            return "Account registration failed. Please try again.";
        }
        return "Account registration failed (HTTP " + response.code() + ").";
    }

    private void calculatePasswordStrength(String password) {
        if (progressPasswordStrength == null || tvPasswordStrengthLabel == null) return;

        if (TextUtils.isEmpty(password)) {
            progressPasswordStrength.setProgress(0);
            tvPasswordStrengthLabel.setText("Too Short");
            tvPasswordStrengthLabel.setTextColor(ContextCompat.getColor(this, R.color.text_hint));
            return;
        }

        int score = 0;
        if (password.length() >= 8) score += 25;
        if (password.matches(".*[a-z].*")) score += 20;
        if (password.matches(".*[A-Z].*")) score += 20;
        if (password.matches(".*[0-9].*")) score += 20;
        if (password.matches(".*[^a-zA-Z0-9].*")) score += 15;

        progressPasswordStrength.setProgress(score);

        if (password.length() < 8) {
            tvPasswordStrengthLabel.setText("Weak (min 8 chars)");
            tvPasswordStrengthLabel.setTextColor(ContextCompat.getColor(this, R.color.error));
            progressPasswordStrength.setProgressTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.error)));
        } else if (score <= 45) {
            tvPasswordStrengthLabel.setText("Fair");
            tvPasswordStrengthLabel.setTextColor(android.graphics.Color.parseColor("#D97706"));
            progressPasswordStrength.setProgressTintList(android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.parseColor("#D97706")));
        } else if (score <= 75) {
            tvPasswordStrengthLabel.setText("Good");
            tvPasswordStrengthLabel.setTextColor(ContextCompat.getColor(this, R.color.rp_blue));
            progressPasswordStrength.setProgressTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.rp_blue)));
        } else {
            tvPasswordStrengthLabel.setText("Strong 💪");
            tvPasswordStrengthLabel.setTextColor(ContextCompat.getColor(this, R.color.success));
            progressPasswordStrength.setProgressTintList(android.content.res.ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.success)));
        }
    }
}