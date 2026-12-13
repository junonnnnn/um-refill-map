package com.example.umborrowbuddy.features.module6.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Recent check-ins at a station, counted by what people saw. Pure, for unit tests. */
public final class CheckInSummary {

    /** Only check-ins this recent are counted. */
    public static final long WINDOW_MS = TimeUnit.HOURS.toMillis(24);

    private final Map<CheckInStatus, Integer> counts;
    private final int total;

    private CheckInSummary(@NonNull Map<CheckInStatus, Integer> counts, int total) {
        this.counts = Collections.unmodifiableMap(counts);
        this.total = total;
    }

    /**
     * Counts check-ins from the last {@link #WINDOW_MS} before {@code now}. Check-ins without
     * a server time yet, or dated in the future by more than a minute of clock skew, are skipped.
     */
    @NonNull
    public static CheckInSummary of(@NonNull List<StationCheckIn> checkIns, @NonNull Date now) {
        Map<CheckInStatus, Integer> counts = new EnumMap<>(CheckInStatus.class);
        long from = now.getTime() - WINDOW_MS;
        long to = now.getTime() + TimeUnit.MINUTES.toMillis(1);
        int total = 0;
        for (StationCheckIn checkIn : checkIns) {
            if (checkIn.updatedAt == null) continue;
            long at = checkIn.updatedAt.getTime();
            if (at < from || at > to) continue;
            Integer current = counts.get(checkIn.status);
            counts.put(checkIn.status, current == null ? 1 : current + 1);
            total++;
        }
        return new CheckInSummary(counts, total);
    }

    public int count(@NonNull CheckInStatus status) {
        Integer value = counts.get(status);
        return value == null ? 0 : value;
    }

    public int total() {
        return total;
    }

    public boolean isEmpty() {
        return total == 0;
    }

    /** The user's own check-in among {@code checkIns}, or null if they have none. */
    @Nullable
    public static StationCheckIn mine(@NonNull List<StationCheckIn> checkIns, @NonNull String uid) {
        for (StationCheckIn checkIn : checkIns) {
            if (uid.equals(checkIn.uid)) return checkIn;
        }
        return null;
    }
}
