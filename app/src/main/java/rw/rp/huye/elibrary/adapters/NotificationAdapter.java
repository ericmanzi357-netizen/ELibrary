package rw.rp.huye.elibrary.adapters;

import android.content.Intent;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.activities.BookDetailsActivity;
import rw.rp.huye.elibrary.models.NotificationItem;
import rw.rp.huye.elibrary.utils.CoverImageLoader;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    public interface OnNotificationDeleteListener {
        void onDeleteNotification(NotificationItem item);
    }

    private List<NotificationItem> notifications = new ArrayList<>();
    private OnNotificationDeleteListener deleteListener;

    public void setDeleteListener(OnNotificationDeleteListener listener) {
        this.deleteListener = listener;
    }

    public void setNotifications(List<NotificationItem> items) {
        this.notifications = items == null ? new ArrayList<>() : items;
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
        NotificationItem item = notifications.get(position);
        holder.tvTitle.setText(item.getTitle() == null ? "Library Update" : item.getTitle());
        holder.tvStatus.setText(item.getMessage() == null ? "" : item.getMessage());

        if (holder.tvDate != null) {
            String dateText = item.getDate();
            holder.tvDate.setText(TextUtils.isEmpty(dateText) ? "" : "📅 " + dateText);
            holder.tvDate.setVisibility(TextUtils.isEmpty(dateText) ? View.GONE : View.VISIBLE);
        }

        String type = item.getType() == null ? "" : item.getType().toUpperCase();
        if ("APPROVED".equalsIgnoreCase(type) || "BORROW_APPROVED".equalsIgnoreCase(type)) {
            holder.tvTitle.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.success));
        } else if ("CUSTOMIZATION_REQUIRED".equalsIgnoreCase(type) || "SUBMISSION_REVISION".equalsIgnoreCase(type)) {
            holder.tvTitle.setTextColor(android.graphics.Color.parseColor("#D97706"));
        } else if ("COLLECTED".equalsIgnoreCase(type) || "BORROW_COLLECTED".equalsIgnoreCase(type)) {
            holder.tvTitle.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.rp_blue));
        } else if ("OVERDUE".equalsIgnoreCase(type) || "BORROW_OVERDUE".equalsIgnoreCase(type)) {
            holder.tvTitle.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.error));
        } else {
            holder.tvTitle.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.rp_navy));
        }

        Glide.with(holder.ivCover)
                .load(CoverImageLoader.resolve(holder.ivCover.getContext(), item.getCoverUrl()))
                .placeholder(R.drawable.ic_rp_logo)
                .error(R.drawable.ic_rp_logo)
                .into(holder.ivCover);

        if (holder.btnDelete != null) {
            holder.btnDelete.setOnClickListener(v -> {
                if (deleteListener != null) {
                    deleteListener.onDeleteNotification(item);
                }
            });
        }

        holder.itemView.setOnClickListener(v -> {
            if (item.getRelatedBook() != null) {
                Intent intent = new Intent(holder.itemView.getContext(), BookDetailsActivity.class);
                intent.putExtra("book", item.getRelatedBook());
                holder.itemView.getContext().startActivity(intent);
            }
        });
    }

    @Override
    public int getItemCount() {
        return notifications.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvTitle;
        final TextView tvStatus;
        final TextView tvDate;
        final TextView btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivNotificationCover);
            tvTitle = itemView.findViewById(R.id.tvNotificationTitle);
            tvStatus = itemView.findViewById(R.id.tvNotificationStatus);
            tvDate = itemView.findViewById(R.id.tvNotificationDate);
            btnDelete = itemView.findViewById(R.id.btnDeleteNotification);
        }
    }
}