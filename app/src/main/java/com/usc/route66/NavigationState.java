package com.usc.route66;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.android.gms.maps.model.LatLng;

/**
 * Manages the currently active navigation destination persistently.
 * Replaces fragile static cross-activity fields with SharedPreferences storage.
 */
public class NavigationState {

    private static final String PREFS_NAME = "route66_nav_state";
    private static final String KEY_IS_NAVIGATING = "is_navigating";
    private static final String KEY_DEST_LAT = "dest_lat";
    private static final String KEY_DEST_LNG = "dest_lng";

    private NavigationState() {}

    public static void setDestination(Context context, LatLng destination) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (destination == null) {
            prefs.edit().clear().apply();
        } else {
            prefs.edit()
                    .putBoolean(KEY_IS_NAVIGATING, true)
                    .putLong(KEY_DEST_LAT, Double.doubleToRawLongBits(destination.latitude))
                    .putLong(KEY_DEST_LNG, Double.doubleToRawLongBits(destination.longitude))
                    .apply();
        }
    }

    public static LatLng getDestination(Context context) {
        if (context == null) return null;
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_IS_NAVIGATING, false)) {
            return null;
        }
        double lat = Double.longBitsToDouble(prefs.getLong(KEY_DEST_LAT, 0));
        double lng = Double.longBitsToDouble(prefs.getLong(KEY_DEST_LNG, 0));
        return new LatLng(lat, lng);
    }

    public static boolean isNavigatingTo(Context context, LatLng point) {
        if (point == null) return false;
        LatLng dest = getDestination(context);
        return MapActivity.areLatLngsEqual(point, dest);
    }

    public static void clear(Context context) {
        setDestination(context, null);
    }
}
