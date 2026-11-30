package rw.rp.huye.elibrary.api;

import android.content.Context;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import rw.rp.huye.elibrary.BuildConfig;

import java.util.concurrent.TimeUnit;

public class RetrofitClient {

    private static RetrofitClient instance;
    private static volatile String authToken;
    private static volatile String configuredBaseUrl;
    private final OkHttpClient client;
    private final OkHttpClient fileClient;
    private ApiService apiService;
    private ApiService fileApiService;

    private RetrofitClient() {
        OkHttpClient.Builder clientBuilder = new OkHttpClient.Builder()
                .addInterceptor((Interceptor.Chain chain) -> {
                    okhttp3.Request.Builder request = chain.request().newBuilder();
                    String token = authToken;
                    if (token != null && !token.isEmpty()) {
                        request.header("Authorization", "Bearer " + token);
                    }
                    return chain.proceed(request.build());
                });
        client = clientBuilder.build();
        fileClient = clientBuilder
                .writeTimeout(15, TimeUnit.MINUTES)
                .readTimeout(15, TimeUnit.MINUTES)
                .callTimeout(20, TimeUnit.MINUTES)
                .build();
        updateServices(getConfiguredBaseUrl());
    }

    private Retrofit createRetrofit(OkHttpClient client, String baseUrl) {
        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build();
    }

    private synchronized void updateServices(String baseUrl) {
        apiService = createRetrofit(client, baseUrl).create(ApiService.class);
        fileApiService = createRetrofit(fileClient, baseUrl).create(ApiService.class);
    }

    private static String getConfiguredBaseUrl() {
        return configuredBaseUrl == null ? BuildConfig.API_BASE_URL : configuredBaseUrl;
    }

    public static synchronized void initialize(Context context) {
        configuredBaseUrl = ApiEndpoint.getBaseUrl(context);
        if (instance != null) {
            instance.updateServices(configuredBaseUrl);
        }
    }

    public static synchronized void setBaseUrl(Context context, String baseUrl) {
        ApiEndpoint.saveBaseUrl(context, baseUrl);
        configuredBaseUrl = baseUrl;
        if (instance != null) {
            instance.updateServices(baseUrl);
        }
    }

    public static synchronized RetrofitClient getInstance() {
        if (instance == null) {
            instance = new RetrofitClient();
        }
        return instance;
    }

    public ApiService getApiService() {
        return apiService;
    }

    public ApiService getFileApiService() {
        return fileApiService;
    }

    public static void setAuthToken(String token) {
        authToken = token;
    }
}