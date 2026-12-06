package com.usc.route66;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class GasStation {
    @SerializedName("_id")
    public String id;

    @SerializedName("station_name")
    public String station_name;
    
    @SerializedName("company")
    public String company;

    @SerializedName("address")
    public Address address;

    @SerializedName("location")
    public Location location;

    @SerializedName("services")
    public List<String> services;
    
    @SerializedName("is_active")
    public boolean is_active;

    @SerializedName("created_at")
    public String created_at;

    @SerializedName("updated_at")
    public String updated_at;

    // Joins from API (if any)
    @SerializedName("fuels")
    public List<Fuel> fuels;

    /** Distance in meters returned by MongoDB $geoNear in /map/stations-near */
    @SerializedName("distance")
    public Double distance;

    public double calculatedDistanceKm;

    public static class Location {
        @SerializedName("type")
        public String type;
        @SerializedName("coordinates")
        public List<Double> coordinates; // [lng, lat]
    }

    public static class Address {
        @SerializedName("street")
        public String street;
        @SerializedName("city")
        public String city;
        @SerializedName("province")
        public String province;
    }

    public double getLat() {
        if (location != null && location.coordinates != null && location.coordinates.size() >= 2) {
            return location.coordinates.get(1);
        }
        return 0.0;
    }

    public double getLng() {
        if (location != null && location.coordinates != null && location.coordinates.size() >= 2) {
            return location.coordinates.get(0);
        }
        return 0.0;
    }

    public double getDistanceKm() {
        if (distance != null) {
            return Math.round((distance / 1000.0) * 100.0) / 100.0;
        }
        return calculatedDistanceKm;
    }

    public String getFormattedAddress() {
        if (address != null) {
            StringBuilder sb = new StringBuilder();
            if (address.street != null && !address.street.isEmpty()) sb.append(address.street);
            if (address.city != null && !address.city.isEmpty()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(address.city);
            }
            return sb.toString();
        }
        return "No address info";
    }
}
