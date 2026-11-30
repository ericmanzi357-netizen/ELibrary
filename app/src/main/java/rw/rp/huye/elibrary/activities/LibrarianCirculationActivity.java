package rw.rp.huye.elibrary.activities;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.BorrowingResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;

public class LibrarianCirculationActivity extends AppCompatActivity {

    private EditText etQrCodeInput;
    private LinearLayout layoutBorrowingsContainer;
    private final List<BorrowingResponse> requestList = new ArrayList<>();
    private Long selectedBorrowingId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_librarian_circulation);

        ImageButton btnBack = findViewById(R.id.btnBack);
        etQrCodeInput = findViewById(R.id.etQrCodeInput);
        AppCompatButton btnConfirmCollect = findViewById(R.id.btnConfirmCollect);
        AppCompatButton btnConfirmReturn = findViewById(R.id.btnConfirmReturn);
        layoutBorrowingsContainer = findViewById(R.id.layoutBorrowingsContainer);

        btnBack.setOnClickListener(v -> finish());
        btnConfirmCollect.setOnClickListener(v -> processQrAction(true));
        btnConfirmReturn.setOnClickListener(v -> processQrAction(false));
        loadBorrowings();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadBorrowings();
    }

    private void loadBorrowings() {
        RetrofitClient.getInstance().getApiService().getBorrowings().enqueue(new Callback<List<BorrowingResponse>>() {
            @Override
            public void onResponse(Call<List<BorrowingResponse>> call, Response<List<BorrowingResponse>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    showMessage(errorMessage(response));
                    return;
                }
                requestList.clear();
                requestList.addAll(response.body());
                renderRequests();
            }

            @Override
            public void onFailure(Call<List<BorrowingResponse>> call, Throwable error) {
                showMessage(error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage());
            }
        });
    }

    private void processQrAction(boolean collect) {
        String qrCode = etQrCodeInput.getText().toString().trim();
        if (TextUtils.isEmpty(qrCode)) {
            etQrCodeInput.setError(collect
                    ? "Scan or enter physical copy QR code (e.g. ECA-001) to collect"
                    : "Scan or enter physical copy QR code to confirm return");
            etQrCodeInput.requestFocus();
            return;
        }

        BorrowingResponse selected = findSelectedBorrowing();
        if (selected == null) {
            for (BorrowingResponse item : requestList) {
                if (collect && "APPROVED".equalsIgnoreCase(item.getStatus())) {
                    selected = item;
                    selectedBorrowingId = item.getId();
                    break;
                } else if (!collect && ("COLLECTED".equalsIgnoreCase(item.getStatus()) || "OVERDUE".equalsIgnoreCase(item.getStatus()))) {
                    if (qrCode.equalsIgnoreCase(item.getQrCodeData()) || selected == null) {
                        selected = item;
                        selectedBorrowingId = item.getId();
                        if (qrCode.equalsIgnoreCase(item.getQrCodeData())) break;
                    }
                }
            }
        }

        if (selected == null) {
            showMessage(collect
                    ? "No approved request available for collection. Select a request or check copy QR code."
                    : "No collected or overdue request found for return.");
            return;
        }

        if (collect && !"APPROVED".equalsIgnoreCase(selected.getStatus())) {
            showMessage("Only an approved request (status APPROVED) can be collected with a QR code.");
            return;
        }

        if (!collect && !"COLLECTED".equalsIgnoreCase(selected.getStatus())
                && !"OVERDUE".equalsIgnoreCase(selected.getStatus())) {
            showMessage("Select a collected or overdue borrowing to return with QR code.");
            return;
        }

        Call<BorrowingResponse> call = collect
                ? RetrofitClient.getInstance().getApiService().collectBook(qrCode, selected.getId())
                : RetrofitClient.getInstance().getApiService().returnBook(selected.getId(), qrCode);

        executeAction(call, collect
                ? "✓ Book collection recorded via QR Code (" + qrCode + ")."
                : "✓ Book return recorded via QR Code (" + qrCode + ").");
    }

    private void approveBorrowing(BorrowingResponse borrowing) {
        RetrofitClient.getInstance().getApiService().approveBorrowing(borrowing.getId())
                .enqueue(new Callback<BorrowingResponse>() {
                    @Override
                    public void onResponse(Call<BorrowingResponse> call, Response<BorrowingResponse> response) {
                        if (!response.isSuccessful()) {
                            showMessage(errorMessage(response));
                            return;
                        }
                        showMessage("Borrowing request approved.");
                        loadBorrowings();
                    }

                    @Override
                    public void onFailure(Call<BorrowingResponse> call, Throwable error) {
                        showMessage(error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage());
                    }
                });
    }

    private void executeAction(Call<BorrowingResponse> call, String successMessage) {
        call.enqueue(new Callback<BorrowingResponse>() {
            @Override
            public void onResponse(Call<BorrowingResponse> action, Response<BorrowingResponse> response) {
                if (!response.isSuccessful()) {
                    showMessage(errorMessage(response));
                    return;
                }
                etQrCodeInput.setText("");
                showMessage(successMessage);
                loadBorrowings();
            }

            @Override
            public void onFailure(Call<BorrowingResponse> action, Throwable error) {
                showMessage(error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage());
            }
        });
    }

    private void renderRequests() {
        layoutBorrowingsContainer.removeAllViews();
        if (requestList.isEmpty()) {
            TextView emptyState = new TextView(this);
            emptyState.setText("No borrowing records are available.");
            emptyState.setTextColor(getColor(R.color.text_secondary));
            emptyState.setPadding(12, 16, 12, 16);
            layoutBorrowingsContainer.addView(emptyState);
            return;
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (BorrowingResponse item : requestList) {
            View card = inflater.inflate(R.layout.item_book_card, layoutBorrowingsContainer, false);
            TextView tvTitle = card.findViewById(R.id.tvTitle);
            TextView tvBorrower = card.findViewById(R.id.tvAuthorYear);
            TextView tvStatus = card.findViewById(R.id.tvCategoryTag);
            TextView tvAction = card.findViewById(R.id.tvFileSize);

            tvTitle.setText(item.getBookTitle());
            String qrTag = TextUtils.isEmpty(item.getQrCodeData()) ? "" : " • QR: " + item.getQrCodeData();
            tvBorrower.setText("Request #" + item.getId() + " • " + item.getBorrowerName() + qrTag);
            tvStatus.setText(item.getStatus());

            if ("PENDING".equalsIgnoreCase(item.getStatus())) {
                tvAction.setText("Approve");
                tvAction.setOnClickListener(v -> approveBorrowing(item));
            } else if ("APPROVED".equalsIgnoreCase(item.getStatus())) {
                tvAction.setText("Scan QR Collect");
                tvAction.setOnClickListener(v -> {
                    selectedBorrowingId = item.getId();
                    showMessage("Selected request #" + item.getId() + " for QR collection.");
                });
            } else if ("COLLECTED".equalsIgnoreCase(item.getStatus()) || "OVERDUE".equalsIgnoreCase(item.getStatus())) {
                tvAction.setText("Scan QR Return");
                tvAction.setOnClickListener(v -> {
                    selectedBorrowingId = item.getId();
                    if (!TextUtils.isEmpty(item.getQrCodeData())) {
                        etQrCodeInput.setText(item.getQrCodeData());
                    }
                    showMessage("Selected request #" + item.getId() + " for QR return.");
                });
            } else {
                tvAction.setText(item.getStatus());
            }

            card.setOnClickListener(v -> {
                selectedBorrowingId = item.getId();
                if (!TextUtils.isEmpty(item.getQrCodeData())) {
                    etQrCodeInput.setText(item.getQrCodeData());
                }
                showMessage("Selected request #" + item.getId());
            });

            layoutBorrowingsContainer.addView(card);
        }
    }

    private BorrowingResponse findSelectedBorrowing() {
        for (BorrowingResponse item : requestList) {
            if (item.getId() != null && item.getId().equals(selectedBorrowingId)) return item;
        }
        return null;
    }

    private String errorMessage(Response<?> response) {
        try {
            if (response.errorBody() != null) return response.errorBody().string();
        } catch (IOException ignored) {
            return "The circulation request failed. Please try again.";
        }
        return "The circulation request failed (HTTP " + response.code() + ").";
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}