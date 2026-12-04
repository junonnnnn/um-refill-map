package com.example.umborrowbuddy.features.module4.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class MaintenanceQueueAdapter extends RecyclerView.Adapter<MaintenanceQueueAdapter.ReportViewHolder> {

    public interface OnReportClickListener {
        void onReportClick(@NonNull MaintenanceReport report);
    }

    private final List<MaintenanceReport> reports = new ArrayList<>();
    private final OnReportClickListener listener;

    public MaintenanceQueueAdapter(@NonNull OnReportClickListener listener) {
        this.listener = listener;
    }

    public void setReports(@NonNull List<MaintenanceReport> newReports) {
        reports.clear();
        reports.addAll(newReports);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReportViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_report_queue, parent, false);
        return new ReportViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportViewHolder holder, int position) {
        holder.bind(reports.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return reports.size();
    }

    static final class ReportViewHolder extends RecyclerView.ViewHolder {
        private final TextView priorityBadge;
        private final TextView statusBadge;
        private final TextView ageText;
        private final TextView stationText;
        private final TextView categoryText;
        private final TextView descriptionText;

        ReportViewHolder(@NonNull View itemView) {
            super(itemView);
            priorityBadge = itemView.findViewById(R.id.m4_item_priority);
            statusBadge = itemView.findViewById(R.id.m4_item_status);
            ageText = itemView.findViewById(R.id.m4_item_age);
            stationText = itemView.findViewById(R.id.m4_item_station);
            categoryText = itemView.findViewById(R.id.m4_item_category);
            descriptionText = itemView.findViewById(R.id.m4_item_description);
        }

        void bind(@NonNull MaintenanceReport report, @NonNull OnReportClickListener listener) {
            Context context = itemView.getContext();
            priorityBadge.setText(report.getPriority().getLabel());
            priorityBadge.setBackgroundColor(ContextCompat.getColor(context, priorityColor(report.getPriority())));

            statusBadge.setText(report.getStatus().getDisplayLabel());
            statusBadge.setBackgroundColor(ContextCompat.getColor(context, statusColor(report.getStatus())));

            ageText.setText(formatAge(context, report.getCreatedAt()));
            stationText.setText(report.getStationName());
            categoryText.setText(report.getCategory());
            descriptionText.setText(report.getDescription());

            itemView.setOnClickListener(v -> listener.onReportClick(report));
        }

        @ColorRes
        private static int priorityColor(@NonNull MaintenancePriority priority) {
            switch (priority) {
                case URGENT:
                    return R.color.m4_priority_urgent;
                case HIGH:
                    return R.color.m4_priority_high;
                case LOW:
                    return R.color.m4_priority_low;
                case MEDIUM:
                default:
                    return R.color.m4_priority_medium;
            }
        }

        @ColorRes
        private static int statusColor(@NonNull MaintenanceStatus status) {
            switch (status) {
                case IN_PROGRESS:
                    return R.color.m4_status_in_progress;
                case RESOLVED:
                case CLOSED:
                    return R.color.m4_status_resolved;
                case OPEN:
                default:
                    return R.color.m4_status_open;
            }
        }

        @NonNull
        private static String formatAge(@NonNull Context context, @Nullable Date createdAt) {
            if (createdAt == null) {
                return context.getString(R.string.m4_age_just_now);
            }
            long diffMs = Math.max(0L, System.currentTimeMillis() - createdAt.getTime());
            long minutes = diffMs / 60_000L;
            if (minutes < 1) {
                return context.getString(R.string.m4_age_just_now);
            }
            if (minutes < 60) {
                return context.getString(R.string.m4_age_minutes, (int) minutes);
            }
            long hours = minutes / 60L;
            if (hours < 24) {
                return context.getString(R.string.m4_age_hours, (int) hours);
            }
            long days = hours / 24L;
            return context.getString(R.string.m4_age_days, (int) days);
        }
    }
}
