package rw.rp.huye.elibrary.activities;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.ContextCompat;

import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.repository.BookRepository;
import rw.rp.huye.elibrary.utils.LibraryAssistant;

public class AiAssistantActivity extends AppCompatActivity {

    private LinearLayout layoutChatMessages;
    private ScrollView scrollChat;
    private EditText etChatMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_assistant);

        ImageButton btnBack = findViewById(R.id.btnBack);
        layoutChatMessages = findViewById(R.id.layoutChatMessages);
        scrollChat = findViewById(R.id.scrollChat);
        etChatMessage = findViewById(R.id.etChatMessage);
        AppCompatButton btnSendChat = findViewById(R.id.btnSendChat);

        TextView chipRecommend = findViewById(R.id.chipPromptRecommend);
        TextView chipCapstone = findViewById(R.id.chipPromptCapstone);
        TextView chipPdf = findViewById(R.id.chipPromptPdf);

        btnBack.setOnClickListener(v -> finish());

        BookRepository repo = BookRepository.getInstance(this);
        String name = repo.getLoggedInUserName();
        String role = repo.getUserRole();
        String year = repo.getAcademicYear();
        String dept = repo.getUserDepartment();

        String welcomeMsg = LibraryAssistant.getWelcomeMessage(name, role, year, dept);
        addAiMessage(welcomeMsg);

        btnSendChat.setOnClickListener(v -> sendMessage());

        if ("ROLE_LIBRARIAN".equalsIgnoreCase(role)) {
            if (chipRecommend != null) {
                chipRecommend.setText("📋 Pending Submissions Review");
                chipRecommend.setOnClickListener(v -> sendQuickPrompt("How do I review pending submissions?"));
            }
            if (chipCapstone != null) {
                chipCapstone.setText("📢 Post Student Alert");
                chipCapstone.setOnClickListener(v -> sendQuickPrompt("How do I post a notification for a student?"));
            }
            if (chipPdf != null) {
                chipPdf.setText("📚 Catalog Summary");
                chipPdf.setOnClickListener(v -> sendQuickPrompt("Show library catalog summary"));
            }
        } else if ("ROLE_STAFF".equalsIgnoreCase(role)) {
            if (chipRecommend != null) {
                chipRecommend.setText("📚 Teaching References");
                chipRecommend.setOnClickListener(v -> sendQuickPrompt("Recommend teaching textbooks for my department"));
            }
            if (chipCapstone != null) {
                chipCapstone.setText("📄 Upload Lecture Notes");
                chipCapstone.setOnClickListener(v -> sendQuickPrompt("How do I upload lecture notes and textbooks?"));
            }
            if (chipPdf != null) {
                chipPdf.setText("📄 Downloadable PDFs");
                chipPdf.setOnClickListener(v -> sendQuickPrompt("Show downloadable PDF textbooks"));
            }
        } else {
            if (chipRecommend != null) chipRecommend.setOnClickListener(v -> sendQuickPrompt("Recommend books for my course"));
            if (chipCapstone != null) {
                if ("Y4".equalsIgnoreCase(year)) {
                    chipCapstone.setText("🎓 Capstone Project Rules");
                    chipCapstone.setOnClickListener(v -> sendQuickPrompt("Capstone project submission guidelines"));
                } else if ("Y3".equalsIgnoreCase(year)) {
                    chipCapstone.setText("🎓 Final Year Project Rules");
                    chipCapstone.setOnClickListener(v -> sendQuickPrompt("Final year project submission guidelines"));
                } else {
                    chipCapstone.setOnClickListener(v -> sendQuickPrompt("Document submission guidelines"));
                }
            }
            if (chipPdf != null) chipPdf.setOnClickListener(v -> sendQuickPrompt("Show downloadable PDF textbooks"));
        }
    }

    private void sendQuickPrompt(String prompt) {
        etChatMessage.setText(prompt);
        sendMessage();
    }

    private void sendMessage() {
        String userQuery = etChatMessage.getText().toString().trim();
        if (TextUtils.isEmpty(userQuery)) return;

        addUserMessage(userQuery);
        etChatMessage.setText("");

        processAiQuery(userQuery);
    }

    private void processAiQuery(String userQuery) {
        BookRepository repo = BookRepository.getInstance(this);
        String department = repo.getUserDepartment();
        String year = repo.getAcademicYear();
        String role = repo.getUserRole();
        List<Book> cachedBooks = repo.getAllBooks();

        if (cachedBooks != null && !cachedBooks.isEmpty()) {
            String answer = LibraryAssistant.answerQuery(userQuery, cachedBooks, department, year, role);
            addAiMessage(answer);
        } else {
            repo.refreshBooks(new BookRepository.BooksCallback() {
                @Override
                public void onSuccess(List<Book> books) {
                    if (!isFinishing() && !isDestroyed()) {
                        String answer = LibraryAssistant.answerQuery(userQuery, books, department, year, role);
                        addAiMessage(answer);
                    }
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        String answer = LibraryAssistant.answerQuery(userQuery, null, department, year, role);
                        addAiMessage(answer);
                    }
                }
            });
        }
    }

    private void addUserMessage(String message) {
        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextColor(ContextCompat.getColor(this, R.color.white));
        tv.setBackgroundResource(R.drawable.bg_button_primary);
        tv.setPadding(28, 18, 28, 18);
        tv.setTextSize(14);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.END;
        params.topMargin = 14;
        tv.setLayoutParams(params);

        layoutChatMessages.addView(tv);
        scrollToBottom();
    }

    private void addAiMessage(String message) {
        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        tv.setBackgroundResource(R.drawable.bg_card);
        tv.setPadding(28, 18, 28, 18);
        tv.setTextSize(14);
        tv.setLineSpacing(4f, 1f);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.START;
        params.topMargin = 14;
        tv.setLayoutParams(params);

        layoutChatMessages.addView(tv);
        scrollToBottom();
    }

    private void scrollToBottom() {
        scrollChat.post(() -> scrollChat.fullScroll(ScrollView.FOCUS_DOWN));
    }
}