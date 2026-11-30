package rw.rp.huye.elibrary.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.ImageView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.viewpager2.widget.ViewPager2;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.adapters.OnboardingAdapter;
import rw.rp.huye.elibrary.api.ApiEndpoint;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.OnboardingItem;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private AppCompatButton btnAction;
    private TextView tvSubLink;
    private TextView tvSkip;
    private TextView tvApiSettings;
    private ImageView dot1, dot2, dot3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        viewPager = findViewById(R.id.viewPager);
        btnAction = findViewById(R.id.btnAction);
        tvSubLink = findViewById(R.id.tvSubLink);
        tvSkip = findViewById(R.id.tvSkip);
        tvApiSettings = findViewById(R.id.tvApiSettings);
        dot1 = findViewById(R.id.dot1);
        dot2 = findViewById(R.id.dot2);
        dot3 = findViewById(R.id.dot3);

        List<OnboardingItem> items = new ArrayList<>();
        items.add(new OnboardingItem(
                getString(R.string.onboarding_badge_1),
                getString(R.string.onboarding_title_1),
                getString(R.string.onboarding_desc_1),
                R.drawable.ic_onboarding_slide1
        ));
        items.add(new OnboardingItem(
                getString(R.string.onboarding_badge_2),
                getString(R.string.onboarding_title_2),
                getString(R.string.onboarding_desc_2),
                R.drawable.ic_onboarding_slide2
        ));
        items.add(new OnboardingItem(
                getString(R.string.onboarding_badge_3),
                getString(R.string.onboarding_title_3),
                getString(R.string.onboarding_desc_3),
                R.drawable.ic_onboarding_slide3
        ));

        OnboardingAdapter adapter = new OnboardingAdapter(items);
        viewPager.setAdapter(adapter);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateUiForPage(position);
            }
        });

        btnAction.setOnClickListener(v -> {
            int current = viewPager.getCurrentItem();
            if (current < items.size() - 1) {
                viewPager.setCurrentItem(current + 1);
            } else {
                navigateToLogin();
            }
        });

        tvSkip.setOnClickListener(v -> navigateToLogin());
        tvApiSettings.setOnClickListener(v -> showApiSettings());

        tvSubLink.setOnClickListener(v -> navigateToLogin());
    }

    private void updateUiForPage(int position) {
        dot1.setImageResource(position == 0 ? R.drawable.dot_active : R.drawable.dot_inactive);
        dot2.setImageResource(position == 1 ? R.drawable.dot_active : R.drawable.dot_inactive);
        dot3.setImageResource(position == 2 ? R.drawable.dot_active : R.drawable.dot_inactive);

        if (position == 2) {
            btnAction.setText(R.string.get_started);
            tvSubLink.setText(R.string.already_have_account_signin);
            tvSkip.setVisibility(View.GONE);
            tvApiSettings.setVisibility(View.GONE);
        } else {
            btnAction.setText(R.string.continue_button);
            tvSubLink.setText(R.string.rp_huye_footer);
            tvSkip.setVisibility(View.VISIBLE);
            tvApiSettings.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
        }
    }

    private void showApiSettings() {
        EditText urlInput = new EditText(this);
        urlInput.setSingleLine(true);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setHint("http://192.168.1.10:8081/api/");
        urlInput.setText(ApiEndpoint.getBaseUrl(this));
        urlInput.setSelection(urlInput.length());

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = (int) (24 * getResources().getDisplayMetrics().density);
        content.setPadding(horizontalPadding, 0, horizontalPadding, 0);
        content.addView(urlInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("API connection")
                .setMessage("Enter the server IP or API URL. Use Test before saving to verify it.")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Test", null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                final String candidate;
                try {
                    candidate = ApiEndpoint.normalizeBaseUrl(urlInput.getText().toString());
                } catch (IllegalArgumentException error) {
                    urlInput.setError(error.getMessage());
                    return;
                }
                testApiUrl(candidate);
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    String normalized = ApiEndpoint.normalizeBaseUrl(urlInput.getText().toString());
                    RetrofitClient.setBaseUrl(this, normalized);
                    Toast.makeText(this, "API URL saved.", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                } catch (IllegalArgumentException error) {
                    urlInput.setError(error.getMessage());
                }
            });
        });
        dialog.show();
    }

    private void testApiUrl(String baseUrl) {
        Toast.makeText(this, "Testing API URL…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String result;
            try {
                OkHttpClient client = new OkHttpClient.Builder()
                        .connectTimeout(5, TimeUnit.SECONDS)
                        .readTimeout(5, TimeUnit.SECONDS)
                        .callTimeout(8, TimeUnit.SECONDS)
                        .build();
                Request request = new Request.Builder()
                        .url(baseUrl + "categories")
                        .get()
                        .build();
                try (Response response = client.newCall(request).execute()) {
                    int code = response.code();
                    if (response.isSuccessful()) {
                        result = "API reachable (HTTP " + code + ").";
                    } else if (code == 401 || code == 403) {
                        result = "Server reachable; API requires sign-in (HTTP " + code + ").";
                    } else {
                        result = "Server responded, but returned HTTP " + code + ". Check the API path.";
                    }
                }
            } catch (IOException error) {
                result = "Cannot connect to this URL: " + error.getLocalizedMessage();
            }
            String testResult = result;
            new Handler(Looper.getMainLooper()).post(() ->
                    Toast.makeText(this, testResult, Toast.LENGTH_LONG).show());
        }, "api-url-test").start();
    }

    private void navigateToLogin() {
        Intent intent = new Intent(OnboardingActivity.this, LoginActivity.class);
        startActivity(intent);
        finish();
    }
}