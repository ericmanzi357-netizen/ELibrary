package rw.rp.huye.elibrary.activities;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.fragments.ExploreFragment;
import rw.rp.huye.elibrary.fragments.HomeFragment;
import rw.rp.huye.elibrary.fragments.LibraryFragment;
import rw.rp.huye.elibrary.fragments.NotificationsFragment;
import rw.rp.huye.elibrary.fragments.ProfileFragment;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);

        // Load default fragment (HomeFragment)
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new HomeFragment())
                    .commit();
        }

        bottomNav.setOnItemSelectedListener(item -> {
            Fragment targetFragment;
            int itemId = item.getItemId();

            if (itemId == R.id.nav_home) {
                targetFragment = new HomeFragment();
            } else if (itemId == R.id.nav_explore) {
                targetFragment = new ExploreFragment();
            } else if (itemId == R.id.nav_library) {
                targetFragment = new LibraryFragment();
            } else if (itemId == R.id.nav_notifications) {
                targetFragment = new NotificationsFragment();
            } else if (itemId == R.id.nav_profile) {
                targetFragment = new ProfileFragment();
            } else {
                targetFragment = null;
            }

            if (targetFragment != null) {
                getSupportFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container, targetFragment)
                        .commit();
                return true;
            }
            return false;
        });
    }
}