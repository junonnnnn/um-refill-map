package com.example.umborrowbuddy.features.module4.ui;

import android.Manifest;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module1.auth.AuthGuard;
import com.example.umborrowbuddy.features.module1.auth.AuthRepository;
import com.example.umborrowbuddy.features.module1.auth.LoginActivity;
import com.example.umborrowbuddy.features.module1.auth.RoleRouter;
import com.example.umborrowbuddy.features.module3.model.ReportPhoto;
import com.example.umborrowbuddy.features.module4.data.MaintenanceRepository;
import com.example.umborrowbuddy.features.module4.data.StationFollowStore;
import com.example.umborrowbuddy.features.module4.model.MaintenancePriority;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.features.module4.model.MaintenanceStatus;
import com.example.umborrowbuddy.features.module4.model.TimelineEntry;
import com.example.umborrowbuddy.features.module4.notifications.FcmTopicManager;
import com.example.umborrowbuddy.features.module4.notifications.NotificationHelper;
import com.example.umborrowbuddy.shared.model.UserProfile;
import com.example.umborrowbuddy.shared.model.UserRole;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReportDetailActivity extends AppCompatActivity {

    public static final String EXTRA_REPORT_ID = "com.example.umborrowbuddy.extra.REPORT_ID";

    private static final int PHOTO_DISPLAY_MAX_SIDE_PX = 1200;

    private AuthRepository authRepository;
    private MaintenanceRepository maintenanceRepository;
    private TimelineAdapter timelineAdapter;

    private TextView priorityBadge;
    private TextView statusBadge;
    private TextView stationText;
    private TextView categoryText;
    private TextView descriptionText;
    private Button followStationButton;
    private ProgressBar loadingView;
    private TextView feedbackView;
    private View staffActionsCard;
    private EditText repairNoteInput;
    private ImageView repairPhotoPreview;
    private Button addProgressButton;
    private Button markResolvedButton;
    private View reportPhotoSection;
    private TextView reportPhotoStatus;
    private ImageView reportPhotoView;

    /** Report whose photo is loaded or loading; null allows a retry on the next bind. */
    @Nullable
    private String photoRequestedForId;
    @Nullable
    private ExecutorService photoDecodeExecutor;

    private String reportId;
    private MaintenanceReport currentReport;
    private UserRole currentUserRole = UserRole.REPORTER;
    private String currentStaffName = "Staff";
    @Nullable
    private String selectedPhotoUri;

    private final ActivityResultLauncher<String> pickPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedPhotoUri = uri.toString();
                    repairPhotoPreview.setVisibility(View.VISIBLE);
                    repairPhotoPreview.setImageURI(Uri.parse(selectedPhotoUri));
                }
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    NotificationHelper.ensureChannel(this);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.m4_activity_report_detail);

        View root = findViewById(R.id.m4_detail_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets keyboard = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard.bottom));
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);

        reportId = getIntent().getStringExtra(EXTRA_REPORT_ID);
        authRepository = new AuthRepository();
        maintenanceRepository = new MaintenanceRepository();

        priorityBadge = findViewById(R.id.m4_detail_priority);
        statusBadge = findViewById(R.id.m4_detail_status);
        stationText = findViewById(R.id.m4_detail_station);
        categoryText = findViewById(R.id.m4_detail_category);
        descriptionText = findViewById(R.id.m4_detail_description);
        followStationButton = findViewById(R.id.m4_follow_station_btn);
        loadingView = findViewById(R.id.m4_detail_loading);
        feedbackView = findViewById(R.id.m4_detail_feedback);
        staffActionsCard = findViewById(R.id.m4_staff_actions_card);
        repairNoteInput = findViewById(R.id.m4_repair_note_input);
        repairPhotoPreview = findViewById(R.id.m4_repair_photo_preview);
        addProgressButton = findViewById(R.id.m4_add_progress_btn);
        markResolvedButton = findViewById(R.id.m4_mark_resolved_btn);
        reportPhotoSection = findViewById(R.id.m4_report_photo_section);
        reportPhotoStatus = findViewById(R.id.m4_report_photo_status);
        reportPhotoView = findViewById(R.id.m4_report_photo);

        RecyclerView timelineRecycler = findViewById(R.id.m4_timeline_recycler);
        timelineAdapter = new TimelineAdapter();
        timelineRecycler.setLayoutManager(new LinearLayoutManager(this));
        timelineRecycler.setAdapter(timelineAdapter);

        findViewById(R.id.m4_attach_photo_btn).setOnClickListener(v ->
                pickPhotoLauncher.launch("image/*"));

        followStationButton.setOnClickListener(v -> {
            if (currentReport == null) {
                return;
            }
            boolean nowFollowing = StationFollowStore.toggleFollow(this, currentReport.getStationId());
            FcmTopicManager.setStationFollowed(currentReport.getStationId(), nowFollowing);
            updateFollowButton(nowFollowing);
            if (nowFollowing) {
                requestNotificationPermissionIfNeeded();
            }
        });

        addProgressButton.setOnClickListener(v -> submitStatusUpdate(false));
        markResolvedButton.setOnClickListener(v -> confirmAndResolve());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reportId == null || reportId.trim().isEmpty()) {
            showFeedback(getString(R.string.m4_missing_report_id));
            return;
        }
        if (AuthGuard.checkAuthState() != AuthGuard.AuthState.AUTHENTICATED_AND_VERIFIED) {
            kickToLogin();
            return;
        }
        FirebaseUser user = authRepository.getCurrentUser();
        if (user == null) {
            kickToLogin();
            return;
        }

        loadingView.setVisibility(View.VISIBLE);
        authRepository.getUserProfile(user.getUid(), new AuthRepository.Callback<UserProfile>() {
            @Override
            public void onSuccess(UserProfile profile) {
                if (profile == null) {
                    RoleRouter.routeProfile(ReportDetailActivity.this, null);
                    return;
                }
                currentUserRole = profile.getRoleEnum();
                if (user.getEmail() != null && !user.getEmail().isEmpty()) {
                    currentStaffName = user.getEmail();
                }
                loadReport();
            }

            @Override
            public void onFailure(String errorMessage) {
                loadingView.setVisibility(View.GONE);
                showFeedback(errorMessage);
            }
        });
    }

    private void loadReport() {
        maintenanceRepository.loadReportById(reportId, new MaintenanceRepository.DetailCallback() {
            @Override
            public void onLoaded(@NonNull MaintenanceReport report) {
                loadingView.setVisibility(View.GONE);
                bindReport(report);
            }

            @Override
            public void onError(@NonNull String message) {
                loadingView.setVisibility(View.GONE);
                showFeedback(message);
            }
        });
    }

    private void bindReport(@NonNull MaintenanceReport report) {
        currentReport = report;
        priorityBadge.setText(report.getPriority().getLabel());
        priorityBadge.setBackgroundColor(ContextCompat.getColor(this, priorityColor(report.getPriority())));

        statusBadge.setText(report.getStatus().getDisplayLabel());
        statusBadge.setBackgroundColor(ContextCompat.getColor(this, statusColor(report.getStatus())));

        stationText.setText(report.getStationName());
        categoryText.setText(report.getCategory());
        descriptionText.setText(report.getDescription());
        showReportPhoto(report);
        timelineAdapter.setEntries(report.getTimeline());

        updateFollowButton(StationFollowStore.isFollowing(this, report.getStationId()));

        boolean isStaff = AuthGuard.isRoleAuthorized(
                currentUserRole, UserRole.MAINTENANCE_STAFF, UserRole.ADMIN);
        boolean canEdit = isStaff && report.getStatus().isQueueOpen();
        staffActionsCard.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        if (canEdit) {
            addProgressButton.setEnabled(true);
            markResolvedButton.setEnabled(true);
        }
    }

    @Override
    protected void onDestroy() {
        if (photoDecodeExecutor != null) {
            photoDecodeExecutor.shutdown();
        }
        super.onDestroy();
    }

    /** Loads the reporter's photo once per report; decoding happens off the main thread. */
    private void showReportPhoto(@NonNull MaintenanceReport report) {
        if (!report.hasPhoto()) {
            reportPhotoSection.setVisibility(View.GONE);
            return;
        }
        reportPhotoSection.setVisibility(View.VISIBLE);
        String requestedId = report.getId();
        if (requestedId.equals(photoRequestedForId)) {
            return;
        }
        photoRequestedForId = requestedId;
        reportPhotoView.setVisibility(View.GONE);
        reportPhotoStatus.setVisibility(View.VISIBLE);
        reportPhotoStatus.setText(R.string.m4_report_photo_loading);

        maintenanceRepository.loadReportPhoto(requestedId, new MaintenanceRepository.PhotoCallback() {
            @Override
            public void onLoaded(@NonNull byte[] jpeg) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (photoDecodeExecutor == null) {
                    photoDecodeExecutor = Executors.newSingleThreadExecutor();
                }
                photoDecodeExecutor.execute(() -> {
                    Bitmap bitmap = decodePhoto(jpeg);
                    runOnUiThread(() -> onReportPhotoReady(requestedId, bitmap));
                });
            }

            @Override
            public void onUnavailable() {
                onReportPhotoReady(requestedId, null);
            }
        });
    }

    private void onReportPhotoReady(@NonNull String requestedId, @Nullable Bitmap bitmap) {
        if (isFinishing() || isDestroyed() || !requestedId.equals(photoRequestedForId)) {
            return;
        }
        if (bitmap == null) {
            photoRequestedForId = null;
            reportPhotoView.setVisibility(View.GONE);
            reportPhotoStatus.setVisibility(View.VISIBLE);
            reportPhotoStatus.setText(R.string.m4_report_photo_unavailable);
        } else {
            reportPhotoStatus.setVisibility(View.GONE);
            reportPhotoView.setImageBitmap(bitmap);
            reportPhotoView.setVisibility(View.VISIBLE);
        }
    }

    @Nullable
    private static Bitmap decodePhoto(@NonNull byte[] jpeg) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null;
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = ReportPhoto.sampleSizeFor(
                    bounds.outWidth, bounds.outHeight, PHOTO_DISPLAY_MAX_SIDE_PX);
            return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
        } catch (OutOfMemoryError tooLarge) {
            return null;
        }
    }

    private void confirmAndResolve() {
        if (currentReport == null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.m4_resolve_dialog_title)
                .setMessage(R.string.m4_resolve_dialog_message)
                .setNegativeButton(R.string.m4_resolve_cancel, null)
                .setPositiveButton(R.string.m4_resolve_confirm, (dialog, which) -> submitStatusUpdate(true))
                .show();
    }

    private void submitStatusUpdate(boolean resolve) {
        if (currentReport == null) {
            return;
        }
        addProgressButton.setEnabled(false);
        markResolvedButton.setEnabled(false);
        loadingView.setVisibility(View.VISIBLE);
        String note = repairNoteInput.getText() != null ? repairNoteInput.getText().toString() : "";

        MaintenanceRepository.UpdateCallback callback = new MaintenanceRepository.UpdateCallback() {
            @Override
            public void onUpdated(@NonNull MaintenanceReport updatedReport) {
                loadingView.setVisibility(View.GONE);
                repairNoteInput.setText("");
                selectedPhotoUri = null;
                repairPhotoPreview.setImageURI(null);
                repairPhotoPreview.setVisibility(View.GONE);
                bindReport(updatedReport);
                String latestNote = updatedReport.getTimeline().isEmpty()
                        ? ""
                        : updatedReport.getTimeline()
                                .get(updatedReport.getTimeline().size() - 1)
                                .getNote();
                NotificationHelper.showStatusUpdateNotification(
                        ReportDetailActivity.this,
                        updatedReport,
                        latestNote);
                showFeedback(getString(R.string.m4_updated_firestore));
            }

            @Override
            public void onError(@NonNull String message) {
                loadingView.setVisibility(View.GONE);
                addProgressButton.setEnabled(true);
                markResolvedButton.setEnabled(true);
                showFeedback(message);
            }
        };

        if (resolve) {
            maintenanceRepository.markResolved(
                    currentReport, note, selectedPhotoUri, currentStaffName, callback);
        } else {
            maintenanceRepository.addProgressUpdate(
                    currentReport, note, selectedPhotoUri, currentStaffName, callback);
        }
    }

    private void updateFollowButton(boolean following) {
        followStationButton.setText(following
                ? R.string.m4_following_station
                : R.string.m4_follow_station);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !NotificationHelper.hasNotificationPermission(this)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            NotificationHelper.ensureChannel(this);
        }
    }

    private void showFeedback(@NonNull String message) {
        feedbackView.setVisibility(View.VISIBLE);
        feedbackView.setText(message);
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

    private void kickToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
