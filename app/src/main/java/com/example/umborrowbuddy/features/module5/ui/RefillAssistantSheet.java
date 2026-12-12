package com.example.umborrowbuddy.features.module5.ui;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;

import com.example.umborrowbuddy.R;
import com.example.umborrowbuddy.features.module1.auth.AuthGuard;
import com.example.umborrowbuddy.features.module1.auth.AuthRepository;
import com.example.umborrowbuddy.features.module1.auth.LoginActivity;
import com.example.umborrowbuddy.features.module1.auth.RoleRouter;
import com.example.umborrowbuddy.features.module2.StationReportContract;
import com.example.umborrowbuddy.features.module5.ai.RefillAssistantClient;
import com.example.umborrowbuddy.features.module5.ai.RefillAssistantPromptBuilder;
import com.example.umborrowbuddy.features.module5.ai.RefillAssistantReplyFormatter;
import com.example.umborrowbuddy.features.module5.data.RefillAssistantRepository;
import com.example.umborrowbuddy.features.module5.data.RefillAssistantStationRecords;
import com.example.umborrowbuddy.features.module5.model.RefillAssistantReportDraft;
import com.example.umborrowbuddy.shared.model.UserProfile;
import com.example.umborrowbuddy.shared.model.UserRole;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;

/**
 * The Refill Station Assistant chat, shown as a bottom-sheet window over the current screen.
 *
 * <p>Opened by the floating button. The conversation lives only in memory and is discarded
 * when the window closes.</p>
 */
public final class RefillAssistantSheet extends BottomSheetDialogFragment {

    public static final String TAG = "m5_refill_assistant_sheet";
    private static final float WINDOW_HEIGHT_FRACTION = 0.88f;

    private AuthRepository authRepository;
    private RefillAssistantRepository stationRepository;
    @Nullable private RefillAssistantClient assistant;

    private LinearLayout messageList;
    private ScrollView chatScroll;
    private EditText messageInput;
    private MaterialButton sendButton;
    private MaterialButton retryProfileButton;
    private LinearProgressIndicator progress;
    private View suggestionsScroll;
    private ChipGroup suggestions;
    private MaterialCardView reportPanel;
    private MaterialAutoCompleteTextView stationPicker;
    private ArrayAdapter<RefillAssistantStationRecords.StationOption> stationAdapter;
    @Nullable private View thinkingBubble;
    @Nullable private View reportActions;

    private final List<RefillAssistantStationRecords.StationOption> stations = new ArrayList<>();
    @Nullable private RefillAssistantStationRecords.StationOption selectedStation;
    @Nullable private RefillAssistantStationRecords.StationOption reportStation;
    private boolean ready;
    private boolean requestInFlight;
    private boolean profileCheckInFlight;

