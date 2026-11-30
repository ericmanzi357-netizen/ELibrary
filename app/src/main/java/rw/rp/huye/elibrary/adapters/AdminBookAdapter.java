package rw.rp.huye.elibrary.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.utils.CoverImageLoader;

public class AdminBookAdapter extends RecyclerView.Adapter<AdminBookAdapter.ViewHolder> {

    public interface OnAdminBookActionListener {
        void onEditBook(Book book);
        void onDeleteBook(Book book);
    }

    private List<Book> books;
    private final OnAdminBookActionListener listener;

    public AdminBookAdapter(List<Book> books, OnAdminBookActionListener listener) {
        this.books = books;
        this.listener = listener;
    }

    public void setBooks(List<Book> books) {
        this.books = books;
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
        Book book = books.get(position);
        holder.tvTitle.setText(book.getTitle());
        holder.tvAuthorYear.setText(String.format("%s • %s", book.getAuthor(), book.getPublicationYear()));
        holder.tvCategoryTag.setText(book.getCategory().toUpperCase());
        holder.tvFileSize.setText("✏️ Edit | 🗑️ Delete");

        CoverImageLoader.loadCover(holder.ivCover, book);

        holder.tvFileSize.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditBook(book);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onDeleteBook(book);
            }
            return true;
        });

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onEditBook(book);
            }
        });
    }

    @Override
    public int getItemCount() {
        return books != null ? books.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivCover;
        final TextView tvTitle;
        final TextView tvAuthorYear;
        final TextView tvCategoryTag;
        final TextView tvFileSize;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvAuthorYear = itemView.findViewById(R.id.tvAuthorYear);
            tvCategoryTag = itemView.findViewById(R.id.tvCategoryTag);
            tvFileSize = itemView.findViewById(R.id.tvFileSize);
        }
    }
}