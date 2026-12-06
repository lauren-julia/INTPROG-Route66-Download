package com.usc.route66;

import com.google.gson.annotations.SerializedName;

public class Fuel {
    @SerializedName("_id")
    public String id;

    @SerializedName("station_id")
    public String station_id;

    @SerializedName("brand")
    public String brand;

    @SerializedName(value = "type", alternate = {"fuel_type"})
    public String fuel_type;

    @SerializedName(value = "price", alternate = {"current_price"})
    public double price;

    @SerializedName("price_change")
    public double price_change;

    @SerializedName("is_active")
    public boolean is_active;

    @SerializedName("created_at")
    public String created_at;

    @SerializedName("updated_at")
    public String updated_at;
}