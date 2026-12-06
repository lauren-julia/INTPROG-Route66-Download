package com.usc.route66;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.maps.model.LatLng;
import com.google.android.material.button.MaterialButton;

import java.util.List;

public class GasStationAdapter extends RecyclerView.Adapter<GasStationAdapter.ViewHolder> {

    private List<GasStation> stations;
    private final RecyclerView.RecycledViewPool fuelViewPool = new RecyclerView.RecycledViewPool();

    public GasStationAdapter(List<GasStation> stations) {
        this.stations = stations;
    }

    public void updateList(List<GasStation> newList) {
        this.stations = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_station_clean_card, parent, false);

        return new ViewHolder(view, fuelViewPool);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        GasStation station = stations.get(position);
        LatLng stationLatLng = new LatLng(station.getLat(), station.getLng());

        holder.tvBSName.setText(station.station_name);
        holder.tvBSAddress.setText(station.getFormattedAddress());
        holder.ivLogo.setImageResource(BaseActivity.resolveLogoRes(station.company));

        holder.fuelChipAdapter.setFuels(station.fuels);

        // Logic to toggle between Navigate and Remove based on persistent navigation state
        if (NavigationState.isNavigatingTo(holder.itemView.getContext(), stationLatLng)) {
            holder.btnBSNavigate.setText("Remove");
        } else {
            holder.btnBSNavigate.setText("Navigate");
        }

        holder.btnBSNavigate.setOnClickListener(v -> {
            Intent intent = new Intent(v.getContext(), MapActivity.class);
            if (holder.btnBSNavigate.getText().toString().equalsIgnoreCase("Remove")) {
                intent.putExtra("ACTION", "REMOVE_ROUTE");
            } else {
                intent.putExtra("DEST_LAT", station.getLat());
                intent.putExtra("DEST_LNG", station.getLng());
                intent.putExtra("STATION_NAME", station.station_name);
            }
            v.getContext().startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return stations != null ? stations.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {

        final TextView tvBSName;
        final TextView tvBSAddress;
        final ImageView ivLogo;
        final RecyclerView rvStationFuels;
        final FuelChipAdapter fuelChipAdapter;
        final MaterialButton btnBSNavigate;

        public ViewHolder(@NonNull View itemView, RecyclerView.RecycledViewPool viewPool) {
            super(itemView);

            tvBSName = itemView.findViewById(R.id.tvBSName);
            tvBSAddress = itemView.findViewById(R.id.tvBSAddress);
            ivLogo = itemView.findViewById(R.id.ivLogo);
            rvStationFuels = itemView.findViewById(R.id.rvStationFuels);
            btnBSNavigate = itemView.findViewById(R.id.btnBSNavigate);

            fuelChipAdapter = new FuelChipAdapter();
            LinearLayoutManager layoutManager = new LinearLayoutManager(
                    itemView.getContext(), LinearLayoutManager.HORIZONTAL, false);
            layoutManager.setInitialPrefetchItemCount(4);
            rvStationFuels.setLayoutManager(layoutManager);
            rvStationFuels.setRecycledViewPool(viewPool);
            rvStationFuels.setAdapter(fuelChipAdapter);
        }
    }
}
