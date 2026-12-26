package dev.reroute.app;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Focused smoked-glass modal sheets for OriginOS Pro Lab.
 * Keeps the main Lab screen sleek and uncluttered while giving 1-tap access
 * to deep Vivo / OriginOS hardware diagnostics, display tuners & system tools.
 */
public final class OriginOsLabDialogs {

    private OriginOsLabDialogs() {
    }

    private static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static float density(Activity a) {
        return a.getResources().getDisplayMetrics().density;
    }

    private static Dialog createBaseDialog(Activity activity) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.78f);
        }
        return dialog;
    }

    private static void finalizeDialog(Dialog dialog, View content) {
        dialog.setContentView(content);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
        }
        L10n.show(dialog);
    }

    private static LinearLayout createModalCard(Activity a, String title, String subtitle) {
        float d = density(a);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(a, 18), dp(a, 17), dp(a, 18), dp(a, 15));
        card.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                d, 24f,
                EliteUiComponents.COL_SOLID_SURFACE_TOP, EliteUiComponents.COL_SOLID_SURFACE_BOT,
                0x368AB4F8, 0x1EFFFFFF, 0x18FFFFFF
        ));
        EliteUiComponents.TiltLightController.registerView(card);

        TextView tvT = new TextView(a);
        tvT.setText(title);
        AppTypography.applyModalTitle(tvT);
        card.addView(tvT);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvS = new TextView(a);
            tvS.setText(subtitle);
            AppTypography.applyBody(tvS);
            tvS.setLineSpacing(dp(a, 2), 1f);
            tvS.setPadding(0, dp(a, 4), 0, dp(a, 11));
            card.addView(tvS);
        }
        return card;
    }

    private static LinearLayout wrapOuter(Activity a, View card) {
        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);

        LinearLayout outer = new LinearLayout(a);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 14));
        outer.addView(card);
        sv.addView(outer);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        return root;
    }

    private static TextView createPillBtn(Activity a, String label, boolean primaryCta) {
        float d = density(a);
        TextView btn = new TextView(a);
        btn.setText(label);
        AppTypography.applyButtonLabel(btn, 13f);
        btn.setTextColor(primaryCta ? EliteUiComponents.COL_CTA_INK : EliteUiComponents.COL_PLATINUM);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(a, 18), dp(a, 11), dp(a, 18), dp(a, 11));
        if (primaryCta) {
            btn.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                    d, 999f, EliteUiComponents.COL_CTA_BG, EliteUiComponents.COL_CTA_BG,
                    0x00000000, 0x00000000, 0x00000000
            ));
        } else {
            btn.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                    d, 999f, EliteUiComponents.COL_WELL, EliteUiComponents.COL_WELL,
                    0x1EFFFFFF, 0x1EFFFFFF, 0x1EFFFFFF
            ));
        }
        btn.setClickable(true);
        EliteUiComponents.attachPressPhysics(btn, 0.96f);
        return btn;
    }

    private static String concisePlugLabel(String label) {
        if (label == null) return "—";
        String low = label.toLowerCase(Locale.ROOT);
        if (low.contains("ac power") || low.contains("ac")) return "AC";
        if (low.contains("usb")) return "USB";
        if (low.contains("qi") || low.contains("wireless")) return "Qi";
        if (low.contains("discharg")) return "Discharge";
        if (low.contains("charg")) return "Charged";
        return label;
    }

    private static LinearLayout createMetricRow(Activity a, String k, final TextView tvVal) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 14), dp(a, 5), dp(a, 14), dp(a, 5));

        TextView tvK = new TextView(a);
        tvK.setText(k);
        AppTypography.applyBody(tvK);
        tvK.setPadding(0, 0, dp(a, 10), 0);
        tvK.setSingleLine(true);
        row.addView(tvK);

        AppTypography.applyMonoData(tvVal, 12.2f, true);
        tvVal.setTextColor(EliteUiComponents.COL_INK);
        tvVal.setGravity(Gravity.END);
        tvVal.setSingleLine(true);
        tvVal.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tvVal.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tvVal);
        return row;
    }

    private static View createThinDivider(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(EliteUiComponents.COL_DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1);
        lp.setMargins(dp(a, 14), 0, dp(a, 14), 0);
        v.setLayoutParams(lp);
        return v;
    }

    private static LinearLayout createWellBox(Activity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 16f, EliteUiComponents.COL_WELL, EliteUiComponents.COL_WELL,
                0x16FFFFFF, 0x16FFFFFF, 0x16FFFFFF
        ));
        return box;
    }

    // ==================== 1. LIVE CHARGING & HARDWARE MONITOR (USB-C + BATTERY + CALIBRATION) ====================

    private static EditText createNumericInput(Activity a, String initialText) {
        EditText et = new EditText(a);
        et.setText(initialText);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        AppTypography.applyMonoData(et, 14f, true);
        et.setTextColor(EliteUiComponents.COL_INK);
        et.setHintTextColor(EliteUiComponents.COL_TERTIARY);
        et.setGravity(Gravity.CENTER);
        et.setSingleLine(true);
        et.setPadding(dp(a, 10), dp(a, 9), dp(a, 10), dp(a, 9));
        et.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 10f, 0xFF0D0F15, 0xFF0D0F15,
                0x305B95FF, 0x20FFFFFF, 0x20FFFFFF
        ));
        return et;
    }

    private static float parseCalFloat(EditText et, float fallback, float min, float max) {
        try {
            String raw = et.getText() != null ? et.getText().toString().trim().replace(',', '.') : "";
            if (raw.isEmpty()) return fallback;
            float v = Float.parseFloat(raw);
            if (Float.isNaN(v) || Float.isInfinite(v)) return fallback;
            return Math.max(min, Math.min(max, v));
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static void showBatteryHardwareDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        LinearLayout card = createModalCard(
                a,
                "Charging and battery",
                "Live power and session chart"
        );

        // --- CARD 1: HERO PRECISION POWER ARC GAUGE (Porsche Taycan / Lucid Air Telemetry) ---
        LinearLayout arcCard = createWellBox(a);
        arcCard.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));

        LinearLayout arcHead = new LinearLayout(a);
        arcHead.setOrientation(LinearLayout.HORIZONTAL);
        arcHead.setGravity(Gravity.CENTER_VERTICAL);

        final TextView tvPrimarySourceTitle = new TextView(a);
        tvPrimarySourceTitle.setText("On battery (system API)");
        tvPrimarySourceTitle.setTextSize(11.0f);
        tvPrimarySourceTitle.setTypeface(AppTypography.semiBold(a));
        tvPrimarySourceTitle.setTextColor(EliteUiComponents.COL_ACCENT);
        tvPrimarySourceTitle.setSingleLine(true);
        tvPrimarySourceTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tvPrimarySourceTitle.setPadding(0, 0, dp(a, 6), 0);
        tvPrimarySourceTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        arcHead.addView(tvPrimarySourceTitle);

        final TextView tvPrimaryBadge = new TextView(a);
        tvPrimaryBadge.setText("Loading...");
        AppTypography.applyMonoData(tvPrimaryBadge, 10.5f, false);
        tvPrimaryBadge.setTextColor(EliteUiComponents.COL_ACCENT);
        tvPrimaryBadge.setSingleLine(true);
        arcHead.addView(tvPrimaryBadge);
        arcCard.addView(arcHead);

        final EliteUiComponents.PrecisionPowerArcView powerArcView = new EliteUiComponents.PrecisionPowerArcView(a);
        LinearLayout.LayoutParams arcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 130)
        );
        arcLp.setMargins(0, dp(a, 2), 0, dp(a, 2));
        powerArcView.setLayoutParams(arcLp);
        arcCard.addView(powerArcView);

        final TextView tvUsbExtra = new TextView(a);
        AppTypography.applyCaption(tvUsbExtra);
        tvUsbExtra.setGravity(Gravity.CENTER);
        tvUsbExtra.setPadding(0, dp(a, 2), 0, 0);
        tvUsbExtra.setVisibility(View.GONE);
        arcCard.addView(tvUsbExtra);

        final TextView tvAdapterRow = new TextView(a);
        tvAdapterRow.setTextSize(10.5f);
        tvAdapterRow.setTypeface(AppTypography.semiBold(a));
        tvAdapterRow.setTextColor(EliteUiComponents.COL_CYAN_ICE);
        tvAdapterRow.setGravity(Gravity.CENTER);
        tvAdapterRow.setPadding(0, dp(a, 2), 0, 0);
        tvAdapterRow.setVisibility(View.GONE);
        arcCard.addView(tvAdapterRow);

        final TextView tvDiagNote = new TextView(a);
        tvDiagNote.setTextSize(10.5f);
        tvDiagNote.setTextColor(EliteUiComponents.COL_TERTIARY);
        tvDiagNote.setGravity(Gravity.CENTER);
        tvDiagNote.setPadding(0, dp(a, 2), 0, 0);

        card.addView(arcCard);

        // --- CARD 2: SECONDARY COMPACT BATTERY STRIP (shown alongside USB-C / Wall estimate) ---
        final LinearLayout batSecondaryCard = createWellBox(a);
        batSecondaryCard.setOrientation(LinearLayout.HORIZONTAL);
        batSecondaryCard.setGravity(Gravity.CENTER_VERTICAL);
        batSecondaryCard.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
        LinearLayout.LayoutParams batSecLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        batSecLp.setMargins(0, dp(a, 7), 0, 0);
        batSecondaryCard.setLayoutParams(batSecLp);
        batSecondaryCard.setVisibility(View.GONE);

        TextView tvSecLbl = new TextView(a);
        tvSecLbl.setText("To battery");
        tvSecLbl.setTextSize(11.0f);
        tvSecLbl.setTypeface(AppTypography.semiBold(a));
        tvSecLbl.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvSecLbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        batSecondaryCard.addView(tvSecLbl);

        final TextView tvSecMetrics = new TextView(a);
        AppTypography.applyMonoData(tvSecMetrics, 11.5f, true);
        tvSecMetrics.setTextColor(EliteUiComponents.COL_LED_GREEN);
        tvSecMetrics.setSingleLine(true);
        batSecondaryCard.addView(tvSecMetrics);

        card.addView(batSecondaryCard);

        // --- CARD 2B: LIVE SESSION CHARGING CURVE ---
        final EliteUiComponents.ChargingCurveView curveView = new EliteUiComponents.ChargingCurveView(a);
        LinearLayout.LayoutParams curveLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 104)
        );
        curveLp.setMargins(0, dp(a, 7), 0, 0);
        curveView.setLayoutParams(curveLp);
        card.addView(curveView);

        // --- CARD 3: OPTIONAL CALIBRATION (for mode without USB-C sysfs telemetry, OFF by default) ---
        final ChargingMonitorEngine.CalibrationConfig calState = ChargingMonitorEngine.loadCalibration(a);

        final LinearLayout calCard = createWellBox(a);
        calCard.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        LinearLayout.LayoutParams calLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        calLp.setMargins(0, dp(a, 10), 0, 0);
        calCard.setLayoutParams(calLp);

        final TextView tvUsbLiveHint = new TextView(a);
        tvUsbLiveHint.setText("Hardware USB-C sensor is active — manual calibration not needed");
        tvUsbLiveHint.setTextSize(11f);
        tvUsbLiveHint.setTextColor(EliteUiComponents.COL_LED_GREEN);
        tvUsbLiveHint.setGravity(Gravity.CENTER);
        tvUsbLiveHint.setVisibility(View.GONE);
        calCard.addView(tvUsbLiveHint);

        final LinearLayout calToggleContainer = new LinearLayout(a);
        calToggleContainer.setOrientation(LinearLayout.VERTICAL);

        LinearLayout calHeader = new LinearLayout(a);
        calHeader.setOrientation(LinearLayout.HORIZONTAL);
        calHeader.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout calTitleCol = new LinearLayout(a);
        calTitleCol.setOrientation(LinearLayout.VERTICAL);
        calTitleCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvCalTitle = new TextView(a);
        tvCalTitle.setText("Wall power estimate");
        tvCalTitle.setTextSize(12.2f);
        tvCalTitle.setTypeface(AppTypography.semiBold());
        tvCalTitle.setTextColor(EliteUiComponents.COL_INK);
        calTitleCol.addView(tvCalTitle);

        TextView tvCalSub = new TextView(a);
        tvCalSub.setText("For charging without a USB sensor");
        tvCalSub.setTextSize(10.5f);
        tvCalSub.setTextColor(EliteUiComponents.COL_TERTIARY);
        calTitleCol.addView(tvCalSub);
        calHeader.addView(calTitleCol);

        final EliteUiComponents.PrecisionSwitchView swCal =
                new EliteUiComponents.PrecisionSwitchView(a, calState.enabled);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(dp(a, 46), dp(a, 26));
        swLp.setMargins(dp(a, 8), 0, 0, 0);
        swCal.setLayoutParams(swLp);
        calHeader.addView(swCal);
        calToggleContainer.addView(calHeader);

        final LinearLayout calControlsBox = new LinearLayout(a);
        calControlsBox.setOrientation(LinearLayout.VERTICAL);
        calControlsBox.setPadding(0, dp(a, 10), 0, 0);
        calControlsBox.setVisibility(calState.enabled ? View.VISIBLE : View.GONE);

        final EliteUiComponents.SegmentedChoiceView segMode = new EliteUiComponents.SegmentedChoiceView(
                a,
                new String[]{"Auto-Eff (+15–20%)", "Manual coeff."},
                calState.manualMode ? 1 : 0
        );
        segMode.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 34)
        ));
        calControlsBox.addView(segMode);

        final TextView tvAutoHint = new TextView(a);
        tvAutoHint.setText("Accounts for converter loss and screen draw (~15–20% added) only while actively charging.");
        tvAutoHint.setTextSize(10.8f);
        tvAutoHint.setLineSpacing(dp(a, 2), 1f);
        tvAutoHint.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvAutoHint.setPadding(dp(a, 2), dp(a, 8), dp(a, 2), dp(a, 4));
        tvAutoHint.setVisibility(calState.manualMode ? View.GONE : View.VISIBLE);
        calControlsBox.addView(tvAutoHint);

        final LinearLayout manualBox = new LinearLayout(a);
        manualBox.setOrientation(LinearLayout.VERTICAL);
        manualBox.setPadding(0, dp(a, 8), 0, 0);
        manualBox.setVisibility(calState.manualMode ? View.VISIBLE : View.GONE);

        LinearLayout inputsRow = new LinearLayout(a);
        inputsRow.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout colPow = new LinearLayout(a);
        colPow.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colPowLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colPowLp.setMargins(0, 0, dp(a, 6), 0);
        colPow.setLayoutParams(colPowLp);
        TextView lblPow = new TextView(a);
        lblPow.setText("Power mult.");
        lblPow.setTextSize(10.5f);
        lblPow.setTextColor(EliteUiComponents.COL_SECONDARY);
        lblPow.setPadding(dp(a, 2), 0, 0, dp(a, 4));
        colPow.addView(lblPow);
        final EditText etPowerMult = createNumericInput(a, String.format(Locale.US, "%.2f", calState.powerMultiplier));
        colPow.addView(etPowerMult);
        inputsRow.addView(colPow);

        LinearLayout colCur = new LinearLayout(a);
        colCur.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colCurLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colCurLp.setMargins(dp(a, 6), 0, 0, 0);
        colCur.setLayoutParams(colCurLp);
        TextView lblCur = new TextView(a);
        lblCur.setText("Current divider");
        lblCur.setTextSize(10.5f);
        lblCur.setTextColor(EliteUiComponents.COL_SECONDARY);
        lblCur.setPadding(dp(a, 2), 0, 0, dp(a, 4));
        colCur.addView(lblCur);
        final EditText etCurrDiv = createNumericInput(a, String.format(Locale.US, "%.2f", calState.currentDivisor));
        colCur.addView(etCurrDiv);
        inputsRow.addView(colCur);
        manualBox.addView(inputsRow);

        TextView tvManualHint = new TextView(a);
        tvManualHint.setText("Default: power ×1.20, current /1.00. For 10V charge-pump you can set a divider matching your USB tester.");
        tvManualHint.setTextSize(10.2f);
        tvManualHint.setTextColor(EliteUiComponents.COL_TERTIARY);
        tvManualHint.setPadding(dp(a, 2), dp(a, 6), dp(a, 2), 0);
        manualBox.addView(tvManualHint);
        calControlsBox.addView(manualBox);

        LinearLayout calActions = new LinearLayout(a);
        calActions.setOrientation(LinearLayout.HORIZONTAL);
        calActions.setGravity(Gravity.END);
        calActions.setPadding(0, dp(a, 10), 0, 0);

        final TextView btnCalReset = createPillBtn(a, "Reset", false);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        resetLp.setMargins(0, 0, dp(a, 8), 0);
        btnCalReset.setLayoutParams(resetLp);
        calActions.addView(btnCalReset);

        final TextView btnCalApply = createPillBtn(a, "Apply", true);
        btnCalApply.setVisibility(calState.manualMode ? View.VISIBLE : View.GONE);
        calActions.addView(btnCalApply);
        calControlsBox.addView(calActions);

        calToggleContainer.addView(calControlsBox);
        calCard.addView(calToggleContainer);
        DetailSection calibration = new DetailSection(a, "Power calibration");
        calibration.addDetail(calCard);
        calibration.addDetail(tvDiagNote);

        // --- CARD 4: HARDWARE TELEMETRY TABLE ---
        LinearLayout box = createWellBox(a);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bLp.setMargins(0, dp(a, 8), 0, 0);
        box.setLayoutParams(bLp);

        final TextView tvTemp = new TextView(a);
        final TextView tvCpuSoc = new TextView(a);
        final TextView tvCycles = new TextView(a);
        final TextView tvCapacity = new TextView(a);
        final TextView tvRam = new TextView(a);
        final TextView tvStorage = new TextView(a);
        final TextView tvDisp = new TextView(a);
        final TextView tvOs = new TextView(a);

        box.addView(createMetricRow(a, "Battery temp", tvTemp));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "Processor", tvCpuSoc));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "Cycles & battery", tvCycles));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "Battery capacity", tvCapacity));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "RAM", tvRam));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "Storage", tvStorage));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "Display", tvDisp));
        box.addView(createThinDivider(a));
        box.addView(createMetricRow(a, "Device", tvOs));
        DetailSection hardware = new DetailSection(a, "Battery & device");
        hardware.addDetail(box);
        card.addView(hardware);
        card.addView(calibration);

        // --- BOTTOM BAR ---
        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.CENTER_VERTICAL);
        btnBar.setPadding(0, dp(a, 10), 0, 0);

        final TextView btnRefresh = createPillBtn(a, "Update", false);
        btnBar.addView(btnRefresh);

        final TextView btnResetPeak = createPillBtn(a, "Reset peak", false);
        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rpLp.setMargins(dp(a, 7), 0, 0, 0);
        btnResetPeak.setLayoutParams(rpLp);
        btnBar.addView(btnResetPeak);

        View spacer = new View(a);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        btnBar.addView(spacer);

        TextView btnClose = createPillBtn(a, "Close", true);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        // --- LIVE DUAL-SOURCE SESSION (SINGLE PERSISTENT SHIZUKU SHELL + AUTO-PAUSE) ---
        final ChargingMonitorEngine.LiveSession session = new ChargingMonitorEngine.LiveSession(
                a,
                new ChargingMonitorEngine.SnapshotListener() {
                    @Override
                    public void onSnapshot(ChargingMonitorEngine.ChargingSnapshot s) {
                        if (!dialog.isShowing() || a.isFinishing() || a.isDestroyed()) return;

                        String batConciseLine = String.format(Locale.US,
                                "%s%.1f W  ·  %.2f V  ·  %.2f A (%d%%)",
                                s.charging ? "+" : "-",
                                s.batteryPowerW,
                                s.batteryVoltageV,
                                s.batteryCurrentA,
                                s.batteryLevel);

                        // 1. Hero Precision Power Arc Card (USB-C preferred, Calibration estimate, or Battery API)
                        if (s.usbTelemetryAvailable) {
                            tvPrimarySourceTitle.setText("Charging (USB)");
                            tvPrimarySourceTitle.setTextColor(EliteUiComponents.COL_ACCENT);
                            if (s.cablePlugged && s.usbOnline) {
                                String badge = (s.usbType != null && !s.usbType.isEmpty())
                                        ? (s.usbSourceNode + " · " + s.usbType)
                                        : s.usbSourceNode;
                                tvPrimaryBadge.setText(badge);
                                tvPrimaryBadge.setTextColor(EliteUiComponents.COL_LED_GREEN);
                                powerArcView.setPowerTelemetry(
                                        s.usbPowerW,
                                        true,
                                        true,
                                        String.format(Locale.US, "%.2f V  ·  %.2f A  ·  BAT %d%%",
                                                s.usbVoltageV, s.usbCurrentA, s.batteryLevel)
                                );
                                if (s.hasLossStats) {
                                    tvUsbExtra.setText(String.format(Locale.US,
                                            "Losses & screen: %.1f W  ·  Path eff: %d%%",
                                            s.lossAndScreenW, s.efficiencyPercent));
                                    tvUsbExtra.setVisibility(View.VISIBLE);
                                } else {
                                    tvUsbExtra.setVisibility(View.GONE);
                                }
                            } else {
                                tvPrimaryBadge.setText("Cable disconnected");
                                tvPrimaryBadge.setTextColor(EliteUiComponents.COL_TERTIARY);
                                powerArcView.setPowerTelemetry(0f, false, true, "0.00 V  ·  0.00 A  ·  Disconnected");
                                tvUsbExtra.setVisibility(View.GONE);
                            }
                            batSecondaryCard.setVisibility(View.VISIBLE);
                            tvSecMetrics.setText(batConciseLine);
                            tvUsbLiveHint.setVisibility(s.cablePlugged && s.usbOnline ? View.VISIBLE : View.GONE);
                            calToggleContainer.setVisibility(s.cablePlugged && s.usbOnline ? View.GONE : View.VISIBLE);
                        } else if (s.estimateActive) {
                            tvPrimarySourceTitle.setText("Wall estimate");
                            tvPrimarySourceTitle.setTextColor(EliteUiComponents.COL_LED_AMBER);
                            tvPrimaryBadge.setText(s.estimateLabel);
                            tvPrimaryBadge.setTextColor(EliteUiComponents.COL_SECONDARY);
                            powerArcView.setPowerTelemetry(
                                    s.estPowerW,
                                    true,
                                    false,
                                    String.format(Locale.US, "~%.2f V  ·  ~%.2f A  ·  %d%%",
                                            s.estVoltageV, s.estCurrentA, s.batteryLevel)
                            );
                            tvUsbExtra.setText("Estimated from battery data");
                            tvUsbExtra.setVisibility(View.VISIBLE);
                            batSecondaryCard.setVisibility(View.VISIBLE);
                            tvSecMetrics.setText(batConciseLine);
                            tvUsbLiveHint.setVisibility(View.GONE);
                            calToggleContainer.setVisibility(View.VISIBLE);
                        } else {
                            // Standard BatteryManager terminal telemetry
                            tvPrimarySourceTitle.setText("On battery (system API)");
                            tvPrimarySourceTitle.setTextColor(EliteUiComponents.COL_ACCENT);
                            tvPrimaryBadge.setText(s.batteryLevel + "% · " + concisePlugLabel(s.pluggedLabel));
                            tvPrimaryBadge.setTextColor(EliteUiComponents.COL_ACCENT);
                            powerArcView.setPowerTelemetry(
                                    s.batteryPowerW,
                                    s.charging,
                                    false,
                                    String.format(Locale.US, "%.2f V  ·  %.2f A  (%d mA)",
                                            s.batteryVoltageV, s.batteryCurrentA, Math.round(s.batteryCurrentA * 1000f))
                            );
                            tvUsbExtra.setVisibility(View.GONE);
                            batSecondaryCard.setVisibility(View.GONE);
                            tvUsbLiveHint.setVisibility(View.GONE);
                            calToggleContainer.setVisibility(View.VISIBLE);
                        }

                        if (s.cablePlugged && (s.adapterRatedPowerW > 0 || s.adapterMaxVoltageV >= 4.5f)) {
                            StringBuilder ab = new StringBuilder("Adapter · ");
                            if (s.adapterRatedPowerW > 0) {
                                ab.append("up to ").append(s.adapterRatedPowerW).append(" W");
                            }
                            if (s.vivoFlashEngine) {
                                if (s.adapterRatedPowerW > 0) ab.append(" · ");
                                ab.append("FlashCharge");
                            }
                            if (s.adapterMaxVoltageV >= 4.5f && s.adapterMaxCurrentA >= 0.1f) {
                                if (s.adapterRatedPowerW > 0 || s.vivoFlashEngine) ab.append(" · ");
                                ab.append(String.format(Locale.US, "max %.1f V / %.1f A", s.adapterMaxVoltageV, s.adapterMaxCurrentA));
                            }
                            tvAdapterRow.setText(ab.toString());
                            tvAdapterRow.setVisibility(View.VISIBLE);
                        } else {
                            tvAdapterRow.setVisibility(View.GONE);
                        }
                        tvDiagNote.setText(s.diagnosticNote != null ? s.diagnosticNote : "");
                        curveView.setPoints(s.sessionPoints, s.sessionPeakPowerW, s.sessionMaxTempC);

                        // 3. Hardware Table
                        tvTemp.setText(String.format(Locale.US, "%.1f °C", s.batteryTempC));
                        if (s.batteryTempC >= 41.5f) tvTemp.setTextColor(EliteUiComponents.COL_LED_RED);
                        else if (s.batteryTempC >= 37.0f) tvTemp.setTextColor(EliteUiComponents.COL_LED_AMBER);
                        else tvTemp.setTextColor(EliteUiComponents.COL_LED_GREEN);

                        String freqStr = s.cpuPeakFreqMhz > 0 ? (s.cpuPeakFreqMhz + " MHz") : "N/A";
                        String socTempStr = s.socTempC > 0f ? String.format(Locale.US, "%.1f °C", s.socTempC) : "hidden by kernel";
                        tvCpuSoc.setText(freqStr + "  ·  " + socTempStr);
                        if (s.socTempC >= 65f) tvCpuSoc.setTextColor(EliteUiComponents.COL_LED_RED);
                        else if (s.socTempC >= 48f) tvCpuSoc.setTextColor(EliteUiComponents.COL_LED_AMBER);
                        else tvCpuSoc.setTextColor(EliteUiComponents.COL_CYAN_ICE);

                        String cycStr = s.cycleCount >= 0 ? (s.cycleCount + " cycles") : "N/A";
                        tvCycles.setText(cycStr + "  ·  " + s.healthLabel);
                        tvCapacity.setText(s.chargeCounterMah > 0 ? (s.chargeCounterMah + " mAh") : "Hidden by kernel");
                        tvRam.setText(String.format(Locale.US, "%.1f / %.1f GB", s.ramFreeGb, s.ramTotalGb));
                        tvStorage.setText(String.format(Locale.US, "%.1f / %.0f GB", s.storageFreeGb, s.storageTotalGb));
                        tvDisp.setText(s.refreshRateHz + " Hz  ·  " + s.densityDpi + " dpi (" + s.smallestWidthDp + "dp)");
                        tvOs.setText(s.deviceModel + " · " + s.socName);
                    }
                }
        );

        // --- CALIBRATION CONTROLS WIRING ---
        swCal.setOnToggleListener(new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
            @Override
            public void onToggle(boolean checked) {
                calState.enabled = checked;
                calControlsBox.setVisibility(checked ? View.VISIBLE : View.GONE);
                ChargingMonitorEngine.saveCalibration(a, calState);
                session.forceRefreshNow();
            }
        });

        segMode.setOnChoiceSelectedListener(new EliteUiComponents.SegmentedChoiceView.OnChoiceSelectedListener() {
            @Override
            public void onChoiceSelected(int index) {
                calState.manualMode = (index == 1);
                tvAutoHint.setVisibility(calState.manualMode ? View.GONE : View.VISIBLE);
                manualBox.setVisibility(calState.manualMode ? View.VISIBLE : View.GONE);
                btnCalApply.setVisibility(calState.manualMode ? View.VISIBLE : View.GONE);
                ChargingMonitorEngine.saveCalibration(a, calState);
                session.forceRefreshNow();
            }
        });

        btnCalApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calState.powerMultiplier = parseCalFloat(etPowerMult, ChargingMonitorEngine.DEFAULT_POWER_MULT, 0.50f, 3.00f);
                calState.currentDivisor = parseCalFloat(etCurrDiv, ChargingMonitorEngine.DEFAULT_CURRENT_DIV, 0.25f, 3.00f);
                etPowerMult.setText(String.format(Locale.US, "%.2f", calState.powerMultiplier));
                etCurrDiv.setText(String.format(Locale.US, "%.2f", calState.currentDivisor));
                calState.enabled = true;
                calState.manualMode = true;
                ChargingMonitorEngine.saveCalibration(a, calState);
                session.forceRefreshNow();
                L10n.makeToast(a, String.format(Locale.US,
                        "Calibration applied: ×%.2f W, /%.2f A",
                        calState.powerMultiplier, calState.currentDivisor), Toast.LENGTH_SHORT).show();
            }
        });

        btnCalReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ChargingMonitorEngine.CalibrationConfig fresh = ChargingMonitorEngine.resetCalibration(a);
                calState.enabled = fresh.enabled;
                calState.manualMode = fresh.manualMode;
                calState.powerMultiplier = fresh.powerMultiplier;
                calState.currentDivisor = fresh.currentDivisor;
                swCal.setChecked(false, true);
                segMode.setSelectedIndex(0, true);
                etPowerMult.setText(String.format(Locale.US, "%.2f", fresh.powerMultiplier));
                etCurrDiv.setText(String.format(Locale.US, "%.2f", fresh.currentDivisor));
                calControlsBox.setVisibility(View.GONE);
                tvAutoHint.setVisibility(View.VISIBLE);
                manualBox.setVisibility(View.GONE);
                btnCalApply.setVisibility(View.GONE);
                session.forceRefreshNow();
                L10n.makeToast(a, "Calibration reset (off, ×1.20 / 1.00)", Toast.LENGTH_SHORT).show();
            }
        });

        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                session.forceRefreshNow();
            }
        });

        btnResetPeak.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                session.resetSessionStats();
                L10n.makeToast(a, "Peak and session chart reset", Toast.LENGTH_SHORT).show();
            }
        });

        // --- AUTO-PAUSE ON APP BACKGROUNDING / MINIMIZE ---
        final Application app = a.getApplication();
        final Application.ActivityLifecycleCallbacks lifecycleCb = new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity act, Bundle b) {}
            @Override public void onActivityStarted(Activity act) {}
            @Override
            public void onActivityResumed(Activity act) {
                if (act == a) {
                    session.setPaused(false);
                }
            }
            @Override
            public void onActivityPaused(Activity act) {
                if (act == a) {
                    session.setPaused(true);
                }
            }
            @Override public void onActivityStopped(Activity act) {}
            @Override public void onActivitySaveInstanceState(Activity act, Bundle b) {}
            @Override
            public void onActivityDestroyed(Activity act) {
                if (act == a) {
                    session.stop();
                }
            }
        };
        if (app != null) {
            app.registerActivityLifecycleCallbacks(lifecycleCb);
        }

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                session.stop();
                if (app != null) {
                    try {
                        app.unregisterActivityLifecycleCallbacks(lifecycleCb);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });

        finalizeDialog(dialog, wrapOuter(a, card));
        session.start();
    }

    // ==================== 2. LIVE NETWORK & DNS RADAR ====================

    public static void showNetworkRadarDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Network & DNS Radar",
                "Measure real latency (TCP RTT) to key nodes and active Private DNS"
        );

        final TextView tvDns = new TextView(a);
        tvDns.setText("Active DNS: " + OriginOsTweaksEngine.getCurrentPrivateDnsLabel(a));
        tvDns.setTextSize(12f);
        tvDns.setTypeface(AppTypography.semiBold());
        tvDns.setTextColor(EliteUiComponents.COL_GOLD);
        tvDns.setPadding(0, 0, 0, dp(a, 8));
        card.addView(tvDns);

        final LinearLayout listBox = createWellBox(a);
        final TextView tvWait = new TextView(a);
        tvWait.setText("Measuring server latency...");
        tvWait.setTextSize(12f);
        tvWait.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvWait.setPadding(dp(a, 12), dp(a, 14), dp(a, 12), dp(a, 14));
        listBox.addView(tvWait);
        card.addView(listBox);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);

        final TextView btnRetry = createPillBtn(a, "Retry", false);
        TextView btnClose = createPillBtn(a, "Close", true);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cLp.setMargins(dp(a, 8), 0, 0, 0);
        btnClose.setLayoutParams(cLp);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnRetry);
        btnBar.addView(btnClose);
        card.addView(btnBar);

        final Runnable runTest = new Runnable() {
            @Override
            public void run() {
                btnRetry.setEnabled(false);
                listBox.removeAllViews();
                TextView wait = new TextView(a);
                wait.setText("Measuring node latency (TCP 443 + DoT 853)...");
                wait.setTextSize(12f);
                wait.setTextColor(EliteUiComponents.COL_SECONDARY);
                wait.setPadding(dp(a, 12), dp(a, 14), dp(a, 12), dp(a, 14));
                listBox.addView(wait);

                OriginOsTweaksEngine.runNetworkPingTest(a, new OriginOsTweaksEngine.PingCallback() {
                    @Override
                    public void onResult(List<OriginOsTweaksEngine.PingNodeResult> results, String activeDnsLabel) {
                        if (!dialog.isShowing() || a.isFinishing() || a.isDestroyed()) return;
                        btnRetry.setEnabled(true);
                        tvDns.setText("Active DNS: " + activeDnsLabel);
                        listBox.removeAllViews();
                        for (int i = 0; i < results.size(); i++) {
                            if (i > 0) listBox.addView(createThinDivider(a));
                            OriginOsTweaksEngine.PingNodeResult r = results.get(i);
                            TextView val = new TextView(a);
                            StringBuilder sb = new StringBuilder();
                            sb.append(r.rttMs < 0 ? "443 ×" : (r.rttMs + " ms"));
                            if (r.hasDotCheck) {
                                sb.append(r.dotRttMs < 0 ? " · DoT ×" : (" · DoT " + r.dotRttMs + " ms"));
                            }
                            if (r.rttMs < 0 && (!r.hasDotCheck || r.dotRttMs < 0)) {
                                val.setText("No response");
                                val.setTextColor(EliteUiComponents.COL_LED_RED);
                            } else {
                                val.setText(sb.toString());
                                if (r.rttMs >= 0 && r.rttMs <= 70 && (!r.hasDotCheck || r.dotRttMs > 0)) {
                                    val.setTextColor(EliteUiComponents.COL_LED_GREEN);
                                } else if (r.rttMs >= 0 && r.rttMs <= 160 && (!r.hasDotCheck || r.dotRttMs > 0)) {
                                    val.setTextColor(EliteUiComponents.COL_GOLD);
                                } else {
                                    val.setTextColor(EliteUiComponents.COL_LED_AMBER);
                                }
                            }
                            listBox.addView(createMetricRow(a, r.label + " (" + r.host + ")", val));
                        }
                    }
                });
            }
        };

        btnRetry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                runTest.run();
            }
        });

        finalizeDialog(dialog, wrapOuter(a, card));
        runTest.run();
    }

    // ==================== 3. HIDDEN VIVO / ORIGINOS MENUS ====================

    public static void showHiddenMenusDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        String oem = RomProfile.getOsShortLabel(a);
        boolean isColorOs = RomProfile.isColorOs(a);
        LinearLayout card = createModalCard(
                a,
                "Hidden menus (" + oem + ")",
                "Direct access to engineering screens of " + oem + " and Android (with Shizuku auto-support)"
        );

        LinearLayout box = createWellBox(a);
        addMenuItem(a, box, "3G / 4G Switcher (Mobile network)",
                "Quick shortcut to 3G / 4G / 5G network mode and SIM settings",
                OriginOsTweaksEngine.MENU_MOBILE_NETWORK_3G_4G, dialog);
        box.addView(createThinDivider(a));
        addMenuItem(a, box, "4G / 5G Network Mode (RadioInfo)",
                "Force LTE Only, NR Only, VoLTE, and modem stats",
                OriginOsTweaksEngine.MENU_RADIO_5G, dialog);
        box.addView(createThinDivider(a));
        addMenuItem(a, box,
                isColorOs ? "OPPO Engineering Menu (*#899#)" : "Vivo Engineering Menu (CIT)",
                "Factory tests for display, cameras, sensors, and audio",
                OriginOsTweaksEngine.MENU_VIVO_ENGINEER, dialog);
        box.addView(createThinDivider(a));
        addMenuItem(a, box, "Background power manager " + oem,
                "Autostart, background mode, and power saving limits",
                OriginOsTweaksEngine.MENU_VIVO_BG_POWER, dialog);
        box.addView(createThinDivider(a));
        addMenuItem(a, box, "Android Developer Options",
                "Wireless debugging (Wi-Fi ADB), USB debugging, and refresh rate",
                OriginOsTweaksEngine.MENU_DEV_OPTIONS, dialog);
        box.addView(createThinDivider(a));
        addMenuItem(a, box, "Default apps",
                "Assistant, browser, dialer, and link handlers",
                OriginOsTweaksEngine.MENU_DEFAULT_APPS, dialog);
        if (!isColorOs) {
            box.addView(createThinDivider(a));
            addCustomMenuItem(a, box, "Vivo offline AI models",
                    "Pause interception for 2 minutes to download offline models",
                    dialog, new Runnable() {
                        @Override
                        public void run() {
                            VivoNativeAiHelper.openVivoOfflineModelsScreen(a);
                        }
                    });
            box.addView(createThinDivider(a));
            addCustomMenuItem(a, box, "Vivo eraser (native NPU, no VPN)",
                    "Open Vivo Gallery to use the offline AI eraser",
                    dialog, new Runnable() {
                        @Override
                        public void run() {
                            VivoNativeAiHelper.launchVivoNativeEraser(a, null);
                        }
                    });
            box.addView(createThinDivider(a));
            addCustomMenuItem(a, box, "BlueLM · Power Button (X300 Pro / X500 Pro Max)",
                    "Auto-enable \"Using the power button\" for phones with a left action key",
                    dialog, new Runnable() {
                        @Override
                        public void run() {
                            BlueLmPowerWakeupEngine.startAutoEnable(a, null);
                        }
                    });
        }
        card.addView(box);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);
        TextView btnClose = createPillBtn(a, "Close", true);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    private static void addMenuItem(final Activity a, LinearLayout parent, String title, String sub,
                                    final int menuId, final Dialog dialog) {
        addCustomMenuItem(a, parent, title, sub, dialog, new Runnable() {
            @Override
            public void run() {
                OriginOsTweaksEngine.launchHiddenMenu(a, menuId);
            }
        });
    }

    private static void addCustomMenuItem(final Activity a, LinearLayout parent, String title, String sub,
                                          final Dialog dialog, final Runnable action) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 13), dp(a, 11), dp(a, 13), dp(a, 11));
        row.setClickable(true);
        EliteUiComponents.attachPressPhysics(row, 0.98f);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                dialog.dismiss();
                if (action != null) action.run();
            }
        });

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvT = new TextView(a);
        tvT.setText(title);
        tvT.setTextSize(13.2f);
        tvT.setTypeface(AppTypography.semiBold());
        tvT.setTextColor(EliteUiComponents.COL_INK);
        col.addView(tvT);

        TextView tvS = new TextView(a);
        tvS.setText(sub);
        tvS.setTextSize(11f);
        tvS.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvS.setPadding(0, dp(a, 2), 0, 0);
        col.addView(tvS);
        row.addView(col);

        TextView ch = new TextView(a);
        ch.setText("›");
        ch.setTextSize(20f);
        ch.setTextColor(EliteUiComponents.COL_GOLD);
        ch.setPadding(dp(a, 8), 0, 0, 0);
        row.addView(ch);
        parent.addView(row);
    }

    // ==================== 4. DISPLAY, 120HZ, DPI & TIMEOUT TUNER ====================

    public static void showDisplayTunerDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        String oem = RomProfile.getOsShortLabel(a);
        LinearLayout card = createModalCard(
                a,
                "Screen and animations", null
        );

        // 1) Animation speed
        TextView lblAnim = new TextView(a);
        lblAnim.setText("Animation speed");
        AppTypography.applyBody(lblAnim);
        lblAnim.setPadding(0, dp(a, 14), 0, 0);
        card.addView(lblAnim);

        EliteUiComponents.SegmentedChoiceView animBar = new EliteUiComponents.SegmentedChoiceView(
                a,
                new String[]{"0,5×", "0,75×", "1×"},
                OriginOsTweaksEngine.getCurrentAnimationPreset(a)
        );
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 36));
        barLp.setMargins(0, dp(a, 6), 0, dp(a, 12));
        animBar.setOnChoiceSelectedListener(new EliteUiComponents.SegmentedChoiceView.OnChoiceSelectedListener() {
            @Override
            public void onChoiceSelected(int index) {
                GeminiPowerService.performHaptic(a);
                if (!OriginOsTweaksEngine.applyAnimationPreset(a, index)) {
                    L10n.makeToast(a, "WRITE_SECURE_SETTINGS or Shizuku required", Toast.LENGTH_LONG).show();
                }
            }
        });
        card.addView(animBar, barLp);

        // 2) 120Hz & Stay Awake switches inside well
        LinearLayout swBox = createWellBox(a);
        swBox.addView(createSwitchItem(
                a,
                "Prefer 120 Hz",
                "In all apps",
                OriginOsTweaksEngine.isForced120HzEnabled(a),
                new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GeminiPowerService.performHaptic(a);
                        if (!OriginOsTweaksEngine.setForced120Hz(a, checked)) {
                            L10n.makeToast(a, "Allow \"Modify system settings\" or start Shizuku", Toast.LENGTH_LONG).show();
                        }
                    }
                }
        ));
        swBox.addView(createThinDivider(a));
        swBox.addView(createSwitchItem(
                a,
                "Keep screen on",
                "While charging",
                OriginOsTweaksEngine.isStayAwakeEnabled(a),
                new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GeminiPowerService.performHaptic(a);
                        if (!OriginOsTweaksEngine.setStayAwake(a, checked)) {
                            L10n.makeToast(a, "WRITE_SECURE_SETTINGS or Shizuku required", Toast.LENGTH_LONG).show();
                        }
                    }
                }
        ));
        swBox.addView(createThinDivider(a));
        swBox.addView(createSwitchItem(
                a,
                "Status bar clock seconds",
                "HH:MM:SS format in the status bar (clock_seconds)",
                OriginOsTweaksEngine.isClockSecondsEnabled(a),
                new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GeminiPowerService.performHaptic(a);
                        if (!OriginOsTweaksEngine.setClockSecondsEnabled(a, checked)) {
                            L10n.makeToast(a, "WRITE_SECURE_SETTINGS or Shizuku required", Toast.LENGTH_LONG).show();
                        }
                    }
                }
        ));
        swBox.addView(createThinDivider(a));
        swBox.addView(createSwitchItem(
                a,
                "Disable ad personalization",
                "In system services of " + oem,
                OriginOsTweaksEngine.isSystemPrivacyHardened(a),
                new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
                    @Override
                    public void onToggle(boolean checked) {
                        GeminiPowerService.performHaptic(a);
                        if (!OriginOsTweaksEngine.applySystemPrivacyHardening(a, checked)) {
                            L10n.makeToast(a, "WRITE_SECURE_SETTINGS or Shizuku required", Toast.LENGTH_LONG).show();
                        }
                    }
                }
        ));
        card.addView(swBox);

        // 3) Screen timeout selector
        TextView lblTo = new TextView(a);
        lblTo.setText("Screen timeout");
        AppTypography.applyBody(lblTo);
        lblTo.setPadding(0, dp(a, 14), 0, 0);
        card.addView(lblTo);

        final int[] timeoutVals = new int[]{30000, 60000, 120000, 300000, 1800000};
        int curTo = OriginOsTweaksEngine.getScreenTimeoutMs(a);
        int curToIdx = 1;
        for (int i = 0; i < timeoutVals.length; i++) {
            if (Math.abs(curTo - timeoutVals[i]) <= 15000) {
                curToIdx = i;
                break;
            }
        }
        EliteUiComponents.SegmentedChoiceView toBar = new EliteUiComponents.SegmentedChoiceView(
                a,
                new String[]{"30 s", "1 min", "2 min", "5 min", "30 min"},
                curToIdx
        );
        LinearLayout.LayoutParams toLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 36));
        toLp.setMargins(0, dp(a, 6), 0, dp(a, 12));
        toBar.setOnChoiceSelectedListener(new EliteUiComponents.SegmentedChoiceView.OnChoiceSelectedListener() {
            @Override
            public void onChoiceSelected(int index) {
                GeminiPowerService.performHaptic(a);
                if (!OriginOsTweaksEngine.setScreenTimeoutMs(a, timeoutVals[index])) {
                    L10n.makeToast(a, "Allow \"Modify system settings\" or Shizuku", Toast.LENGTH_LONG).show();
                }
            }
        });
        card.addView(toBar, toLp);

        // 4) DPI Scaler (via Shizuku wm density)
        final int curDpi = a.getResources().getDisplayMetrics().densityDpi;
        DetailSection scale = new DetailSection(a, "Interface scale",
                curDpi + " DPI", EliteUiComponents.COL_SECONDARY, false);

        final TextView tvDpiStatus = new TextView(a);
        tvDpiStatus.setText("Requires Shizuku. Lower values shrink UI elements. Reset restores default scale.");
        tvDpiStatus.setTextSize(11f);
        tvDpiStatus.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvDpiStatus.setPadding(0, 0, 0, dp(a, 8));
        scale.addDetail(tvDpiStatus);

        LinearLayout dpiRow = new LinearLayout(a);
        dpiRow.setOrientation(LinearLayout.HORIZONTAL);
        int compactDpi = Math.max(320, Math.round(curDpi * 0.90f));
        int ultraDpi = Math.max(300, Math.round(curDpi * 0.82f));

        addDpiChip(a, dpiRow, "Reset", 0, tvDpiStatus, 0);
        addDpiChip(a, dpiRow, compactDpi + " DPI", compactDpi, tvDpiStatus, dp(a, 6));
        addDpiChip(a, dpiRow, ultraDpi + " DPI", ultraDpi, tvDpiStatus, dp(a, 6));
        scale.addDetail(dpiRow);
        card.addView(scale);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);
        TextView btnClose = createPillBtn(a, "Done", true);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    private static void addDpiChip(final Activity a, LinearLayout row, String label,
                                   final int targetDpi, final TextView tvStatus, int leftMargin) {
        TextView chip = createPillBtn(a, label, false);
        chip.setTextSize(11f);
        chip.setPadding(dp(a, 8), dp(a, 9), dp(a, 8), dp(a, 9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(leftMargin, 0, 0, 0);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                OriginOsTweaksEngine.applyDpiPreset(targetDpi, new OriginOsTweaksEngine.OpCallback() {
                    @Override
                    public void onProgress(String msg) {
                    }

                    @Override
                    public void onComplete(boolean ok, String summary) {
                        tvStatus.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                        tvStatus.setText(summary);
                    }
                });
            }
        });
        row.addView(chip);
    }

    private static LinearLayout createSwitchItem(final Activity a, String title, String sub,
                                                 boolean initial,
                                                 final EliteUiComponents.PrecisionSwitchView.OnToggleListener listener) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));

        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMargins(0, 0, dp(a, 10), 0);
        col.setLayoutParams(cLp);

        TextView tvT = new TextView(a);
        tvT.setText(title);
        tvT.setTextSize(12.8f);
        tvT.setTypeface(AppTypography.semiBold());
        tvT.setTextColor(EliteUiComponents.COL_INK);
        col.addView(tvT);

        TextView tvS = new TextView(a);
        tvS.setText(sub);
        tvS.setTextSize(10.8f);
        tvS.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvS.setPadding(0, dp(a, 2), 0, 0);
        col.addView(tvS);
        row.addView(col);

        final EliteUiComponents.PrecisionSwitchView sw = new EliteUiComponents.PrecisionSwitchView(a, initial);
        sw.setOnToggleListener(listener);
        row.addView(sw);
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !sw.isChecked();
                sw.setChecked(next, true);
                if (listener != null) listener.onToggle(next);
            }
        });
        return row;
    }

    // ==================== 5. FULLSCREEN AMOLED DISPLAY TESTER ====================

    public static void showAmoledTesterDialog(final Activity a) {
        final Dialog dialog = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final int[] step = new int[]{0};
        final String[] names = new String[]{
                "1/7 · OLED Black (#000000)",
                "2/7 · 5% Gray (#0D0D0D — OLED green tint test)",
                "3/7 · Pure White (#FFFFFF — burn-in & dead pixels)",
                "4/7 · Red subpixel (#FF0000)",
                "5/7 · Green subpixel (#00FF00)",
                "6/7 · Blue subpixel (#0000FF)",
                "7/7 · 10-bit Gray Gradient (banding check)"
        };
        final int[] colors = new int[]{
                0xFF000000, 0xFF0D0D0D, 0xFFFFFFFF, 0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFF000000
        };

        FrameLayout root = new FrameLayout(a);
        final View canvasView = new View(a) {
            private final Paint p = new Paint();

            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                int idx = step[0];
                if (idx == 6) {
                    p.setShader(new LinearGradient(0f, 0f, 0f, getHeight(),
                            0xFF000000, 0xFFFFFFFF, Shader.TileMode.CLAMP));
                    canvas.drawRect(0f, 0f, getWidth(), getHeight(), p);
                } else {
                    p.setShader(null);
                    canvas.drawColor(colors[idx]);
                }
            }
        };
        root.addView(canvasView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        final TextView hintPill = new TextView(a);
        hintPill.setText(names[0] + "\nTap — next color · Hold — exit");
        hintPill.setTextSize(12f);
        hintPill.setGravity(Gravity.CENTER);
        hintPill.setTextColor(0xFFFFFFFF);
        hintPill.setPadding(dp(a, 16), dp(a, 10), dp(a, 16), dp(a, 10));
        hintPill.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 16f, 0xCC06080E, 0xDC040508, 0x44FFFFFF, 0x18FFFFFF, 0x0AFFFFFF
        ));
        FrameLayout.LayoutParams hLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        hLp.setMargins(dp(a, 16), 0, dp(a, 16), dp(a, 42));
        root.addView(hintPill, hLp);

        final Handler hideHandler = new Handler(Looper.getMainLooper());
        final Runnable hideHint = new Runnable() {
            @Override
            public void run() {
                hintPill.animate().alpha(0f).setDuration(350L).start();
            }
        };

        canvasView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                step[0] = (step[0] + 1) % names.length;
                canvasView.invalidate();
                hintPill.animate().cancel();
                hintPill.setAlpha(1f);
                hintPill.setText(names[step[0]] + "\nTap — next · Hold — exit");
                hideHandler.removeCallbacks(hideHint);
                hideHandler.postDelayed(hideHint, 1800L);
            }
        });
        canvasView.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                GeminiPowerService.performHaptic(a);
                dialog.dismiss();
                return true;
            }
        });

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                hideHandler.removeCallbacks(hideHint);
            }
        });

        dialog.setContentView(root);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                WindowManager.LayoutParams wlp = w.getAttributes();
                wlp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                w.setAttributes(wlp);
            }
        }
        L10n.show(dialog);
        if (w != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController ctrl = w.getInsetsController();
            if (ctrl != null) {
                ctrl.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
        hideHandler.postDelayed(hideHint, 2400L);
    }

    // ==================== 6. TURBO CACHE TRIM, ART DEXOPT & PRIVACY ====================

    public static void showTurboCleanupDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Cleanup & optimization",
                "Shizuku is required to trim cache and optimize apps."
        );

        final TextView tvLog = new TextView(a);
        tvLog.setText("Choose action");
        tvLog.setTextSize(11.6f);
        tvLog.setLineSpacing(dp(a, 2), 1f);
        tvLog.setTextColor(EliteUiComponents.COL_PLATINUM);
        tvLog.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        tvLog.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 12f, EliteUiComponents.COL_WELL, 0xD40A0D16,
                0x28FFFFFF, 0x10FFFFFF, 0x06FFFFFF
        ));
        card.addView(tvLog);

        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setPadding(0, dp(a, 12), 0, 0);

        final TextView btnTrim = createPillBtn(a, "Clear all apps cache (Trim Caches)", true);
        final TextView btnDex = createPillBtn(a, "Optimize apps (ART bg-dexopt-job)", false);
        final TextView btnRestartGsa = createPillBtn(a, "Restart Google + Circle to Search (fix glitches)", false);
        final TextView btnClip = createPillBtn(a, "Clear clipboard (passwords / codes)", false);

        LinearLayout.LayoutParams mTop = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        mTop.setMargins(0, dp(a, 8), 0, 0);

        btnTrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                btnTrim.setEnabled(false);
                btnDex.setEnabled(false);
                btnRestartGsa.setEnabled(false);
                OriginOsTweaksEngine.runSystemOptimization(OriginOsTweaksEngine.OPT_TRIM_CACHE, new OriginOsTweaksEngine.OpCallback() {
                    @Override
                    public void onProgress(String msg) {
                        tvLog.setTextColor(EliteUiComponents.COL_GOLD);
                        tvLog.setText(msg);
                    }

                    @Override
                    public void onComplete(boolean ok, String summary) {
                        btnTrim.setEnabled(true);
                        btnDex.setEnabled(true);
                        btnRestartGsa.setEnabled(true);
                        tvLog.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                        tvLog.setText(summary);
                    }
                });
            }
        });

        btnDex.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                btnTrim.setEnabled(false);
                btnDex.setEnabled(false);
                btnRestartGsa.setEnabled(false);
                OriginOsTweaksEngine.runSystemOptimization(OriginOsTweaksEngine.OPT_DEXOPT, new OriginOsTweaksEngine.OpCallback() {
                    @Override
                    public void onProgress(String msg) {
                        tvLog.setTextColor(EliteUiComponents.COL_GOLD);
                        tvLog.setText(msg);
                    }

                    @Override
                    public void onComplete(boolean ok, String summary) {
                        btnTrim.setEnabled(true);
                        btnDex.setEnabled(true);
                        btnRestartGsa.setEnabled(true);
                        tvLog.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                        tvLog.setText(summary);
                    }
                });
            }
        });

        btnRestartGsa.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                btnTrim.setEnabled(false);
                btnDex.setEnabled(false);
                btnRestartGsa.setEnabled(false);
                OriginOsTweaksEngine.runSystemOptimization(OriginOsTweaksEngine.OPT_RESTART_GOOGLE_CTS, new OriginOsTweaksEngine.OpCallback() {
                    @Override
                    public void onProgress(String msg) {
                        tvLog.setTextColor(EliteUiComponents.COL_GOLD);
                        tvLog.setText(msg);
                    }

                    @Override
                    public void onComplete(boolean ok, String summary) {
                        btnTrim.setEnabled(true);
                        btnDex.setEnabled(true);
                        btnRestartGsa.setEnabled(true);
                        tvLog.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                        tvLog.setText(summary);
                    }
                });
            }
        });

        btnClip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                boolean ok = OriginOsTweaksEngine.clearClipboard(a);
                tvLog.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                tvLog.setText(ok ? "Clipboard completely cleared." : "Failed to clear clipboard.");
            }
        });

        actions.addView(btnTrim, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        actions.addView(btnDex, mTop);
        actions.addView(btnRestartGsa, mTop);
        actions.addView(btnClip, mTop);
        card.addView(actions);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);
        TextView btnClose = createPillBtn(a, "Close", false);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    // ==================== 7. X-AXIS HAPTICS STUDIO ====================

    public static void showHapticsStudioDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Test vibration",
                "Tap an option to feel the haptic response."
        );

        String[] names = new String[]{
                "Clock tick", "Crisp click",
                "Heavy thud", "Double click",
                "Camera shutter", "Heartbeat"
        };
        int[] ids = new int[]{
                OriginOsTweaksEngine.HAPTIC_TICK, OriginOsTweaksEngine.HAPTIC_CLICK,
                OriginOsTweaksEngine.HAPTIC_HEAVY, OriginOsTweaksEngine.HAPTIC_DOUBLE,
                OriginOsTweaksEngine.HAPTIC_SHUTTER, OriginOsTweaksEngine.HAPTIC_HEARTBEAT
        };

        for (int rowIdx = 0; rowIdx < 3; rowIdx++) {
            LinearLayout r = new LinearLayout(a);
            r.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            if (rowIdx > 0) rLp.setMargins(0, dp(a, 8), 0, 0);
            r.setLayoutParams(rLp);

            for (int colIdx = 0; colIdx < 2; colIdx++) {
                final int idx = rowIdx * 2 + colIdx;
                final int pat = ids[idx];
                TextView btn = createPillBtn(a, names[idx], false);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (colIdx == 1) bLp.setMargins(dp(a, 8), 0, 0, 0);
                btn.setLayoutParams(bLp);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        OriginOsTweaksEngine.playHapticPattern(a, pat);
                    }
                });
                r.addView(btn);
            }
            card.addView(r);
        }

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);
        TextView btnClose = createPillBtn(a, "Close", true);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    // ==================== 8. PUSH & PERMISSIONS UNLOCKER ====================

    public static void showPushBoosterDialog(final Activity a) {
        if (a == null || a.isFinishing() || a.isDestroyed()) return;
        try {
            a.startActivity(new Intent(a, PushPermissionsActivity.class));
        } catch (Throwable ignored) {}
    }

    // ==================== 9. A-GPS PRECISION MODULE (BASIC + ADVANCED SUPL/NTP) ====================

    public static void showAgpsDialog(final Activity a, final Runnable onRequestLocationPerm) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Satellites & GPS",
                "Check signal and refresh A-GPS data."
        );

        // --- TIER 1: BASIC MODE (NO SHIZUKU, NO ROOT) ---

        LinearLayout gnssBox = createWellBox(a);
        final TextView tvSats = new TextView(a);
        tvSats.setText("Waiting for GPS...");
        final TextView tvConst = new TextView(a);
        tvConst.setText("GPS 0 · GLON 0 · GAL 0 · BDS 0");
        final TextView tvSignal = new TextView(a);
        tvSignal.setText("— dB-Hz");
        final TextView tvAcc = new TextView(a);
        tvAcc.setText("Waiting for fix");

        gnssBox.addView(createMetricRow(a, "Satellites (in fix / visible)", tvSats));
        gnssBox.addView(createThinDivider(a));
        gnssBox.addView(createMetricRow(a, "Groups", tvConst));
        gnssBox.addView(createThinDivider(a));
        gnssBox.addView(createMetricRow(a, "Avg CN0 signal", tvSignal));
        gnssBox.addView(createThinDivider(a));
        gnssBox.addView(createMetricRow(a, "Fix accuracy", tvAcc));
        card.addView(gnssBox);

        final boolean hasLocPerm = AgpsManager.hasFineLocationPermission(a);
        final AgpsManager.GnssMonitorSession gnssSession = new AgpsManager.GnssMonitorSession(a, new AgpsManager.GnssUpdateListener() {
            @Override
            public void onGnssUpdated(AgpsManager.GnssLiveStats s) {
                if (!dialog.isShowing() || a.isFinishing() || a.isDestroyed()) return;
                if (!s.providerEnabled) {
                    tvSats.setText("GPS is off");
                    tvSats.setTextColor(EliteUiComponents.COL_LED_AMBER);
                    tvAcc.setText("Enable Location in quick settings");
                    tvAcc.setTextColor(EliteUiComponents.COL_LED_AMBER);
                    return;
                }
                tvSats.setText(s.usedSatellites + " / " + s.totalSatellites);
                tvSats.setTextColor(s.usedSatellites >= 4 ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_GOLD);
                tvConst.setText(String.format(Locale.US, "GPS %d · GLON %d · GAL %d · BDS %d",
                        s.gpsTotal, s.glonassTotal, s.galileoTotal, s.beidouTotal));
                tvConst.setTextColor(EliteUiComponents.COL_PLATINUM);
                tvSignal.setText(s.avgCn0DbHz > 0f ? String.format(Locale.US, "%.1f dB-Hz", s.avgCn0DbHz) : "—");
                tvSignal.setTextColor(s.avgCn0DbHz >= 28f ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_GOLD);
                if (s.hasFix) {
                    tvAcc.setText(String.format(Locale.US, "±%.1f m (Fix!)", s.accuracyMeters));
                    tvAcc.setTextColor(EliteUiComponents.COL_LED_GREEN);
                } else {
                    tvAcc.setText("Searching for satellites...");
                    tvAcc.setTextColor(EliteUiComponents.COL_SECONDARY);
                }
            }
        });

        final TextView tvBasicLog = new TextView(a);
        tvBasicLog.setTextSize(11.3f);
        tvBasicLog.setLineSpacing(dp(a, 2), 1f);
        tvBasicLog.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvBasicLog.setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8));
        tvBasicLog.setVisibility(View.GONE);
        LinearLayout.LayoutParams blLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        blLp.setMargins(0, dp(a, 8), 0, 0);
        tvBasicLog.setLayoutParams(blLp);
        tvBasicLog.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 12f, EliteUiComponents.COL_WELL, 0xD40A0D16,
                0x24FFFFFF, 0x10FFFFFF, 0x06FFFFFF
        ));

        if (!hasLocPerm) {
            tvSats.setText("Permission required");
            tvSats.setTextColor(EliteUiComponents.COL_LED_AMBER);
            tvAcc.setText("ACCESS_FINE_LOCATION");

            TextView btnPerm = createPillBtn(a, "Allow location for monitor & XTRA", true);
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            pLp.setMargins(0, dp(a, 10), 0, 0);
            btnPerm.setLayoutParams(pLp);
            btnPerm.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GeminiPowerService.performHaptic(a);
                    dialog.dismiss();
                    if (onRequestLocationPerm != null) {
                        onRequestLocationPerm.run();
                    }
                }
            });
            card.addView(btnPerm);
        } else {
            final boolean[] clearOld = new boolean[]{true};
            LinearLayout clearBox = createWellBox(a);
            LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cbLp.setMargins(0, dp(a, 8), 0, 0);
            clearBox.setLayoutParams(cbLp);
            clearBox.addView(createSwitchItem(
                    a,
                "Clear old data",
                "Clear A-GPS data before update",
                    true,
                    new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
                        @Override
                        public void onToggle(boolean checked) {
                            clearOld[0] = checked;
                        }
                    }
            ));
            card.addView(clearBox);

            TextView btnRefreshBasic = createPillBtn(a, "Refresh almanacs & A-GPS (XTRA + time)", true);
            LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rbLp.setMargins(0, dp(a, 9), 0, 0);
            btnRefreshBasic.setLayoutParams(rbLp);
            btnRefreshBasic.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GeminiPowerService.performHaptic(a);
                    AgpsManager.BasicRefreshResult r = AgpsManager.refreshAgpsBasic(a, clearOld[0]);
                    tvBasicLog.setVisibility(View.VISIBLE);
                    tvBasicLog.setTextColor((r.timeInjected || r.xtraInjected)
                            ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                    tvBasicLog.setText(r.message);
                }
            });
            card.addView(btnRefreshBasic);
            card.addView(tvBasicLog);
        }

        // --- TIER 2: ADVANCED SUPL / NTP (SHIZUKU OR ADB, ALWAYS VISIBLE!) ---
        final AgpsManager.AgpsSystemConfig sysCfg = AgpsManager.readSystemConfig(a);

        DetailSection advanced = new DetailSection(a, "SUPL & NTP servers",
                sysCfg.canWriteAdvanced ? "Available" : "Shizuku / ADB",
                EliteUiComponents.COL_SECONDARY, false);

        LinearLayout curCfgBox = createWellBox(a);
        final TextView tvCurSupl = new TextView(a);
        tvCurSupl.setText(sysCfg.suplHost + ":" + sysCfg.suplPort);
        final TextView tvCurNtp = new TextView(a);
        tvCurNtp.setText(sysCfg.ntpServer);
        final TextView tvCurAgps = new TextView(a);
        tvCurAgps.setText(sysCfg.assistedGpsEnabled ? "On (1)" : "Off (0)");
        curCfgBox.addView(createMetricRow(a, "A-GPS (assisted_gps_enabled)", tvCurAgps));
        curCfgBox.addView(createThinDivider(a));
        curCfgBox.addView(createMetricRow(a, "SUPL server", tvCurSupl));
        curCfgBox.addView(createThinDivider(a));
        curCfgBox.addView(createMetricRow(a, "NTP time server", tvCurNtp));
        advanced.addDetail(curCfgBox);

        final TextView tvAdvLog = new TextView(a);
        tvAdvLog.setTextSize(11.3f);
        tvAdvLog.setLineSpacing(dp(a, 2), 1f);
        tvAdvLog.setTextColor(sysCfg.canWriteAdvanced ? EliteUiComponents.COL_SECONDARY : EliteUiComponents.COL_LED_AMBER);
        tvAdvLog.setText(sysCfg.canWriteAdvanced
                ? ("Permission source: " + sysCfg.privilegeSource + ". TCP reachability of the host is checked before saving.")
                : "Shizuku or ADB (WRITE_SECURE_SETTINGS) required. Basic XTRA refresh and satellite monitor above work without them.");
        tvAdvLog.setPadding(0, dp(a, 8), 0, dp(a, 8));
        advanced.addDetail(tvAdvLog);

        // Custom / Selected SUPL input + Preset quick-fill buttons
        final EditText etSupl = new EditText(a);
        etSupl.setHint("supl.vodafone.com:7275");
        etSupl.setHintTextColor(0xFF7D8699);
        etSupl.setText("supl.vodafone.com:7275");
        etSupl.setTextSize(12.5f);
        etSupl.setTextColor(EliteUiComponents.COL_INK);
        etSupl.setSingleLine(true);
        etSupl.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        etSupl.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        etSupl.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 12f, EliteUiComponents.COL_WELL, 0xD40A0D16,
                0x36FFFFFF, 0x14FFFFFF, 0x08FFFFFF
        ));
        advanced.addDetail(etSupl);

        // 3 SUPL Preset chips
        LinearLayout suplChipRow = new LinearLayout(a);
        suplChipRow.setOrientation(LinearLayout.HORIZONTAL);
        suplChipRow.setPadding(0, dp(a, 7), 0, dp(a, 8));
        String[] shortPresetLabels = new String[]{"Vodafone EU", "Google", "Sony Global"};
        for (int i = 0; i < AgpsManager.SUPL_PRESETS.length; i++) {
            final String hp = AgpsManager.SUPL_PRESETS[i][1] + ":" + AgpsManager.SUPL_PRESETS[i][2];
            TextView chip = createPillBtn(a, shortPresetLabels[i], false);
            chip.setTextSize(10.8f);
            chip.setPadding(dp(a, 6), dp(a, 7), dp(a, 6), dp(a, 7));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) cLp.setMargins(dp(a, 6), 0, 0, 0);
            chip.setLayoutParams(cLp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GeminiPowerService.performHaptic(a);
                    etSupl.setText(hp);
                }
            });
            suplChipRow.addView(chip);
        }
        advanced.addDetail(suplChipRow);

        // NTP selector
        final int[] selectedNtp = new int[]{0};
        EliteUiComponents.SegmentedChoiceView ntpBar = new EliteUiComponents.SegmentedChoiceView(
                a,
                new String[]{"NTP MSK-IX", "NTP Pool", "Google Time"},
                0
        );
        ntpBar.setOnChoiceSelectedListener(new EliteUiComponents.SegmentedChoiceView.OnChoiceSelectedListener() {
            @Override
            public void onChoiceSelected(int index) {
                selectedNtp[0] = index;
                GeminiPowerService.performHaptic(a);
            }
        });
        ntpBar.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 36)));
        advanced.addDetail(ntpBar);

        LinearLayout advBtns = new LinearLayout(a);
        advBtns.setOrientation(LinearLayout.HORIZONTAL);
        advBtns.setPadding(0, dp(a, 10), 0, 0);

        final TextView btnApplySupl = createPillBtn(a, "Check TCP & apply", sysCfg.canWriteAdvanced);
        final TextView btnResetSupl = createPillBtn(a, "Factory reset", false);
        LinearLayout.LayoutParams aLp1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f);
        LinearLayout.LayoutParams aLp2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        aLp2.setMargins(dp(a, 7), 0, 0, 0);
        btnApplySupl.setLayoutParams(aLp1);
        btnResetSupl.setLayoutParams(aLp2);
        btnApplySupl.setTextSize(11.3f);
        btnResetSupl.setTextSize(11.3f);

        btnApplySupl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                String raw = etSupl.getText() != null ? etSupl.getText().toString().trim() : "";
                String host = raw;
                int port = 7275;
                int colon = raw.lastIndexOf(':');
                if (colon > 0) {
                    host = raw.substring(0, colon).trim();
                    try {
                        port = Integer.parseInt(raw.substring(colon + 1).trim());
                    } catch (Throwable ignored) {
                        port = -1;
                    }
                }
                String ntp = AgpsManager.NTP_PRESETS[Math.max(0, Math.min(AgpsManager.NTP_PRESETS.length - 1, selectedNtp[0]))][1];
                btnApplySupl.setEnabled(false);
                btnResetSupl.setEnabled(false);
                AgpsManager.testAndApplySuplAsync(a, host, port, ntp, new AgpsManager.ApplyCallback() {
                    @Override
                    public void onProgress(String status) {
                        if (!dialog.isShowing()) return;
                        tvAdvLog.setTextColor(EliteUiComponents.COL_GOLD);
                        tvAdvLog.setText(status);
                    }

                    @Override
                    public void onComplete(boolean ok, String summary) {
                        if (!dialog.isShowing()) return;
                        btnApplySupl.setEnabled(true);
                        btnResetSupl.setEnabled(true);
                        tvAdvLog.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                        tvAdvLog.setText(summary);
                        AgpsManager.AgpsSystemConfig updated = AgpsManager.readSystemConfig(a);
                        tvCurSupl.setText(updated.suplHost + ":" + updated.suplPort);
                        tvCurNtp.setText(updated.ntpServer);
                        tvCurAgps.setText(updated.assistedGpsEnabled ? "On (1)" : "Off (0)");
                    }
                });
            }
        });

        btnResetSupl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                btnApplySupl.setEnabled(false);
                btnResetSupl.setEnabled(false);
                AgpsManager.resetAgpsToStockAsync(a, new AgpsManager.ApplyCallback() {
                    @Override
                    public void onProgress(String status) {
                        if (!dialog.isShowing()) return;
                        tvAdvLog.setTextColor(EliteUiComponents.COL_GOLD);
                        tvAdvLog.setText(status);
                    }

                    @Override
                    public void onComplete(boolean ok, String summary) {
                        if (!dialog.isShowing()) return;
                        btnApplySupl.setEnabled(true);
                        btnResetSupl.setEnabled(true);
                        tvAdvLog.setTextColor(ok ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
                        tvAdvLog.setText(summary);
                        AgpsManager.AgpsSystemConfig updated = AgpsManager.readSystemConfig(a);
                        tvCurSupl.setText(updated.suplHost + ":" + updated.suplPort);
                        tvCurNtp.setText(updated.ntpServer);
                    }
                });
            }
        });

        advBtns.addView(btnApplySupl);
        advBtns.addView(btnResetSupl);
        advanced.addDetail(advBtns);
        card.addView(advanced);

        LinearLayout foot = new LinearLayout(a);
        foot.setGravity(Gravity.END);
        foot.setPadding(0, dp(a, 14), 0, 0);
        TextView btnClose = createPillBtn(a, "Close", false);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        foot.addView(btnClose);
        card.addView(foot);

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                gnssSession.stop();
            }
        });

        finalizeDialog(dialog, wrapOuter(a, card));
        if (hasLocPerm) {
            gnssSession.start();
        }
    }

    // ==================== 10. AI CLOUD REGIONAL & ROUTING DIAGNOSTICS ====================

    public static void showAiCloudDiagnosticsDialog(final Activity a) {
        showAiCloudDiagnosticsDialog(a, null);
    }

    public static void showAiCloudDiagnosticsDialog(final Activity a, final Runnable onDnsChanged) {
        final Dialog dialog = createBaseDialog(a);
        final LinearLayout card = createModalCard(
                a,
                "Network diagnostics",
                "Checking connection to Google services"
        );

        final TextView tvVerdictTitle = new TextView(a);
        tvVerdictTitle.setText("Running diagnostics...");
        tvVerdictTitle.setTextSize(13.8f);
        tvVerdictTitle.setTypeface(AppTypography.semiBold());
        tvVerdictTitle.setTextColor(EliteUiComponents.COL_GOLD);

        final TextView tvVerdictBody = new TextView(a);
        tvVerdictBody.setText("Checking system DNS, TLS, and server responses...");
        tvVerdictBody.setTextSize(11.5f);
        tvVerdictBody.setLineSpacing(dp(a, 2), 1f);
        tvVerdictBody.setTextColor(EliteUiComponents.COL_PLATINUM);
        tvVerdictBody.setPadding(0, dp(a, 4), 0, 0);

        LinearLayout verdictBox = createWellBox(a);
        verdictBox.setPadding(dp(a, 13), dp(a, 11), dp(a, 13), dp(a, 11));
        verdictBox.addView(tvVerdictTitle);
        verdictBox.addView(tvVerdictBody);
        card.addView(verdictBox);
        DetailSection networkDetails = new DetailSection(a, "Check results");
        LinearLayout.LayoutParams networkLp = (LinearLayout.LayoutParams) networkDetails.getLayoutParams();
        networkLp.topMargin = dp(a, 12);

        final LinearLayout detailsBox = createWellBox(a);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        dLp.setMargins(0, dp(a, 10), 0, 0);
        detailsBox.setLayoutParams(dLp);
        networkDetails.addDetail(detailsBox);
        card.addView(networkDetails);

        LinearLayout dnsBtnBar = new LinearLayout(a);
        dnsBtnBar.setOrientation(LinearLayout.HORIZONTAL);
        dnsBtnBar.setPadding(0, dp(a, 12), 0, 0);

        final TextView btnDnsCustom = createPillBtn(a, "Custom DNS", false);
        final TextView btnDnsAuto = createPillBtn(a, "DNS → Auto", false);
        btnDnsCustom.setTextSize(11.5f);
        btnDnsAuto.setTextSize(11.5f);
        btnDnsCustom.setPadding(dp(a, 10), dp(a, 9), dp(a, 10), dp(a, 9));
        btnDnsAuto.setPadding(dp(a, 10), dp(a, 9), dp(a, 10), dp(a, 9));
        LinearLayout.LayoutParams dmLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams daLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        daLp.setMargins(dp(a, 8), 0, 0, 0);
        btnDnsCustom.setLayoutParams(dmLp);
        btnDnsAuto.setLayoutParams(daLp);
        dnsBtnBar.addView(btnDnsCustom);
        dnsBtnBar.addView(btnDnsAuto);
        card.addView(dnsBtnBar);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 8), 0, 0);

        final TextView btnRetry = createPillBtn(a, "Retry", false);
        TextView btnClose = createPillBtn(a, "Close", true);

        LinearLayout.LayoutParams m8b = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        m8b.setMargins(dp(a, 8), 0, 0, 0);
        btnClose.setLayoutParams(m8b);

        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnRetry);
        btnBar.addView(btnClose);
        card.addView(btnBar);

        final Runnable runDiag = new Runnable() {
            @Override
            public void run() {
                btnRetry.setEnabled(false);
                tvVerdictTitle.setText("Running network and AI cloud diagnostics...");
                tvVerdictTitle.setTextColor(EliteUiComponents.COL_GOLD);
                detailsBox.removeAllViews();

                AiCloudDiagnosticsEngine.runFullDiagnostics(a, new AiCloudDiagnosticsEngine.Callback() {
                    @Override
                    public void onProgress(String step) {
                        if (!dialog.isShowing()) return;
                        tvVerdictBody.setText(step);
                    }

                    @Override
                    public void onComplete(AiCloudDiagnosticsEngine.DiagnosticsReport r) {
                        if (!dialog.isShowing() || a.isFinishing() || a.isDestroyed()) return;
                        btnRetry.setEnabled(true);
                        tvVerdictTitle.setText(r.verdictTitle);
                        if (r.verdictTone == 0) tvVerdictTitle.setTextColor(EliteUiComponents.COL_LED_GREEN);
                        else if (r.verdictTone == 1) tvVerdictTitle.setTextColor(EliteUiComponents.COL_LED_AMBER);
                        else tvVerdictTitle.setTextColor(EliteUiComponents.COL_LED_RED);
                        tvVerdictBody.setText(r.verdictBody);

                        detailsBox.removeAllViews();
                        for (int i = 0; i < r.probes.size(); i++) {
                            if (i > 0) detailsBox.addView(createThinDivider(a));
                            AiCloudDiagnosticsEngine.EndpointProbe p = r.probes.get(i);
                            TextView val = new TextView(a);
                            val.setText(p.detail);
                            if ("ok".equals(p.errorKind)) val.setTextColor(EliteUiComponents.COL_LED_GREEN);
                            else if ("rate_limit".equals(p.errorKind) || "dns_fail".equals(p.errorKind)) val.setTextColor(EliteUiComponents.COL_LED_AMBER);
                            else val.setTextColor(EliteUiComponents.COL_LED_RED);
                            detailsBox.addView(createMetricRow(a, p.label, val));
                        }
                        detailsBox.addView(createThinDivider(a));
                        TextView tvDns = new TextView(a);
                        tvDns.setText(r.privateDnsMode + " · " + r.privateDnsHost);
                        tvDns.setTextColor(EliteUiComponents.COL_PLATINUM);
                        detailsBox.addView(createMetricRow(a, "Private DNS", tvDns));

                        detailsBox.addView(createThinDivider(a));
                        TextView tvNet = new TextView(a);
                        tvNet.setText(r.networkSummary + " · Proxy: " + r.systemProxy);
                        tvNet.setTextColor(EliteUiComponents.COL_SECONDARY);
                        detailsBox.addView(createMetricRow(a, "Connecting", tvNet));

                        detailsBox.addView(createThinDivider(a));
                        TextView tvTz = new TextView(a);
                        tvTz.setText(r.timezoneId + " · " + r.localeTag);
                        tvTz.setTextColor(EliteUiComponents.COL_SECONDARY);
                        detailsBox.addView(createMetricRow(a, "Zone / Locale", tvTz));

                        detailsBox.addView(createThinDivider(a));
                        TextView tvDnsCheck = new TextView(a);
                        tvDnsCheck.setText(r.dnsCheckSummary);
                        tvDnsCheck.setTextSize(11f);
                        tvDnsCheck.setTextColor(r.dnsIssueSuspected ? EliteUiComponents.COL_LED_AMBER : EliteUiComponents.COL_SECONDARY);
                        tvDnsCheck.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
                        detailsBox.addView(tvDnsCheck);

                        detailsBox.addView(createThinDivider(a));
                        TextView tvLocal = new TextView(a);
                        tvLocal.setText("Local audit: " + r.localAuditNote);
                        tvLocal.setTextSize(11f);
                        tvLocal.setTextColor(r.localAppConflict ? EliteUiComponents.COL_LED_AMBER : EliteUiComponents.COL_LED_GREEN);
                        tvLocal.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
                        detailsBox.addView(tvLocal);
                    }
                });
            }
        };

        btnDnsCustom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                showCustomDnsDialog(a, new Runnable() {
                    @Override
                    public void run() {
                        if (onDnsChanged != null) {
                            onDnsChanged.run();
                        }
                        if (dialog.isShowing() && !a.isFinishing() && !a.isDestroyed()) {
                            runDiag.run();
                        }
                    }
                });
            }
        });

        btnDnsAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                boolean ok = OriginOsTweaksEngine.applyPrivateDnsPreset(a, OriginOsTweaksEngine.DNS_AUTO);
                if (!ok) {
                    L10n.makeToast(a, "Shizuku or WRITE_SECURE_SETTINGS required", Toast.LENGTH_SHORT).show();
                    return;
                }
                L10n.makeToast(a, "Private DNS switched to \"Auto\" — re-checking...", Toast.LENGTH_SHORT).show();
                if (onDnsChanged != null) {
                    onDnsChanged.run();
                }
                tvVerdictTitle.setText("Switching DNS to \"Auto\"...");
                tvVerdictTitle.setTextColor(EliteUiComponents.COL_GOLD);
                tvVerdictBody.setText("Resetting Private DNS and re-checking route...");
                card.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (dialog.isShowing() && !a.isFinishing() && !a.isDestroyed()) {
                            if (onDnsChanged != null) {
                                onDnsChanged.run();
                            }
                            runDiag.run();
                        }
                    }
                }, 700L);
            }
        });

        btnRetry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                runDiag.run();
            }
        });

        finalizeDialog(dialog, wrapOuter(a, card));
        runDiag.run();
    }

    // ==================== 11. APP EXCLUSION BLACKLIST (OFFLINE AI / CAMERA AUTO-PAUSE) ====================

    public static void showAppBlacklistDialog(final Activity a, final Runnable onUpdated) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "App exclusions",
                "In selected apps Reroute will pause gestures, sensors, and the bottom bar."
        );

        final Set<String> selected = GeminiPowerService.getExcludedPackages(a);

        // Build unified list: known offline AI presets + all installed launcher apps
        final LinkedHashMap<String, String> allApps = new LinkedHashMap<String, String>();
        allApps.put("com.pocketpalai", "PocketPal AI (offline LLM)");
        allApps.put("ai.mlc.mlcchat", "MLC Chat (offline LLM)");
        allApps.put("com.termux", "Termux (Llama / CLI)");
        allApps.put("com.layla", "Layla AI (offline LLM)");
        allApps.put("com.chatterui", "ChatterUI (offline LLM)");
        allApps.put("com.danemadsen.maid", "Maid (offline LLM)");
        allApps.put("com.ollamachat", "Ollama Client");
        allApps.put("com.vivo.aiengine", "Vivo AI Engine (BlueLM)");
        allApps.put("com.vivo.bluelm", "Vivo BlueLM Offline");

        LinearLayout presetRow = new LinearLayout(a);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        presetRow.setPadding(0, 0, 0, dp(a, 8));
        final String[] aiPkgs = new String[]{"com.pocketpalai", "ai.mlc.mlcchat", "com.termux", "com.layla", "com.chatterui", "com.danemadsen.maid", "com.ollamachat"};
        final String[] gamePkgs = new String[]{"com.miHoYo.GenshinImpact", "com.kurogame.wutheringwaves.global", "com.tencent.ig", "com.pubg.krmobile", "com.activision.callofduty.shooter", "com.mobile.legends", "com.antutu.ABenchMark"};
        TextView chipAi = createPillBtn(a, "+ Local AI", false);
        chipAi.setTextSize(11f);
        chipAi.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        TextView chipGames = createPillBtn(a, "+ Games / Benchmarks", false);
        chipGames.setTextSize(11f);
        chipGames.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        LinearLayout.LayoutParams cgLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cgLp.setMargins(dp(a, 6), 0, 0, 0);
        chipGames.setLayoutParams(cgLp);
        presetRow.addView(chipAi);
        presetRow.addView(chipGames);
        card.addView(presetRow);

        try {
            PackageManager pm = a.getPackageManager();
            Intent mainIntent = new Intent(Intent.ACTION_MAIN);
            mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);
            if (resolved != null) {
                for (ResolveInfo ri : resolved) {
                    if (ri.activityInfo != null && ri.activityInfo.packageName != null) {
                        String pkg = ri.activityInfo.packageName;
                        if (a.getPackageName().equals(pkg)) continue;
                        if (!allApps.containsKey(pkg)) {
                            CharSequence lbl = ri.loadLabel(pm);
                            allApps.put(pkg, lbl != null ? lbl.toString() : pkg);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        // Also ensure any user-added custom packages appear
        for (String s : selected) {
            if (!allApps.containsKey(s)) {
                allApps.put(s, s);
            }
        }

        // Manual package add row
        LinearLayout addRow = new LinearLayout(a);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        addRow.setPadding(0, 0, 0, dp(a, 10));

        final EditText etPkg = new EditText(a);
        etPkg.setHint("Add package (e.g. com.example.llm)");
        etPkg.setHintTextColor(0xFF7D8699);
        etPkg.setTextSize(12f);
        etPkg.setTextColor(EliteUiComponents.COL_INK);
        etPkg.setSingleLine(true);
        etPkg.setPadding(dp(a, 11), dp(a, 8), dp(a, 11), dp(a, 8));
        etPkg.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 12f, EliteUiComponents.COL_WELL, 0xD40A0D16,
                0x30FFFFFF, 0x12FFFFFF, 0x06FFFFFF
        ));
        etPkg.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        addRow.addView(etPkg);

        TextView btnAdd = createPillBtn(a, "+", true);
        btnAdd.setPadding(dp(a, 14), dp(a, 8), dp(a, 14), dp(a, 8));
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        addLp.setMargins(dp(a, 7), 0, 0, 0);
        btnAdd.setLayoutParams(addLp);
        addRow.addView(btnAdd);
        card.addView(addRow);

        ScrollView listScroll = new ScrollView(a);
        listScroll.setVerticalScrollBarEnabled(false);
        LinearLayout.LayoutParams lsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 300)
        );
        listScroll.setLayoutParams(lsLp);

        final LinearLayout listBox = createWellBox(a);
        listScroll.addView(listBox);
        card.addView(listScroll);

        final Runnable[] renderListRef = new Runnable[1];
        renderListRef[0] = new Runnable() {
            @Override
            public void run() {
                listBox.removeAllViews();
                List<Map.Entry<String, String>> entries = new ArrayList<Map.Entry<String, String>>(allApps.entrySet());
                Collections.sort(entries, new Comparator<Map.Entry<String, String>>() {
                    @Override
                    public int compare(Map.Entry<String, String> o1, Map.Entry<String, String> o2) {
                        boolean s1 = selected.contains(o1.getKey());
                        boolean s2 = selected.contains(o2.getKey());
                        if (s1 != s2) return s1 ? -1 : 1;
                        return o1.getValue().compareToIgnoreCase(o2.getValue());
                    }
                });
                for (int i = 0; i < entries.size(); i++) {
                    if (i > 0) listBox.addView(createThinDivider(a));
                    final String pkg = entries.get(i).getKey();
                    String title = entries.get(i).getValue();
                    boolean isChecked = selected.contains(pkg);
                    listBox.addView(createSwitchItem(
                            a,
                            title,
                            pkg,
                            isChecked,
                            new EliteUiComponents.PrecisionSwitchView.OnToggleListener() {
                                @Override
                                public void onToggle(boolean checked) {
                                    GeminiPowerService.performHaptic(a);
                                    if (checked) selected.add(pkg);
                                    else selected.remove(pkg);
                                    GeminiPowerService.setExcludedPackages(a, selected);
                                    if (onUpdated != null) onUpdated.run();
                                }
                            }
                    ));
                }
            }
        };

        btnAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String p = etPkg.getText() != null ? etPkg.getText().toString().trim() : "";
                if (p.length() < 3 || !p.contains(".")) {
                    L10n.makeToast(a, "Enter a package name like com.app.name", Toast.LENGTH_SHORT).show();
                    return;
                }
                GeminiPowerService.performHaptic(a);
                allApps.put(p, p);
                selected.add(p);
                GeminiPowerService.setExcludedPackages(a, selected);
                etPkg.setText("");
                renderListRef[0].run();
                if (onUpdated != null) onUpdated.run();
            }
        });

        renderListRef[0].run();

        chipAi.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                int added = 0;
                for (int i = 0; i < aiPkgs.length; i++) {
                    if (allApps.containsKey(aiPkgs[i]) && selected.add(aiPkgs[i])) added++;
                }
                GeminiPowerService.setExcludedPackages(a, selected);
                renderListRef[0].run();
                if (onUpdated != null) onUpdated.run();
                L10n.makeToast(a, added > 0 ? ("AI apps added: " + added) : "Installed AI apps are already listed", Toast.LENGTH_SHORT).show();
            }
        });
        chipGames.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                int added = 0;
                for (int i = 0; i < gamePkgs.length; i++) {
                    if (allApps.containsKey(gamePkgs[i]) && selected.add(gamePkgs[i])) added++;
                }
                GeminiPowerService.setExcludedPackages(a, selected);
                renderListRef[0].run();
                if (onUpdated != null) onUpdated.run();
                L10n.makeToast(a, added > 0 ? ("Games/benchmarks added: " + added) : "Installed games are already listed", Toast.LENGTH_SHORT).show();
            }
        });

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);

        TextView btnDefaults = createPillBtn(a, "Default", false);
        btnDefaults.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                selected.clear();
                selected.addAll(GeminiPowerService.DEFAULT_EXCLUDED_PACKAGES);
                GeminiPowerService.setExcludedPackages(a, selected);
                renderListRef[0].run();
                if (onUpdated != null) onUpdated.run();
            }
        });
        btnBar.addView(btnDefaults);

        TextView btnClose = createPillBtn(a, "Done", true);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cLp.setMargins(dp(a, 8), 0, 0, 0);
        btnClose.setLayoutParams(cLp);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    /** Custom Private DNS (DoT hostname) editor dialog. */
    public static void showCustomDnsDialog(final Activity a, final Runnable onApplied) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Private DNS",
                "Enter a DNS-over-TLS hostname without https://, e.g. dns.quad9.net"
        );

        TextView tvCur = new TextView(a);
        tvCur.setText("Now: " + OriginOsTweaksEngine.getCurrentPrivateDnsLabel(a));
        tvCur.setTextSize(11.5f);
        tvCur.setTypeface(AppTypography.semiBold(a));
        tvCur.setTextColor(EliteUiComponents.COL_GOLD);
        tvCur.setPadding(0, 0, 0, dp(a, 10));
        card.addView(tvCur);

        final EditText etHost = new EditText(a);
        String existing = OriginOsTweaksEngine.getCustomPrivateDnsHost(a);
        etHost.setText(existing);
        etHost.setSelection(existing.length());
        etHost.setHint("E.g. dns.quad9.net");
        etHost.setHintTextColor(0xFF7D8699);
        etHost.setTextSize(13f);
        etHost.setTextColor(EliteUiComponents.COL_INK);
        etHost.setSingleLine(true);
        etHost.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        etHost.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        etHost.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 12f, EliteUiComponents.COL_WELL, 0xD40A0D16,
                0x3634D399, 0x16FFFFFF, 0x06FFFFFF
        ));
        card.addView(etHost);

        LinearLayout chipRow = new LinearLayout(a);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0, dp(a, 8), 0, 0);
        String[] quickHosts = new String[]{
                OriginOsTweaksEngine.HOST_CLOUDFLARE,
                OriginOsTweaksEngine.HOST_ADGUARD,
                OriginOsTweaksEngine.HOST_QUAD9
        };
        String[] quickLabels = new String[]{"Cloudflare", "AdGuard", "Quad9"};
        for (int i = 0; i < quickHosts.length; i++) {
            final String qh = quickHosts[i];
            TextView chip = new TextView(a);
            chip.setText(quickLabels[i]);
            chip.setTextSize(10.5f);
            chip.setTypeface(AppTypography.semiBold(a));
            chip.setTextColor(EliteUiComponents.COL_SECONDARY);
            chip.setPadding(dp(a, 9), dp(a, 5), dp(a, 9), dp(a, 5));
            chip.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                    density(a), 999f, EliteUiComponents.COL_WELL, EliteUiComponents.COL_WELL,
                    0x22FFFFFF, 0x12FFFFFF, 0x06FFFFFF
            ));
            LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            if (i > 0) chLp.setMargins(dp(a, 6), 0, 0, 0);
            chip.setLayoutParams(chLp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GeminiPowerService.performHaptic(a);
                    etHost.setText(qh);
                    etHost.setSelection(qh.length());
                }
            });
            chipRow.addView(chip);
        }
        card.addView(chipRow);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);

        TextView btnAuto = createPillBtn(a, "Reset (Auto)", false);
        btnAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                if (OriginOsTweaksEngine.applyPrivateDnsPreset(a, OriginOsTweaksEngine.DNS_AUTO)) {
                    L10n.makeToast(a, "Private DNS switched to Auto", Toast.LENGTH_SHORT).show();
                    if (onApplied != null) {
                        onApplied.run();
                        new Handler(Looper.getMainLooper()).postDelayed(onApplied, 500L);
                    }
                    dialog.dismiss();
                } else {
                    L10n.makeToast(a, "Shizuku or WRITE_SECURE_SETTINGS required", Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnBar.addView(btnAuto);

        TextView btnSave = createPillBtn(a, "Apply", true);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        sLp.setMargins(dp(a, 8), 0, 0, 0);
        btnSave.setLayoutParams(sLp);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                String raw = etHost.getText() != null ? etHost.getText().toString().trim() : "";
                if (raw.isEmpty() || !raw.contains(".")) {
                    L10n.makeToast(a, "Enter a valid DoT domain (with a dot)", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (OriginOsTweaksEngine.applyCustomPrivateDns(a, raw)) {
                    L10n.makeToast(a, "Private DNS applied: " + raw, Toast.LENGTH_SHORT).show();
                    if (onApplied != null) {
                        onApplied.run();
                        new Handler(Looper.getMainLooper()).postDelayed(onApplied, 500L);
                    }
                    dialog.dismiss();
                } else {
                    L10n.makeToast(a, "Shizuku or WRITE_SECURE_SETTINGS required", Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnBar.addView(btnSave);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    /** 1-tap privacy-safe Diagnostics Diagnostics Report + JSON Profile Export/Import modal. */
    public static void showBackupRestoreDialog(final Activity a, final Runnable onRestored) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Backup",
                "Copy settings in JSON format and save to a file. To restore, copy the file contents to clipboard."
        );

        DetailSection diagnostics = new DetailSection(a, "Support report");
        diagnostics.addText("The report includes device information. Review it before sharing.");
        final String report = SettingsBackupHelper.buildDiagnosticsReport(a);
        LinearLayout reportWell = createWellBox(a);
        ScrollView rScroll = new ScrollView(a);
        rScroll.setVerticalScrollBarEnabled(false);
        rScroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 165)
        ));
        final TextView tvReport = new TextView(a);
        tvReport.setText(report);
        AppTypography.applyMonoData(tvReport, 10.5f, false);
        tvReport.setTextColor(EliteUiComponents.COL_PLATINUM);
        tvReport.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        rScroll.addView(tvReport);
        reportWell.addView(rScroll);
        diagnostics.addDetail(reportWell);

        LinearLayout row1 = new LinearLayout(a);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, dp(a, 10), 0, dp(a, 6));

        TextView btnCopyRep = createPillBtn(a, "Copy", false);
        btnCopyRep.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnCopyRep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                boolean ok = SettingsBackupHelper.copyToClipboard(a, "Gemini Diagnostics", report);
                L10n.makeToast(a, ok ? "Report copied" : "Failed to copy", Toast.LENGTH_SHORT).show();
            }
        });
        row1.addView(btnCopyRep);

        TextView btnShareRep = createPillBtn(a, "Share", false);
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        shLp.setMargins(dp(a, 8), 0, 0, 0);
        btnShareRep.setLayoutParams(shLp);
        btnShareRep.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, report);
                a.startActivity(Intent.createChooser(share, "Send report"));
            }
        });
        row1.addView(btnShareRep);
        diagnostics.addDetail(row1);

        LinearLayout row2 = new LinearLayout(a);
        row2.setOrientation(LinearLayout.HORIZONTAL);

        row2.setPadding(0, dp(a, 4), 0, dp(a, 18));
        TextView btnExport = createPillBtn(a, "Copy", true);
        btnExport.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                try {
                    String json = SettingsBackupHelper.exportProfileJson(a);
                    if (SettingsBackupHelper.copyToClipboard(a, "Gemini Profile JSON", json)) {
                        L10n.makeToast(a, "Profile JSON copied to clipboard", Toast.LENGTH_SHORT).show();
                    } else {
                        L10n.makeToast(a, "Clipboard write error", Toast.LENGTH_SHORT).show();
                    }
                } catch (Throwable t) {
                    L10n.makeToast(a, "Export error: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
        row2.addView(btnExport);

        TextView btnImport = createPillBtn(a, "Restore", false);
        LinearLayout.LayoutParams imLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        imLp.setMargins(dp(a, 8), 0, 0, 0);
        btnImport.setLayoutParams(imLp);
        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                try {
                    String clip = SettingsBackupHelper.readFromClipboard(a);
                    String msg = SettingsBackupHelper.importProfileJson(a, clip);
                    L10n.makeToast(a, msg, Toast.LENGTH_SHORT).show();
                    if (onRestored != null) {
                        onRestored.run();
                    }
                } catch (Throwable t) {
                    L10n.makeToast(a, "Import: " + t.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        });
        row2.addView(btnImport);
        card.addView(row2);
        card.addView(diagnostics);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);

        TextView btnClose = createPillBtn(a, "Close", false);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    /** Instant Gemini Quick Prompt launcher with curated Russian templates + custom prompt box. */
    public static void showQuickPromptDialog(final Activity a) {
        final Dialog dialog = createBaseDialog(a);
        LinearLayout card = createModalCard(
                a,
                "Gemini Quick Prompt",
                "Text is copied to clipboard automatically and launches the Gemini voice/text overlay"
        );

        final EditText etPrompt = new EditText(a);
        etPrompt.setHint("Enter a question or pick a template below...");
        etPrompt.setHintTextColor(0xFF7D8699);
        etPrompt.setTextSize(13f);
        etPrompt.setTextColor(EliteUiComponents.COL_INK);
        etPrompt.setMinLines(2);
        etPrompt.setMaxLines(4);
        etPrompt.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
        etPrompt.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density(a), 14f, EliteUiComponents.COL_WELL, 0xD40A0D16,
                0x368AB4F8, 0x18FFFFFF, 0x06FFFFFF
        ));
        card.addView(etPrompt);

        LinearLayout chipsBox = createWellBox(a);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cbLp.setMargins(0, dp(a, 10), 0, 0);
        chipsBox.setLayoutParams(cbLp);

        final String[] presets = new String[]{
                "Translate this into natural English:",
                "Summarize the main points in 3 bullets:",
                "Write a polite and clear reply to this message:",
                "Proofread this text, fix errors, and improve style:",
                "Explain in simple terms without jargon:",
                "Find pros, cons, and hidden pitfalls:"
        };
        for (int i = 0; i < presets.length; i++) {
            if (i > 0) chipsBox.addView(createThinDivider(a));
            final String pText = presets[i];
            TextView item = new TextView(a);
            item.setText(pText);
            item.setTextSize(12f);
            item.setTextColor(EliteUiComponents.COL_PLATINUM);
            item.setPadding(dp(a, 12), dp(a, 9), dp(a, 12), dp(a, 9));
            item.setClickable(true);
            item.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GeminiPowerService.performHaptic(a);
                    etPrompt.setText(pText + " ");
                    etPrompt.setSelection(etPrompt.getText().length());
                }
            });
            chipsBox.addView(item);
        }
        card.addView(chipsBox);

        TextView btnPasteClip = createPillBtn(a, "+ Paste text from clipboard", false);
        LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        pcLp.setMargins(0, dp(a, 10), 0, 0);
        btnPasteClip.setLayoutParams(pcLp);
        btnPasteClip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                String clip = SettingsBackupHelper.readFromClipboard(a);
                if (clip.isEmpty()) {
                    L10n.makeToast(a, "Clipboard is empty", Toast.LENGTH_SHORT).show();
                    return;
                }
                String cur = etPrompt.getText() != null ? etPrompt.getText().toString() : "";
                String next = cur.trim().isEmpty() ? clip : (cur.trim() + "\n" + clip);
                etPrompt.setText(next);
                etPrompt.setSelection(etPrompt.getText().length());
            }
        });
        card.addView(btnPasteClip);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 12), 0, 0);

        TextView btnCancel = createPillBtn(a, "Cancel", false);
        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnCancel);

        TextView btnOverlay = createPillBtn(a, "Overlay", false);
        LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        oLp.setMargins(dp(a, 6), 0, 0, 0);
        btnOverlay.setLayoutParams(oLp);
        btnOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = etPrompt.getText() != null ? etPrompt.getText().toString().trim() : "";
                dialog.dismiss();
                GeminiPowerService.triggerGeminiCustomPrompt(a, txt, false);
            }
        });
        btnBar.addView(btnOverlay);

        TextView btnSend = createPillBtn(a, "To Gemini chat", true);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        sLp.setMargins(dp(a, 6), 0, 0, 0);
        btnSend.setLayoutParams(sLp);
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = etPrompt.getText() != null ? etPrompt.getText().toString().trim() : "";
                dialog.dismiss();
                GeminiPowerService.triggerGeminiCustomPrompt(a, txt, true);
            }
        });
        btnBar.addView(btnSend);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }

    /** Interactive 0-100% System Readiness Audit dialog across OriginOS / ColorOS permissions. */
    public static void showReadinessSheetDialog(final Activity a, final Runnable onOpenGuide, final Runnable onOpenSystem) {
        final Dialog dialog = createBaseDialog(a);
        OriginOsTweaksEngine.ReadinessAudit audit = OriginOsTweaksEngine.evaluateReadiness(a);

        LinearLayout card = createModalCard(
                a,
                "Operation check",
                "Passed " + audit.passedCount + " of " + audit.items.size()
                        + ". After setup, Shizuku is only needed for specific tools."
        );

        LinearLayout listWell = createWellBox(a);
        TextView hold = new TextView(a);
        hold.setText(InfoModalsHelper.shortActionName(GeminiPowerService.getPrefInt(a,
                GeminiPowerService.PREF_POWER_HOLD_ACTION, GeminiPowerService.ACTION_GEMINI)));
        listWell.addView(createMetricRow(a, "Power hold", hold));
        hold.setTypeface(AppTypography.medium(a));
        hold.setSingleLine(false);
        for (int i = 0; i < audit.items.size(); i++) {
            listWell.addView(createThinDivider(a));
            OriginOsTweaksEngine.ReadinessItem item = audit.items.get(i);
            TextView tvState = new TextView(a);
            tvState.setText(item.detail);
            listWell.addView(createMetricRow(a, item.title, tvState));
            tvState.setTypeface(AppTypography.medium(a));
            tvState.setTextColor(item.passed ? EliteUiComponents.COL_LED_GREEN : EliteUiComponents.COL_LED_AMBER);
            tvState.setSingleLine(false);
            if (!item.passed && item.fixActionId == 5) {
                TextView grant = createPillBtn(a, L10n.tr(OverlayPermission.GRANT), true);
                grant.setMinHeight(dp(a, 48));
                grant.setOnClickListener(v -> {
                    dialog.dismiss();
                    OverlayPermission.openSettings(a);
                });
                listWell.addView(grant);
            }
        }
        card.addView(listWell);

        LinearLayout btnBar = new LinearLayout(a);
        btnBar.setOrientation(LinearLayout.HORIZONTAL);
        btnBar.setGravity(Gravity.END);
        btnBar.setPadding(0, dp(a, 14), 0, 0);

        TextView btnDoctor = createPillBtn(a, "Diagnostics", false);
        btnDoctor.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                GeminiPowerService.performHaptic(a);
                dialog.dismiss();
                GeminiDoctorDialog.show(a, null);
            }
        });
        btnBar.addView(btnDoctor);

        if (audit.scorePercent < 100) {
            TextView btnFix = createPillBtn(a, "Wizard", false);
            LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            fLp.setMargins(dp(a, 6), 0, 0, 0);
            btnFix.setLayoutParams(fLp);
            btnFix.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    GeminiPowerService.performHaptic(a);
                    dialog.dismiss();
                    if (onOpenGuide != null) onOpenGuide.run();
                }
            });
            btnBar.addView(btnFix);
        }

        TextView btnClose = createPillBtn(a, "Done", true);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cLp.setMargins(dp(a, 8), 0, 0, 0);
        btnClose.setLayoutParams(cLp);
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        btnBar.addView(btnClose);
        card.addView(btnBar);

        finalizeDialog(dialog, wrapOuter(a, card));
    }
}
