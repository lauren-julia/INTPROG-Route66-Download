package com.usc.route66;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MapStyleOptions;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.button.MaterialButton;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.AutocompletePrediction;
import com.google.android.libraries.places.api.model.AutocompleteSessionToken;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.model.RectangularBounds;
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.android.libraries.places.api.net.SearchByTextRequest;
import com.google.maps.android.PolyUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MapActivity extends BaseActivity implements OnMapReadyCallback {

    private static final String TAG = "MapActivity";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final String API_KEY = BuildConfig.MAPS_API_KEY;

    private GoogleMap mMap;
    private PlacesClient placesClient;
    private FusedLocationProviderClient fusedLocationClient;
    private BottomSheetBehavior<View> bottomSheetBehavior;

    private final Set<String> addedPlaceIds = new HashSet<>();
    private final List<GasStation> allDbStations = new ArrayList<>();
    private final List<Marker> stationMarkers = new ArrayList<>();

    private LatLng selectedDestination;
    private Polyline currentRoute;
    private LatLng currentRouteDest;
    private boolean isNavigating = false;

    private AutoCompleteTextView etMapSearch;
    private ArrayAdapter<String> searchAdapter;
    private AutocompleteSessionToken sessionToken;

    private TextView tvBSName;
    private TextView tvBSBrand;
    private TextView tvBSAddress;
    private TextView tvBSMainPrice;
    private ImageView ivStationLogo;
    private MaterialButton btnBSNavigate;

    private final TextView[] tvBSPrices = new TextView[4];
    private final TextView[] tvBSFuelLabels = new TextView[4];
    private final TextView[] tvBSFuelTypes = new TextView[4];
    private final View[] fuelRows = new View[4];

    private String currentSearchQuery = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);
        setupBottomNav(NAV_MAP);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        if (!Places.isInitialized()) {
            Places.initialize(getApplicationContext(), API_KEY);
        }

        placesClient = Places.createClient(this);
        sessionToken = AutocompleteSessionToken.newInstance();

        View bottomSheet = findViewById(R.id.mapStationCard);
        if (bottomSheet != null) {
            bottomSheetBehavior = BottomSheetBehavior.from(bottomSheet);
            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        }

        etMapSearch = findViewById(R.id.etMapSearch);

        tvBSName = findViewById(R.id.tvBSName);
        tvBSBrand = findViewById(R.id.tvBSBrand);
        tvBSAddress = findViewById(R.id.tvBSAddress);
        tvBSMainPrice = findViewById(R.id.tvBSMainPrice);
        ivStationLogo = findViewById(R.id.ivStationLogo);
        btnBSNavigate = findViewById(R.id.btnBSNavigate);

        for (int i = 0; i < 4; i++) {
            tvBSPrices[i] = findViewById(getResources().getIdentifier("tvBSPrice" + (i + 1), "id", getPackageName()));
            tvBSFuelLabels[i] = findViewById(getResources().getIdentifier("tvBSFuelLabel" + (i + 1), "id", getPackageName()));
            tvBSFuelTypes[i] = findViewById(getResources().getIdentifier("tvBSFuelType" + (i + 1), "id", getPackageName()));
            fuelRows[i] = findViewById(getResources().getIdentifier("fuelRow" + (i + 1), "id", getPackageName()));
        }

        setupMapSearch();

        if (btnBSNavigate != null) {
            btnBSNavigate.setOnClickListener(v -> {
                if (selectedDestination != null) {
                    String currentText = btnBSNavigate.getText().toString();
                    if (currentText.equalsIgnoreCase("Remove")) {
                        removeCurrentRoute();
                        Toast.makeText(this, "Route removed", Toast.LENGTH_SHORT).show();
                        
                        // Hide bottom sheet and zoom out to the original Cebu view
                        if (bottomSheetBehavior != null) {
                            bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
                        }
                        if (mMap != null) {
                            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(10.3157, 123.8854), 10f));
                        }
                    } else {
                        btnBSNavigate.setText("Loading...");
                        isNavigating = true;
                        
                        // Hide other pins immediately
                        for (Marker marker : stationMarkers) {
                            if (!areLatLngsEqual(marker.getPosition(), selectedDestination)) {
                                marker.setVisible(false);
                            }
                        }
                        
                        drawRouteOnMap();
                    }
                } else {
                    Toast.makeText(this, "Please select a station first", Toast.LENGTH_SHORT).show();
                }
            });
        }

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;

        if (intent.hasExtra("ACTION") && "REMOVE_ROUTE".equals(intent.getStringExtra("ACTION"))) {
            removeCurrentRoute();
            selectedDestination = null;
            if (bottomSheetBehavior != null) {
                bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
            }
            return;
        }

        if (intent.hasExtra("DEST_LAT") && intent.hasExtra("DEST_LNG")) {
            selectedDestination = new LatLng(
                    intent.getDoubleExtra("DEST_LAT", 0),
                    intent.getDoubleExtra("DEST_LNG", 0)
            );
            isNavigating = true;
            // The drawing and pin hiding will happen in onMapReady or when Map becomes available
            if (mMap != null) {
                // Hide other pins immediately if map is ready
                for (Marker marker : stationMarkers) {
                    if (!areLatLngsEqual(marker.getPosition(), selectedDestination)) {
                        marker.setVisible(false);
                    } else {
                        marker.setVisible(true);
                    }
                }
                drawRouteOnMap();
            }
        }
    }

    private void removeCurrentRoute() {
        isNavigating = false;
        NavigationState.clear(this);
        if (currentRoute != null) {
            currentRoute.remove();
            currentRoute = null;
            currentRouteDest = null;
        }
        
        // Show all hidden markers again
        for (Marker marker : stationMarkers) {
            marker.setVisible(true);
        }
        
        if (btnBSNavigate != null) {
            btnBSNavigate.setText("Navigate");
        }
    }

    public static boolean areLatLngsEqual(LatLng l1, LatLng l2) {
        if (l1 == null || l2 == null) return false;
        double precision = 0.0001; 
        return Math.abs(l1.latitude - l2.latitude) < precision &&
               Math.abs(l1.longitude - l2.longitude) < precision;
    }

    private void updateLogo(String input) {
        if (ivStationLogo == null || input == null) return;
        ivStationLogo.setImageResource(BaseActivity.resolveLogoRes(input));
    }

    private void setupMapSearch() {
        if (etMapSearch == null) return;
        searchAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        etMapSearch.setAdapter(searchAdapter);
        etMapSearch.setOnItemClickListener((parent, view, position, id) -> {
            String selection = (String) parent.getItemAtPosition(position);
            searchMapLocation(selection);
        });
        etMapSearch.setOnEditorActionListener((v, actionId, event) -> {
            String query = etMapSearch.getText().toString().trim();
            if (query.length() >= 2 && mMap != null) searchMapLocation(query);
            else if (query.isEmpty()) resetMapPins();
            else Toast.makeText(this, "Enter a location first", Toast.LENGTH_SHORT).show();
            return true;
        });
        etMapSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().trim();
                if (query.length() >= 2) updateSearchSuggestions(query);
                else if (query.isEmpty()) resetMapPins();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void resetMapPins() {
        if (mMap == null) return;
        currentSearchQuery = null;
        mMap.clear();
        addedPlaceIds.clear();
        stationMarkers.clear();
        removeCurrentRoute();
        if (bottomSheetBehavior != null) bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        addDatabaseMarkers(null, null);
        fetchGasStationsFromGoogleMaps();
        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(10.3157, 123.8854), 10f));
    }

    private void updateSearchSuggestions(String query) {
        RectangularBounds cebuBounds = RectangularBounds.newInstance(new LatLng(9.40, 123.30), new LatLng(11.35, 124.05));
        FindAutocompletePredictionsRequest request = FindAutocompletePredictionsRequest.builder()
                .setSessionToken(sessionToken).setLocationRestriction(cebuBounds).setQuery(query).build();
        placesClient.findAutocompletePredictions(request).addOnSuccessListener(response -> {
            List<String> suggestions = new ArrayList<>();
            for (AutocompletePrediction prediction : response.getAutocompletePredictions()) {
                String fullText = prediction.getFullText(null).toString();
                if (!isExcludedLocation(null, fullText)) suggestions.add(cleanAddress(fullText));
            }
            searchAdapter.clear();
            searchAdapter.addAll(suggestions);
            searchAdapter.notifyDataSetChanged();
        }).addOnFailureListener(e -> Log.e(TAG, "Autocomplete fetch failed", e));
    }

    private void searchMapLocation(String query) {
        if (placesClient == null || mMap == null) return;
        String cleanedQuery = cleanAddress(query);
        currentSearchQuery = cleanedQuery;
        List<Place.Field> fields = Arrays.asList(Place.Field.ID, Place.Field.NAME, Place.Field.LAT_LNG, Place.Field.ADDRESS);
        RectangularBounds cebuBounds = RectangularBounds.newInstance(new LatLng(9.40, 123.30), new LatLng(11.35, 124.05));
        String apiQuery = cleanedQuery;
        if (!apiQuery.toLowerCase().contains("gas")) apiQuery += " gas stations";
        SearchByTextRequest request = SearchByTextRequest.builder(apiQuery, fields).setMaxResultCount(15).setLocationRestriction(cebuBounds).build();
        placesClient.searchByText(request).addOnSuccessListener(response -> {
            if (currentSearchQuery == null || !currentSearchQuery.equals(cleanedQuery)) return;
            removeCurrentRoute();
            mMap.clear();
            addedPlaceIds.clear();
            stationMarkers.clear();
            LatLngBounds.Builder boundsBuilder = new LatLngBounds.Builder();
            boolean hasSearchPoint = false;
            for (Place place : response.getPlaces()) {
                if (!matchesSearchQuery(place, cleanedQuery)) continue;
                if (isExcludedLocation(place.getName(), place.getAddress())) continue;
                
                LatLng pos = place.getLatLng();
                if (pos != null && isInsideCebuMainland(pos.latitude, pos.longitude)) {
                    if (!isTooCloseToDatabaseStation(pos)) {
                        Marker marker = mMap.addMarker(new MarkerOptions().position(pos).title(place.getName()).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
                        if (marker != null) {
                            marker.setTag(place);
                            stationMarkers.add(marker);
                        }
                    }
                    boundsBuilder.include(pos);
                    hasSearchPoint = true;
                }
            }
            addDatabaseMarkers(cleanedQuery, boundsBuilder);
            if (hasSearchPoint) mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 140));
            else Toast.makeText(this, "No matching stations found in \"" + cleanedQuery + "\"", Toast.LENGTH_SHORT).show();
            if (bottomSheetBehavior != null) bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN);
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Map search failed", e);
            Toast.makeText(this, "Search failed", Toast.LENGTH_SHORT).show();
        });
    }

    private boolean isInsideCebuMainland(double lat, double lng) {
        if (lat < 9.35 || lat > 11.40 || lng < 123.25 || lng > 124.10) return false;
        if (lat > 10.95 && lng < 123.94) return false;
        if (lat < 10.10 && lng < 123.28) return false;
        if (lat < 10.30 && lng > 124.00) return false;
        return true;
    }

    private boolean isExcludedLocation(String name, String address) {
        String combined = ((name != null ? name : "") + " " + (address != null ? address : "")).toLowerCase();
        if (combined.contains("madridejos") || combined.contains("santa fe")) return true;
        if (combined.contains("bantayan") && !combined.contains("daanbantayan")) return true;
        if (combined.contains("negros") || combined.contains("bohol") || combined.contains("siquijor") || combined.contains("leyte")) return true;
        return false;
    }

    private boolean addDatabaseMarkers(String zoomQuery, LatLngBounds.Builder builder) {
        if (mMap == null) return false;
        boolean addedAny = false;
        for (GasStation station : allDbStations) {
            if (!isInsideCebuMainland(station.getLat(), station.getLng())) continue;
            if (isExcludedLocation(station.station_name, station.getFormattedAddress())) continue;
            if (zoomQuery != null && !matchesSearchQuery(station, zoomQuery)) continue;
            
            LatLng pos = new LatLng(station.getLat(), station.getLng());
            Marker marker = mMap.addMarker(new MarkerOptions().position(pos).title(station.station_name).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
            if (marker != null) {
                marker.setTag(station);
                stationMarkers.add(marker);
                
                // If currently navigating, hide pins that are not the destination
                if (isNavigating && selectedDestination != null && !areLatLngsEqual(pos, selectedDestination)) {
                    marker.setVisible(false);
                }
            }
            if (builder != null) {
                builder.include(pos);
                addedAny = true;
            }
        }
        return addedAny;
    }

    private boolean matchesSearchQuery(GasStation station, String query) {
        if (query == null || query.isEmpty()) return true;
        String cleaned = cleanAddress(query).toLowerCase();
        String[] terms = cleaned.split("[,\\s]+");
        StringBuilder sb = new StringBuilder();
        sb.append(station.station_name != null ? station.station_name : "").append(" ");
        sb.append(station.company != null ? station.company : "").append(" ");
        sb.append(station.getFormattedAddress() != null ? station.getFormattedAddress() : "").append(" ");
        if (station.fuels != null) {
            for (Fuel fuel : station.fuels) {
                sb.append(fuel.fuel_type != null ? fuel.fuel_type : "").append(" ");
                sb.append(fuel.brand != null ? fuel.brand : "").append(" ");
            }
        }
        String fullData = sb.toString().toLowerCase();
        for (String term : terms) {
            if (term.length() < 2) continue;
            if (!fullData.contains(term)) return false;
        }
        return true;
    }

    private boolean matchesSearchQuery(Place place, String query) {
        if (query == null || query.isEmpty()) return true;
        String cleaned = cleanAddress(query).toLowerCase();
        String[] terms = cleaned.split("[,\\s]+");
        String name = place.getName() != null ? place.getName().toLowerCase() : "";
        String addr = place.getAddress() != null ? place.getAddress().toLowerCase() : "";
        String fullData = name + " " + addr;
        for (String term : terms) {
            if (term.length() < 2) continue;
            if (!fullData.contains(term)) return false;
        }
        return true;
    }

    @Override
    public void openMapPage(View view) { if (etMapSearch != null) etMapSearch.setText(""); resetMapPins(); }

    private void drawRouteOnMap() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
            return;
        }
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                LatLng origin = new LatLng(location.getLatitude(), location.getLongitude());
                fetchAndDrawRoute(origin, selectedDestination);
            } else { 
                Toast.makeText(this, "Location unavailable. Is GPS on?", Toast.LENGTH_SHORT).show(); 
                removeCurrentRoute();
            }
        });
    }

    private void fetchAndDrawRoute(LatLng origin, LatLng dest) {
        String urlString = "https://maps.googleapis.com/maps/api/directions/json?origin=" + origin.latitude + "," + origin.longitude + "&destination=" + dest.latitude + "," + dest.longitude + "&mode=driving&key=" + API_KEY;
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder json = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) json.append(line);
                JSONObject response = new JSONObject(json.toString());
                if (response.optString("status").equals("OK")) {
                    JSONArray routes = response.getJSONArray("routes");
                    if (routes.length() > 0) {
                        String encodedPolyline = routes.getJSONObject(0).getJSONObject("overview_polyline").getString("points");
                        List<LatLng> path = PolyUtil.decode(encodedPolyline);
                        runOnUiThread(() -> {
                            // Clean up previous polyline if any
                            if (currentRoute != null) currentRoute.remove();
                            
                            currentRoute = mMap.addPolyline(new PolylineOptions().addAll(path).width(15).color(Color.rgb(174, 12, 0)).geodesic(true));
                            currentRouteDest = dest;
                            NavigationState.setDestination(MapActivity.this, dest);
                            isNavigating = true;
                            
                            // Re-ensure only destination pin is visible (in case new pins were added during fetch)
                            for (Marker marker : stationMarkers) {
                                if (!areLatLngsEqual(marker.getPosition(), dest)) {
                                    marker.setVisible(false);
                                } else {
                                    marker.setVisible(true);
                                }
                            }
                            
                            mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(new LatLngBounds.Builder().include(origin).include(dest).build(), 150));
                            if (btnBSNavigate != null) btnBSNavigate.setText("Remove");
                            Toast.makeText(this, "Route updated", Toast.LENGTH_SHORT).show();
                        });
                    }
                } else {
                    runOnUiThread(this::removeCurrentRoute);
                }
            } catch (Exception e) { 
                Log.e(TAG, "Route fetch failed", e); 
                runOnUiThread(this::removeCurrentRoute);
            }
        }).start();
    }

    private void fetchGasStationsFromDatabase() {
        ApiClient.getService().getStations(null, null, null).enqueue(new Callback<List<GasStation>>() {
            @Override public void onResponse(@NonNull Call<List<GasStation>> call, @NonNull Response<List<GasStation>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    allDbStations.clear();
                    allDbStations.addAll(response.body());
                    addDatabaseMarkers(currentSearchQuery, null);
                }
                fetchGasStationsFromGoogleMaps();
            }
            @Override public void onFailure(@NonNull Call<List<GasStation>> call, @NonNull Throwable t) { fetchGasStationsFromGoogleMaps(); }
        });
    }

    private void fetchGasStationsFromGoogleMaps() {
        List<Place.Field> fields = Arrays.asList(Place.Field.ID, Place.Field.NAME, Place.Field.LAT_LNG, Place.Field.ADDRESS);
        addedPlaceIds.clear();
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(9.40, 123.30), new LatLng(9.70, 123.55)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(9.70, 123.30), new LatLng(10.00, 123.65)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(10.00, 123.45), new LatLng(10.35, 123.80)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(10.00, 123.80), new LatLng(10.35, 124.05)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(10.35, 123.60), new LatLng(10.70, 123.90)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(10.35, 123.90), new LatLng(10.70, 124.05)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(10.70, 123.95), new LatLng(11.00, 124.05)), fields);
        searchInRegion("gas stations", RectangularBounds.newInstance(new LatLng(11.00, 123.95), new LatLng(11.35, 124.05)), fields);
    }

    private void searchInRegion(String query, RectangularBounds bounds, List<Place.Field> fields) {
        SearchByTextRequest request = SearchByTextRequest.builder(query, fields).setMaxResultCount(20).setLocationRestriction(bounds).build();
        placesClient.searchByText(request).addOnSuccessListener(response -> {
            if (currentSearchQuery != null) return;
            for (Place place : response.getPlaces()) {
                if (place.getId() != null && addedPlaceIds.contains(place.getId())) continue;
                if (isExcludedLocation(place.getName(), place.getAddress())) continue;
                
                LatLng pos = place.getLatLng();
                if (pos != null && isInsideCebuMainland(pos.latitude, pos.longitude)) {
                    if (!isTooCloseToDatabaseStation(pos)) {
                        Marker marker = mMap.addMarker(new MarkerOptions().position(pos).title(place.getName()).icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
                        if (marker != null) {
                            marker.setTag(place);
                            stationMarkers.add(marker);
                            
                            // If currently navigating, hide pins that are not the destination
                            if (isNavigating && selectedDestination != null && !areLatLngsEqual(pos, selectedDestination)) {
                                marker.setVisible(false);
                            }
                        }
                        if (place.getId() != null) addedPlaceIds.add(place.getId());
                    }
                }
            }
        });
    }

    private boolean isTooCloseToDatabaseStation(LatLng googleLoc) {
        for (GasStation station : allDbStations) {
            float[] res = new float[1];
            Location.distanceBetween(googleLoc.latitude, googleLoc.longitude, station.getLat(), station.getLng(), res);
            if (res[0] < 50) return true;
        }
        return false;
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        mMap.setPadding(0, 0, 0, 160);
        mMap.setMapStyle(new MapStyleOptions("[{\"featureType\":\"poi\",\"stylers\":[{\"visibility\":\"off\"}]}]"));
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) mMap.setMyLocationEnabled(true);
        mMap.setOnMarkerClickListener(marker -> {
            Object tag = marker.getTag();
            if (tag instanceof Place) populateBottomSheetFromPlace((Place) tag);
            else if (tag instanceof GasStation) populateBottomSheetFromGasStation((GasStation) tag);
            if (bottomSheetBehavior != null) bottomSheetBehavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            return true;
        });
        mMap.setOnMapClickListener(latLng -> { if (bottomSheetBehavior != null) bottomSheetBehavior.setState(BottomSheetBehavior.STATE_HIDDEN); });
        
        if (selectedDestination != null) {
            // Already handled pin hiding in handleIntent, but re-ensure here if needed
            for (Marker marker : stationMarkers) {
                if (!areLatLngsEqual(marker.getPosition(), selectedDestination)) {
                    marker.setVisible(false);
                } else {
                    marker.setVisible(true);
                }
            }
            drawRouteOnMap();
        } else {
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(new LatLng(10.3157, 123.8854), 10f));
        }
        fetchGasStationsFromDatabase();
    }

    private void populateBottomSheetFromPlace(Place place) {
        selectedDestination = place.getLatLng();
        tvBSName.setText(place.getName());
        tvBSAddress.setText(cleanAddress(place.getAddress()));
        tvBSBrand.setVisibility(View.GONE);
        updateLogo(place.getName());
        updateNavigateButtonText();
        resetFuelPrices();
    }

    private void populateBottomSheetFromGasStation(GasStation station) {
        selectedDestination = new LatLng(station.getLat(), station.getLng());
        tvBSName.setText(station.station_name);
        tvBSAddress.setText(cleanAddress(station.getFormattedAddress()));
        tvBSBrand.setText(station.company != null ? station.company : "Database Station");
        tvBSBrand.setVisibility(View.VISIBLE);
        updateLogo(station.company);
        updateNavigateButtonText();
        resetFuelPrices();
        if (station.fuels != null) {
            for (int i = 0; i < Math.min(station.fuels.size(), 4); i++) {
                Fuel fuel = station.fuels.get(i);
                fuelRows[i].setVisibility(View.VISIBLE);
                tvBSPrices[i].setText(String.format(Locale.getDefault(), "₱%.2f/L", fuel.price));
                tvBSFuelLabels[i].setText(fuel.brand != null ? fuel.brand : "Fuel");
                tvBSFuelTypes[i].setText(fuel.fuel_type != null ? fuel.fuel_type : "Type");
            }
        }
    }

    private void updateNavigateButtonText() {
        if (btnBSNavigate == null) return;
        if (currentRoute != null && selectedDestination != null && currentRouteDest != null &&
            areLatLngsEqual(selectedDestination, currentRouteDest)) {
            btnBSNavigate.setText("Remove");
        } else {
            btnBSNavigate.setText("Navigate");
        }
    }

    private void resetFuelPrices() {
        for (int i = 0; i < 4; i++) {
            fuelRows[i].setVisibility(View.GONE);
            tvBSPrices[i].setText("");
            tvBSFuelLabels[i].setText("");
            tvBSFuelTypes[i].setText("");
        }
    }

    private String cleanAddress(String address) {
        if (address == null) return "";
        return address.replace(", Philippines", "").replace("Philippines", "").trim();
    }
}