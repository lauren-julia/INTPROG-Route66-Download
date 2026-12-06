package com.usc.route66;

import com.google.gson.annotations.SerializedName;

public class PriceHistory {
    @SerializedName("_id")
    public String id;

    @SerializedName("station_id")
    public String station_id;

    @SerializedName("fuel_id")
    public String fuel_id;

    @SerializedName("brand")
    public String brand;

    @SerializedName("fuel_type")
    public String fuel_type;

    @SerializedName("price")
    public double price;

    @SerializedName("changed_at")
    public String changed_at;
}
