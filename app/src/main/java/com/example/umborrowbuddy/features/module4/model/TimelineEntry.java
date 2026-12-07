package com.example.umborrowbuddy.features.module4.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Date;

public final class TimelineEntry {
    private final MaintenanceStatus status;
    private final String note;
    private final String photoUrl;
    private final String updatedBy;
    private final Date timestamp;

    public TimelineEntry(
            @NonNull MaintenanceStatus status,
            @Nullable String note,
            @Nullable String photoUrl,
            @Nullable String updatedBy,
            @Nullable Date timestamp) {
        this.status = status;
        this.note = note == null ? "" : note.trim();
        this.photoUrl = photoUrl == null ? "" : photoUrl.trim();
        this.updatedBy = updatedBy == null ? "" : updatedBy.trim();
        this.timestamp = timestamp;
    }

    @NonNull
    public MaintenanceStatus getStatus() {
        return status;
    }

    @NonNull
    public String getNote() {
        return note;
    }

    @NonNull
    public String getPhotoUrl() {
        return photoUrl;
    }

    @NonNull
    public String getUpdatedBy() {
        return updatedBy;
    }

    @Nullable
    public Date getTimestamp() {
        return timestamp;
    }
}
