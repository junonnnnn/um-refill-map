package com.example.umborrowbuddy.features.module4.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TimelineAdapter {
    public interface PhotoLoader {
        void load(@NonNull String photoId, @NonNull ImageView target);
    }

    private final List<TimelineEntry> entries = new ArrayList<>();
    private final LinearLayout container;
    @Nullable
    private final PhotoLoader photoLoader;

    public TimelineAdapter(@NonNull LinearLayout container, @Nullable PhotoLoader photoLoader) {
        this.container = container;
        this.photoLoader = photoLoader;
    }

    public void setEntries(@NonNull List<TimelineEntry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    public void notifyDataSetChanged() {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        for (int i = 0; i < entries.size(); i++) {
            View row = inflater.inflate(R.layout.m4_item_timeline_step, container, false);
            new StepViewHolder(row).bind(entries.get(i), i == entries.size() - 1, photoLoader);
            container.addView(row);
        }
    }

    static final class StepViewHolder {
        private final View itemView;
        private final View dotView;
        private final View lineView;
        private final TextView statusText;
        private final TextView metaText;
        private final TextView noteText;
        private final ImageView photoView;

        StepViewHolder(@NonNull View itemView) {
            this.itemView = itemView;
            dotView = itemView.findViewById(R.id.m4_timeline_dot);
            lineView = itemView.findViewById(R.id.m4_timeline_line);
            statusText = itemView.findViewById(R.id.m4_timeline_status);
            metaText = itemView.findViewById(R.id.m4_timeline_meta);
            noteText = itemView.findViewById(R.id.m4_timeline_note);
            photoView = itemView.findViewById(R.id.m4_timeline_photo);
        }

        void bind(@NonNull TimelineEntry entry, boolean isLast, @Nullable PhotoLoader photoLoader) {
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
            
            photoView.setTag(null);
            photoView.setImageDrawable(null);
            photoView.setVisibility(View.GONE);
            if (entry.hasStoredPhoto() && photoLoader != null) {
                photoView.setTag(entry.getPhotoId());
                photoLoader.load(entry.getPhotoId(), photoView);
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
