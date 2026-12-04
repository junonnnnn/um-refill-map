package com.example.umborrowbuddy.features.module4.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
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
import com.example.umborrowbuddy.features.module4.data.MaintenanceQueueSorter;
import com.example.umborrowbuddy.features.module4.data.MaintenanceQueueSorter.QueueFilter;
import com.example.umborrowbuddy.features.module4.data.MaintenanceRepository;
import com.example.umborrowbuddy.features.module4.model.MaintenanceReport;
import com.example.umborrowbuddy.shared.model.UserProfile;
import com.example.umborrowbuddy.shared.model.UserRole;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseUser;

import java.util.Collections;
import java.util.List;

public class MaintenanceQueueActivity extends AppCompatActivity {

    private AuthRepository authRepository;
    private MaintenanceRepository maintenanceRepository;
    private MaintenanceQueueAdapter adapter;

    private TextView subtitleText;
    private TextView sampleBanner;
    private ProgressBar loadingView;
    private TextView feedbackView;
    private RecyclerView recyclerView;

    private List<MaintenanceReport> allReports = Collections.emptyList();
    private QueueFilter activeFilter = QueueFilter.ALL_OPEN;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.m4_activity_maintenance_queue);

        View root = findViewById(R.id.m4_queue_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left + view.getPaddingLeft(),
                    bars.top + view.getPaddingTop(),
                    bars.right + view.getPaddingRight(),
                    bars.bottom + view.getPaddingBottom());
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);

        authRepository = new AuthRepository();
        maintenanceRepository = new MaintenanceRepository();

        subtitleText = findViewById(R.id.m4_queue_subtitle);
        sampleBanner = findViewById(R.id.m4_sample_banner);
        loadingView = findViewById(R.id.m4_queue_loading);
        feedbackView = findViewById(R.id.m4_queue_feedback);
        recyclerView = findViewById(R.id.m4_queue_recycler);

        adapter = new MaintenanceQueueAdapter(report -> {
            Intent intent = new Intent(this, ReportDetailActivity.class);
            intent.putExtra(ReportDetailActivity.EXTRA_REPORT_ID, report.getId());
            startActivity(intent);
        });
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        ChipGroup chipGroup = findViewById(R.id.m4_filter_chip_group);
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.m4_chip_urgent) {
                activeFilter = QueueFilter.URGENT_ONLY;
            } else if (id == R.id.m4_chip_open) {
                activeFilter = QueueFilter.OPEN;
            } else if (id == R.id.m4_chip_in_progress) {
                activeFilter = QueueFilter.IN_PROGRESS;
            } else if (id == R.id.m4_chip_resolved) {
                activeFilter = QueueFilter.RESOLVED;
            } else {
                activeFilter = QueueFilter.ALL_OPEN;
            }
            applyFilterAndSort();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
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
                    RoleRouter.routeProfile(MaintenanceQueueActivity.this, null);
                    return;
                }
                UserRole role = profile.getRoleEnum();
                if (!AuthGuard.isRoleAuthorized(role, UserRole.MAINTENANCE_STAFF, UserRole.ADMIN)) {
                    RoleRouter.routeUserByRole(MaintenanceQueueActivity.this, role);
                    return;
                }
                loadQueue();
            }

            @Override
            public void onFailure(String errorMessage) {
                loadingView.setVisibility(View.GONE);
                showFeedback(errorMessage);
            }
        });
    }

    private void loadQueue() {
        maintenanceRepository.loadReports(new MaintenanceRepository.LoadCallback() {
            @Override
            public void onLoaded(@NonNull List<MaintenanceReport> reports, boolean isSampleData) {
                loadingView.setVisibility(View.GONE);
                sampleBanner.setVisibility(isSampleData ? View.VISIBLE : View.GONE);
                allReports = reports;
                applyFilterAndSort();
            }

            @Override
            public void onError(@NonNull String message) {
                loadingView.setVisibility(View.GONE);
                showFeedback(message);
            }
        });
    }

    private void applyFilterAndSort() {
        List<MaintenanceReport> visible = MaintenanceQueueSorter.filterAndSort(allReports, activeFilter);
        adapter.setReports(visible);
        subtitleText.setText(getString(R.string.m4_queue_count, visible.size()));
        if (visible.isEmpty()) {
            showFeedback(getString(R.string.m4_empty_queue));
        } else {
            feedbackView.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private void showFeedback(@NonNull String message) {
        recyclerView.setVisibility(View.GONE);
        feedbackView.setVisibility(View.VISIBLE);
        feedbackView.setText(message);
    }

    private void kickToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
