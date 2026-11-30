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

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.CategoryResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;

public class AdminCategoriesActivity extends AppCompatActivity {

    private EditText etNewCategory;
    private LinearLayout layoutCategoryContainer;
    private final List<String> categories = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_categories);

        ImageButton btnBack = findViewById(R.id.btnBack);
        etNewCategory = findViewById(R.id.etNewCategory);
        AppCompatButton btnAddCategory = findViewById(R.id.btnAddCategory);
        layoutCategoryContainer = findViewById(R.id.layoutCategoryContainer);

        btnBack.setOnClickListener(v -> finish());

        btnAddCategory.setOnClickListener(v -> {
            String newCat = etNewCategory.getText().toString().trim();
            if (!TextUtils.isEmpty(newCat)) {
                if (!categories.contains(newCat)) {
                    categories.add(newCat);
                    etNewCategory.setText("");
                    renderCategories();
                    Toast.makeText(this, "Category '" + newCat + "' added!", Toast.LENGTH_SHORT).show();
                } else {
                    etNewCategory.setError("Category already exists");
                }
            } else {
                etNewCategory.setError("Category name is required");
            }
        });

        loadCategories();
    }

    private void loadCategories() {
        RetrofitClient.getInstance().getApiService().getCategories().enqueue(new Callback<List<CategoryResponse>>() {
            @Override
            public void onResponse(Call<List<CategoryResponse>> call, Response<List<CategoryResponse>> response) {
                if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                    categories.clear();
                    for (CategoryResponse cat : response.body()) {
                        if (cat != null && !TextUtils.isEmpty(cat.getName())) {
                            categories.add(cat.getName());
                        }
                    }
                } else {
                    populateDefaultCategories();
                }
                renderCategories();
            }

            @Override
            public void onFailure(Call<List<CategoryResponse>> call, Throwable t) {
                populateDefaultCategories();
                renderCategories();
            }
        });
    }

    private void populateDefaultCategories() {
        if (categories.isEmpty()) {
            categories.add("Electrical");
            categories.add("Energy");
            categories.add("Mathematics");
            categories.add("Civil");
            categories.add("ICT & Software Engineering");
        }
    }

    private void renderCategories() {
        layoutCategoryContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < categories.size(); i++) {
            final String catName = categories.get(i);
            View itemView = inflater.inflate(R.layout.item_book_card, layoutCategoryContainer, false);
            TextView tvTitle = itemView.findViewById(R.id.tvTitle);
            TextView tvAuthorYear = itemView.findViewById(R.id.tvAuthorYear);
            TextView tvCategoryTag = itemView.findViewById(R.id.tvCategoryTag);
            TextView tvFileSize = itemView.findViewById(R.id.tvFileSize);

            if (tvTitle != null) tvTitle.setText(catName);
            if (tvAuthorYear != null) tvAuthorYear.setText("RP Huye Academic Department Category");
            if (tvCategoryTag != null) tvCategoryTag.setText("ACTIVE");
            if (tvFileSize != null) {
                tvFileSize.setText("🗑️ Delete");
                tvFileSize.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.error));
                tvFileSize.setOnClickListener(v -> confirmDeleteCategory(catName));
            }

            layoutCategoryContainer.addView(itemView);
        }
    }

    private void confirmDeleteCategory(String catName) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Category")
                .setMessage("Are you sure you want to delete category '" + catName + "'?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    categories.remove(catName);
                    renderCategories();
                    Toast.makeText(this, "Category '" + catName + "' removed.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}