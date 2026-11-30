package rw.rp.huye.elibrary.api;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.PUT;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.Streaming;
import rw.rp.huye.elibrary.models.Book;

public interface ApiService {

    @POST("auth/login")
    Call<AuthResponse> login(@Body AuthRequest request);

    @POST("auth/register")
    Call<AuthResponse> register(@Body SignupRequest request);

    @GET("categories")
    Call<List<CategoryResponse>> getCategories();

    @GET("users")
    Call<List<UserResponse>> getUsers();

    @GET("dashboard/stats")
    Call<Map<String, Object>> getDashboardStats();

    @PUT("users/{id}/status")
    Call<UserResponse> updateUserStatus(@Path("id") Long id, @Query("status") String status);

    @GET("borrowings")
    Call<List<BorrowingResponse>> getBorrowings();

    @GET("borrowings/user/{userId}")
    Call<List<BorrowingResponse>> getUserBorrowings(@Path("userId") String userId);

    @POST("borrowings/request")
    Call<BorrowingResponse> requestBorrowing(@Query("bookId") String bookId,
                                             @Query("borrowType") String borrowType);

    @POST("borrowings/{id}/approve")
    Call<BorrowingResponse> approveBorrowing(@Path("id") Long id);

    @POST("borrowings/collect-qr")
    Call<BorrowingResponse> collectBook(@Query("qrCodeData") String qrCodeData,
                                        @Query("borrowingId") Long borrowingId);

    @POST("borrowings/{id}/return")
    Call<BorrowingResponse> returnBook(@Path("id") Long id, @Query("qrCodeData") String qrCodeData);

    @GET("books")
    Call<List<BookResponse>> getAllBooks();

    @GET("books/pending-approvals")
    Call<List<BookResponse>> getPendingBookApprovals();

    @GET("books/my-submissions")
    Call<List<BookResponse>> getMySubmissions();

    @POST("books/{id}/approve")
    Call<String> approveBookSubmission(@Path("id") String bookId);

    @POST("books/{id}/reject")
    Call<String> rejectBookSubmission(@Path("id") String bookId);

    @GET("books/search")
    Call<List<Book>> searchBooks(@Query("query") String query, @Query("category") String category);

    @GET("books/{id}")
    Call<BookResponse> getBookById(@Path("id") String bookId);

    @POST("books")
    Call<BookResponse> createBook(@Body BookRequest book);

    @Multipart
    @POST("books/submit")
    Call<BookResponse> submitDocument(@Part("metadata") RequestBody metadata,
                                      @Part MultipartBody.Part pdf);

    @PUT("books/{id}")
    Call<BookResponse> updateBook(@Path("id") String id, @Body BookRequest book);

    @Multipart
    @POST("books/{id}/pdf")
    Call<BookResponse> uploadBookPdf(@Path("id") String id, @Part MultipartBody.Part pdf);

    @Streaming
    @GET("books/{id}/pdf")
    Call<ResponseBody> getBookPdf(@Path("id") String id, @Query("mode") String mode);

    @DELETE("books/{id}")
    Call<Void> deleteBook(@Path("id") String id);

    @POST("bookmarks/{userId}/{bookId}")
    Call<Void> addBookmark(@Path("userId") String userId, @Path("bookId") String bookId);
}