package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import org.json.JSONException;
import org.json.JSONObject;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.AuthRequest;
import rw.rp.huye.elibrary.api.AuthResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.repository.BookRepository;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private EditText etIdentifier;
    private EditText etPassword;
    private AppCompatButton btnSignIn;
    private RadioGroup roleSelector;
    private TextView lblIdentifier;
    private TextView tvCreateAccount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etIdentifier = findViewById(R.id.etIdentifier);
        etPassword = findViewById(R.id.etPassword);
        btnSignIn = findViewById(R.id.btnSignIn);
        roleSelector = findViewById(R.id.roleSelector);
        lblIdentifier = findViewById(R.id.lblIdentifier);
        etIdentifier.setHint("Enter your registration number");
        tvCreateAccount = findViewById(R.id.tvCreateAccount);
        roleSelector.setOnCheckedChangeListener((group, checkedId) -> updateLoginFields());
        updateLoginFields();
        btnSignIn.setOnClickListener(v -> attemptLogin());

        TextView tvHelpLink = findViewById(R.id.tvHelpLink);
        if (tvHelpLink != null) {
            tvHelpLink.setOnClickListener(v -> showServerIpDialog());
        }

        tvCreateAccount.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            int selectedRole = roleSelector.getCheckedRadioButtonId();
            intent.putExtra(RegisterActivity.EXTRA_REGISTRATION_ROLE,
                    selectedRole == R.id.radioStaff ? "ROLE_STAFF" : "ROLE_STUDENT");
            startActivity(intent);
        });

    }

    private void attemptLogin() {
        String identifier = etIdentifier.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (TextUtils.isEmpty(identifier)) {
            etIdentifier.setError("Student ID or email is required");
            etIdentifier.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        int selectedRole = roleSelector.getCheckedRadioButtonId();
        String expectedRole = selectedRole == R.id.radioLibrarian
                ? "ROLE_LIBRARIAN"
                : selectedRole == R.id.radioStaff ? "ROLE_STAFF" : "ROLE_STUDENT";
        if ("ROLE_STUDENT".equals(expectedRole) && !identifier.matches("(?i)^[0-9]{2}rp[0-9]{5}$")) {
            etIdentifier.setError("Use your registration number in the format 24rp11536");
            etIdentifier.requestFocus();
            return;
        }

        btnSignIn.setEnabled(false);
        btnSignIn.setText("Signing in…");
        RetrofitClient.getInstance().getApiService()
                .login(new AuthRequest(identifier, password))
                .enqueue(new Callback<AuthResponse>() {
                    @Override
                    public void onResponse(Call<AuthResponse> call, Response<AuthResponse> response) {
                        btnSignIn.setEnabled(true);
                        btnSignIn.setText(R.string.sign_in);
                        if (!response.isSuccessful() || response.body() == null) {
                            Toast.makeText(LoginActivity.this, errorMessage(response), Toast.LENGTH_LONG).show();
                            return;
                        }
                        AuthResponse session = response.body();
                        if (!expectedRole.equals(session.getRole())) {
                            Toast.makeText(LoginActivity.this,
                                    "This account does not match the selected account type.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        BookRepository.getInstance(LoginActivity.this).setSession(session);
                        Class<?> destination = MainActivity.class;
                        startActivity(new Intent(LoginActivity.this, destination));
                        finish();
                    }

                    @Override
                    public void onFailure(Call<AuthResponse> call, Throwable error) {
                        btnSignIn.setEnabled(true);
                        btnSignIn.setText(R.string.sign_in);
                        String message = error.getMessage() == null
                                ? "Unable to connect to the library service." : error.getMessage();
                        Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void updateLoginFields() {
        int selectedRole = roleSelector.getCheckedRadioButtonId();
        if (selectedRole == R.id.radioStudent) {
            lblIdentifier.setText("Registration number");
            etIdentifier.setHint("Enter your registration number");
            etIdentifier.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
            tvCreateAccount.setVisibility(android.view.View.VISIBLE);
        } else {
            lblIdentifier.setText("Email address");
            etIdentifier.setHint(selectedRole == R.id.radioLibrarian
                    ? "Librarian email address" : "Staff email address");
            etIdentifier.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    | android.text.InputType.TYPE_CLASS_TEXT);
            tvCreateAccount.setVisibility(selectedRole == R.id.radioLibrarian
                    ? android.view.View.GONE : android.view.View.VISIBLE);
        }
    }

    private String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() != null) {
                String body = response.errorBody().string();
                try {
                    String message = new JSONObject(body).optString("message");
                    if (!TextUtils.isEmpty(message)) return message;
                } catch (JSONException ignored) {
                    return body;
                }
            }
        } catch (java.io.IOException ignored) {
            return "Sign in failed. Please try again.";
        }
        return "Sign in failed (HTTP " + response.code() + ").";
    }

    private void showServerIpDialog() {
        EditText urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setHint("http://192.168.1.10:8081/api/");
        urlInput.setText(rw.rp.huye.elibrary.api.ApiEndpoint.getBaseUrl(this));
        urlInput.setSelection(urlInput.getText().length());

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = (int) (24 * getResources().getDisplayMetrics().density);
        content.setPadding(horizontalPadding, 0, horizontalPadding, 0);
        content.addView(urlInput);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Server IP & Network Settings")
                .setMessage("Enter your PC's IP address and port (e.g. http://192.168.1.5:8081/api/).")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    try {
                        String normalized = rw.rp.huye.elibrary.api.ApiEndpoint.normalizeBaseUrl(urlInput.getText().toString());
                        rw.rp.huye.elibrary.api.RetrofitClient.setBaseUrl(this, normalized);
                        Toast.makeText(this, "Server IP updated successfully.", Toast.LENGTH_SHORT).show();
                    } catch (IllegalArgumentException error) {
                        Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }
}