package com.example.umborrowbuddy.features.module6;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module1.auth.AuthGuard;
import com.example.umborrowbuddy.features.module1.auth.AuthRepository;
import com.example.umborrowbuddy.features.module1.auth.LoginActivity;
import com.example.umborrowbuddy.features.module1.auth.RoleRouter;
import com.example.umborrowbuddy.features.module6.data.CommunityRepository;
import com.example.umborrowbuddy.features.module6.model.CheckInStatus;
import com.example.umborrowbuddy.features.module6.model.CheckInSummary;
import com.example.umborrowbuddy.features.module6.model.CommunityReport;
import com.example.umborrowbuddy.features.module6.model.ReportConfirmation;
import com.example.umborrowbuddy.features.module6.model.StationCheckIn;
import com.example.umborrowbuddy.shared.model.UserProfile;
import com.example.umborrowbuddy.shared.model.UserRole;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Module 6 community screen for one station, opened through {@link CommunityContract}.
 *
 * <ul>
 *   <li>Check-in: what the user saw at the station, one per user per station, summarised for
 *   the last 24 hours as counts only.</li>
 *   <li>"I'm seeing this too" on the station's open reports, one per user per report, so people
 *   confirm instead of filing duplicates and staff see how many are affected.</li>
 *   <li>The user's own contribution totals.</li>
 * </ul>
 * Nothing loads until Module 1's server-backed profile check succeeds. Community input is
 * advisory: it never changes a station's or a report's status.
 */
public class CommunityActivity extends AppCompatActivity {

    private AuthRepository authRepository;
    private CommunityRepository repository;

    private TextView stationName;
    private TextView stationPlace;
    private ProgressBar progress;
    private TextView feedback;
    private Button retryButton;
    private View content;
    private ChipGroup checkInGroup;
    private TextView myCheckInText;
    private Button saveCheckInButton;
    private Button removeCheckInButton;
    private TextView summaryText;
    private LinearLayout reportsList;
    private TextView contributionsText;

