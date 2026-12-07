package com.example.umborrowbuddy.features.module5.ui;

import android.app.Activity;
import android.app.Application;
import android.graphics.Outline;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentActivity;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module1.auth.AuthGuard;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Shows a draggable chatbot button on every app screen once the user is signed in and verified.
 *
 * <p>Register once from the Application with {@link #install(Application)}. The button only
 * opens {@link RefillAssistantSheet}, which still performs the full server profile and
 * role check; the button itself grants no access.</p>
 */
public final class RefillAssistantFloatingButton implements Application.ActivityLifecycleCallbacks {

    /**
     * Screens before sign-in get no button. Every other app screen, including Module 2's
     * demo map, shows it while the user is signed in and verified.
     */
    private static final Set<String> EXCLUDED_SCREENS = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList(
                    "com.example.umborrowbuddy.features.module1.auth.LoginActivity",
                    "com.example.umborrowbuddy.features.module1.auth.RegisterActivity",
                    "com.example.umborrowbuddy.features.module1.auth.VerifyEmailActivity",
                    "com.example.umborrowbuddy.features.module1.auth.ResetPasswordActivity")));

    /** Module 2 map screens keep a "My location" button in the bottom-right corner. */
    private static final Set<String> MAP_SCREENS = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList(
                    "com.example.umborrowbuddy.MainActivity",
                    "com.example.umborrowbuddy.features.module2.StationDirectoryActivity")));

    private static final String APP_PACKAGE = "com.example.umborrowbuddy.";
    private static final int MAP_BUTTON_CLEARANCE_DP = 88;
    private static final int BUTTON_SIZE_DP = 56;
    private static final int BUTTON_CORNER_DP = 12;
    private static boolean installed;

    private RefillAssistantFloatingButton() {
    }

    /** Registers the button for all Activities; safe to call more than once. */
    public static synchronized void install(@NonNull Application application) {
        if (installed) return;
        application.registerActivityLifecycleCallbacks(new RefillAssistantFloatingButton());
        installed = true;
    }

    /** Pure rule for which screens may show the button; exposed for unit tests. */
    static boolean isEligibleScreen(@NonNull String activityClassName) {
        return activityClassName.startsWith(APP_PACKAGE)
                && !EXCLUDED_SCREENS.contains(activityClassName);
    }

    /**
     * Extra space kept below the button: none, so it sits in the bottom-right corner, except on
     * map screens, where it sits just above the map's own "My location" button.
     */
    static int bottomClearanceDp(@NonNull String activityClassName) {
        return MAP_SCREENS.contains(activityClassName) ? MAP_BUTTON_CLEARANCE_DP : 0;
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        // The chat opens as a sheet, which needs an AndroidX FragmentActivity (all app screens).
        if (!(activity instanceof FragmentActivity)
                || !isEligibleScreen(activity.getClass().getName())) return;
        boolean signedIn = AuthGuard.checkAuthState()
                == AuthGuard.AuthState.AUTHENTICATED_AND_VERIFIED;
        View existing = activity.findViewById(R.id.m5_floating_assistant);
        if (!signedIn) {
            if (existing != null) existing.setVisibility(View.GONE);
            return;
        }
        if (existing != null) {
            existing.setVisibility(View.VISIBLE);
            return;
        }
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content instanceof FrameLayout) {
            addButton(activity, (FrameLayout) content);
        }
    }

    private static void addButton(@NonNull Activity activity, @NonNull FrameLayout content) {
        // The chatbot picture itself is the button: a rounded square with a soft shadow.
        ImageView button = new ImageView(activity);
        button.setId(R.id.m5_floating_assistant);
        button.setImageResource(R.drawable.m5_ic_assistant);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setContentDescription(activity.getString(R.string.m5_open_assistant));
        button.setClickable(true);
        button.setFocusable(true);
        int corner = dp(activity, BUTTON_CORNER_DP);
        button.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), corner);
            }
        });
        button.setClipToOutline(true);
        button.setElevation(dp(activity, 6));
        TypedValue ripple = new TypedValue();
        if (activity.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground, ripple, true)) {
            button.setForeground(ContextCompat.getDrawable(activity, ripple.resourceId));
        }
        ViewCompat.setTooltipText(button, activity.getString(R.string.m5_open_assistant));

        int margin = dp(activity, 16);
        int size = dp(activity, BUTTON_SIZE_DP);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size,
                Gravity.BOTTOM | Gravity.END);
        // Bottom-right corner; people can still drag it elsewhere.
        int bottomMargin = margin
                + dp(activity, bottomClearanceDp(activity.getClass().getName()));
        params.setMargins(margin, margin, margin, bottomMargin);
        content.addView(button, params);

        // Keep the button above the navigation bar and keyboard on edge-to-edge screens.
        ViewCompat.setOnApplyWindowInsetsListener(button, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
            lp.rightMargin = margin + bars.right;
            lp.bottomMargin = bottomMargin + bars.bottom;
            view.setLayoutParams(lp);
            return insets;
        });
        ViewCompat.requestApplyInsets(button);

        button.setOnTouchListener(new DragToMoveListener(activity));
        button.setOnClickListener(view -> openAssistant(activity));
    }

    private static void openAssistant(@NonNull Activity activity) {
        RefillAssistantSheet.show((FragmentActivity) activity);
    }

    /** Lets people drag the button away from controls it covers; a tap still opens the chat. */
    private static final class DragToMoveListener implements View.OnTouchListener {
        private final int touchSlop;
        private float downRawX;
        private float downRawY;
        private float startTranslationX;
        private float startTranslationY;
        private boolean dragging;

        DragToMoveListener(@NonNull Activity activity) {
            touchSlop = ViewConfiguration.get(activity).getScaledTouchSlop();
        }

        @Override
        public boolean onTouch(View view, MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downRawX = event.getRawX();
                    downRawY = event.getRawY();
                    startTranslationX = view.getTranslationX();
                    startTranslationY = view.getTranslationY();
                    dragging = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getRawX() - downRawX;
                    float dy = event.getRawY() - downRawY;
                    if (!dragging && Math.hypot(dx, dy) > touchSlop) {
                        dragging = true;
                        view.setPressed(false);
                        view.cancelLongPress();
                    }
                    if (dragging) {
                        moveWithinParent(view, startTranslationX + dx, startTranslationY + dy);
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    // Consume the release after a drag so it is not treated as a tap.
                    return dragging;
                default:
                    return false;
            }
        }

        private static void moveWithinParent(@NonNull View view, float x, float y) {
            View parent = (View) view.getParent();
            if (parent == null) return;
            float minX = -view.getLeft();
            float maxX = parent.getWidth() - view.getRight();
            float minY = -view.getTop();
            float maxY = parent.getHeight() - view.getBottom();
            view.setTranslationX(Math.max(minX, Math.min(maxX, x)));
            view.setTranslationY(Math.max(minY, Math.min(maxY, y)));
        }
    }

    private static int dp(@NonNull Activity activity, int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                activity.getResources().getDisplayMetrics());
    }

    @Override public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) { }
    @Override public void onActivityStarted(@NonNull Activity activity) { }
    @Override public void onActivityPaused(@NonNull Activity activity) { }
    @Override public void onActivityStopped(@NonNull Activity activity) { }
    @Override public void onActivitySaveInstanceState(@NonNull Activity activity,
                                                      @NonNull Bundle outState) { }
    @Override public void onActivityDestroyed(@NonNull Activity activity) { }
}
