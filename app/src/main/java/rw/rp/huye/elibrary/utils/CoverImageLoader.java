package rw.rp.huye.elibrary.utils;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.widget.ImageView;

import com.bumptech.glide.Glide;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.api.ApiEndpoint;
import rw.rp.huye.elibrary.models.Book;

public final class CoverImageLoader {

    private static final int[] FALLBACK_COVERS = new int[]{
            R.drawable.ic_onboarding_slide1,
            R.drawable.ic_onboarding_slide2,
            R.drawable.ic_onboarding_slide3,
            R.drawable.rp_huye_college_logo,
            R.drawable.ic_rp_logo
    };

    private CoverImageLoader() {
    }

    public static String resolve(Context context, String imageUrl) {
        if (TextUtils.isEmpty(imageUrl)) return null;
        Uri uri = Uri.parse(imageUrl.trim());
        if (!TextUtils.isEmpty(uri.getScheme()) && !TextUtils.isEmpty(uri.getHost())) {
            return imageUrl;
        }

        String path = imageUrl.trim();
        while (path.startsWith("/")) {
            path = path.substring(1);
        }
        Uri apiUri = Uri.parse(ApiEndpoint.getBaseUrl(context));
        Uri rootUri = apiUri.buildUpon().encodedPath("/").clearQuery().fragment(null).build();
        return rootUri.buildUpon().appendEncodedPath(path).build().toString();
    }

    public static int getFallbackCoverRes(Book book) {
        if (book == null) return R.drawable.ic_rp_logo;
        if (book.getCoverDrawableRes() != 0 && book.getCoverDrawableRes() != R.drawable.ic_rp_logo) {
            return book.getCoverDrawableRes();
        }
        String key = (book.getId() + "_" + book.getCategory() + "_" + book.getTitle());
        int index = Math.abs(key.hashCode()) % FALLBACK_COVERS.length;
        return FALLBACK_COVERS[index];
    }

    public static void loadCover(ImageView imageView, Book book) {
        if (imageView == null) return;
        Context context = imageView.getContext();
        int fallback = getFallbackCoverRes(book);
        String resolvedUrl = book == null ? null : resolve(context, book.getCoverImageUrl());

        if (!TextUtils.isEmpty(resolvedUrl)) {
            Glide.with(imageView)
                    .load(resolvedUrl)
                    .placeholder(fallback)
                    .error(fallback)
                    .into(imageView);
        } else {
            Glide.with(imageView)
                    .load(fallback)
                    .into(imageView);
        }
    }
}