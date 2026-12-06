package com.usc.route66;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Query;

public interface MongoApiService {

    // List + search stations
    @GET("app/stations")
    Call<List<GasStation>> getStations(
            @Query("city") String city,
            @Query("fuel_type") String fuelType,
            @Query("max_price") Double maxPrice
    );

    // Map view / chatbot nearby stations
    @GET("map/stations-near")
    Call<List<GasStation>> getNearbyStations(
            @Query("lat") double lat,
            @Query("lng") double lng,
            @Query("radius") int radius
    );

    // Latest price changes for notifications
    @GET("app/notifications/latest")
    Call<List<PriceUpdateResponse>> getGlobalPriceUpdates();

    // AI Chatbot — POST /chat
    @POST("chat")
    Call<ChatResponse> sendChatMessage(@Body ChatRequest request);
}
