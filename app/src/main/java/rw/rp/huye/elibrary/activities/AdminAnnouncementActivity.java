package rw.rp.huye.elibrary.activities;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.api.UserResponse;
import rw.rp.huye.elibrary.repository.CustomNotificationRepository;

public class AdminAnnouncementActivity extends AppCompatActivity {

    private Spinner spinnerTargetAudience;
    private LinearLayout layoutSelectStudent;
    private Spinner spinnerSelectStudent;
    private Spinner spinnerCategory;
    private EditText etTitle;
    private EditText etBody;

    private final List<UserResponse> studentList = new ArrayList<>();
    private final List<String> studentDisplayNames = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_announcement);

        ImageButton btnBack = findViewById(R.id.btnBack);
        spinnerTargetAudience = findViewById(R.id.spinnerTargetAudience);
        layoutSelectStudent = findViewById(R.id.layoutSelectStudent);
        spinnerSelectStudent = findViewById(R.id.spinnerSelectStudent);
        spinnerCategory = findViewById(R.id.spinnerAnnouncementCategory);
        etTitle = findViewById(R.id.etAnnouncementTitle);
        etBody = findViewById(R.id.etAnnouncementBody);
        AppCompatButton btnSend = findViewById(R.id.btnSendAnnouncement);

        String[] audiences = new String[]{
                "📢 All Students & Staff (Broadcast)",
                "🎯 Specific Student (Customization Needed)",
                "🎓 Year 3 Students (Final Year Projects)",
                "🎓 Year 4 Students (Capstone Projects)"
        };
        ArrayAdapter<String> audienceAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, audiences);
        spinnerTargetAudience.setAdapter(audienceAdapter);

        spinnerTargetAudience.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                boolean showStudentPicker = position == 1;
                layoutSelectStudent.setVisibility(showStudentPicker ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        String[] categories = new String[]{
                "⚠️ Customization Required",
                "📄 Document Revision Needed",
                "📢 General Announcement",
                "ℹ️ Library Notice"
        };
        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(catAdapter);

        btnBack.setOnClickListener(v -> finish());
        btnSend.setOnClickListener(v -> attemptSend());

        loadStudentsList();
    }

    private void loadStudentsList() {
        RetrofitClient.getInstance().getApiService().getUsers().enqueue(new Callback<List<UserResponse>>() {
            @Override
            public void onResponse(Call<List<UserResponse>> call, Response<List<UserResponse>> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                studentList.clear();
                studentDisplayNames.clear();

                for (UserResponse u : response.body()) {
                    if (u == null) continue;
                    studentList.add(u);
                    String name = u.getFullName() == null ? "User #" + u.getId() : u.getFullName();
                    String sid = u.getStudentId() == null ? "No ID" : u.getStudentId();
                    String dept = u.getDepartment() == null ? "" : " • " + u.getDepartment();
                    studentDisplayNames.add(name + " (ID: " + sid + dept + ")");
                }

                if (studentDisplayNames.isEmpty()) {
                    studentDisplayNames.add("No registered students found");
                }

                ArrayAdapter<String> studentAdapter = new ArrayAdapter<>(AdminAnnouncementActivity.this,
                        android.R.layout.simple_spinner_dropdown_item, studentDisplayNames);
                spinnerSelectStudent.setAdapter(studentAdapter);
            }

            @Override
            public void onFailure(Call<List<UserResponse>> call, Throwable t) {
            }
        });
    }

    private void attemptSend() {
        String title = etTitle.getText().toString().trim();
        String body = etBody.getText().toString().trim();
        int audiencePos = spinnerTargetAudience.getSelectedItemPosition();
        String catSelection = spinnerCategory.getSelectedItem().toString();

        if (TextUtils.isEmpty(title)) {
            etTitle.setError("Title is required");
            etTitle.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(body)) {
            etBody.setError("Message body is required");
            etBody.requestFocus();
            return;
        }

        String targetGroup = "ALL";
        String targetUserId = "";
        String targetStudentId = "";

        if (audiencePos == 1) {
            targetGroup = "STUDENT_SPECIFIC";
            int selectedStudentPos = spinnerSelectStudent.getSelectedItemPosition();
            if (selectedStudentPos >= 0 && selectedStudentPos < studentList.size()) {
                UserResponse selectedStudent = studentList.get(selectedStudentPos);
                targetUserId = selectedStudent.getId() == null ? "" : String.valueOf(selectedStudent.getId());
                targetStudentId = selectedStudent.getStudentId() == null ? "" : selectedStudent.getStudentId();
            }
        } else if (audiencePos == 2) {
            targetGroup = "Y3";
        } else if (audiencePos == 3) {
            targetGroup = "Y4";
        }

        String notifType = "ANNOUNCEMENT";
        if (catSelection.contains("Customization")) {
            notifType = "CUSTOMIZATION_REQUIRED";
        } else if (catSelection.contains("Revision")) {
            notifType = "SUBMISSION_REVISION";
        }

        String dateStr = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date());

        CustomNotificationRepository.sendNotification(
                this,
                title,
                body,
                notifType,
                targetUserId,
                targetStudentId,
                targetGroup,
                dateStr
        );

        String targetLabel = audiencePos == 1 ? "selected student" : "target audience";
        Toast.makeText(this, "Notification sent to " + targetLabel + " successfully!", Toast.LENGTH_LONG).show();
        finish();
    }
}