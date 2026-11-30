package rw.rp.huye.elibrary.fragments;

import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.adapters.NotificationAdapter;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.BorrowingResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.NotificationItem;
import rw.rp.huye.elibrary.repository.BookRepository;

public class NotificationsFragment extends Fragment {

    private NotificationAdapter adapter;
    private TextView emptyView;
    private TextView btnClearAllNotifications;
    private final List<NotificationItem> allNotifications = new ArrayList<>();

    public NotificationsFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_notifications, container, false);
        RecyclerView recyclerView = view.findViewById(R.id.recyclerViewNotifications);
        emptyView = view.findViewById(R.id.tvNotificationsEmpty);
        btnClearAllNotifications = view.findViewById(R.id.btnClearAllNotifications);

        adapter = new NotificationAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);

        if (getContext() != null) {
            BookRepository repo = BookRepository.getInstance(getContext());
            boolean isStudentInterface = !"ROLE_LIBRARIAN".equalsIgnoreCase(repo.getUserRole());
            if (isStudentInterface) {
                adapter.setDeleteListener(item -> confirmDeleteNotification(item));
                if (btnClearAllNotifications != null) {
                    btnClearAllNotifications.setOnClickListener(v -> confirmClearAllNotifications());
                }
            } else {
                adapter.setDeleteListener(null);
                if (btnClearAllNotifications != null) {
                    btnClearAllNotifications.setVisibility(View.GONE);
                }
            }
        }

        androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipeRefresh = view.findViewById(R.id.swipeRefreshNotifications);
        if (swipeRefresh != null) {
            swipeRefresh.setOnRefreshListener(() -> loadNotifications(swipeRefresh));
        }

        loadNotifications();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadNotifications();
    }

    private void loadNotifications() {
        loadNotifications(null);
    }

    private void loadNotifications(@Nullable androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe) {
        if (getContext() == null || adapter == null) return;

        allNotifications.clear();
        BookRepository repo = BookRepository.getInstance(getContext());
        String userId = repo.getUserId();
        String studentId = repo.getStudentId();
        String role = repo.getUserRole();
        String year = repo.getAcademicYear();
        Set<String> dismissedKeys = getDismissedNotificationKeys();

        // 1. Fetch Custom Targeted Librarian Notifications
        List<NotificationItem> customNotifs = rw.rp.huye.elibrary.repository.CustomNotificationRepository
                .getNotificationsForUser(getContext(), userId, studentId, role, year);
        for (NotificationItem item : customNotifs) {
            if (item != null && !dismissedKeys.contains(item.getId())) {
                allNotifications.add(item);
            }
        }

        // 1. Fetch Borrowing Notifications
        Call<List<BorrowingResponse>> borrowCall = userId != null && !userId.isEmpty()
                ? RetrofitClient.getInstance().getApiService().getUserBorrowings(userId)
                : RetrofitClient.getInstance().getApiService().getBorrowings();

        borrowCall.enqueue(new Callback<List<BorrowingResponse>>() {
            @Override
            public void onResponse(Call<List<BorrowingResponse>> call, Response<List<BorrowingResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    for (BorrowingResponse b : response.body()) {
                        if (b == null) continue;
                        String status = b.getStatus() == null ? "" : b.getStatus().toUpperCase();
                        String title = b.getBookTitle() == null ? "Book Request" : b.getBookTitle();
                        String qr = TextUtils.isEmpty(b.getQrCodeData()) ? "" : " • QR: " + b.getQrCodeData();
                        String date = b.getRelevantDate();
                        String itemKey = b.getId() + "_" + status;

                        if (dismissedKeys.contains(itemKey)) continue;

                        if ("APPROVED".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "🎉 Book Borrow Approved!",
                                    "Your request for \"" + title + "\" has been approved! Visit the RP Huye Library QR desk to collect your physical book.",
                                    date,
                                    "BORROW_APPROVED",
                                    b.getBookCoverUrl(),
                                    b.toBook()
                            ));
                        } else if ("COLLECTED".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "📚 Book Collected (Active Loan)",
                                    "Physical book \"" + title + "\" is currently in your possession" + qr + ".",
                                    date,
                                    "BORROW_COLLECTED",
                                    b.getBookCoverUrl(),
                                    b.toBook()
                            ));
                        } else if ("OVERDUE".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "⚠️ Overdue Book Return Notice",
                                    "Physical book \"" + title + "\" is overdue. Please return it to the RP Huye library desk immediately.",
                                    date,
                                    "BORROW_OVERDUE",
                                    b.getBookCoverUrl(),
                                    b.toBook()
                            ));
                        } else if ("PENDING".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "📋 Borrow Request Submitted",
                                    "Request #" + b.getId() + " for \"" + title + "\" is pending librarian review.",
                                    date,
                                    "BORROW_PENDING",
                                    b.getBookCoverUrl(),
                                    b.toBook()
                            ));
                        }
                    }
                }
                loadSubmissionNotifications(role, dismissedKeys, swipe);
            }

            @Override
            public void onFailure(Call<List<BorrowingResponse>> call, Throwable t) {
                if (!isAdded()) return;
                loadSubmissionNotifications(role, dismissedKeys, swipe);
            }
        });
    }

    private void loadSubmissionNotifications(String role, Set<String> dismissedKeys, @Nullable androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe) {
        Call<List<BookResponse>> subCall = "ROLE_LIBRARIAN".equalsIgnoreCase(role)
                ? RetrofitClient.getInstance().getApiService().getPendingBookApprovals()
                : RetrofitClient.getInstance().getApiService().getMySubmissions();

        subCall.enqueue(new Callback<List<BookResponse>>() {
            @Override
            public void onResponse(Call<List<BookResponse>> call, Response<List<BookResponse>> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    for (BookResponse sub : response.body()) {
                        if (sub == null) continue;
                        String status = sub.getApprovalStatus() == null ? "" : sub.getApprovalStatus().toUpperCase();
                        String title = sub.toBook().getTitle();
                        String itemKey = "sub_" + sub.getId() + "_" + status;

                        if (dismissedKeys.contains(itemKey)) continue;

                        if ("APPROVED".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "✅ Academic Submission Approved",
                                    "\"" + title + "\" was approved and is now published in the library catalog.",
                                    "",
                                    "SUBMISSION_APPROVED",
                                    sub.getCoverImageUrl(),
                                    sub.toBook()
                            ));
                        } else if ("REJECTED".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "❌ Submission Update",
                                    "\"" + title + "\" was not approved. Contact library staff for feedback.",
                                    "",
                                    "SUBMISSION_REJECTED",
                                    sub.getCoverImageUrl(),
                                    sub.toBook()
                            ));
                        } else if ("PENDING_APPROVAL".equalsIgnoreCase(status)) {
                            allNotifications.add(new NotificationItem(
                                    itemKey,
                                    "📄 Submission Pending Review",
                                    "\"" + title + "\" is currently awaiting review by RP Huye library staff.",
                                    "",
                                    "SUBMISSION_PENDING",
                                    sub.getCoverImageUrl(),
                                    sub.toBook()
                            ));
                        }
                    }
                }
                updateUi(swipe);
            }

            @Override
            public void onFailure(Call<List<BookResponse>> call, Throwable t) {
                if (!isAdded()) return;
                updateUi(swipe);
            }
        });
    }

    private void confirmDeleteNotification(NotificationItem item) {
        if (getContext() == null || item == null) return;
        new AlertDialog.Builder(getContext())
                .setTitle("Remove Notification?")
                .setMessage("Remove this notification from your notifications list?")
                .setPositiveButton("Remove", (dialog, which) -> {
                    dismissNotificationKey(item.getId());
                    allNotifications.remove(item);
                    updateUi(null);
                    Toast.makeText(getContext(), "Notification removed.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmClearAllNotifications() {
        if (getContext() == null || allNotifications.isEmpty()) return;
        new AlertDialog.Builder(getContext())
                .setTitle("Clear All Notifications?")
                .setMessage("Are you sure you want to clear all notifications?")
                .setPositiveButton("Clear All", (dialog, which) -> {
                    for (NotificationItem item : allNotifications) {
                        dismissNotificationKey(item.getId());
                    }
                    allNotifications.clear();
                    updateUi(null);
                    Toast.makeText(getContext(), "All notifications cleared.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private Set<String> getDismissedNotificationKeys() {
        if (getContext() == null) return new HashSet<>();
        String userId = BookRepository.getInstance(getContext()).getUserId();
        String key = "dismissed_notifications_" + (TextUtils.isEmpty(userId) ? "guest" : userId);
        return getContext().getSharedPreferences("elibrary_prefs", Context.MODE_PRIVATE)
                .getStringSet(key, new HashSet<>());
    }

    private void dismissNotificationKey(String notificationKey) {
        if (getContext() == null || TextUtils.isEmpty(notificationKey)) return;
        String userId = BookRepository.getInstance(getContext()).getUserId();
        String key = "dismissed_notifications_" + (TextUtils.isEmpty(userId) ? "guest" : userId);
        Set<String> dismissed = new HashSet<>(getDismissedNotificationKeys());
        dismissed.add(notificationKey);
        getContext().getSharedPreferences("elibrary_prefs", Context.MODE_PRIVATE)
                .edit().putStringSet(key, dismissed).apply();
    }

    private void updateUi(@Nullable androidx.swiperefreshlayout.widget.SwipeRefreshLayout swipe) {
        adapter.setNotifications(allNotifications);
        if (emptyView != null) {
            emptyView.setText("No notifications yet.");
            emptyView.setVisibility(allNotifications.isEmpty() ? View.VISIBLE : View.GONE);
        }
        if (btnClearAllNotifications != null) {
            BookRepository repo = getContext() == null ? null : BookRepository.getInstance(getContext());
            boolean isStudentInterface = repo != null && !"ROLE_LIBRARIAN".equalsIgnoreCase(repo.getUserRole());
            btnClearAllNotifications.setVisibility(isStudentInterface && !allNotifications.isEmpty() ? View.VISIBLE : View.GONE);
        }
        if (swipe != null) swipe.setRefreshing(false);
    }
}