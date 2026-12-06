package com.usc.route66;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * ViewModel for NotificationActivity.
 * Caches fetched price updates across configuration changes (e.g., screen rotation)
 * so the /app/notifications/latest endpoint isn't unnecessarily re-queried.
 */
public class NotificationViewModel extends ViewModel {

    private static final String TAG = "NotificationViewModel";

    private final MutableLiveData<List<PriceUpdateResponse>> updatesLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loadingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorLiveData = new MutableLiveData<>();

    private String currentFilter = "ALL";
    private Call<List<PriceUpdateResponse>> pendingCall;

    public LiveData<List<PriceUpdateResponse>> getUpdates() {
        return updatesLiveData;
    }

    public LiveData<Boolean> isLoading() {
        return loadingLiveData;
    }

    public LiveData<String> getError() {
        return errorLiveData;
    }

    public String getCurrentFilter() {
        return currentFilter;
    }

    public void setCurrentFilter(String filter) {
        this.currentFilter = filter;
    }

    public void loadNotificationsIfNeeded() {
        if (updatesLiveData.getValue() != null) {
            return;
        }
        fetchNotifications();
    }

    public void fetchNotifications() {
        if (pendingCall != null) {
            pendingCall.cancel();
        }

        loadingLiveData.setValue(true);
        errorLiveData.setValue(null);

        pendingCall = ApiClient.getService().getGlobalPriceUpdates();
        pendingCall.enqueue(new Callback<List<PriceUpdateResponse>>() {
            @Override
            public void onResponse(@NonNull Call<List<PriceUpdateResponse>> call,
                                   @NonNull Response<List<PriceUpdateResponse>> response) {
                if (call.isCanceled()) return;
                loadingLiveData.setValue(false);

                if (response.isSuccessful() && response.body() != null) {
                    updatesLiveData.setValue(response.body());
                } else {
                    errorLiveData.setValue("Server error: " + response.code());
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<PriceUpdateResponse>> call, @NonNull Throwable t) {
                if (call.isCanceled()) return;
                loadingLiveData.setValue(false);
                Log.e(TAG, "Error: " + t.getMessage());
                errorLiveData.setValue("Couldn't refresh prices");
            }
        });
    }

    public List<PriceUpdateResponse> getFilteredUpdates() {
        List<PriceUpdateResponse> all = updatesLiveData.getValue();
        if (all == null) return Collections.emptyList();
        if ("ALL".equals(currentFilter)) return new ArrayList<>(all);

        List<PriceUpdateResponse> filtered = new ArrayList<>();
        for (PriceUpdateResponse update : all) {
            if (currentFilter.equals(update.getTrend())) {
                filtered.add(update);
            }
        }
        return filtered;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (pendingCall != null) {
            pendingCall.cancel();
            pendingCall = null;
        }
    }
}
