package com.usc.route66;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class NotificationActivity extends BaseActivity {

    private RecyclerView rvNotifications;
    private NotificationAdapter adapter;
    private final List<PriceUpdateResponse> notifList = new ArrayList<>();
    private View loadingLayout;
    private NotificationViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification);

        setupBottomNav(NAV_NEWS);

        rvNotifications = findViewById(R.id.rvNotifications);
        loadingLayout = findViewById(R.id.loadingLayout);

        rvNotifications.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotificationAdapter(notifList);
        rvNotifications.setAdapter(adapter);

        viewModel = new ViewModelProvider(this).get(NotificationViewModel.class);

        findViewById(R.id.chipAll).setOnClickListener(v -> applyFilter("ALL"));
        findViewById(R.id.chipRollback).setOnClickListener(v -> applyFilter("DOWN"));
        findViewById(R.id.chipPriceUp).setOnClickListener(v -> applyFilter("UP"));

        observeViewModel();
        viewModel.loadNotificationsIfNeeded();
    }

    private void observeViewModel() {
        viewModel.isLoading().observe(this, loading -> {
            boolean isLoading = Boolean.TRUE.equals(loading);
            loadingLayout.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            rvNotifications.setVisibility(isLoading ? View.GONE : View.VISIBLE);
        });

        viewModel.getUpdates().observe(this, updates -> {
            if (updates != null) {
                refreshFilteredList(false);
            }
        });

        viewModel.getError().observe(this, errorMsg -> {
            if (errorMsg != null) {
                Toast.makeText(NotificationActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyFilter(String filterType) {
        viewModel.setCurrentFilter(filterType);
        refreshFilteredList(true);
    }

    private void refreshFilteredList(boolean showEmptyToast) {
        notifList.clear();
        notifList.addAll(viewModel.getFilteredUpdates());
        adapter.notifyDataSetChanged();

        if (showEmptyToast && notifList.isEmpty()) {
            Toast.makeText(this, "No updates found for this category", Toast.LENGTH_SHORT).show();
        }
    }
}
