package rw.rp.huye.elibrary.adapters;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.activities.BookDetailsActivity;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.utils.CoverImageLoader;

public class SubmissionNotificationAdapter extends RecyclerView.Adapter<SubmissionNotificationAdapter.ViewHolder> {

    private List<BookResponse> submissions = new ArrayList<>();

    public void setSubmissions(List<BookResponse> submissions) {
        this.submissions = submissions == null ? new ArrayList<>() : submissions;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_submission_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        BookResponse response = submissions.get(position);
        Book book = response.toBook();
        holder.title.setText(book.getTitle() == null ? "Untitled document" : book.getTitle());
        String status = response.getApprovalStatus();
        if ("APPROVED".equalsIgnoreCase(status)) {
            holder.status.setText("Approved — published in library catalog.");
            holder.title.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.success));
        } else if ("REJECTED".equalsIgnoreCase(status)) {
            holder.status.setText("Not approved. Contact library staff for feedback.");
            holder.title.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.error));
        } else {
            holder.status.setText("Pending review by RP Huye library staff.");
            holder.title.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.rp_navy));
        }

        CoverImageLoader.loadCover(holder.cover, book);

        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(holder.itemView.getContext(), BookDetailsActivity.class);
            intent.putExtra("book", book);
            holder.itemView.getContext().startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return submissions.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView cover;
        final TextView title;
        final TextView status;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cover = itemView.findViewById(R.id.ivNotificationCover);
            title = itemView.findViewById(R.id.tvNotificationTitle);
            status = itemView.findViewById(R.id.tvNotificationStatus);
        }
    }
}