package com.example.umborrowbuddy.features.module3;

import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module1.auth.AuthGuard;
import com.example.umborrowbuddy.features.module1.auth.AuthRepository;
import com.example.umborrowbuddy.features.module1.auth.LoginActivity;
import com.example.umborrowbuddy.features.module1.auth.RoleRouter;
import com.example.umborrowbuddy.features.module2.StationReportContract;
import com.example.umborrowbuddy.features.module3.data.IssueReportRepository;
import com.example.umborrowbuddy.features.module3.data.ReportPhotoEncoder;
import com.example.umborrowbuddy.features.module3.model.IssueCategory;
import com.example.umborrowbuddy.features.module3.model.IssueReportDraft;
import com.example.umborrowbuddy.features.module3.model.ReportPhoto;
import com.example.umborrowbuddy.features.module3.model.StationIdParser;
import com.example.umborrowbuddy.shared.model.UserProfile;
import com.example.umborrowbuddy.shared.model.UserRole;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseUser;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Module 3 issue reporting. Receives Module 2's {@link StationReportContract} intent
 * (action REPORT_ISSUE, extra STATION_ID) or lets the reporter type a station ID, and can
 * attach one optional photo of the problem (taken with the camera app or chosen from the
 * gallery). The form stays disabled until Module 1's server-backed profile check succeeds,
 * and the station is confirmed in {@code refill_stations} before a report is written.
 */
public class IssueReportActivity extends AppCompatActivity {

    private static final String STATE_HAS_PHOTO = "m3_has_photo";
    private static final String PHOTO_DIR = "m3_photos";
    private static final String CAPTURE_FILE = "capture.jpg";
    private static final String ATTACHED_FILE = "attached.jpg";
    private static final int PREVIEW_MAX_SIDE_PX = 800;

    private AuthRepository authRepository;
    private IssueReportRepository reportRepository;

    private EditText stationInput;
    private TextView stationStatus;
    private ChipGroup categoryGroup;
    private TextView categoryError;
    private EditText descriptionInput;
    private Button takePhotoButton;
    private Button choosePhotoButton;
    private Button removePhotoButton;
    private TextView photoStatus;
    private ImageView photoPreview;
    private Button submitButton;
    private ProgressBar progress;
    private TextView feedback;
    private Button retryButton;

    /** Set only after the server profile check succeeds; null means the form is gated. */
    @Nullable private String reporterUid;
    @Nullable private String resolvedStationId;
    @Nullable private String resolvedStationName;
    private int lookupGeneration;
    private boolean submitting;

    /** Compressed JPEG ready to upload; null when no photo is attached. */
    @Nullable private byte[] photoJpeg;
    private boolean processingPhoto;
    private int photoGeneration;
    @Nullable private ExecutorService photoExecutor;

