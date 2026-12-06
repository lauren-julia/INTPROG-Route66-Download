package com.usc.route66;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.util.concurrent.TimeUnit;

/**
 * Singleton Retrofit client.
 *
 * Usage:
 *   MongoApiService service = ApiClient.getService();
 *   service.getStations(...).enqueue(...);
 */
public class ApiClient {

    private static final String BASE_URL = "https://route66ext.dcism.org/";

    private static Retrofit retrofit;

    private ApiClient() {}

    public static Retrofit getClient() {
        if (retrofit == null) {
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .build();

            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
        }
        return retrofit;
    }

    public static MongoApiService getService() {
        return getClient().create(MongoApiService.class);
    }
}