    /** Shows the assistant over {@code activity}, unless it is already open. */
    public static void show(@NonNull FragmentActivity activity) {
        FragmentManager manager = activity.getSupportFragmentManager();
        if (manager.isStateSaved() || manager.findFragmentByTag(TAG) != null) return;
        new RefillAssistantSheet().show(manager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        BottomSheetBehavior<?> behavior = dialog.getBehavior();
        behavior.setSkipCollapsed(true);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.m5_sheet_refill_assistant, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        messageList = view.findViewById(R.id.m5_message_list);
        chatScroll = view.findViewById(R.id.m5_chat_scroll);
        messageInput = view.findViewById(R.id.m5_message_input);
        sendButton = view.findViewById(R.id.m5_send);
        retryProfileButton = view.findViewById(R.id.m5_profile_retry);
        progress = view.findViewById(R.id.m5_progress);
        suggestionsScroll = view.findViewById(R.id.m5_suggestions_scroll);
        suggestions = view.findViewById(R.id.m5_suggestions);
        reportPanel = view.findViewById(R.id.m5_report_panel);
        stationPicker = view.findViewById(R.id.m5_station_picker);

        authRepository = new AuthRepository();
        stationRepository = new RefillAssistantRepository();

        // Keep the composer above the keyboard and system bars (edge-to-edge on new Android).
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(),
                    v.getPaddingRight(), Math.max(ime.bottom, bars.bottom));
            return insets;
        });

        view.findViewById(R.id.m5_close).setOnClickListener(v -> dismiss());
        sendButton.setOnClickListener(v -> sendTypedMessage());
        messageInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_SEND) return false;
            sendTypedMessage();
            return true;
        });
        retryProfileButton.setOnClickListener(v -> validateProfile());

        stationAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_list_item_1, new ArrayList<>());
        stationPicker.setAdapter(stationAdapter);
        stationPicker.setOnItemClickListener((parent, item, position, id) ->
                selectedStation = stationAdapter.getItem(position));
        view.findViewById(R.id.m5_report_cancel).setOnClickListener(v ->
                reportPanel.setVisibility(View.GONE));
        view.findViewById(R.id.m5_report_start).setOnClickListener(v -> startReportHelp());

        addSuggestion(R.string.m5_suggest_working, false);
        addSuggestion(R.string.m5_suggest_where, false);
        addSuggestion(R.string.m5_suggest_report_leak, false);
        addSuggestion(R.string.m5_suggest_prepare_report, true);

        addBubble(getString(R.string.m5_welcome), false);
        updateControls();
    }

    @Override
    public void onStart() {
        super.onStart();
        sizeWindow();
        validateProfile();
    }

    /** Keeps the sheet at most ~88% of the screen, shrinking it to fit above the keyboard. */
    private void sizeWindow() {
        Dialog dialog = getDialog();
        if (!(dialog instanceof BottomSheetDialog)) return;
        View sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet == null || !(sheet.getParent() instanceof View)) return;
        View parent = (View) sheet.getParent();
        int maxHeight = (int) (getResources().getDisplayMetrics().heightPixels
                * WINDOW_HEIGHT_FRACTION);
        View.OnLayoutChangeListener fit = (v, l, t, r, b, ol, ot, or, ob) -> {
            int target = Math.min(maxHeight, v.getHeight());
            ViewGroup.LayoutParams params = sheet.getLayoutParams();
            if (target > 0 && params.height != target) {
                params.height = target;
                sheet.setLayoutParams(params);
            }
        };
        parent.addOnLayoutChangeListener(fit);
        ViewGroup.LayoutParams params = sheet.getLayoutParams();
        params.height = maxHeight;
        sheet.setLayoutParams(params);
        ((BottomSheetDialog) dialog).getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    // ---- Account check (Module 1) ----

    private void validateProfile() {
        if (profileCheckInFlight || ready) return;
        if (AuthGuard.checkAuthState() != AuthGuard.AuthState.AUTHENTICATED_AND_VERIFIED) {
            kickToLogin();
            return;
        }
        FirebaseUser user = authRepository.getCurrentUser();
        if (user == null) {
            kickToLogin();
            return;
        }
        profileCheckInFlight = true;
        retryProfileButton.setVisibility(View.GONE);
        updateControls();
        authRepository.getUserProfile(user.getUid(), new AuthRepository.Callback<UserProfile>() {
            @Override
            public void onSuccess(UserProfile profile) {
                profileCheckInFlight = false;
                if (!isUsable()) return;
                if (profile == null) {
                    RoleRouter.routeProfile(requireActivity(), null);
                    dismiss();
                    return;
                }
                if (!AuthGuard.isRoleAuthorized(profile.getRoleEnum(),
                        UserRole.REPORTER, UserRole.MAINTENANCE_STAFF, UserRole.ADMIN)) {
                    addBubble(getString(R.string.m5_profile_unauthorized), false);
                    updateControls();
                    return;
                }
                if (assistant == null) {
                    assistant = RefillAssistantClient.create(requireContext().getApplicationContext(),
                            ContextCompat.getMainExecutor(requireContext()));
                }
                ready = true;
                loadStations();
            }

            @Override
            public void onFailure(String errorMessage) {
                profileCheckInFlight = false;
                if (!isUsable()) return;
                addBubble(getString(R.string.m5_profile_failed), false);
                retryProfileButton.setVisibility(View.VISIBLE);
                updateControls();
            }
        });
    }

    private void kickToLogin() {
        Intent intent = new Intent(requireContext(), LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        dismiss();
    }

    // ---- Stations (Module 2 data, read-only) ----

    private void loadStations() {
        updateControls();
        stationRepository.loadCurrentStationContext(new RefillAssistantRepository.Callback() {
            @Override
            public void onLoaded(@NonNull String stationContext,
                                 @NonNull List<RefillAssistantStationRecords.StationOption> loaded) {
                if (!isUsable()) return;
                setStations(loaded);
                updateControls();
            }

            @Override
            public void onFailure() {
                if (!isUsable()) return;
                addBubble(getString(R.string.m5_station_data_unavailable), false);
                updateControls();
            }
        });
    }

    private void setStations(@NonNull List<RefillAssistantStationRecords.StationOption> loaded) {
        String keepId = selectedStation != null ? selectedStation.id : null;
        stations.clear();
        stations.addAll(loaded);
        stationAdapter.clear();
        stationAdapter.addAll(loaded);
        selectedStation = null;
        for (RefillAssistantStationRecords.StationOption station : loaded) {
            if (station.id.equals(keepId)) selectedStation = station;
        }
        stationPicker.setText(selectedStation == null ? "" : selectedStation.toString(), false);
    }

    // ---- Report help ----

    private void startReportHelp() {
        if (selectedStation == null) {
            Toast.makeText(requireContext(), R.string.m5_report_station_required,
                    Toast.LENGTH_SHORT).show();
            return;
        }
        reportStation = selectedStation;
        reportPanel.setVisibility(View.GONE);
        sendPrompt(getString(R.string.m5_report_start_prompt,
                        reportStation.name, reportStation.building),
                RefillAssistantPromptBuilder.reportHelpInstruction(
                        reportStation.name, reportStation.building));
    }

    /** Offers the drafted description and Module 3's form for the chosen station. */
    private void showReportActions(@NonNull String description) {
        if (reportActions != null) messageList.removeView(reportActions);
        RefillAssistantStationRecords.StationOption station = reportStation;
        if (station == null) return;

        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton copy = new MaterialButton(requireContext(), null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        copy.setText(R.string.m5_copy_reply);
        copy.setTextColor(MaterialColors.getColor(copy,
                com.google.android.material.R.attr.colorPrimary));
        copy.setStrokeColor(ColorStateList.valueOf(MaterialColors.getColor(copy,
                com.google.android.material.R.attr.colorOutline)));
        copy.setOnClickListener(v -> {
            copyToClipboard(description);
            Toast.makeText(requireContext(), R.string.m5_copied, Toast.LENGTH_SHORT).show();
        });
        MaterialButton open = new MaterialButton(requireContext());
        open.setText(R.string.m5_open_report_form);
        open.setOnClickListener(v -> openReportForm(station.id, description));

        row.addView(copy);
        LinearLayout.LayoutParams openParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        openParams.setMarginStart(dp(8));
        row.addView(open, openParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(4);
        messageList.addView(row, params);
        reportActions = row;
        scrollToBottom();
    }

    /**
     * Opens Module 3's existing form through Module 2's public contract with the station
     * preselected. The draft goes to the clipboard only; the user pastes, reviews and
     * submits it. Module 5 never fills in or submits the form.
     */
    private void openReportForm(@NonNull String stationId, @NonNull String description) {
        Intent intent = StationReportContract.forStation(requireContext(), stationId);
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.m5_report_form_unavailable,
                    Toast.LENGTH_LONG).show();
            return;
        }
        copyToClipboard(description);
        Toast.makeText(requireContext(), R.string.m5_report_form_opened,
                Toast.LENGTH_LONG).show();
    }

    private void copyToClipboard(@NonNull String text) {
        ClipboardManager clipboard = (ClipboardManager)
                requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.m5_clip_label), text));
    }

    // ---- Chat ----

    private void addSuggestion(@StringRes int text, boolean opensReportPanel) {
        Chip chip = new Chip(requireContext());
        chip.setText(text);
        chip.setOnClickListener(v -> {
            if (opensReportPanel) {
                reportPanel.setVisibility(View.VISIBLE);
                chatScroll.post(() -> chatScroll.smoothScrollTo(0, reportPanel.getTop()));
            } else {
                sendPrompt(getString(text));
            }
        });
        suggestions.addView(chip);
    }

    private void sendTypedMessage() {
        String message = messageInput.getText().toString().trim();
        if (message.isEmpty() || !canSend()) return;
        messageInput.setText("");
        sendPrompt(message);
    }

    private void sendPrompt(@NonNull String message) {
        sendPrompt(message, message);
    }

    /** Shows {@code displayed} in the chat and sends {@code message} to the model. */
    private void sendPrompt(@NonNull String displayed, @NonNull String message) {
        RefillAssistantClient current = assistant;
        if (!canSend() || current == null) return;
        suggestionsScroll.setVisibility(View.GONE);
        if (reportActions != null) {
            messageList.removeView(reportActions);
            reportActions = null;
        }
        addBubble(displayed, true);
        requestInFlight = true;
        showThinking(true);
        updateControls();

        stationRepository.loadCurrentStationContext(new RefillAssistantRepository.Callback() {
            @Override
            public void onLoaded(@NonNull String stationContext,
                                 @NonNull List<RefillAssistantStationRecords.StationOption> loaded) {
                if (!isUsable()) return;
                setStations(loaded);
                current.sendMessage(stationContext, message, new RefillAssistantClient.Callback() {
                    @Override
                    public void onReply(@NonNull String text) {
                        if (!isUsable()) return;
                        finishRequest();
                        RefillAssistantReportDraft draft = RefillAssistantReportDraft.parse(
                                RefillAssistantReplyFormatter.toPlainText(text));
                        addBubble(draft.displayText, false);
                        if (reportStation != null && draft.description != null) {
                            showReportActions(draft.description);
                        }
                    }

                    @Override
                    public void onFailure(boolean busy) {
                        if (!isUsable()) return;
                        finishRequest();
                        addBubble(getString(busy ? R.string.m5_generation_busy
                                : R.string.m5_generation_failed), false);
                    }
                });
            }

            @Override
            public void onFailure() {
                if (!isUsable()) return;
                finishRequest();
                addBubble(getString(R.string.m5_station_data_unavailable), false);
            }
        });
    }

    private void finishRequest() {
        requestInFlight = false;
        showThinking(false);
        updateControls();
    }

    private boolean canSend() {
        return ready && !requestInFlight && assistant != null;
    }

    private void updateControls() {
        boolean enabled = canSend();
        sendButton.setEnabled(enabled);
        messageInput.setEnabled(ready);
        for (int i = 0; i < suggestions.getChildCount(); i++) {
            suggestions.getChildAt(i).setEnabled(enabled);
        }
        View start = reportPanel.findViewById(R.id.m5_report_start);
        start.setEnabled(enabled);
        progress.setVisibility(profileCheckInFlight || (!ready && !retryVisible())
                ? View.VISIBLE : View.INVISIBLE);
    }

    private boolean retryVisible() {
        return retryProfileButton.getVisibility() == View.VISIBLE;
    }

    private void showThinking(boolean show) {
        if (show && thinkingBubble == null) {
            thinkingBubble = addBubble(getString(R.string.m5_thinking), false);
            ((TextView) thinkingBubble).setAlpha(0.7f);
        } else if (!show && thinkingBubble != null) {
            messageList.removeView(thinkingBubble);
            thinkingBubble = null;
        }
    }

    @NonNull
    private View addBubble(@NonNull String text, boolean fromUser) {
        Context context = requireContext();
        TextView bubble = new TextView(context);
        bubble.setText(text);
        bubble.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge);
        bubble.setBackgroundResource(fromUser ? R.drawable.m5_bg_bubble_user
                : R.drawable.m5_bg_bubble_bot);
        int background = MaterialColors.getColor(context, fromUser
                ? com.google.android.material.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorSurfaceContainerHigh, 0);
        int foreground = MaterialColors.getColor(context, fromUser
                ? com.google.android.material.R.attr.colorOnPrimary
                : com.google.android.material.R.attr.colorOnSurface, 0);
        bubble.setBackgroundTintList(ColorStateList.valueOf(background));
        bubble.setTextColor(foreground);
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
        bubble.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.78f));
        bubble.setTextIsSelectable(!fromUser);
        bubble.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = fromUser ? Gravity.END : Gravity.START;
        params.topMargin = dp(10);
        messageList.addView(bubble, params);
        scrollToBottom();
        return bubble;
    }

    private void scrollToBottom() {
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private boolean isUsable() {
        return isAdded() && getView() != null;
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }
}
