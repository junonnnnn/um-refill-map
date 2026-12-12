package com.example.umborrowbuddy.features.module4.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Date;

public final class TimelineEntry {
    private final MaintenanceStatus status;
    private final String note;
    private final String photoUrl;
    private final String photoId;
    private final String updatedBy;
    private final Date timestamp;

    public TimelineEntry(
            @NonNull MaintenanceStatus status,
            @Nullable String note,
            @Nullable String photoUrl,
            @Nullable String updatedBy,
            @Nullable Date timestamp) {
        this(status, note, photoUrl, null, updatedBy, timestamp);
    }

    public TimelineEntry(
            @NonNull MaintenanceStatus status,
            @Nullable String note,
            @Nullable String photoUrl,
            @Nullable String photoId,
            @Nullable String updatedBy,
            @Nullable Date timestamp) {
        this.status = status;
        this.note = note == null ? "" : note.trim();
        this.photoUrl = photoUrl == null ? "" : photoUrl.trim();
        this.photoId = photoId == null ? "" : photoId.trim();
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
    public String getPhotoId() {
        return photoId;
    }

    public boolean hasStoredPhoto() {
        return !photoId.isEmpty();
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
