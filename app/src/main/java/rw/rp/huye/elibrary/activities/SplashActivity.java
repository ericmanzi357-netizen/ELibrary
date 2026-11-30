package rw.rp.huye.elibrary.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.repository.BookRepository;

public class SplashActivity extends AppCompatActivity {

    private static final int SPLASH_DURATION = 2000; // 2 seconds delay

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        RetrofitClient.initialize(this);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            BookRepository repo = BookRepository.getInstance(SplashActivity.this);
            Class<?> targetActivity;
            if (repo.isLoggedIn()) {
                targetActivity = MainActivity.class;
            } else {
                targetActivity = OnboardingActivity.class;
            }
            Intent intent = new Intent(SplashActivity.this, targetActivity);
            startActivity(intent);
            finish();
        }, SPLASH_DURATION);
    }
}