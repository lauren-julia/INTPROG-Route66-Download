package com.usc.route66;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.List;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ChatbotActivity extends BaseActivity {

    private RecyclerView recyclerView;
    private EditText etMessage;
    private ImageButton btnSend;
    private View welcomeSection, suggestionScroll;
    private List<Message> messageList;
    private ChatAdapter chatAdapter;
    private List<GasStation> allStations = new ArrayList<>();
    private FusedLocationProviderClient fusedLocationClient;

    private double userLat = 10.3157;
    private double userLng = 123.8854;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;

    // Keep a reference so we can cancel if the activity is destroyed
    private Call<ChatResponse> pendingChatCall;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chatbot);
        setupBottomNav(NAV_CHATBOT);

        recyclerView = findViewById(R.id.chatRecyclerView);
        welcomeSection = findViewById(R.id.welcomeSection);
        suggestionScroll = findViewById(R.id.suggestionScroll);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);

        messageList = new ArrayList<>();
        chatAdapter = new ChatAdapter(messageList);
        recyclerView.setAdapter(chatAdapter);
        LinearLayoutManager llm = new LinearLayoutManager(this);
        llm.setStackFromEnd(true);
        recyclerView.setLayoutManager(llm);

        // --- WELCOME SECTION LISTENERS ---
        findViewById(R.id.cardCheapest).setOnClickListener(v -> handlePresetClick("Which station has the cheapest diesel near me?"));
        findViewById(R.id.cardRollback).setOnClickListener(v -> handlePresetClick("Show me rollback stations today."));
        View cardTrends = findViewById(R.id.cardTrends);
        if (cardTrends != null) cardTrends.setOnClickListener(v -> handlePresetClick("Why are fuel prices increasing?"));

        // --- IN-CHAT SUGGESTION CHIP LISTENERS ---
        findViewById(R.id.chipNearest).setOnClickListener(v -> handlePresetClick("Nearest gas stations"));
        findViewById(R.id.chipCheapest).setOnClickListener(v -> handlePresetClick("Cheapest gas stations"));
        findViewById(R.id.chipBest).setOnClickListener(v -> handlePresetClick("Best prices nearby"));

        btnSend.setOnClickListener(v -> {
            String question = etMessage.getText().toString().trim();
            if (!question.isEmpty()) {
                startChatUI();
                addToChat(question, Message.SENT_BY_USER);
                etMessage.setText("");
                sendMessageToBackend(question);
            }
        });

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        checkLocationPermissionAndFetch();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Cancel any in-flight chat request to avoid leaking the Activity
        if (pendingChatCall != null) {
            pendingChatCall.cancel();
            pendingChatCall = null;
        }
    }

    private void startChatUI() {
        if (welcomeSection.getVisibility() == View.VISIBLE) {
            welcomeSection.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
            if (suggestionScroll != null) suggestionScroll.setVisibility(View.VISIBLE);
        }
    }

    private void handlePresetClick(String query) {
        startChatUI();
        addToChat(query, Message.SENT_BY_USER);
        sendMessageToBackend(query);
    }

    private void sendMessageToBackend(String message) {
        addToChat("Typing...", Message.SENT_BY_BOT);

        // Take up to 15 nearest stations (already sorted by distance from /map/stations-near $geoNear)
        int limit = Math.min(allStations.size(), 15);
        List<ChatRequest.ContextStation> contextStations = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            GasStation station = allStations.get(i);
            double distanceKm = station.getDistanceKm();
            if (distanceKm == 0.0 && station.location != null && station.location.coordinates != null && station.location.coordinates.size() >= 2) {
                float[] res = new float[1];
                Location.distanceBetween(
                        userLat, userLng,
                        station.getLat(),
                        station.getLng(),
                        res
                );
                distanceKm = Math.round(res[0] / 1000.0 * 100.0) / 100.0;
            }

            List<ChatRequest.ContextFuel> contextFuels = new ArrayList<>();
            if (station.fuels != null) {
                for (Fuel fuel : station.fuels) {
                    contextFuels.add(new ChatRequest.ContextFuel(
                            fuel.fuel_type,
                            fuel.brand,
                            fuel.price,
                            fuel.updated_at
                    ));
                }
            }
            contextStations.add(new ChatRequest.ContextStation(
                    station.station_name,
                    station.company,
                    distanceKm,
                    contextFuels
            ));
        }

        ChatRequest request = new ChatRequest(
                message,
                new ChatRequest.UserLocation(userLat, userLng),
                contextStations
        );

        // Cancel any previous in-flight request before firing a new one
        if (pendingChatCall != null) {
            pendingChatCall.cancel();
        }

        pendingChatCall = ApiClient.getService().sendChatMessage(request);
        pendingChatCall.enqueue(new Callback<ChatResponse>() {
            @Override
            public void onResponse(@NonNull Call<ChatResponse> call, @NonNull Response<ChatResponse> response) {
                if (call.isCanceled()) return;

                if (response.isSuccessful() && response.body() != null) {
                    ChatResponse body = response.body();
                    if (body.reply != null && !body.reply.isEmpty()) {
                        addResponseToChat(body.reply);
                    } else if (body.error != null) {
                        addResponseToChat("Server error: " + body.error);
                    } else {
                        addResponseToChat("Received an empty response. Please try again.");
                    }
                } else {
                    String errorMsg = "HTTP Error " + response.code() + ": Server busy.";
                    try (ResponseBody errorBody = response.errorBody()) {
                        if (errorBody != null) {
                            String rawError = errorBody.string();
                            ChatResponse errBody = new Gson().fromJson(rawError, ChatResponse.class);
                            if (errBody != null && errBody.error != null && !errBody.error.isEmpty()) {
                                errorMsg = "Server error (" + response.code() + "): " + errBody.error;
                            }
                        }
                    } catch (Exception ignored) {
                        // Fall back to generic HTTP error message
                    }
                    addResponseToChat(errorMsg);
                }
            }

            @Override
            public void onFailure(@NonNull Call<ChatResponse> call, @NonNull Throwable t) {
                if (call.isCanceled()) return;
                addResponseToChat("Network error: " + t.getMessage());
            }
        });
    }

    private void addToChat(String message, String sentBy) {
        runOnUiThread(() -> {
            messageList.add(new Message(message, sentBy));
            chatAdapter.notifyItemInserted(messageList.size() - 1);
            recyclerView.smoothScrollToPosition(messageList.size() - 1);
        });
    }

    private void addResponseToChat(String response) {
        runOnUiThread(() -> {
            if (!messageList.isEmpty()) {
                int lastIndex = messageList.size() - 1;
                messageList.get(lastIndex).setText(response);
                chatAdapter.notifyItemChanged(lastIndex);
                recyclerView.smoothScrollToPosition(lastIndex);
            }
        });
    }

    private void checkLocationPermissionAndFetch() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            getLastLocation();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            getLastLocation();
        }
    }

    private void getLastLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            fetchGasStations();
            return;
        }
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            if (location != null) {
                userLat = location.getLatitude();
                userLng = location.getLongitude();
            }
            fetchGasStations();
        });
    }

    private void fetchGasStations() {
        ApiClient.getService().getNearbyStations(userLat, userLng, 5000)
                .enqueue(new Callback<List<GasStation>>() {
                    @Override
                    public void onResponse(@NonNull Call<List<GasStation>> call, @NonNull Response<List<GasStation>> response) {
                        if (response.isSuccessful() && response.body() != null) {
                            allStations.clear();
                            allStations.addAll(response.body());
                        }
                    }
                    @Override
                    public void onFailure(@NonNull Call<List<GasStation>> call, @NonNull Throwable t) {
                        // Silently fail — chatbot will work with empty context
                    }
                });
    }
}
