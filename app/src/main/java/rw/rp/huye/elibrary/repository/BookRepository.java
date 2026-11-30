package rw.rp.huye.elibrary.repository;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import rw.rp.huye.elibrary.api.AuthResponse;
import rw.rp.huye.elibrary.api.BookResponse;
import rw.rp.huye.elibrary.api.RetrofitClient;
import rw.rp.huye.elibrary.models.Book;

public class BookRepository {

    private static final String PREF_NAME = "elibrary_prefs";
    private static final String KEY_BOOKMARKS = "bookmarked_book_ids";
    private static final String KEY_LOGGED_IN = "is_user_logged_in";
    private static final String KEY_USER_NAME = "user_full_name";
    private static final String KEY_USER_ROLE = "user_role";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_TOKEN = "auth_token";
    private static final String KEY_STUDENT_ID = "student_id";
    private static final String KEY_DEPARTMENT = "department";
    private static final String KEY_YEAR = "year_of_study";

    private static BookRepository instance;
    private final SharedPreferences preferences;
    private final List<Book> masterBookList;

    private BookRepository(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        RetrofitClient.setAuthToken(preferences.getString(KEY_TOKEN, null));
        masterBookList = new ArrayList<>();
    }

    public static synchronized BookRepository getInstance(Context context) {
        if (instance == null) {
            instance = new BookRepository(context);
        }
        return instance;
    }

    public List<Book> getAllBooks() {
        synchronized (masterBookList) {
            Set<String> bookmarkedIds = getBookmarkedIds();
            for (Book book : masterBookList) {
                if (book != null) {
                    book.setBookmarked(bookmarkedIds.contains(book.getId()));
                }
            }
            return new ArrayList<>(masterBookList);
        }
    }

    public void refreshBooks(BooksCallback callback) {
        RetrofitClient.getInstance().getApiService().getAllBooks().enqueue(new Callback<List<BookResponse>>() {
            @Override
            public void onResponse(Call<List<BookResponse>> call, Response<List<BookResponse>> response) {
                if (!response.isSuccessful() || response.body() == null) {
                    callback.onError("Unable to load library resources (HTTP " + response.code() + ").");
                    return;
                }
                synchronized (masterBookList) {
                    masterBookList.clear();
                    for (BookResponse item : response.body()) {
                        if (item != null) masterBookList.add(item.toBook());
                    }
                }
                callback.onSuccess(getAllBooks());
            }

            @Override
            public void onFailure(Call<List<BookResponse>> call, Throwable error) {
                callback.onError(error.getMessage() == null ? "Unable to connect to the library service." : error.getMessage());
            }
        });
    }

    public interface BooksCallback {
        void onSuccess(List<Book> books);
        void onError(String message);
    }

    public void addBook(Book book) {
        if (book != null) {
            synchronized (masterBookList) {
                masterBookList.add(0, book);
            }
        }
    }

    public void updateBook(Book updatedBook) {
        if (updatedBook == null || updatedBook.getId().isEmpty()) return;
        synchronized (masterBookList) {
            for (int i = 0; i < masterBookList.size(); i++) {
                Book existing = masterBookList.get(i);
                if (existing != null && existing.getId().equals(updatedBook.getId())) {
                    masterBookList.set(i, updatedBook);
                    break;
                }
            }
        }
    }

    public void deleteBook(String bookId) {
        if (bookId == null || bookId.isEmpty()) return;
        synchronized (masterBookList) {
            for (int i = 0; i < masterBookList.size(); i++) {
                Book existing = masterBookList.get(i);
                if (existing != null && existing.getId().equals(bookId)) {
                    masterBookList.remove(i);
                    break;
                }
            }
        }
    }

    public List<Book> getBookmarkedBooks() {
        synchronized (masterBookList) {
            List<Book> saved = new ArrayList<>();
            Set<String> bookmarkedIds = getBookmarkedIds();
            for (Book book : masterBookList) {
                if (book != null && bookmarkedIds.contains(book.getId())) {
                    book.setBookmarked(true);
                    saved.add(book);
                }
            }
            return saved;
        }
    }

    public void setBookmarked(String bookId, boolean isBookmarked) {
        Set<String> bookmarkedIds = new HashSet<>(getBookmarkedIds());
        if (isBookmarked) {
            bookmarkedIds.add(bookId);
        } else {
            bookmarkedIds.remove(bookId);
        }
        preferences.edit().putStringSet(KEY_BOOKMARKS, bookmarkedIds).apply();
    }

    public boolean isBookmarked(String bookId) {
        return getBookmarkedIds().contains(bookId);
    }

    private Set<String> getBookmarkedIds() {
        return preferences.getStringSet(KEY_BOOKMARKS, new HashSet<>());
    }

    public void setLoggedInUser(String name, String role) {
        preferences.edit()
                .putBoolean(KEY_LOGGED_IN, true)
                .putString(KEY_USER_NAME, name)
                .putString(KEY_USER_ROLE, role)
                .apply();
    }

    public void setSession(AuthResponse response) {
        preferences.edit()
                .putBoolean(KEY_LOGGED_IN, true)
                .putString(KEY_USER_NAME, response.getFullName())
                .putString(KEY_USER_ROLE, response.getRole())
                .putString(KEY_USER_ID, response.getId() == null ? null : response.getId().toString())
                .putString(KEY_STUDENT_ID, response.getStudentId())
                .putString(KEY_DEPARTMENT, response.getDepartment())
                .putString(KEY_YEAR, response.getYearOfStudy())
                .putString(KEY_TOKEN, response.getToken())
                .apply();
        RetrofitClient.setAuthToken(response.getToken());
    }

    public void setLoggedInUser(String name) {
        setLoggedInUser(name, "ROLE_STUDENT");
    }

    public String getLoggedInUserName() {
        return preferences.getString(KEY_USER_NAME, "Library member");
    }

    public String getUserRole() {
        return preferences.getString(KEY_USER_ROLE, "");
    }

    public String getAuthToken() {
        return preferences.getString(KEY_TOKEN, null);
    }

    public String getUserId() {
        return preferences.getString(KEY_USER_ID, null);
    }

    public String getStudentId() {
        return preferences.getString(KEY_STUDENT_ID, null);
    }

    public String getUserDepartment() {
        return preferences.getString(KEY_DEPARTMENT, null);
    }

    public String getAcademicYear() {
        return preferences.getString(KEY_YEAR, null);
    }

    public String getUserEmail() {
        return preferences.getString("user_email", null);
    }

    public void updateUserProfileInfo(String fullName, String department, String year, String email) {
        preferences.edit()
                .putString(KEY_USER_NAME, fullName)
                .putString(KEY_DEPARTMENT, department)
                .putString(KEY_YEAR, year)
                .putString("user_email", email)
                .apply();
    }

    public void setProfileImageUri(String uriString) {
        preferences.edit().putString("profile_image_uri", uriString).apply();
    }

    public String getProfileImageUri() {
        return preferences.getString("profile_image_uri", null);
    }

    public boolean isAdmin() {
        return "ROLE_LIBRARIAN".equalsIgnoreCase(getUserRole());
    }

    public boolean isLoggedIn() {
        return preferences.getBoolean(KEY_LOGGED_IN, false);
    }

    public void logout() {
        preferences.edit().clear().apply();
        RetrofitClient.setAuthToken(null);
    }
}