package com.usc.route66;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Recycled horizontal adapter for fuel price chips inside GasStationAdapter cards,
 * replacing dynamic view inflation in onBindViewHolder.
 */
public class FuelChipAdapter extends RecyclerView.Adapter<FuelChipAdapter.ViewHolder> {

    private List<Fuel> fuels = Collections.emptyList();

    public void setFuels(List<Fuel> fuels) {
        this.fuels = fuels != null ? fuels : Collections.emptyList();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_fuel_box_rollback, parent, false);
        view.setBackgroundResource(R.drawable.bg_chip_blue);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Fuel fuel = fuels.get(position);

        String brandName = (fuel.brand != null) ? fuel.brand.toUpperCase(Locale.getDefault()) + " " : "";
        holder.tvFuelType.setText(brandName + (fuel.fuel_type != null ? fuel.fuel_type : ""));
        holder.tvPrice.setText(String.format(Locale.getDefault(), "₱%.2f", fuel.price));
    }

    @Override
    public int getItemCount() {
        return fuels.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvFuelType;
        final TextView tvPrice;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvFuelType = itemView.findViewById(R.id.tvFuelType);
            tvPrice = itemView.findViewById(R.id.tvPriceChange);
            ImageView ivFuelArrow = itemView.findViewById(R.id.ivFuelArrow);

            ivFuelArrow.setVisibility(View.GONE);
            tvFuelType.setTextColor(Color.parseColor("#212121"));
            tvPrice.setTextColor(Color.parseColor("#212121"));
        }
    }
}
