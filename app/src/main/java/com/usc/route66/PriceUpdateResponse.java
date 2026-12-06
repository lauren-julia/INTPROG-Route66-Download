package com.usc.route66;

import com.google.gson.annotations.SerializedName;

/**
 * Direct deserialization model for GET /app/notifications/latest.
 * Also used as the display model in NotificationAdapter — Notification.java is removed.
 */
public class PriceUpdateResponse {

    @SerializedName("station_name") public String stationName;
    @SerializedName("company")      public String company;
    @SerializedName("address")      public GasStation.Address address;
    @SerializedName("brand")        public String brand;
    @SerializedName("fuel_type")    public String fuelType;
    @SerializedName("old_price")    public double oldPrice;
    @SerializedName("new_price")    public double newPrice;
    @SerializedName("updated_at")   public String updatedAt;
    @SerializedName("lat")          public double lat;
    @SerializedName("lng")          public double lng;

    /** "UP" if price rose, "DOWN" if it fell. */
    public String getTrend() {
        return (newPrice < oldPrice) ? "DOWN" : "UP";
    }

    public String getFormattedAddress() {
        if (address == null) return "No address";
        return (address.street != null ? address.street + ", " : "") + address.city;
    }
}
