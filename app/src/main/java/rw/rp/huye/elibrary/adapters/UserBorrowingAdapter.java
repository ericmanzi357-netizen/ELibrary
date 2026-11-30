package rw.rp.huye.elibrary.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.BorrowingResponse;

public class UserBorrowingAdapter extends RecyclerView.Adapter<UserBorrowingAdapter.ViewHolder> {

    private List<BorrowingResponse> borrowings = new ArrayList<>();

    public void setBorrowings(List<BorrowingResponse> borrowings) {
        this.borrowings = borrowings == null ? new ArrayList<>() : borrowings;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_book_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BorrowingResponse item = borrowings.get(position);
        holder.tvTitle.setText(item.getBookTitle() == null ? "Book Borrowing Request" : item.getBookTitle());
        String qrTag = (item.getQrCodeData() == null || item.getQrCodeData().isEmpty())
                ? "" : " • QR: " + item.getQrCodeData();
        holder.tvBorrower.setText("Request #" + item.getId() + qrTag);

        String status = item.getStatus() == null ? "PENDING" : item.getStatus().toUpperCase();
        holder.tvStatus.setText(status);

        if ("APPROVED".equalsIgnoreCase(status)) {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.success));
            holder.tvAction.setText("Ready for QR Collect at Desk");
        } else if ("COLLECTED".equalsIgnoreCase(status)) {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.rp_blue));
            holder.tvAction.setText("Collected (Active Loan)");
        } else if ("OVERDUE".equalsIgnoreCase(status)) {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.error));
            holder.tvAction.setText("Overdue — Return at Desk");
        } else if ("RETURNED".equalsIgnoreCase(status)) {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_secondary));
            holder.tvAction.setText("Returned");
        } else {
            holder.tvStatus.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.rp_navy));
            holder.tvAction.setText("Awaiting Librarian Approval");
        }
    }

    @Override
    public int getItemCount() {
        return borrowings.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvBorrower;
        final TextView tvStatus;
        final TextView tvAction;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvBorrower = itemView.findViewById(R.id.tvAuthorYear);
            tvStatus = itemView.findViewById(R.id.tvCategoryTag);
            tvAction = itemView.findViewById(R.id.tvFileSize);
        }
    }
}