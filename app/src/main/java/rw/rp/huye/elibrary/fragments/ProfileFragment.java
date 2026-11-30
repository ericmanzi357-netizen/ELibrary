package rw.rp.huye.elibrary.fragments;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;

import java.io.File;
import java.util.List;
import java.util.Locale;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.activities.LoginActivity;
import rw.rp.huye.elibrary.api.ApiEndpoint;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.repository.BookActivityHistory;
import rw.rp.huye.elibrary.repository.BookRepository;

public class ProfileFragment extends Fragment {

    private ImageView ivProfileAvatar;
    private TextView tvProfileName;
    private TextView tvProfileStudentId;
    private TextView tvProfileDepartment;
    private TextView tvStatSavedCount;
    private TextView tvStatOfflineCount;
    private TextView tvStatCompletedCount;

    private ActivityResultLauncher<Intent> avatarPickerLauncher;

    public ProfileFragment() {
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        avatarPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Uri selectedUri = result.getData().getData();
                        if (selectedUri != null && getContext() != null) {
                            rememberPermission(result.getData(), selectedUri);
                            BookRepository.getInstance(getContext()).setProfileImageUri(selectedUri.toString());
                            loadProfileAvatar(selectedUri.toString());
                            Toast.makeText(getContext(), "Profile picture updated!", Toast.LENGTH_SHORT).show();
                        }
                    }
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_profile, container, false);

        ivProfileAvatar = view.findViewById(R.id.ivProfileAvatar);
        TextView btnUploadAvatar = view.findViewById(R.id.btnUploadAvatar);

        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileStudentId = view.findViewById(R.id.tvProfileStudentId);
        tvProfileDepartment = view.findViewById(R.id.tvProfileDepartment);

        tvStatSavedCount = view.findViewById(R.id.tvStatSavedCount);
        tvStatOfflineCount = view.findViewById(R.id.tvStatOfflineCount);
        tvStatCompletedCount = view.findViewById(R.id.tvStatCompletedCount);

        TextView btnAccountSettings = view.findViewById(R.id.btnAccountSettings);
        TextView btnOfflineDownloads = view.findViewById(R.id.btnOfflineDownloads);
        TextView btnHelpSupport = view.findViewById(R.id.btnHelpSupport);
        TextView btnServerSettings = view.findViewById(R.id.btnServerSettings);
        TextView btnSubmitDocument = view.findViewById(R.id.btnSubmitDocument);
        Button btnSignOut = view.findViewById(R.id.btnSignOut);

        View.OnClickListener pickAvatar = v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            avatarPickerLauncher.launch(intent);
        };

        if (ivProfileAvatar != null) ivProfileAvatar.setOnClickListener(pickAvatar);
        if (btnUploadAvatar != null) btnUploadAvatar.setOnClickListener(pickAvatar);

        updateProfileDisplay();
        updateLiveStats();
        loadProfileAvatar(null);

        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefreshProfile = view.findViewById(R.id.swipeRefreshProfile);
        if (swipeRefreshProfile != null) {
            swipeRefreshProfile.setOnRefreshListener(() -> {
                updateProfileDisplay();
                updateLiveStats();
                loadProfileAvatar(null);
                swipeRefreshProfile.setRefreshing(false);
            });
        }

        if (btnAccountSettings != null) {
            btnAccountSettings.setOnClickListener(v -> showEditProfileDialog());
        }

        if (btnOfflineDownloads != null) {
            btnOfflineDownloads.setOnClickListener(v -> showOfflineStorageDialog());
        }

        if (btnHelpSupport != null) {
            btnHelpSupport.setOnClickListener(v -> showHelpSupportDialog());
        }

        if (btnServerSettings != null) {
            btnServerSettings.setOnClickListener(v -> showServerIpDialog());
        }

        if (btnSubmitDocument != null) {
            btnSubmitDocument.setOnClickListener(v -> {
                if (getContext() != null) {
                    BookRepository repo = BookRepository.getInstance(getContext());
                    String role = repo.getUserRole();
                    String year = repo.getAcademicYear();
                    if ("ROLE_STUDENT".equalsIgnoreCase(role) && !"Y3".equalsIgnoreCase(year) && !"Y4".equalsIgnoreCase(year)) {
                        Toast.makeText(getContext(),
                                "Document submission is restricted to Y3 (Final Year Project), Y4 (Capstone Project), and Academic Staff (Textbook & Lecture Notes).",
                                Toast.LENGTH_LONG).show();
                    } else {
                        startActivity(new Intent(getContext(), rw.rp.huye.elibrary.activities.SubmitDocumentActivity.class));
                    }
                }
            });
        }

        if (btnSignOut != null) {
            btnSignOut.setOnClickListener(v -> {
                if (getContext() == null) return;
                new AlertDialog.Builder(getContext())
                        .setTitle("Sign Out")
                        .setMessage("Are you sure you want to sign out of your RP Huye E-Library account?")
                        .setPositiveButton("Sign Out", (dialog, which) -> {
                            BookRepository.getInstance(getContext()).logout();
                            Toast.makeText(getContext(), "Signed out successfully", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(getContext(), LoginActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        updateProfileDisplay();
        updateLiveStats();
        loadProfileAvatar(null);
    }

    private void updateProfileDisplay() {
        if (getContext() == null) return;
        BookRepository repository = BookRepository.getInstance(getContext());
        String userName = repository.getLoggedInUserName();
        if (tvProfileName != null) {
            tvProfileName.setText(userName);
        }
        if (tvProfileStudentId != null) {
            String label = "ROLE_STUDENT".equalsIgnoreCase(repository.getUserRole()) ? "Student ID: " : "Staff ID: ";
            tvProfileStudentId.setText(label + (repository.getStudentId() == null ? "" : repository.getStudentId()));
        }
        if (tvProfileDepartment != null) {
            String department = repository.getUserDepartment();
            String year = repository.getAcademicYear();
            String details = TextUtils.isEmpty(department) ? "General Studies" : department;
            if (year != null && !"N/A".equalsIgnoreCase(year)) details += " • " + year;
            tvProfileDepartment.setText(details);
        }
    }

    private void loadProfileAvatar(String uriString) {
        if (ivProfileAvatar == null || getContext() == null) return;
        if (TextUtils.isEmpty(uriString)) {
            uriString = BookRepository.getInstance(getContext()).getProfileImageUri();
        }
        if (!TextUtils.isEmpty(uriString)) {
            Glide.with(this)
                    .load(Uri.parse(uriString))
                    .placeholder(R.drawable.rp_huye_college_logo)
                    .error(R.drawable.rp_huye_college_logo)
                    .into(ivProfileAvatar);
        }
    }

    private void updateLiveStats() {
        if (getContext() == null) return;
        BookRepository repo = BookRepository.getInstance(getContext());
        int savedCount = repo.getBookmarkedBooks().size();
        int offlineCount = BookActivityHistory.getCompletedDownloadBookIds(getContext()).size();
        int completedCount = BookActivityHistory.getReadBookIds(getContext()).size();

        if (tvStatSavedCount != null) tvStatSavedCount.setText(String.valueOf(savedCount));
        if (tvStatOfflineCount != null) tvStatOfflineCount.setText(String.valueOf(offlineCount));
        if (tvStatCompletedCount != null) tvStatCompletedCount.setText(String.valueOf(completedCount));
    }

    private void showEditProfileDialog() {
        if (getContext() == null) return;
        BookRepository repo = BookRepository.getInstance(getContext());

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, 10, padding, 0);

        // 1. Full Name
        TextView lblName = new TextView(getContext());
        lblName.setText("Full Name");
        lblName.setTextSize(12);
        content.addView(lblName);

        EditText etName = new EditText(getContext());
        etName.setText(repo.getLoggedInUserName());
        etName.setSingleLine(true);
        content.addView(etName);

        // 2. Department
        TextView lblDept = new TextView(getContext());
        lblDept.setText("Department");
        lblDept.setTextSize(12);
        lblDept.setPadding(0, 16, 0, 0);
        content.addView(lblDept);

        EditText etDept = new EditText(getContext());
        etDept.setText(repo.getUserDepartment() == null ? "" : repo.getUserDepartment());
        etDept.setSingleLine(true);
        content.addView(etDept);

        // 3. Academic Level / Year
        TextView lblYear = new TextView(getContext());
        lblYear.setText("Academic Level");
        lblYear.setTextSize(12);
        lblYear.setPadding(0, 16, 0, 0);
        content.addView(lblYear);

        Spinner spinnerYear = new Spinner(getContext());
        String[] yearOptions = new String[]{"Y1", "Y2", "Y3", "Y4", "Short Course", "N/A (Staff)"};
        ArrayAdapter<String> yearAdapter = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_dropdown_item, yearOptions);
        spinnerYear.setAdapter(yearAdapter);
        String currentYear = repo.getAcademicYear();
        for (int i = 0; i < yearOptions.length; i++) {
            if (yearOptions[i].equalsIgnoreCase(currentYear)) {
                spinnerYear.setSelection(i);
                break;
            }
        }
        content.addView(spinnerYear);

        // 4. Email
        TextView lblEmail = new TextView(getContext());
        lblEmail.setText("Email Address");
        lblEmail.setTextSize(12);
        lblEmail.setPadding(0, 16, 0, 0);
        content.addView(lblEmail);

        EditText etEmail = new EditText(getContext());
        etEmail.setText(repo.getUserEmail() == null ? "" : repo.getUserEmail());
        etEmail.setSingleLine(true);
        content.addView(etEmail);

        new AlertDialog.Builder(getContext())
                .setTitle("✏️ Edit Profile Info")
                .setView(content)
                .setPositiveButton("Save Changes", (dialog, which) -> {
                    String newName = etName.getText().toString().trim();
                    String newDept = etDept.getText().toString().trim();
                    String newYear = spinnerYear.getSelectedItem().toString();
                    String newEmail = etEmail.getText().toString().trim();

                    if (TextUtils.isEmpty(newName)) {
                        Toast.makeText(getContext(), "Full name cannot be empty.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    repo.updateUserProfileInfo(newName, newDept, newYear, newEmail);
                    updateProfileDisplay();
                    Toast.makeText(getContext(), "Profile details updated successfully!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showOfflineStorageDialog() {
        if (getContext() == null) return;
        File pdfDir = new File(getContext().getCacheDir(), "pdfs");
        long cacheSizeBytes = 0;
        int fileCount = 0;
        if (pdfDir.exists() && pdfDir.isDirectory()) {
            File[] files = pdfDir.listFiles();
            if (files != null) {
                fileCount = files.length;
                for (File f : files) cacheSizeBytes += f.length();
            }
        }
        List<String> downloads = BookActivityHistory.getCompletedDownloadBookIds(getContext());
        int totalDownloaded = downloads.size();

        String sizeFormatted;
        if (cacheSizeBytes >= 1024 * 1024) {
            sizeFormatted = String.format(Locale.getDefault(), "%.1f MB", cacheSizeBytes / (1024.0 * 1024.0));
        } else {
            sizeFormatted = String.format(Locale.getDefault(), "%d KB", cacheSizeBytes / 1024);
        }

        String msg = String.format(Locale.getDefault(),
                "💾 Completed PDF Downloads: %d file(s)\n" +
                "📦 Cached PDF Storage: %d file(s) (%s)\n\n" +
                "Offline PDFs are stored securely on your device for reading without internet connection.",
                totalDownloaded, fileCount, sizeFormatted);

        final long totalBytes = cacheSizeBytes;
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext())
                .setTitle("Manage Offline Storage")
                .setMessage(msg)
                .setPositiveButton("OK", null);

        if (totalBytes > 0 || fileCount > 0) {
            builder.setNeutralButton("Clear PDF Cache", (dialog, which) -> {
                if (pdfDir.exists() && pdfDir.isDirectory()) {
                    File[] files = pdfDir.listFiles();
                    if (files != null) {
                        for (File f : files) {
                            if (f != null && f.isFile()) {
                                boolean ignored = f.delete();
                            }
                        }
                    }
                }
                Toast.makeText(getContext(), "Offline PDF cache cleared.", Toast.LENGTH_SHORT).show();
                updateLiveStats();
            });
        }

        builder.show();
    }

    private void showHelpSupportDialog() {
        if (getContext() == null) return;
        String message = "🏛️ RP Huye Campus Library Support Desk\n\n" +
                "📍 Location: Main Campus Library, 1st Floor\n\n" +
                "🕒 Operating Hours:\n" +
                "• Monday – Friday: 08:00 AM – 09:00 PM\n" +
                "• Saturday: 09:00 AM – 05:00 PM\n" +
                "• Sunday: Closed\n\n" +
                "✉️ Support Email: library.support@rp.ac.rw\n" +
                "📞 Support Hotline: +250 788 123 456";

        new AlertDialog.Builder(getContext())
                .setTitle("Help & Library Support")
                .setMessage(message)
                .setPositiveButton("Email Support", (dialog, which) -> {
                    Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
                    emailIntent.setData(Uri.parse("mailto:library.support@rp.ac.rw"));
                    emailIntent.putExtra(Intent.EXTRA_SUBJECT, "RP Huye E-Library Support Request");
                    try {
                        startActivity(Intent.createChooser(emailIntent, "Send Email Support"));
                    } catch (Exception e) {
                        Toast.makeText(getContext(), "Email client unavailable.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Call Helpline", (dialog, which) -> {
                    Intent callIntent = new Intent(Intent.ACTION_DIAL);
                    callIntent.setData(Uri.parse("tel:+250788123456"));
                    try {
                        startActivity(callIntent);
                    } catch (Exception e) {
                        Toast.makeText(getContext(), "Phone dialer unavailable.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showServerIpDialog() {
        if (getContext() == null) return;
        EditText urlInput = new EditText(getContext());
        urlInput.setSingleLine(true);
        urlInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setHint("http://192.168.1.10:8081/api/");
        urlInput.setText(ApiEndpoint.getBaseUrl(getContext()));
        urlInput.setSelection(urlInput.getText().length());

        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = (int) (24 * getResources().getDisplayMetrics().density);
        content.setPadding(horizontalPadding, 0, horizontalPadding, 0);
        content.addView(urlInput);

        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setTitle("Server IP & Network Settings")
                .setMessage("Enter your PC's IP address and port (e.g. http://192.168.1.5:8081/api/).")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    String normalized = ApiEndpoint.normalizeBaseUrl(urlInput.getText().toString());
                    RetrofitClient.setBaseUrl(getContext(), normalized);
                    Toast.makeText(getContext(), "Server IP updated successfully.", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                } catch (IllegalArgumentException error) {
                    urlInput.setError(error.getMessage());
                }
            });
        });
        dialog.show();
    }

    private void rememberPermission(Intent resultData, Uri uri) {
        if (uri == null || getContext() == null) return;
        int flags = resultData.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
        if (flags != 0) {
            try {
                getContext().getContentResolver().takePersistableUriPermission(uri, flags);
            } catch (SecurityException ignored) {
            }
        }
    }
}