    private final ActivityResultLauncher<Uri> takePicture = registerForActivityResult(
            new ActivityResultContracts.TakePicture(), saved -> {
                if (Boolean.TRUE.equals(saved)) {
                    processPhoto(Uri.fromFile(photoFile(CAPTURE_FILE)), true);
                }
            });

    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    processPhoto(uri, false);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.m3_activity_issue_report);

        View root = findViewById(R.id.m3_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);

        authRepository = new AuthRepository();
        reportRepository = new IssueReportRepository();

        stationInput = findViewById(R.id.m3_station_input);
        stationStatus = findViewById(R.id.m3_station_status);
        categoryGroup = findViewById(R.id.m3_category_group);
        categoryError = findViewById(R.id.m3_category_error);
        descriptionInput = findViewById(R.id.m3_description_input);
        takePhotoButton = findViewById(R.id.m3_take_photo_btn);
        choosePhotoButton = findViewById(R.id.m3_choose_photo_btn);
        removePhotoButton = findViewById(R.id.m3_remove_photo_btn);
        photoStatus = findViewById(R.id.m3_photo_status);
        photoPreview = findViewById(R.id.m3_photo_preview);
        submitButton = findViewById(R.id.m3_submit_btn);
        progress = findViewById(R.id.m3_progress);
        feedback = findViewById(R.id.m3_feedback);
        retryButton = findViewById(R.id.m3_retry_btn);

        takePhotoButton.setOnClickListener(v -> takePhoto());
        choosePhotoButton.setOnClickListener(v -> pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));
        removePhotoButton.setOnClickListener(v -> removePhoto());
        submitButton.setOnClickListener(v -> submit());
        retryButton.setOnClickListener(v -> validateProfile());
        categoryGroup.setOnCheckedStateChangeListener((group, ids) -> categoryError.setVisibility(View.GONE));
        stationInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && reporterUid != null && !text(stationInput).isEmpty()) {
                lookUpStation(false);
            }
        });
        stationInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                if (resolvedStationId != null && !resolvedStationId.equals(s.toString().trim())) {
                    resolvedStationId = null;
                    resolvedStationName = null;
                    setStationStatus(null);
                }
            }
        });

        if (savedInstanceState == null) {
            deletePhotoFiles();
            String fromModule2 = getIntent().getStringExtra(StationReportContract.EXTRA_STATION_ID);
            if (fromModule2 != null) {
                stationInput.setText(fromModule2.trim());
            }
        } else if (savedInstanceState.getBoolean(STATE_HAS_PHOTO)) {
            restoreAttachedPhoto();
        }
        updatePhotoControls();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!submitting) {
            validateProfile();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_HAS_PHOTO, photoJpeg != null);
    }

    @Override
    protected void onDestroy() {
        if (photoExecutor != null) {
            photoExecutor.shutdown();
        }
        if (isFinishing()) {
            deletePhotoFiles();
        }
        super.onDestroy();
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
        reporterUid = null;
        updateSubmitEnabled();
        retryButton.setVisibility(View.GONE);
        feedback.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);

        String uid = user.getUid();
        authRepository.getUserProfile(uid, new AuthRepository.Callback<UserProfile>() {
            @Override
            public void onSuccess(UserProfile profile) {
                if (isGone()) return;
                progress.setVisibility(View.GONE);
                if (profile == null) {
                    RoleRouter.routeProfile(IssueReportActivity.this, null);
                    return;
                }
                if (!AuthGuard.isRoleAuthorized(profile.getRoleEnum(),
                        UserRole.REPORTER, UserRole.MAINTENANCE_STAFF, UserRole.ADMIN)) {
                    showFeedback(R.string.m3_profile_failed, true);
                    return;
                }
                reporterUid = uid;
                updateSubmitEnabled();
                if (resolvedStationId == null && !text(stationInput).isEmpty()) {
                    lookUpStation(false);
                }
            }

            @Override
            public void onFailure(String errorMessage) {
                if (isGone()) return;
                progress.setVisibility(View.GONE);
                showFeedback(R.string.m3_profile_failed, true);
            }
        });
    }

    // ---------------------------------------------------------------- Station lookup

    private void lookUpStation(boolean thenSubmit) {
        stationInput.setError(null);
        String raw = text(stationInput);
        if (raw.isEmpty()) {
            setStationStatus(null);
            if (thenSubmit) stationInput.setError(getString(R.string.m3_station_required));
            return;
        }
        String stationId = StationIdParser.parse(raw);
        if (stationId == null) {
            setStationStatus(null);
            stationInput.setError(getString(R.string.m3_station_invalid));
            return;
        }
        if (stationId.equals(resolvedStationId)) {
            if (thenSubmit) submitResolved();
            return;
        }

        resolvedStationId = null;
        resolvedStationName = null;
        int generation = ++lookupGeneration;
        setStationStatus(getString(R.string.m3_station_checking));
        if (thenSubmit) setSubmitting(true);

        reportRepository.lookUpStation(stationId, new IssueReportRepository.StationCallback() {
            @Override
            public void onFound(@NonNull String id, @NonNull String name) {
                if (isStale(generation, thenSubmit)) return;
                resolvedStationId = id;
                resolvedStationName = name;
                setStationStatus(getString(R.string.m3_station_found, name));
                if (thenSubmit) submitResolved();
            }

            @Override
            public void onNotFound() {
                if (isStale(generation, thenSubmit)) return;
                if (thenSubmit) setSubmitting(false);
                setStationStatus(null);
                stationInput.setError(getString(R.string.m3_station_not_found));
            }

            @Override
            public void onFailure() {
                if (isStale(generation, thenSubmit)) return;
                if (thenSubmit) setSubmitting(false);
                setStationStatus(getString(R.string.m3_station_lookup_failed));
            }
        });
    }

    private boolean isStale(int generation, boolean thenSubmit) {
        if (isGone()) return true;
        if (generation != lookupGeneration) {
            if (thenSubmit) setSubmitting(false);
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- Photo

    private void takePhoto() {
        Uri target;
        try {
            File file = photoFile(CAPTURE_FILE);
            ensureParentDir(file);
            target = FileProvider.getUriForFile(this, getPackageName() + ".m3photos", file);
        } catch (IOException | IllegalArgumentException unavailable) {
            setPhotoStatus(getString(R.string.m3_photo_failed));
            return;
        }
        try {
            takePicture.launch(target);
        } catch (ActivityNotFoundException noCameraApp) {
            setPhotoStatus(getString(R.string.m3_no_camera_app));
        }
    }

    /** Compresses the image off the main thread; only the latest request may update the form. */
    private void processPhoto(@NonNull Uri source, boolean deleteSourceAfter) {
        int generation = ++photoGeneration;
        processingPhoto = true;
        setPhotoStatus(getString(R.string.m3_photo_processing));
        updatePhotoControls();

        ContentResolver resolver = getContentResolver();
        File attached = photoFile(ATTACHED_FILE);
        File capture = photoFile(CAPTURE_FILE);
        photoExecutor().execute(() -> {
            byte[] jpeg;
            Bitmap preview;
            try {
                jpeg = ReportPhotoEncoder.encode(resolver, source);
                preview = decodePreview(jpeg);
                writeQuietly(attached, jpeg);
            } catch (IOException | RuntimeException | OutOfMemoryError unusable) {
                jpeg = null;
                preview = null;
            }
            if (deleteSourceAfter) {
                //noinspection ResultOfMethodCallIgnored
                capture.delete();
            }
            byte[] result = jpeg;
            Bitmap shown = preview;
            runOnUiThread(() -> onPhotoReady(generation, result, shown, R.string.m3_photo_failed));
        });
    }

    /** Re-reads the already compressed photo after the activity was recreated. */
    private void restoreAttachedPhoto() {
        int generation = ++photoGeneration;
        processingPhoto = true;
        File attached = photoFile(ATTACHED_FILE);
        photoExecutor().execute(() -> {
            byte[] jpeg;
            Bitmap preview;
            try {
                jpeg = readFile(attached);
                preview = decodePreview(jpeg);
            } catch (IOException | RuntimeException | OutOfMemoryError lost) {
                jpeg = null;
                preview = null;
            }
            byte[] result = jpeg;
            Bitmap shown = preview;
            runOnUiThread(() -> onPhotoReady(generation, result, shown, 0));
        });
    }

    private void onPhotoReady(int generation, @Nullable byte[] jpeg, @Nullable Bitmap preview,
                              @StringRes int failureMessage) {
        if (isGone() || generation != photoGeneration) return;
        processingPhoto = false;
        if (jpeg == null || preview == null) {
            photoJpeg = null;
            photoPreview.setImageDrawable(null);
            setPhotoStatus(failureMessage == 0 ? null : getString(failureMessage));
        } else {
            photoJpeg = jpeg;
            photoPreview.setImageBitmap(preview);
            setPhotoStatus(getString(R.string.m3_photo_attached, (jpeg.length + 1023) / 1024));
        }
        updatePhotoControls();
    }

    private void removePhoto() {
        ++photoGeneration;
        processingPhoto = false;
        photoJpeg = null;
        photoPreview.setImageDrawable(null);
        setPhotoStatus(null);
        //noinspection ResultOfMethodCallIgnored
        photoFile(ATTACHED_FILE).delete();
        updatePhotoControls();
    }

    private void updatePhotoControls() {
        boolean idle = !submitting && !processingPhoto;
        takePhotoButton.setEnabled(idle);
        choosePhotoButton.setEnabled(idle);
        removePhotoButton.setEnabled(!submitting);
        int attached = photoJpeg != null ? View.VISIBLE : View.GONE;
        photoPreview.setVisibility(attached);
        removePhotoButton.setVisibility(attached);
        updateSubmitEnabled();
    }

    @NonNull
    private ExecutorService photoExecutor() {
        if (photoExecutor == null) {
            photoExecutor = Executors.newSingleThreadExecutor();
        }
        return photoExecutor;
    }

    @NonNull
    private File photoFile(@NonNull String name) {
        return new File(new File(getCacheDir(), PHOTO_DIR), name);
    }

    private void deletePhotoFiles() {
        //noinspection ResultOfMethodCallIgnored
        photoFile(CAPTURE_FILE).delete();
        //noinspection ResultOfMethodCallIgnored
        photoFile(ATTACHED_FILE).delete();
    }

    private static void ensureParentDir(@NonNull File file) throws IOException {
        File dir = file.getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Couldn't create " + dir.getName());
        }
    }

    /** Keeps a copy for activity recreation; the photo still works in memory if this fails. */
    private static void writeQuietly(@NonNull File file, @NonNull byte[] data) {
        try {
            ensureParentDir(file);
            try (OutputStream out = new FileOutputStream(file)) {
                out.write(data);
            }
        } catch (IOException ignored) {
            // Only rotation/process-death restore is affected.
        }
    }

    @NonNull
    private static byte[] readFile(@NonNull File file) throws IOException {
        long length = file.length();
        if (length <= 0 || length > ReportPhoto.MAX_BYTES) {
            throw new IOException("No attached photo");
        }
        byte[] data = new byte[(int) length];
        try (InputStream in = new FileInputStream(file)) {
            int offset = 0;
            while (offset < data.length) {
                int read = in.read(data, offset, data.length - offset);
                if (read < 0) throw new IOException("Photo file ended early");
                offset += read;
            }
        }
        return data;
    }

    @Nullable
    private static Bitmap decodePreview(@NonNull byte[] jpeg) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, bounds);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = ReportPhoto.sampleSizeFor(bounds.outWidth, bounds.outHeight,
                PREVIEW_MAX_SIDE_PX);
        return BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
    }

    // ---------------------------------------------------------------- Submission

    private void submit() {
        if (reporterUid == null || submitting || processingPhoto) return;
        feedback.setVisibility(View.GONE);
        descriptionInput.setError(null);

        boolean valid = true;
        if (selectedCategory() == null) {
            categoryError.setVisibility(View.VISIBLE);
            valid = false;
        }
        IssueReportDraft.DescriptionProblem problem =
                IssueReportDraft.checkDescription(text(descriptionInput));
        if (problem == IssueReportDraft.DescriptionProblem.MISSING) {
            descriptionInput.setError(getString(R.string.m3_description_required));
            valid = false;
        } else if (problem == IssueReportDraft.DescriptionProblem.TOO_LONG) {
            descriptionInput.setError(getString(R.string.m3_description_too_long,
                    IssueReportDraft.MAX_DESCRIPTION_LENGTH));
            valid = false;
        }
        if (!valid) return;

        // Confirms (or reuses) the station lookup, then calls submitResolved().
        lookUpStation(true);
    }

    private void submitResolved() {
        IssueReportDraft draft;
        try {
            draft = IssueReportDraft.create(resolvedStationId, resolvedStationName,
                    selectedCategory(), text(descriptionInput), reporterUid);
        } catch (IllegalArgumentException invalid) {
            setSubmitting(false);
            showFeedback(R.string.m3_submit_failed, false);
            return;
        }
        setSubmitting(true);
        reportRepository.submit(draft, photoJpeg, new IssueReportRepository.SubmitCallback() {
            @Override
            public void onSubmitted(@NonNull String reportId) {
                if (isGone()) return;
                Toast.makeText(IssueReportActivity.this, R.string.m3_submitted, Toast.LENGTH_LONG).show();
                setResult(RESULT_OK);
                finish();
            }

            @Override
            public void onFailure(boolean permissionDenied) {
                if (isGone()) return;
                setSubmitting(false);
                showFeedback(permissionDenied ? R.string.m3_submit_denied : R.string.m3_submit_failed, false);
            }
        });
    }

    private void setSubmitting(boolean value) {
        submitting = value;
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
        stationInput.setEnabled(!value);
        descriptionInput.setEnabled(!value);
        for (int i = 0; i < categoryGroup.getChildCount(); i++) {
            categoryGroup.getChildAt(i).setEnabled(!value);
        }
        if (value) {
            feedback.setVisibility(View.VISIBLE);
            feedback.setText(R.string.m3_submitting);
        }
        updatePhotoControls();
    }

    private void updateSubmitEnabled() {
        submitButton.setEnabled(reporterUid != null && !submitting && !processingPhoto);
    }

    @Nullable
    private IssueCategory selectedCategory() {
        int id = categoryGroup.getCheckedChipId();
        if (id == R.id.m3_category_no_water) return IssueCategory.NO_WATER;
        if (id == R.id.m3_category_leak) return IssueCategory.LEAK;
        if (id == R.id.m3_category_water_quality) return IssueCategory.WATER_QUALITY;
        if (id == R.id.m3_category_temperature) return IssueCategory.TEMPERATURE;
        if (id == R.id.m3_category_hygiene) return IssueCategory.HYGIENE;
        if (id == R.id.m3_category_damaged) return IssueCategory.DAMAGED;
        if (id == R.id.m3_category_other) return IssueCategory.OTHER;
        return null;
    }

    // ---------------------------------------------------------------- Helpers

    private void setStationStatus(@Nullable String message) {
        stationStatus.setVisibility(message == null ? View.GONE : View.VISIBLE);
        stationStatus.setText(message);
    }

    private void setPhotoStatus(@Nullable String message) {
        photoStatus.setVisibility(message == null ? View.GONE : View.VISIBLE);
        photoStatus.setText(message);
    }

    private void showFeedback(@StringRes int message, boolean offerRetry) {
        feedback.setVisibility(View.VISIBLE);
        feedback.setText(message);
        retryButton.setVisibility(offerRetry ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private static String text(@NonNull EditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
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