    @Nullable private String stationId;
    /** Set only after the server profile check succeeds; null means the screen is gated. */
    @Nullable private String uid;
    @Nullable private UserRole role;
    @Nullable private StationCheckIn myCheckIn;
    /** Ignores results of loads that a newer load has replaced. */
    private int loadGeneration;
    private boolean writing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.m6_activity_community);

        View root = findViewById(R.id.m6_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);

        authRepository = new AuthRepository();
        repository = new CommunityRepository();

        stationName = findViewById(R.id.m6_station_name);
        stationPlace = findViewById(R.id.m6_station_place);
        progress = findViewById(R.id.m6_progress);
        feedback = findViewById(R.id.m6_feedback);
        retryButton = findViewById(R.id.m6_retry_btn);
        content = findViewById(R.id.m6_content);
        checkInGroup = findViewById(R.id.m6_checkin_group);
        myCheckInText = findViewById(R.id.m6_my_checkin);
        saveCheckInButton = findViewById(R.id.m6_save_checkin_btn);
        removeCheckInButton = findViewById(R.id.m6_remove_checkin_btn);
        summaryText = findViewById(R.id.m6_checkin_summary);
        reportsList = findViewById(R.id.m6_reports_list);
        contributionsText = findViewById(R.id.m6_contributions);

        // Up returns to whichever screen opened this one (the station sheet on the map).
        findViewById(R.id.m6_up_btn).setOnClickListener(v -> finish());
        retryButton.setOnClickListener(v -> validateProfile());
        saveCheckInButton.setOnClickListener(v -> saveCheckIn());
        removeCheckInButton.setOnClickListener(v -> removeCheckIn());

        String requested = getIntent().getStringExtra(CommunityContract.EXTRA_STATION_ID);
        stationId = requested == null || requested.trim().isEmpty() ? null : requested.trim();
        if (stationId == null) {
            showFeedback(R.string.m6_missing_station, false);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (stationId != null && !writing) {
            validateProfile();
        }
    }

    // ---------------------------------------------------------------- Module 1 gate

    private void validateProfile() {
        if (AuthGuard.checkAuthState() != AuthGuard.AuthState.AUTHENTICATED_AND_VERIFIED) {
            kickToLogin();
            return;
        }
        FirebaseUser user = authRepository.getCurrentUser();
        if (user == null) {
            kickToLogin();
            return;
        }
        uid = null;
        int generation = ++loadGeneration;
        setLoading(true);
        String currentUid = user.getUid();
        authRepository.getUserProfile(currentUid, new AuthRepository.Callback<UserProfile>() {
            @Override
            public void onSuccess(UserProfile profile) {
                if (isStale(generation)) return;
                if (profile == null) {
                    RoleRouter.routeProfile(CommunityActivity.this, null);
                    return;
                }
                UserRole profileRole = profile.getRoleEnum();
                if (!AuthGuard.isRoleAuthorized(profileRole,
                        UserRole.REPORTER, UserRole.MAINTENANCE_STAFF, UserRole.ADMIN)) {
                    setLoading(false);
                    showFeedback(R.string.m6_profile_failed, true);
                    return;
                }
                uid = currentUid;
                role = profileRole;
                loadStation(generation);
            }

            @Override
            public void onFailure(String errorMessage) {
                if (isStale(generation)) return;
                setLoading(false);
                showFeedback(R.string.m6_profile_failed, true);
            }
        });
    }

    // ---------------------------------------------------------------- loading

    private void loadStation(int generation) {
        String station = stationId;
        if (station == null) return;
        repository.loadStation(station, new CommunityRepository.Callback<CommunityRepository.StationInfoResult>() {
            @Override
            public void onSuccess(@NonNull CommunityRepository.StationInfoResult result) {
                if (isStale(generation)) return;
                if (result.station == null) {
                    setLoading(false);
                    showFeedback(R.string.m6_station_not_found, false);
                    return;
                }
                stationName.setText(result.station.name);
                stationPlace.setText(getString(R.string.m6_station_place,
                        result.station.building, result.station.floor));
                loadCheckIns(generation, true);
            }

            @Override
            public void onFailure(boolean denied) {
                if (isStale(generation)) return;
                setLoading(false);
                showFeedback(R.string.m6_load_failed, true);
            }
        });
    }

    /** @param continueToReports true on a full load, false when only check-ins changed */
    private void loadCheckIns(int generation, boolean continueToReports) {
        String station = stationId;
        String me = uid;
        if (station == null || me == null) return;
        repository.loadCheckIns(station, new CommunityRepository.Callback<List<StationCheckIn>>() {
            @Override
            public void onSuccess(@NonNull List<StationCheckIn> checkIns) {
                if (isStale(generation)) return;
                bindCheckIns(checkIns, me);
                if (continueToReports) {
                    loadReports(generation);
                } else {
                    loadContributions(generation);
                }
            }

            @Override
            public void onFailure(boolean denied) {
                if (isStale(generation)) return;
                setLoading(false);
                showFeedback(R.string.m6_load_failed, true);
            }
        });
    }

    private void loadReports(int generation) {
        String station = stationId;
        String me = uid;
        if (station == null || me == null) return;
        repository.loadOpenReports(station, me,
                new CommunityRepository.Callback<List<CommunityRepository.ReportWithConfirmations>>() {
                    @Override
                    public void onSuccess(@NonNull List<CommunityRepository.ReportWithConfirmations> reports) {
                        if (isStale(generation)) return;
                        bindReports(reports, me);
                        setLoading(false);
                        feedback.setVisibility(View.GONE);
                        retryButton.setVisibility(View.GONE);
                        content.setVisibility(View.VISIBLE);
                        loadContributions(generation);
                    }

                    @Override
                    public void onFailure(boolean denied) {
                        if (isStale(generation)) return;
                        setLoading(false);
                        showFeedback(R.string.m6_load_failed, true);
                    }
                });
    }

    private void loadContributions(int generation) {
        String me = uid;
        if (me == null) return;
        repository.loadContributions(me, new CommunityRepository.Callback<CommunityRepository.Contributions>() {
            @Override
            public void onSuccess(@NonNull CommunityRepository.Contributions totals) {
                if (isStale(generation)) return;
                contributionsText.setText(getString(R.string.m6_contributions,
                        (int) totals.reports, (int) totals.confirmations, (int) totals.checkIns));
            }

            @Override
            public void onFailure(boolean denied) {
                if (isStale(generation)) return;
                contributionsText.setText(R.string.m6_contributions_unavailable);
            }
        });
    }

    /** Reloads everything after a write, keeping the current content on screen meanwhile. */
    private void refreshAfterWrite() {
        int generation = ++loadGeneration;
        setLoading(true);
        loadCheckIns(generation, true);
    }

    // ---------------------------------------------------------------- check-ins

    private void bindCheckIns(@NonNull List<StationCheckIn> checkIns, @NonNull String me) {
        myCheckIn = CheckInSummary.mine(checkIns, me);
        if (myCheckIn == null) {
            myCheckInText.setText(R.string.m6_my_checkin_none);
            checkInGroup.clearCheck();
            saveCheckInButton.setText(R.string.m6_save_checkin);
            removeCheckInButton.setVisibility(View.GONE);
        } else {
            myCheckInText.setText(getString(R.string.m6_my_checkin,
                    getString(myCheckIn.status.label), whenLabel(myCheckIn.updatedAt)));
            checkInGroup.check(chipFor(myCheckIn.status));
            saveCheckInButton.setText(R.string.m6_update_checkin);
            removeCheckInButton.setVisibility(View.VISIBLE);
        }

        CheckInSummary summary = CheckInSummary.of(checkIns, new Date());
        if (summary.isEmpty()) {
            summaryText.setText(R.string.m6_summary_none);
            return;
        }
        List<String> lines = new ArrayList<>();
        for (CheckInStatus status : CheckInStatus.values()) {
            int count = summary.count(status);
            if (count > 0) {
                lines.add(getResources().getQuantityString(status.summary, count, count));
            }
        }
        summaryText.setText(android.text.TextUtils.join("\n", lines));
    }

    private void saveCheckIn() {
        String station = stationId;
        String me = uid;
        CheckInStatus status = statusFor(checkInGroup.getCheckedChipId());
        if (station == null || me == null || writing) return;
        if (status == null) {
            Toast.makeText(this, R.string.m6_choose_checkin, Toast.LENGTH_SHORT).show();
            return;
        }
        setWriting(true);
        repository.saveCheckIn(station, me, status, writeCallback(R.string.m6_checkin_saved));
    }

    private void removeCheckIn() {
        String station = stationId;
        String me = uid;
        if (station == null || me == null || writing || myCheckIn == null) return;
        setWriting(true);
        repository.removeCheckIn(station, me, writeCallback(R.string.m6_checkin_removed));
    }

    @IdRes
    private static int chipFor(@NonNull CheckInStatus status) {
        switch (status) {
            case WORKING: return R.id.m6_checkin_working;
            case NOT_WORKING: return R.id.m6_checkin_not_working;
            case SLOW: return R.id.m6_checkin_slow;
            default: return R.id.m6_checkin_dirty;
        }
    }

    @Nullable
    private static CheckInStatus statusFor(@IdRes int chipId) {
        if (chipId == R.id.m6_checkin_working) return CheckInStatus.WORKING;
        if (chipId == R.id.m6_checkin_not_working) return CheckInStatus.NOT_WORKING;
        if (chipId == R.id.m6_checkin_slow) return CheckInStatus.SLOW;
        if (chipId == R.id.m6_checkin_dirty) return CheckInStatus.DIRTY;
        return null;
    }

    // ---------------------------------------------------------------- confirmations

    private void bindReports(@NonNull List<CommunityRepository.ReportWithConfirmations> reports,
                             @NonNull String me) {
        reportsList.removeAllViews();
        if (reports.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(R.string.m6_reports_none);
            reportsList.addView(none);
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        for (CommunityRepository.ReportWithConfirmations item : reports) {
            View card = inflater.inflate(R.layout.m6_item_report, reportsList, false);
            CommunityReport report = item.report;
            TextView title = card.findViewById(R.id.m6_report_title);
            TextView description = card.findViewById(R.id.m6_report_description);
            TextView count = card.findViewById(R.id.m6_report_count);
            TextView note = card.findViewById(R.id.m6_report_note);
            Button action = card.findViewById(R.id.m6_report_action);

            title.setText(getString(R.string.m6_report_title,
                    report.category.isEmpty() ? getString(R.string.m6_report_no_category) : report.category,
                    getString("IN_PROGRESS".equals(report.status)
                            ? R.string.m6_report_status_in_progress : R.string.m6_report_status_open),
                    dateLabel(report.createdAt)));
            description.setText(report.description);
            count.setText(item.count == 0 ? getString(R.string.m6_confirmation_count_none)
                    : getResources().getQuantityString(R.plurals.m6_confirmation_count,
                    (int) item.count, (int) item.count));

            switch (ReportConfirmation.eligibility(role, report, me)) {
                case ALLOWED:
                    action.setVisibility(View.VISIBLE);
                    action.setText(item.confirmedByMe ? R.string.m6_retract : R.string.m6_confirm);
                    action.setEnabled(!writing);
                    action.setOnClickListener(v -> toggleConfirmation(report, item.confirmedByMe));
                    break;
                case OWN_REPORT:
                    note.setVisibility(View.VISIBLE);
                    note.setText(R.string.m6_own_report);
                    break;
                case NOT_A_REPORTER:
                    note.setVisibility(View.VISIBLE);
                    note.setText(R.string.m6_staff_count_only);
                    break;
                default:
                    break;
            }
            reportsList.addView(card);
        }
    }

    private void toggleConfirmation(@NonNull CommunityReport report, boolean confirmedByMe) {
        String me = uid;
        if (me == null || writing) return;
        setWriting(true);
        if (confirmedByMe) {
            repository.retract(report, me, writeCallback(R.string.m6_retracted));
        } else {
            repository.confirm(report, me, writeCallback(R.string.m6_confirmed));
        }
    }

    // ---------------------------------------------------------------- shared helpers

    @NonNull
    private CommunityRepository.Callback<Boolean> writeCallback(@StringRes int success) {
        return new CommunityRepository.Callback<Boolean>() {
            @Override
            public void onSuccess(@NonNull Boolean ignored) {
                if (isGone()) return;
                setWriting(false);
                Toast.makeText(CommunityActivity.this, success, Toast.LENGTH_SHORT).show();
                refreshAfterWrite();
            }

            @Override
            public void onFailure(boolean denied) {
                if (isGone()) return;
                setWriting(false);
                Toast.makeText(CommunityActivity.this,
                        denied ? R.string.m6_save_denied : R.string.m6_save_failed,
                        Toast.LENGTH_LONG).show();
                if (denied) refreshAfterWrite();
            }
        };
    }

    private void setWriting(boolean busy) {
        writing = busy;
        saveCheckInButton.setEnabled(!busy);
        removeCheckInButton.setEnabled(!busy);
        for (int i = 0; i < reportsList.getChildCount(); i++) {
            View action = reportsList.getChildAt(i).findViewById(R.id.m6_report_action);
            if (action != null) action.setEnabled(!busy);
        }
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
    }

    private void setLoading(boolean loading) {
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            feedback.setVisibility(View.GONE);
            retryButton.setVisibility(View.GONE);
        }
    }

    private void showFeedback(@StringRes int message, boolean offerRetry) {
        feedback.setVisibility(View.VISIBLE);
        feedback.setText(message);
        retryButton.setVisibility(offerRetry ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private String dateLabel(@Nullable Date date) {
        return date == null ? getString(R.string.m6_report_no_date)
                : DateFormat.getMediumDateFormat(this).format(date);
    }

    /**
     * "5 minutes ago" style, for the user's own check-in. The server's clock can run slightly
     * ahead of the phone's, so anything under a minute old (or "in the future") is "just now".
     */
    @NonNull
    private String whenLabel(@Nullable Date date) {
        if (date == null) return getString(R.string.m6_report_no_date);
        long now = System.currentTimeMillis();
        if (now - date.getTime() < android.text.format.DateUtils.MINUTE_IN_MILLIS) {
            return getString(R.string.m6_just_now);
        }
        return android.text.format.DateUtils.getRelativeTimeSpanString(date.getTime(), now,
                android.text.format.DateUtils.MINUTE_IN_MILLIS).toString();
    }

    private boolean isStale(int generation) {
        return isGone() || generation != loadGeneration;
    }

    private boolean isGone() {
        return isFinishing() || isDestroyed();
    }

    private void kickToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
