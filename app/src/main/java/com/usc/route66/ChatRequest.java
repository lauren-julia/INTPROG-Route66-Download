package com.usc.route66;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/**
 * Request body for POST /chat.
 */
public class ChatRequest {

    @SerializedName("message")
    public String message;

    @SerializedName("user_location")
    public UserLocation userLocation;

    @SerializedName("context_stations")
    public List<ContextStation> contextStations;

    public ChatRequest(String message, UserLocation userLocation, List<ContextStation> contextStations) {
        this.message = message;
        this.userLocation = userLocation;
        this.contextStations = contextStations;
    }

    public static class UserLocation {
        @SerializedName("lat") public double lat;
        @SerializedName("lng") public double lng;

        public UserLocation(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    public static class ContextStation {
        @SerializedName("name")         public String name;
        @SerializedName("company")      public String company;
        @SerializedName("distance_km")  public double distanceKm;
        @SerializedName("fuels")        public List<ContextFuel> fuels;

        public ContextStation(String name, String company, double distanceKm, List<ContextFuel> fuels) {
            this.name = name;
            this.company = company;
            this.distanceKm = distanceKm;
            this.fuels = fuels;
        }
    }

    public static class ContextFuel {
        @SerializedName("type")       public String type;
        @SerializedName("brand")      public String brand;
        @SerializedName("price")      public double price;
        @SerializedName("updated_at") public String updatedAt;

        public ContextFuel(String type, String brand, double price, String updatedAt) {
            this.type = type;
            this.brand = brand;
            this.price = price;
            this.updatedAt = updatedAt;
        }
    }
}
