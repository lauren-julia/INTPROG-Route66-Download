package com.usc.route66;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/**
 * Adapter for the notifications list.
 * Consumes PriceUpdateResponse directly — no intermediate Notification wrapper needed.
 */
public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    private List<PriceUpdateResponse> notifications;

    public NotificationAdapter(List<PriceUpdateResponse> notifications) {
        this.notifications = notifications;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification_clean_card, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PriceUpdateResponse n = notifications.get(position);

        holder.tvName.setText(n.stationName);
        holder.tvAddr.setText(n.getFormattedAddress());
        holder.tvMessage.setText(String.format("%s %s: ₱%.2f → ₱%.2f",
                n.brand, n.fuelType, n.oldPrice, n.newPrice));

        double diff = Math.abs(n.newPrice - n.oldPrice);
        holder.tvPriceDiff.setText(String.format(Locale.getDefault(), "₱%.2f", diff));
        holder.tvTime.setText(getRelativeTime(n.updatedAt));

        holder.ivLogo.setImageResource(BaseActivity.resolveLogoRes(n.company));

        boolean isDown = "DOWN".equals(n.getTrend());
        holder.ivArrow.setImageResource(isDown ? R.drawable.arrow_down : R.drawable.arrow_up);
        holder.ivArrow.setColorFilter(Color.parseColor(isDown ? "#15803D" : "#B91C1C"));
        holder.tvPriceDiff.setTextColor(Color.parseColor(isDown ? "#15803D" : "#B91C1C"));
        holder.llTrendChip.getBackground().setTint(Color.parseColor(isDown ? "#DCFCE7" : "#FEE2E2"));
    }

    @Override
    public int getItemCount() {
        return notifications != null ? notifications.size() : 0;
    }

    private static String getRelativeTime(String dateString) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date date = sdf.parse(dateString);
            long diff = System.currentTimeMillis() - date.getTime();
            long days = TimeUnit.MILLISECONDS.toDays(diff);
            if (days == 0) return "Today";
            if (days == 1) return "Yesterday";
            if (days <= 14) return days + " days ago";
            return new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(date);
        } catch (Exception e) {
            return dateString;
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvAddr, tvTime, tvMessage, tvPriceDiff;
        ImageView ivArrow, ivLogo;
        View llTrendChip;

        public ViewHolder(View itemView) {
            super(itemView);
            tvName      = itemView.findViewById(R.id.tvNotifStationName);
            tvAddr      = itemView.findViewById(R.id.tvNotifAddress);
            tvTime      = itemView.findViewById(R.id.tvNotifTime);
            tvMessage   = itemView.findViewById(R.id.tvPriceChangeMessage);
            ivArrow     = itemView.findViewById(R.id.ivTrendArrow);
            tvPriceDiff = itemView.findViewById(R.id.tvPriceDiff);
            llTrendChip = itemView.findViewById(R.id.llTrendChip);
            ivLogo      = itemView.findViewById(R.id.ivNotifLogo);
        }
    }
}
