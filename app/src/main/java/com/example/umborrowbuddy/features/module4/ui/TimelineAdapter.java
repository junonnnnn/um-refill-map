package com.example.umborrowbuddy.features.module4.ui;

import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders the vertical status timeline for report.
 */
public class TimelineAdapter extends RecyclerView.Adapter<TimelineAdapter.StepViewHolder> {

    private final List<TimelineEntry> entries = new ArrayList<>();

    public void setEntries(@NonNull List<TimelineEntry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StepViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.m4_item_timeline_step, parent, false);
        return new StepViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StepViewHolder holder, int position) {
        boolean isLast = position == entries.size() - 1;
        holder.bind(entries.get(position), isLast);
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static final class StepViewHolder extends RecyclerView.ViewHolder {
        private final View dotView;
        private final View lineView;
        private final TextView statusText;
        private final TextView metaText;
        private final TextView noteText;
        private final ImageView photoView;

        StepViewHolder(@NonNull View itemView) {
            super(itemView);
            dotView = itemView.findViewById(R.id.m4_timeline_dot);
            lineView = itemView.findViewById(R.id.m4_timeline_line);
            statusText = itemView.findViewById(R.id.m4_timeline_status);
            metaText = itemView.findViewById(R.id.m4_timeline_meta);
            noteText = itemView.findViewById(R.id.m4_timeline_note);
            photoView = itemView.findViewById(R.id.m4_timeline_photo);
        }

        void bind(@NonNull TimelineEntry entry, boolean isLast) {
            Context context = itemView.getContext();
            dotView.setBackgroundColor(ContextCompat.getColor(context, statusColor(entry.getStatus())));
            lineView.setVisibility(isLast ? View.INVISIBLE : View.VISIBLE);

            statusText.setText(entry.getStatus().getDisplayLabel());
            String timestamp = entry.getTimestamp() == null
                    ? ""
                    : new SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(entry.getTimestamp());
            String updatedBy = entry.getUpdatedBy();
            if (!timestamp.isEmpty() && !updatedBy.isEmpty()) {
                metaText.setText(timestamp + " • " + updatedBy);
            } else {
                metaText.setText(!timestamp.isEmpty() ? timestamp : updatedBy);
            }

            if (entry.getNote().isEmpty()) {
                noteText.setVisibility(View.GONE);
            } else {
                noteText.setVisibility(View.VISIBLE);
                noteText.setText(entry.getNote());
            }

            String photoUrl = entry.getPhotoUrl();
            if (photoUrl.startsWith("content://") || photoUrl.startsWith("file://")) {
                photoView.setVisibility(View.VISIBLE);
                photoView.setImageURI(Uri.parse(photoUrl));
            } else {
                photoView.setVisibility(View.GONE);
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
    }
}
