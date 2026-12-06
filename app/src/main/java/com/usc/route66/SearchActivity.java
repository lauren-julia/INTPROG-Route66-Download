package com.usc.route66;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class SearchActivity extends BaseActivity {

    private static final String TAG = "SearchActivity";

    private RecyclerView rvStations;
    private GasStationAdapter adapter;

    private final List<GasStation> allStations = new ArrayList<>();
    private final List<GasStation> filteredStations = new ArrayList<>();

    private EditText etSearch;
    private TextView tvStationCount;
    private ProgressBar progressBar;
    private View noSearchLayout;

    private TextView chipAll, chipDiesel, chipGasoline, chipNearby;

    private String currentSearchText = "";
    private String currentFilter = "nearby";

    private FusedLocationProviderClient fusedLocationClient;
    private double userLat = 10.3157; // Default Cebu
    private double userLng = 123.8854;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        etSearch = findViewById(R.id.etSearch);
        tvStationCount = findViewById(R.id.tvStationCount);
        rvStations = findViewById(R.id.rvStations);
        progressBar = findViewById(R.id.progressBar);
        noSearchLayout = findViewById(R.id.noSearchLayout);

        chipAll = findViewById(R.id.chipAll);
        chipDiesel = findViewById(R.id.chipDiesel);
        chipGasoline = findViewById(R.id.chipGasoline);
        chipNearby = findViewById(R.id.chipNearby);

        rvStations.setLayoutManager(new LinearLayoutManager(this));
        rvStations.setHasFixedSize(true);
        rvStations.setItemViewCacheSize(20);
        rvStations.setItemAnimator(null);

        adapter = new GasStationAdapter(filteredStations);
        rvStations.setAdapter(adapter);

        setupSearchBar();
        setupFilterChips();

        setupBottomNav(NAV_SEARCH);
        updateFilterChips(currentFilter);

        getLastLocation();
    }

    private void getLastLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {

            fetchGasStations();
            return;
        }

        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                userLat = location.getLatitude();
                userLng = location.getLongitude();
                Log.d(TAG, "Location acquired: " + userLat + ", " + userLng);
            }
            fetchGasStations();
        });
    }

    private void setupSearchBar() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchText = s.toString();
                String trimmed = currentSearchText.trim();

                if (trimmed.length() == 0 || trimmed.length() >= 2) {
                    applyFilters();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void setupFilterChips() {
        chipNearby.setOnClickListener(v -> {
            currentFilter = "nearby";
            updateFilterChips(currentFilter);
            applyFilters();
        });

        chipDiesel.setOnClickListener(v -> {
            currentFilter = "diesel";
            updateFilterChips(currentFilter);
            applyFilters();
        });

        chipGasoline.setOnClickListener(v -> {
            currentFilter = "gasoline";
            updateFilterChips(currentFilter);
            applyFilters();
        });

        chipAll.setOnClickListener(v -> {
            currentFilter = "all";
            updateFilterChips(currentFilter);
            applyFilters();
        });
    }

    private void fetchGasStations() {
        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        if (noSearchLayout != null) noSearchLayout.setVisibility(View.GONE);
        if (rvStations != null) rvStations.setVisibility(View.GONE);

        ApiClient.getService().getStations(null, null, null).enqueue(new Callback<List<GasStation>>() {
            @Override
            public void onResponse(@NonNull Call<List<GasStation>> call, @NonNull Response<List<GasStation>> response) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);

                if (response.isSuccessful() && response.body() != null) {
                    allStations.clear();
                    allStations.addAll(response.body());
                    applyFilters();
                } else {
                    Log.e(TAG, "API failed: " + response.code());
                    Toast.makeText(SearchActivity.this, "Failed to fetch stations", Toast.LENGTH_SHORT).show();
                    showEmptyState();
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<GasStation>> call, @NonNull Throwable t) {
                if (progressBar != null) progressBar.setVisibility(View.GONE);
                Log.e(TAG, "Network error: " + t.getMessage());
                Toast.makeText(SearchActivity.this, "Network error", Toast.LENGTH_SHORT).show();
                showEmptyState();
            }
        });
    }

    private void applyFilters() {
        String query = currentSearchText == null ? "" : currentSearchText.toLowerCase().trim();
        List<GasStation> result = new ArrayList<>();

        for (GasStation station : allStations) {
            if (isInsideCebuMainland(station) && matchesSearchQuery(station, query) && matchesSelectedFilter(station, currentFilter)) {
                result.add(station);
            }
        }

        if ("nearby".equals(currentFilter)) {
            Collections.sort(result, new Comparator<GasStation>() {
                @Override
                public int compare(GasStation s1, GasStation s2) {
                    double dist1 = calculateDistance(userLat, userLng, s1.getLat(), s1.getLng());
                    double dist2 = calculateDistance(userLat, userLng, s2.getLat(), s2.getLng());
                    return Double.compare(dist1, dist2);
                }
            });

            if (result.size() > 20) {
                result = new ArrayList<>(result.subList(0, 20));
            }
        }

        filteredStations.clear();
        filteredStations.addAll(result);
        updateUIState();
    }

    private boolean isInsideCebuMainland(GasStation station) {
        double lat = station.getLat();
        double lng = station.getLng();
        if (lat < 9.40 || lat > 11.35 || lng < 123.25 || lng > 124.10) return false;
        if (lat > 11.00 && lng < 123.90) return false;
        String address = station.getFormattedAddress();
        if (address != null && address.toLowerCase().contains("bantayan")) {
            if (!address.toLowerCase().contains("daanbantayan")) return false;
        }
        return true;
    }

    private boolean matchesSearchQuery(GasStation station, String query) {
        if (query.isEmpty()) return true;

        String name = station.station_name != null ? station.station_name.toLowerCase() : "";
        String company = station.company != null ? station.company.toLowerCase() : "";
        String address = station.getFormattedAddress() != null ? station.getFormattedAddress().toLowerCase() : "";

        if (name.contains(query) || company.contains(query) || address.contains(query)) return true;

        if (station.fuels != null) {
            for (Fuel fuel : station.fuels) {
                String type = fuel.fuel_type != null ? fuel.fuel_type.toLowerCase() : "";
                String brand = fuel.brand != null ? fuel.brand.toLowerCase() : "";
                if (type.contains(query) || brand.contains(query)) return true;
            }
        }
        return false;
    }

    private boolean matchesSelectedFilter(GasStation station, String filter) {
        if (filter == null || filter.equals("all") || filter.equals("nearby")) return true;
        if (station.fuels == null || station.fuels.isEmpty()) return false;

        for (Fuel fuel : station.fuels) {
            if (fuel == null) continue;

            String type = fuel.fuel_type != null ? fuel.fuel_type.toLowerCase() : "";
            String brand = fuel.brand != null ? fuel.brand.toLowerCase() : "";
            String combined = type + " " + brand;

            if (filter.equals("diesel") && combined.contains("diesel")) return true;

            if (filter.equals("gasoline") &&
                    (combined.contains("gasoline") || combined.contains("regular") || combined.contains("unleaded"))) {
                return true;
            }
        }
        return false;
    }

    private void updateUIState() {
        if (filteredStations.isEmpty()) {
            showEmptyState();
        } else {
            if (noSearchLayout != null) noSearchLayout.setVisibility(View.GONE);
            if (rvStations != null) rvStations.setVisibility(View.VISIBLE);
            adapter.updateList(filteredStations);
        }
        updateCount(filteredStations.size());
    }

    private void showEmptyState() {
        if (noSearchLayout != null) noSearchLayout.setVisibility(View.VISIBLE);
        if (rvStations != null) rvStations.setVisibility(View.GONE);
        updateCount(0);
    }

    private void updateCount(int count) {
        if (tvStationCount != null) {
            tvStationCount.setText(String.format(Locale.getDefault(), "%d stations found", count));
        }
    }

    private void updateFilterChips(String activeFilter) {
        setFilterChip(chipNearby, R.drawable.bg_chip_blue, R.drawable.bg_chip_blue_selected, "#1E40AF", activeFilter.equals("nearby"));
        setFilterChip(chipDiesel, R.drawable.bg_chip_blue, R.drawable.bg_chip_blue_selected, "#1E40AF", activeFilter.equals("diesel"));
        setFilterChip(chipGasoline, R.drawable.bg_chip_blue, R.drawable.bg_chip_blue_selected, "#1E40AF", activeFilter.equals("gasoline"));
        setFilterChip(chipAll, R.drawable.bg_chip_blue, R.drawable.bg_chip_blue_selected, "#1E40AF", activeFilter.equals("all"));
    }

    private void setFilterChip(TextView chip, int normalBg, int selectedBg, String normalColor, boolean selected) {
        if (chip == null) return;
        chip.setBackgroundResource(selected ? selectedBg : normalBg);
        chip.setTextColor(selected ? Color.WHITE : Color.parseColor(normalColor));
    }

    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        float[] results = new float[1];
        Location.distanceBetween(lat1, lon1, lat2, lon2, results);
        return results[0] / 1000.0;
    }
}