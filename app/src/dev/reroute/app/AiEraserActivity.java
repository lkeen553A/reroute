package dev.reroute.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Vivo OriginOS-inspired On-Device AI Photo Eraser Pro Studio (v5.3.0):
 * - Mode 0 ("Smart Select"): Tap or circle any object -> SlimSAM-77 snaps to exact silhouette -> LaMa FFC Pro erases cleanly
 * - Mode 1 ("Passersby"): 1-tap YOLOX-s + SlimSAM people scan -> protects main subject, highlights all passers-by
 * - Mode 2 ("Brush"): Precision manual brush + Mask Eraser
 * - Instant Auto-Erase toggle, iridescent shimmer & smooth dissolve reveal
 * - 100% local on-device Apache 2.0 / MIT AI stack (zero VPN, zero cloud upload)
 */
public class AiEraserActivity extends Activity {

    public static final String EXTRA_INITIAL_TOOL = "extra_initial_tool";
    public static final String TOOL_SMART = "smart";
    public static final String TOOL_PEOPLE = "people";
    public static final String TOOL_PRIVACY = "privacy";
    public static final String TOOL_SCENE = "scene";
    public static final String TOOL_REPLACE = "replace";
    public static final String TOOL_STYLE = "style";

    private static final int REQ_PICK_IMAGE = 7201;
    private static final int MAX_DECODE_SIDE = 3840;
    private static final int MAX_HISTORY = 10;

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicLong bitmapKeyGen = new AtomicLong(1L);

    private float dp;

    // UI References
    private AiEraserCanvasView canvasView;
    private LinearLayout emptyStateCard;
    private TextView emptyTitle;
    private TextView emptyHint;
    private boolean suiteReady;
    private TextView usePrivacy;
    private TextView openModels;
    private TextView tvFloatingHint;
    private LinearLayout modelDownloadPanel;
    private LinearLayout editorControlsPanel;
    private LinearLayout brushSubBar;
    private LinearLayout eraserModeBar;
    private LinearLayout studioModeBar;
    private LinearLayout studioGenPanel;
    private LinearLayout studioSubToolsRow;
    private HorizontalScrollView studioPresetsScroll;
    private LinearLayout studioPresetsRow;
    private LinearLayout ctaRow;

    private TextView tvStatusTelemetry;
    private TextView btnUndo;
    private TextView btnRedo;
    private TextView btnCompare;
    private TextView btnUltraToggle;
    private TextView btnAutoToggle;
    private TextView btnShare;
    private TextView btnSave;
    private AiModelManager.DownloadCallback suiteDownloadListener;
    private TextView btnErase;
    private TextView btnClearMask;
    private TextView btnBrushAdd;
    private TextView btnBrushTrim;
    private TextView tvBrushValue;
    private SeekBar brushSlider;

    // 4-Mode AI Studio Pro Switcher ("Eraser" | "Scene" | "Replace" | "Style")
    private TextView studioTabEraser;
    private TextView studioTabScene;
    private TextView studioTabReplace;
    private TextView studioTabStyle;
    private int studioMode = AiPromptPresets.STUDIO_ERASER;

    // Studio Generative Controls (Scene Swap / Replace / Style Makeover)
    private TextView btnAutoSubject;
    private TextView btnStudioSmart;
    private TextView btnStudioBrush;
    private TextView btnFaceLockToggle;
    private TextView tvStrengthLabel;
    private SeekBar strengthSlider;
    private TextView tvStrengthVal;
    private EditText etPrompt;
    private TextView btnClearPrompt;
    private final int[] selectedPresetIdx = new int[]{0, 0, 0, 0};
    private final String[] savedPromptByMode = new String[]{"", "", "", ""};
    private float styleStrength = 0.72f;
    private boolean preserveFace = true;
    private RectF cachedFaceBoxImg = null;
    private long cachedFaceBitmapKey = -1L;

    // Eraser Sub-Mode tabs (Smart | Passersby | Brush | Blur)
    private TextView tabSmart;
    private TextView tabPeople;
    private TextView tabBrush;
    private TextView tabPrivacy;
    private TextView btnPrivacyStyle;
    private int activeMode = AiEraserCanvasView.MODE_SMART;
    private boolean privacyModeActive = false;
    private boolean privacyMosaicStyle = false;
    private boolean autoEraseEnabled = true;
    private boolean useUltraDiffusion = false;

    // Model Suite Download UI
    private TextView tvModelTitle;
    private TextView tvModelStatus;
    private View modelProgressFill;
    private TextView btnDownloadModel;

    // Image & History State
    private Bitmap originalBitmap;
    private final List<Bitmap> history = new ArrayList<Bitmap>();
    private int historyIndex = -1;
    private long currentBitmapKey = 0L;
    private boolean isBusy = false;
    private boolean embeddingReady = false;
    private Runnable pendingAutoEraseRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        dp = getResources().getDisplayMetrics().density;
        AppTypography.warmUp(this);

        buildLayout();
        configureWindow();
        applyInitialToolFromIntent(getIntent());
        refreshModelPanel();
        Uri incomingUri = extractImageUri(getIntent());
        if (incomingUri != null) {
            loadImageFromUri(incomingUri);
        }
    }

    private void applyInitialToolFromIntent(Intent intent) {
        if (intent == null) return;
        selectInitialTool(intent.getStringExtra(EXTRA_INITIAL_TOOL));
    }

    private void selectInitialTool(String tool) {
        if (tool == null || tool.isEmpty()) return;
        if (TOOL_PRIVACY.equals(tool)) {
            emptyTitle.setText("Blur");
            emptyHint.setText("Pick a photo and brush over what you want to hide.");
            applyStudioMode(AiPromptPresets.STUDIO_ERASER, false);
            applyPrivacyModeUi();
        } else if (TOOL_PEOPLE.equals(tool)) {
            emptyTitle.setText("Remove passersby");
            emptyHint.setText("Pick a photo, then mark people to remove.");
            applyStudioMode(AiPromptPresets.STUDIO_ERASER, false);
            applyModeUi(AiEraserCanvasView.MODE_PEOPLE, false);
        } else if (TOOL_SCENE.equals(tool)) {
            emptyTitle.setText("Replace background");
            emptyHint.setText("Pick a photo, select the main subject, and set a new background.");
            applyStudioMode(AiPromptPresets.STUDIO_SCENE, false);
        } else if (TOOL_REPLACE.equals(tool)) {
            emptyTitle.setText("Replace object");
            emptyHint.setText("Pick a photo and mark the area you want to replace.");
            applyStudioMode(AiPromptPresets.STUDIO_REPLACE, false);
        } else if (TOOL_STYLE.equals(tool)) {
            emptyTitle.setText("Change look");
            emptyHint.setText("Choose a portrait and try one of the ready styles.");
            applyStudioMode(AiPromptPresets.STUDIO_STYLE, false);
        } else if (TOOL_SMART.equals(tool)) {
            emptyTitle.setText("Smart Eraser");
            emptyHint.setText("Pick a photo and tap the object to erase.");
            applyStudioMode(AiPromptPresets.STUDIO_ERASER, false);
            applyModeUi(AiEraserCanvasView.MODE_SMART, false);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyInitialToolFromIntent(intent);
        Uri uri = extractImageUri(intent);
        if (uri != null) {
            loadImageFromUri(uri);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelPendingAutoErase();
        if (suiteDownloadListener != null) {
            AiModelManager.removeDownloadListener(suiteDownloadListener);
            suiteDownloadListener = null;
        }
        // Note: do NOT cancel active ModelDownloadService downloads onDestroy so Ultra AI (1.23 GB)
        // keeps downloading cleanly in the background with notification progress!
        if (canvasView != null) {
            canvasView.release();
        }
        clearAllBitmaps();
        worker.shutdownNow();
        new Thread(new Runnable() {
            @Override
            public void run() {
                AiEraserEngine.releaseSession();
                AiSmartSegmenter.releaseAll();
                AiDiffusionUltraEngine.releaseAll();
            }
        }, "reroute-ai-release").start();
    }

    private void configureWindow() {
        try {
            Window w = getWindow();
            if (w != null) {
                w.setStatusBarColor(Color.TRANSPARENT);
                w.setNavigationBarColor(Color.TRANSPARENT);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    w.setDecorFitsSystemWindows(false);
                    View decor = w.getDecorView();
                    WindowInsetsController c = decor != null ? decor.getWindowInsetsController() : null;
                    if (c != null) {
                        c.setSystemBarsAppearance(0,
                                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void buildLayout() {
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(EliteUiComponents.COL_BG);

        // 1. Top Studio Header Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dpInt(12), dpInt(10), dpInt(12), dpInt(10));
        topBar.setBackgroundColor(0xF00A0D15);

        TextView btnBack = createCircleIconBtn("‹");
        btnBack.setContentDescription("Back");
        btnBack.setTextSize(22f);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                finish();
            }
        });
        topBar.addView(btnBack);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tcLp.setMargins(dpInt(10), 0, dpInt(8), 0);
        titleCol.setLayoutParams(tcLp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Photo studio");
        tvTitle.setTextSize(15.5f);
        tvTitle.setTypeface(AppTypography.bold(this));
        tvTitle.setTextColor(EliteUiComponents.COL_INK);
        titleCol.addView(tvTitle);

        tvStatusTelemetry = new TextView(this);
        tvStatusTelemetry.setVisibility(View.GONE);
        tvStatusTelemetry.setTextSize(10.5f);
        tvStatusTelemetry.setTypeface(AppTypography.monoMedium(this));
        tvStatusTelemetry.setTextColor(EliteUiComponents.COL_SECONDARY);
        tvStatusTelemetry.setSingleLine(true);
        tvStatusTelemetry.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleCol.addView(tvStatusTelemetry);
        topBar.addView(titleCol);

        // Quick Share Button (instant send to messaging / photo apps)
        btnShare = createCircleIconBtn("↗");
        btnShare.setTextSize(15.5f);
        btnShare.setContentDescription("Share photo");
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(dpInt(34), dpInt(34));
        shLp.setMargins(0, 0, dpInt(6), 0);
        btnShare.setLayoutParams(shLp);
        btnShare.setAlpha(0.35f);
        btnShare.setEnabled(false);
        btnShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                shareCurrentPhoto();
            }
        });
        topBar.addView(btnShare);

        // Save Button
        btnSave = new TextView(this);
        btnSave.setText("Save");
        btnSave.setTextSize(12.5f);
        btnSave.setTypeface(AppTypography.bold(this));
        btnSave.setTextColor(EliteUiComponents.COL_CTA_INK);
        btnSave.setPadding(dpInt(13), dpInt(7), dpInt(13), dpInt(7));
        GradientDrawable saveBg = new GradientDrawable();
        saveBg.setCornerRadius(dpInt(99));
        saveBg.setColor(EliteUiComponents.COL_CTA_BG);
        btnSave.setBackground(saveBg);
        btnSave.setClickable(true);
        btnSave.setAlpha(0.35f);
        btnSave.setEnabled(false);
        EliteUiComponents.attachPressPhysics(btnSave, 0.95f);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                saveCurrentToGallery();
            }
        });
        topBar.addView(btnSave);
        root.addView(topBar);

        // 2. Central Viewport Stage (Canvas + Floating Mode Hint + Empty State Card)
        FrameLayout stage = new FrameLayout(this);
        stage.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        stage.setBackgroundColor(0xFF05070B);

        canvasView = new AiEraserCanvasView(this);
        canvasView.setInteractionListener(new AiEraserCanvasView.InteractionListener() {
            @Override
            public void onMaskChanged(boolean hasMask) {
                updateActionButtons();
            }

            @Override
            public void onSmartStrokeCompleted(List<float[]> strokePointsImg) {
                hideKeyboard();
                handleSmartSelectionStroke(strokePointsImg);
            }

            @Override
            public void onBrushStrokeCompleted(boolean hasMask) {
                hideKeyboard();
                if (studioMode == AiPromptPresets.STUDIO_ERASER
                        && !privacyModeActive
                        && hasMask && autoEraseEnabled && !isBusy
                        && AiModelManager.isLamaReady(AiEraserActivity.this)) {
                    scheduleAutoErase(240L);
                }
            }

            @Override
            public void onPersonToggled(int selectedCount) {
                updateFloatingHint();
                updateActionButtons();
            }
        });
        stage.addView(canvasView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Floating subtle Vivo-style instruction pill at top of canvas
        tvFloatingHint = new TextView(this);
        tvFloatingHint.setText("Tap an object or draw a circle around it");
        tvFloatingHint.setTextSize(11.8f);
        tvFloatingHint.setTypeface(AppTypography.medium(this));
        tvFloatingHint.setTextColor(EliteUiComponents.COL_PLATINUM);
        tvFloatingHint.setPadding(dpInt(14), dpInt(7), dpInt(14), dpInt(7));
        GradientDrawable fhBg = new GradientDrawable();
        fhBg.setCornerRadius(dpInt(99));
        fhBg.setColor(0xCC0D121E);
        fhBg.setStroke(dpInt(1), 0x3067E8F9);
        tvFloatingHint.setBackground(fhBg);
        FrameLayout.LayoutParams fhLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        fhLp.setMargins(dpInt(14), dpInt(10), dpInt(14), 0);
        tvFloatingHint.setLayoutParams(fhLp);
        tvFloatingHint.setVisibility(View.GONE);
        stage.addView(tvFloatingHint);

        // Empty State Card when launched without a photo
        emptyStateCard = new LinearLayout(this);
        emptyStateCard.setOrientation(LinearLayout.VERTICAL);
        emptyStateCard.setGravity(Gravity.CENTER_HORIZONTAL);
        emptyStateCard.setPadding(dpInt(24), dpInt(26), dpInt(24), dpInt(24));
        emptyStateCard.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                dp, 24f, EliteUiComponents.COL_SOLID_SURFACE_TOP, EliteUiComponents.COL_SOLID_SURFACE_BOT,
                0x3667E8F9, 0x1EFFFFFF, 0x14FFFFFF
        ));
        FrameLayout.LayoutParams esLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        esLp.setMargins(dpInt(22), 0, dpInt(22), 0);
        emptyStateCard.setLayoutParams(esLp);

        emptyStateCard.addView(new EliteUiComponents.ChromaticSquircleIconView(
                this, EliteUiComponents.ICON_VIEWFINDER, 56, EliteUiComponents.PAL_SAPPHIRE));
        emptyTitle = new TextView(this);
        emptyTitle.setText("Open photo");
        emptyTitle.setGravity(Gravity.CENTER);
        emptyTitle.setTextSize(22f);
        emptyTitle.setTypeface(AppTypography.bold(this));
        emptyTitle.setTextColor(EliteUiComponents.COL_INK);
        emptyTitle.setPadding(0, dpInt(12), 0, dpInt(8));
        emptyStateCard.addView(emptyTitle);

        emptyHint = new TextView(this);
        emptyHint.setText("Erase objects, swap backgrounds, and hide details right on your phone.");
        emptyHint.setGravity(Gravity.CENTER);
        AppTypography.applyBody(emptyHint);
        emptyHint.setTextSize(14f);
        emptyHint.setLineSpacing(dpInt(2), 1f);
        emptyHint.setPadding(0, 0, 0, dpInt(21));
        emptyStateCard.addView(emptyHint);

        TextView btnPickBig = createPillBtn("Choose photo", true);
        btnPickBig.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(46)));
        btnPickBig.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                openImagePicker();
            }
        });
        emptyStateCard.addView(btnPickBig);
        stage.addView(emptyStateCard);

        root.addView(stage);

        // 3. Bottom Optical Control Dock (Vivo OriginOS ergonomics)
        LinearLayout bottomDock = new LinearLayout(this);
        bottomDock.setOrientation(LinearLayout.VERTICAL);
        bottomDock.setPadding(dpInt(14), dpInt(10), dpInt(14), dpInt(12));
        bottomDock.setBackgroundColor(0xF5090C14);

        // 3a. Multi-Model AI Pro Suite Download Panel
        modelDownloadPanel = new LinearLayout(this);
        modelDownloadPanel.setOrientation(LinearLayout.VERTICAL);
        modelDownloadPanel.setPadding(dpInt(14), dpInt(13), dpInt(14), dpInt(13));
        modelDownloadPanel.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                dp, 18f, 0xCC121726, 0xCC0D111C, 0x4467E8F9, 0x16FFFFFF, 0x10FFFFFF
        ));

        tvModelTitle = new TextView(this);
        tvModelTitle.setText("Photo processing models");
        tvModelTitle.setTextSize(14f);
        tvModelTitle.setTypeface(AppTypography.bold(this));
        tvModelTitle.setTextColor(EliteUiComponents.COL_INK);
        modelDownloadPanel.addView(tvModelTitle);

        tvModelStatus = new TextView(this);
        tvModelStatus.setText("For eraser, smart object select, and people detection.");
        AppTypography.applyBody(tvModelStatus);
        tvModelStatus.setPadding(0, dpInt(3), 0, dpInt(10));
        modelDownloadPanel.addView(tvModelStatus);

        FrameLayout track = new FrameLayout(this);
        GradientDrawable trBg = new GradientDrawable();
        trBg.setCornerRadius(dpInt(99));
        trBg.setColor(0x24FFFFFF);
        track.setBackground(trBg);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(6));
        trLp.setMargins(0, 0, 0, dpInt(10));
        track.setLayoutParams(trLp);

        modelProgressFill = new View(this);
        GradientDrawable flBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{EliteUiComponents.COL_SAPPHIRE, EliteUiComponents.COL_CYAN_ICE}
        );
        flBg.setCornerRadius(dpInt(99));
        modelProgressFill.setBackground(flBg);
        modelProgressFill.setLayoutParams(new FrameLayout.LayoutParams(dpInt(6), FrameLayout.LayoutParams.MATCH_PARENT));
        track.addView(modelProgressFill);
        modelDownloadPanel.addView(track);

        btnDownloadModel = createPillBtn("Download AI models (110.1 MB)", true);
        btnDownloadModel.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(44)));
        btnDownloadModel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                startSuiteDownload();
            }
        });
        modelDownloadPanel.addView(btnDownloadModel);
        usePrivacy = createPillBtn("Blur without download", false);
        LinearLayout.LayoutParams privacyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(44));
        privacyLp.topMargin = dpInt(8);
        usePrivacy.setOnClickListener(v -> {
            if (isBusy) return;
            selectInitialTool(TOOL_PRIVACY);
        });
        modelDownloadPanel.addView(usePrivacy, privacyLp);
        bottomDock.addView(modelDownloadPanel);

        // 3b. Editor Controls Panel (shown when AI Suite is installed)
        editorControlsPanel = new LinearLayout(this);
        editorControlsPanel.setOrientation(LinearLayout.VERTICAL);

        // Row 1: Undo / Redo / Compare / Auto-Erase Toggle / Photo Picker
        LinearLayout toolRow = new LinearLayout(this);
        toolRow.setOrientation(LinearLayout.HORIZONTAL);
        toolRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams toolLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        toolLp.setMargins(0, 0, 0, dpInt(9));
        toolRow.setLayoutParams(toolLp);

        btnUndo = createMiniChip("↶");
        btnUndo.setContentDescription("Cancel");
        btnUndo.setPadding(dpInt(12), dpInt(6), dpInt(12), dpInt(6));
        btnUndo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                performUndo();
            }
        });
        toolRow.addView(btnUndo);

        btnRedo = createMiniChip("↷");
        btnRedo.setContentDescription("Retry");
        btnRedo.setPadding(dpInt(12), dpInt(6), dpInt(12), dpInt(6));
        btnRedo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                performRedo();
            }
        });
        toolRow.addView(btnRedo);

        btnCompare = createMiniChip("Before/After");
        btnCompare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!v.isEnabled()) return;
                HapticEngine.playClick(AiEraserActivity.this, v);
                boolean next = !canvasView.isSplitCompareMode();
                canvasView.setSplitCompareMode(next);
                refreshCompareChip();
                updateFloatingHint();
            }
        });
        toolRow.addView(btnCompare);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        toolRow.addView(spacer);

        openModels = createMiniChip("Models");
        openModels.setOnClickListener(v -> {
            if (isBusy) return;
            selectInitialTool(TOOL_SMART);
        });
        toolRow.addView(openModels);
        if (RomProfile.isOriginOs(this)) {
            TextView btnVivoNpu = createMiniChip("Vivo NPU");
            btnVivoNpu.setTextColor(0xFF7DD3FC);
            btnVivoNpu.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (isBusy) return;
                    HapticEngine.playClick(AiEraserActivity.this, v);
                    VivoNativeAiHelper.launchVivoNativeEraser(AiEraserActivity.this, getCurrentBitmap());
                }
            });
            btnVivoNpu.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    HapticEngine.playClick(AiEraserActivity.this, v);
                    VivoNativeAiHelper.openVivoOfflineModelsScreen(AiEraserActivity.this);
                    return true;
                }
            });
            toolRow.addView(btnVivoNpu);
        }
        btnUltraToggle = createMiniChip("Ultra ✦");
        btnUltraToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                if (!AiModelManager.isUltraReady(AiEraserActivity.this)) {
                    showUltraEngineDialog();
                } else {
                    useUltraDiffusion = !useUltraDiffusion;
                    refreshUltraToggleChip();
                    L10n.makeToast(AiEraserActivity.this,
                            useUltraDiffusion
                                    ? "Ultra AI ✦ ON: Realistic Vision 5.1 generative diffusion"
                                    : "LaMa FFC Pro: fast removal (~0.7 s)",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnUltraToggle.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                showUltraEngineDialog();
                return true;
            }
        });
        toolRow.addView(btnUltraToggle);

        btnAutoToggle = createMiniChip("Auto");
        btnAutoToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                autoEraseEnabled = !autoEraseEnabled;
                refreshAutoToggleChip();
                L10n.makeToast(AiEraserActivity.this,
                        autoEraseEnabled
                                ? "Auto-erase ON: select object → erased immediately"
                                : "Manual mode: select multiple objects and tap \"Erase\"",
                        Toast.LENGTH_SHORT).show();
            }
        });
        toolRow.addView(btnAutoToggle);

        TextView btnOtherPhoto = createMiniChip("Photos");
        LinearLayout.LayoutParams opLp = (LinearLayout.LayoutParams) btnOtherPhoto.getLayoutParams();
        opLp.setMargins(0, 0, 0, 0);
        btnOtherPhoto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                openImagePicker();
            }
        });
        toolRow.addView(btnOtherPhoto);
        editorControlsPanel.addView(toolRow);

        // Row 1b: Flagship 4-Mode AI Studio Switcher ("Eraser" | "Scene" | "Replace" | "Style")
        studioModeBar = new LinearLayout(this);
        studioModeBar.setOrientation(LinearLayout.HORIZONTAL);
        studioModeBar.setPadding(dpInt(3), dpInt(3), dpInt(3), dpInt(3));
        GradientDrawable smBg = new GradientDrawable();
        smBg.setCornerRadius(dpInt(999));
        smBg.setColor(0xFF0E1320);
        smBg.setStroke(dpInt(1), 0x28FFFFFF);
        studioModeBar.setBackground(smBg);
        LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(38));
        smLp.setMargins(0, 0, 0, dpInt(9));
        studioModeBar.setLayoutParams(smLp);

        studioTabEraser = createStudioModeTab("Eraser", AiPromptPresets.STUDIO_ERASER);
        studioTabScene = createStudioModeTab("Scene ✦", AiPromptPresets.STUDIO_SCENE);
        studioTabReplace = createStudioModeTab("Replace", AiPromptPresets.STUDIO_REPLACE);
        studioTabStyle = createStudioModeTab("Look", AiPromptPresets.STUDIO_STYLE);
        studioModeBar.addView(studioTabEraser);
        studioModeBar.addView(studioTabScene);
        studioModeBar.addView(studioTabReplace);
        studioModeBar.addView(studioTabStyle);
        editorControlsPanel.addView(studioModeBar);

        // Row 2: Brush-Specific Controls (visible in MODE_BRUSH across Eraser / Scene / Replace)
        brushSubBar = new LinearLayout(this);
        brushSubBar.setOrientation(LinearLayout.HORIZONTAL);
        brushSubBar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams bsbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bsbLp.setMargins(0, 0, 0, dpInt(9));
        brushSubBar.setLayoutParams(bsbLp);
        brushSubBar.setVisibility(View.GONE);

        btnBrushAdd = createMiniChip("Brush");
        btnBrushAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                canvasView.setBrushEraseMask(false);
                refreshBrushModeChips();
            }
        });
        brushSubBar.addView(btnBrushAdd);

        btnBrushTrim = createMiniChip("Eraser");
        btnBrushTrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                canvasView.setBrushEraseMask(true);
                refreshBrushModeChips();
            }
        });
        brushSubBar.addView(btnBrushTrim);

        btnPrivacyStyle = createMiniChip("Blur");
        btnPrivacyStyle.setVisibility(View.GONE);
        btnPrivacyStyle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                privacyMosaicStyle = !privacyMosaicStyle;
                refreshPrivacyStyleChip();
                updateFloatingHint();
                updateActionButtons();
            }
        });
        brushSubBar.addView(btnPrivacyStyle);

        brushSlider = new SeekBar(this);
        brushSlider.setMax(64); // 8..72 dp
        brushSlider.setProgress(20); // 28 dp
        brushSlider.setSplitTrack(false);
        styleOpticalSeekBar(brushSlider);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, dpInt(28), 1f);
        sbLp.setMargins(dpInt(4), 0, dpInt(6), 0);
        brushSlider.setLayoutParams(sbLp);
        brushSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int sz = 8 + progress;
                canvasView.setBrushDp(sz);
                tvBrushValue.setText(sz + "dp");
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                canvasView.setShowCenterBrushPreview(true);
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                canvasView.setShowCenterBrushPreview(false);
            }
        });
        brushSubBar.addView(brushSlider);

        tvBrushValue = new TextView(this);
        tvBrushValue.setText("28dp");
        tvBrushValue.setTextSize(11f);
        tvBrushValue.setTypeface(AppTypography.monoSemiBold(this));
        tvBrushValue.setTextColor(EliteUiComponents.COL_CYAN_ICE);
        brushSubBar.addView(tvBrushValue);
        editorControlsPanel.addView(brushSubBar);

        // Row 3a: Eraser Sub-Mode Selector ("Smart Select" | "Passersby" | "Brush")
        eraserModeBar = new LinearLayout(this);
        eraserModeBar.setOrientation(LinearLayout.HORIZONTAL);
        eraserModeBar.setPadding(dpInt(4), dpInt(4), dpInt(4), dpInt(4));
        GradientDrawable mbBg = new GradientDrawable();
        mbBg.setCornerRadius(dpInt(999));
        mbBg.setColor(0xFF121724);
        mbBg.setStroke(dpInt(1), 0x24FFFFFF);
        eraserModeBar.setBackground(mbBg);
        LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(38));
        mbLp.setMargins(0, 0, 0, dpInt(9));
        eraserModeBar.setLayoutParams(mbLp);

        tabSmart = createModeTab("Smart", AiEraserCanvasView.MODE_SMART);
        tabPeople = createModeTab("Passersby", AiEraserCanvasView.MODE_PEOPLE);
        tabBrush = createModeTab("Brush", AiEraserCanvasView.MODE_BRUSH);
        tabPrivacy = new TextView(this);
        tabPrivacy.setText("Blur");
        tabPrivacy.setGravity(Gravity.CENTER);
        tabPrivacy.setSingleLine(true);
        tabPrivacy.setTextSize(12.5f);
        tabPrivacy.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        tabPrivacy.setClickable(true);
        tabPrivacy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                applyPrivacyModeUi();
            }
        });
        eraserModeBar.addView(tabSmart);
        eraserModeBar.addView(tabPeople);
        eraserModeBar.addView(tabBrush);
        eraserModeBar.addView(tabPrivacy);
        editorControlsPanel.addView(eraserModeBar);

        // Row 3b: Generative AI Studio Panel (Scene Swap / Replace / Style Makeover)
        studioGenPanel = new LinearLayout(this);
        studioGenPanel.setOrientation(LinearLayout.VERTICAL);
        studioGenPanel.setVisibility(View.GONE);

        // Sub-tools row: Scene ("Auto-Subject" | "Smart" | "Brush"), Replace ("Smart" | "Brush"), Style ("Face: Keep" + Strength slider)
        studioSubToolsRow = new LinearLayout(this);
        studioSubToolsRow.setOrientation(LinearLayout.HORIZONTAL);
        studioSubToolsRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams sstLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sstLp.setMargins(0, 0, 0, dpInt(8));
        studioSubToolsRow.setLayoutParams(sstLp);

        btnAutoSubject = createMiniChip("Auto-person");
        btnAutoSubject.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                hideKeyboard();
                runAutoSubjectDetect(true);
            }
        });
        studioSubToolsRow.addView(btnAutoSubject);

        btnStudioSmart = createMiniChip("Smart");
        btnStudioSmart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                hideKeyboard();
                setStudioSelectionTool(AiEraserCanvasView.MODE_SMART);
            }
        });
        studioSubToolsRow.addView(btnStudioSmart);

        btnStudioBrush = createMiniChip("Brush");
        btnStudioBrush.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                hideKeyboard();
                setStudioSelectionTool(AiEraserCanvasView.MODE_BRUSH);
            }
        });
        studioSubToolsRow.addView(btnStudioBrush);

        btnFaceLockToggle = createMiniChip("Face: Keep");
        btnFaceLockToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                preserveFace = !preserveFace;
                refreshFaceLockUi();
                if (preserveFace && getCurrentBitmap() != null
                        && (cachedFaceBoxImg == null || cachedFaceBitmapKey != currentBitmapKey)) {
                    runBackgroundFaceDetect();
                } else {
                    canvasView.setFaceLockOverlayRect(preserveFace ? cachedFaceBoxImg : null);
                }
                L10n.makeToast(AiEraserActivity.this,
                        preserveFace
                                ? "Keep Face ON: outfit & world change, your face stays yours"
                                : "Full frame transformation (great for Anime & artistic styles)",
                        Toast.LENGTH_SHORT).show();
            }
        });
        studioSubToolsRow.addView(btnFaceLockToggle);

        tvStrengthLabel = new TextView(this);
        tvStrengthLabel.setText("Strength");
        tvStrengthLabel.setTextSize(11f);
        tvStrengthLabel.setTypeface(AppTypography.semiBold(this));
        tvStrengthLabel.setTextColor(EliteUiComponents.COL_SECONDARY);
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slLp.setMargins(dpInt(4), 0, dpInt(2), 0);
        tvStrengthLabel.setLayoutParams(slLp);
        studioSubToolsRow.addView(tvStrengthLabel);

        strengthSlider = new SeekBar(this);
        strengthSlider.setMax(50); // 36% .. 86%
        strengthSlider.setProgress(36); // 72%
        strengthSlider.setSplitTrack(false);
        styleOpticalSeekBar(strengthSlider);
        LinearLayout.LayoutParams stSbLp = new LinearLayout.LayoutParams(0, dpInt(26), 1f);
        stSbLp.setMargins(0, 0, dpInt(4), 0);
        strengthSlider.setLayoutParams(stSbLp);
        strengthSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int pct = 36 + progress;
                styleStrength = pct / 100f;
                if (tvStrengthVal != null) {
                    tvStrengthVal.setText(pct + "%");
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        studioSubToolsRow.addView(strengthSlider);

        tvStrengthVal = new TextView(this);
        tvStrengthVal.setText("72%");
        tvStrengthVal.setTextSize(11f);
        tvStrengthVal.setTypeface(AppTypography.monoSemiBold(this));
        tvStrengthVal.setTextColor(0xFFC4B5FD);
        studioSubToolsRow.addView(tvStrengthVal);
        studioGenPanel.addView(studioSubToolsRow);

        // Horizontal Presets Strip
        studioPresetsScroll = new HorizontalScrollView(this);
        studioPresetsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams psLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        psLp.setMargins(0, 0, 0, dpInt(8));
        studioPresetsScroll.setLayoutParams(psLp);

        studioPresetsRow = new LinearLayout(this);
        studioPresetsRow.setOrientation(LinearLayout.HORIZONTAL);
        studioPresetsRow.setGravity(Gravity.CENTER_VERTICAL);
        studioPresetsScroll.addView(studioPresetsRow);
        studioGenPanel.addView(studioPresetsScroll);

        // Custom RU/EN Prompt Input Box
        LinearLayout promptBox = new LinearLayout(this);
        promptBox.setOrientation(LinearLayout.HORIZONTAL);
        promptBox.setGravity(Gravity.CENTER_VERTICAL);
        promptBox.setPadding(dpInt(12), dpInt(2), dpInt(6), dpInt(2));
        GradientDrawable pbBg = new GradientDrawable();
        pbBg.setCornerRadius(dpInt(14));
        pbBg.setColor(0xFF111624);
        pbBg.setStroke(dpInt(1), 0x388B5CF6);
        promptBox.setBackground(pbBg);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(40));
        pbLp.setMargins(0, 0, 0, dpInt(9));
        promptBox.setLayoutParams(pbLp);

        etPrompt = new EditText(this);
        etPrompt.setBackground(null);
        etPrompt.setSingleLine(true);
        etPrompt.setTextSize(13f);
        etPrompt.setTypeface(AppTypography.medium(this));
        etPrompt.setTextColor(EliteUiComponents.COL_INK);
        etPrompt.setHintTextColor(0x8894A3B8);
        etPrompt.setHint("Describe scene or look (RU / EN)...");
        etPrompt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        etPrompt.setImeOptions(EditorInfo.IME_ACTION_DONE);
        etPrompt.setPadding(0, dpInt(4), dpInt(6), dpInt(4));
        etPrompt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        etPrompt.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                    hideKeyboard();
                    return true;
                }
                return false;
            }
        });
        promptBox.addView(etPrompt);

        btnClearPrompt = new TextView(this);
        btnClearPrompt.setText("✕");
        btnClearPrompt.setGravity(Gravity.CENTER);
        btnClearPrompt.setTextSize(12f);
        btnClearPrompt.setTypeface(AppTypography.bold(this));
        btnClearPrompt.setTextColor(EliteUiComponents.COL_SECONDARY);
        btnClearPrompt.setLayoutParams(new LinearLayout.LayoutParams(dpInt(30), dpInt(30)));
        btnClearPrompt.setClickable(true);
        btnClearPrompt.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                etPrompt.setText("");
                savedPromptByMode[studioMode] = "";
                etPrompt.requestFocus();
            }
        });
        promptBox.addView(btnClearPrompt);
        studioGenPanel.addView(promptBox);

        editorControlsPanel.addView(studioGenPanel);

        // Row 4: Clear Mask + Primary CTA (Erase / Generate Scene / Replace / Style)
        ctaRow = new LinearLayout(this);
        ctaRow.setOrientation(LinearLayout.HORIZONTAL);

        btnClearMask = createPillBtn("Reset", false);
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(0, dpInt(44), 0.32f);
        clLp.setMargins(0, 0, dpInt(8), 0);
        btnClearMask.setLayoutParams(clLp);
        btnClearMask.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                hideKeyboard();
                cancelPendingAutoErase();
                canvasView.clearMask();
                updateFloatingHint();
                updateActionButtons();
            }
        });
        ctaRow.addView(btnClearMask);

        btnErase = createPillBtn("Erase object", true);
        btnErase.setLayoutParams(new LinearLayout.LayoutParams(0, dpInt(44), 0.68f));
        btnErase.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                hideKeyboard();
                cancelPendingAutoErase();
                onPrimaryCtaClicked();
            }
        });
        ctaRow.addView(btnErase);
        editorControlsPanel.addView(ctaRow);

        bottomDock.addView(editorControlsPanel);
        root.addView(bottomDock);

        // Edge-to-edge WindowInsets padding for notch, gesture bar, AND IME keyboard!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            final LinearLayout tbRef = topBar;
            final LinearLayout bdRef = bottomDock;
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    android.graphics.Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                    android.graphics.Insets bot = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                    tbRef.setPadding(dpInt(12), sys.top + dpInt(8), dpInt(12), dpInt(9));
                    bdRef.setPadding(dpInt(14), dpInt(10), dpInt(14), Math.max(dpInt(22), bot.bottom + dpInt(22)));
                    return insets;
                }
            });
        }

        setContentView(root);
        useUltraDiffusion = AiModelManager.isUltraReady(this);
        refreshAutoToggleChip();
        refreshUltraToggleChip();
        refreshBrushModeChips();
        refreshFaceLockUi();
        applyStudioMode(AiPromptPresets.STUDIO_ERASER, false);
        updateActionButtons();
    }

    private TextView createStudioModeTab(String label, final int targetStudioMode) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setTextSize(12.2f);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        tv.setClickable(true);
        tv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isBusy) return;
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                hideKeyboard();
                applyStudioMode(targetStudioMode, true);
            }
        });
        return tv;
    }

    private void applyStudioMode(int targetMode, boolean userTriggered) {
        if (etPrompt != null && studioMode != AiPromptPresets.STUDIO_ERASER) {
            savedPromptByMode[studioMode] = etPrompt.getText().toString();
        }
        cancelPendingAutoErase();
        this.studioMode = targetMode;

        styleStudioModeTab(studioTabEraser, targetMode == AiPromptPresets.STUDIO_ERASER, false);
        styleStudioModeTab(studioTabScene, targetMode == AiPromptPresets.STUDIO_SCENE, true);
        styleStudioModeTab(studioTabReplace, targetMode == AiPromptPresets.STUDIO_REPLACE, true);
        styleStudioModeTab(studioTabStyle, targetMode == AiPromptPresets.STUDIO_STYLE, true);

        boolean isEraser = (targetMode == AiPromptPresets.STUDIO_ERASER);
        eraserModeBar.setVisibility(isEraser ? View.VISIBLE : View.GONE);
        studioGenPanel.setVisibility(isEraser ? View.GONE : View.VISIBLE);
        btnUltraToggle.setVisibility(isEraser ? View.VISIBLE : View.GONE);

        if (isEraser) {
            canvasView.setMaskTintMode(AiEraserCanvasView.MASK_TINT_ERASE);
            canvasView.setFaceLockOverlayRect(null);
            btnClearMask.setVisibility(View.VISIBLE);
            if (privacyModeActive) {
                applyPrivacyModeUi();
            } else {
                applyModeUi(activeMode == AiEraserCanvasView.MODE_VIEW_ONLY ? AiEraserCanvasView.MODE_SMART : activeMode, false);
            }
        } else {
            privacyModeActive = false;
            if (btnPrivacyStyle != null) {
                btnPrivacyStyle.setVisibility(View.GONE);
            }
            btnAutoToggle.setVisibility(View.GONE);
            canvasView.clearDetectedPeople();

            if (targetMode == AiPromptPresets.STUDIO_SCENE) {
                canvasView.setMaskTintMode(AiEraserCanvasView.MASK_TINT_KEEP);
                canvasView.setFaceLockOverlayRect(null);
                btnClearMask.setVisibility(View.VISIBLE);
                btnAutoSubject.setVisibility(View.VISIBLE);
                btnStudioSmart.setVisibility(View.VISIBLE);
                btnStudioBrush.setVisibility(View.VISIBLE);
                btnFaceLockToggle.setVisibility(View.GONE);
                tvStrengthLabel.setVisibility(View.GONE);
                strengthSlider.setVisibility(View.GONE);
                tvStrengthVal.setVisibility(View.GONE);
                etPrompt.setHint("New background: space, beach, night city...");
                setStudioSelectionTool(AiEraserCanvasView.MODE_SMART);
            } else if (targetMode == AiPromptPresets.STUDIO_REPLACE) {
                canvasView.setMaskTintMode(AiEraserCanvasView.MASK_TINT_REPLACE);
                canvasView.setFaceLockOverlayRect(null);
                btnClearMask.setVisibility(View.VISIBLE);
                btnAutoSubject.setVisibility(View.GONE);
                btnStudioSmart.setVisibility(View.VISIBLE);
                btnStudioBrush.setVisibility(View.VISIBLE);
                btnFaceLockToggle.setVisibility(View.GONE);
                tvStrengthLabel.setVisibility(View.GONE);
                strengthSlider.setVisibility(View.GONE);
                tvStrengthVal.setVisibility(View.GONE);
                etPrompt.setHint("What to replace selection with? (RU / EN)");
                setStudioSelectionTool(AiEraserCanvasView.MODE_SMART);
            } else {
                // STUDIO_STYLE
                canvasView.setMaskTintMode(AiEraserCanvasView.MASK_TINT_REPLACE);
                canvasView.clearMask();
                btnClearMask.setVisibility(View.GONE);
                brushSubBar.setVisibility(View.GONE);
                btnAutoSubject.setVisibility(View.GONE);
                btnStudioSmart.setVisibility(View.GONE);
                btnStudioBrush.setVisibility(View.GONE);
                btnFaceLockToggle.setVisibility(View.VISIBLE);
                tvStrengthLabel.setVisibility(View.VISIBLE);
                strengthSlider.setVisibility(View.VISIBLE);
                tvStrengthVal.setVisibility(View.VISIBLE);
                etPrompt.setHint("New look & world (e.g. me in space)...");
                activeMode = AiEraserCanvasView.MODE_VIEW_ONLY;
                canvasView.setMode(AiEraserCanvasView.MODE_VIEW_ONLY);
                refreshFaceLockUi();
            }

            rebuildStudioPresetsRow();
            if (studioPresetsScroll != null) {
                studioPresetsScroll.scrollTo(0, 0);
            }

            String prevPrompt = savedPromptByMode[targetMode];
            AiPromptPresets.Preset[] presets = AiPromptPresets.getPresetsForMode(targetMode);
            int pIdx = Math.max(0, Math.min(presets.length - 1, selectedPresetIdx[targetMode]));
            if (prevPrompt != null && !prevPrompt.trim().isEmpty()) {
                etPrompt.setText(prevPrompt);
            } else {
                etPrompt.setText(presets[pIdx].ruHint);
            }
            if (targetMode == AiPromptPresets.STUDIO_STYLE) {
                int strPct = Math.max(36, Math.min(86, Math.round(styleStrength * 100f)));
                strengthSlider.setProgress(strPct - 36);
                tvStrengthVal.setText(strPct + "%");
            }

            if (userTriggered && getCurrentBitmap() != null && AiModelManager.isSuiteReady(this) && !isBusy) {
                if (targetMode == AiPromptPresets.STUDIO_SCENE && !canvasView.hasMask()) {
                    runAutoSubjectDetect(false);
                } else if (targetMode == AiPromptPresets.STUDIO_STYLE && preserveFace) {
                    if (cachedFaceBoxImg != null && cachedFaceBitmapKey == currentBitmapKey) {
                        canvasView.setFaceLockOverlayRect(cachedFaceBoxImg);
                    } else {
                        runBackgroundFaceDetect();
                    }
                }
            }
        }

        stylePrimaryCta();
        updateFloatingHint();
        updateActionButtons();
    }

    private void styleStudioModeTab(TextView tv, boolean active, boolean cosmicAccent) {
        if (tv == null) return;
        tv.setTypeface(active ? AppTypography.bold(this) : AppTypography.medium(this));
        tv.setTextColor(active ? EliteUiComponents.COL_INK : EliteUiComponents.COL_SECONDARY);
        if (active) {
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    cosmicAccent
                            ? new int[]{0x588B5CF6, 0x4838BDF8}
                            : new int[]{0x443B82F6, 0x3A67E8F9}
            );
            bg.setCornerRadius(dpInt(999));
            bg.setStroke(dpInt(1), cosmicAccent ? 0x88C084FC : 0x6667E8F9);
            tv.setBackground(bg);
        } else {
            tv.setBackground(null);
        }
    }

    private void setStudioSelectionTool(int canvasMode) {
        this.activeMode = canvasMode;
        canvasView.setMode(canvasMode);
        brushSubBar.setVisibility(canvasMode == AiEraserCanvasView.MODE_BRUSH ? View.VISIBLE : View.GONE);
        styleSmallToggleChip(btnStudioSmart, canvasMode == AiEraserCanvasView.MODE_SMART, EliteUiComponents.COL_CYAN_ICE);
        styleSmallToggleChip(btnStudioBrush, canvasMode == AiEraserCanvasView.MODE_BRUSH, 0xFFC084FC);
        styleSmallToggleChip(btnAutoSubject, false, EliteUiComponents.COL_LED_GREEN);
        updateFloatingHint();
    }

    private void refreshFaceLockUi() {
        if (btnFaceLockToggle == null) return;
        btnFaceLockToggle.setText(preserveFace ? "Face: Keep" : "Full photo");
        styleSmallToggleChip(btnFaceLockToggle, preserveFace, EliteUiComponents.COL_LED_GREEN);
    }

    private void rebuildStudioPresetsRow() {
        if (studioPresetsRow == null) return;
        studioPresetsRow.removeAllViews();
        final AiPromptPresets.Preset[] presets = AiPromptPresets.getPresetsForMode(studioMode);
        final int curSel = Math.max(0, Math.min(presets.length - 1, selectedPresetIdx[studioMode]));
        for (int i = 0; i < presets.length; i++) {
            final int idx = i;
            final AiPromptPresets.Preset p = presets[i];
            TextView chip = new TextView(this);
            chip.setText(p.chipLabel);
            chip.setSingleLine(true);
            chip.setTextSize(11.8f);
            chip.setPadding(dpInt(12), dpInt(6), dpInt(12), dpInt(6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dpInt(6), 0);
            chip.setLayoutParams(lp);
            chip.setClickable(true);
            EliteUiComponents.attachPressPhysics(chip, 0.94f);
            stylePresetChip(chip, idx == curSel);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HapticEngine.playDockTick(AiEraserActivity.this, v);
                    hideKeyboard();
                    selectedPresetIdx[studioMode] = idx;
                    etPrompt.setText(p.ruHint);
                    savedPromptByMode[studioMode] = p.ruHint;
                    if (studioMode == AiPromptPresets.STUDIO_STYLE) {
                        styleStrength = p.defaultStrength;
                        int pct = Math.max(36, Math.min(86, Math.round(styleStrength * 100f)));
                        strengthSlider.setProgress(pct - 36);
                        tvStrengthVal.setText(pct + "%");
                        boolean isArt = p.chipLabel.toLowerCase(Locale.ROOT).contains("anime");
                        preserveFace = !isArt;
                        refreshFaceLockUi();
                        canvasView.setFaceLockOverlayRect(preserveFace ? cachedFaceBoxImg : null);
                    }
                    for (int k = 0; k < studioPresetsRow.getChildCount(); k++) {
                        View child = studioPresetsRow.getChildAt(k);
                        if (child instanceof TextView) {
                            stylePresetChip((TextView) child, k == idx);
                        }
                    }
                }
            });
            studioPresetsRow.addView(chip);
        }
    }

    private void stylePresetChip(TextView tv, boolean active) {
        tv.setTypeface(active ? AppTypography.bold(this) : AppTypography.medium(this));
        tv.setTextColor(active ? EliteUiComponents.COL_INK : EliteUiComponents.COL_PLATINUM);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpInt(99));
        if (active) {
            bg.setColors(new int[]{0x558B5CF6, 0x4538BDF8});
            bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            bg.setStroke(dpInt(1), 0xAA67E8F9);
        } else {
            bg.setColor(0x18FFFFFF);
            bg.setStroke(dpInt(1), 0x24FFFFFF);
        }
        tv.setBackground(bg);
    }

    private void stylePrimaryCta() {
        if (btnErase == null) return;
        boolean generative = (studioMode != AiPromptPresets.STUDIO_ERASER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpInt(999));
        if (generative) {
            bg.setColors(new int[]{0xFF7C3AED, 0xFF2563EB, 0xFF06B6D4});
            bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            btnErase.setTextColor(0xFFFFFFFF);
        } else {
            bg.setColor(EliteUiComponents.COL_CTA_BG);
            btnErase.setTextColor(EliteUiComponents.COL_CTA_INK);
        }
        btnErase.setBackground(bg);
    }

    private void hideKeyboard() {
        try {
            if (etPrompt != null) {
                etPrompt.clearFocus();
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(etPrompt.getWindowToken(), 0);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private TextView createModeTab(String label, final int mode) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setTextSize(12.5f);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        tv.setClickable(true);
        tv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playDockTick(AiEraserActivity.this, v);
                applyModeUi(mode, true);
            }
        });
        return tv;
    }

    private void applyModeUi(int mode, boolean triggerScan) {
        cancelPendingAutoErase();
        this.privacyModeActive = false;
        this.activeMode = mode;
        canvasView.setMode(mode);

        styleModeTab(tabSmart, mode == AiEraserCanvasView.MODE_SMART);
        styleModeTab(tabPeople, mode == AiEraserCanvasView.MODE_PEOPLE);
        styleModeTab(tabBrush, mode == AiEraserCanvasView.MODE_BRUSH);
        styleModeTab(tabPrivacy, false);

        brushSubBar.setVisibility(mode == AiEraserCanvasView.MODE_BRUSH ? View.VISIBLE : View.GONE);
        if (btnPrivacyStyle != null) {
            btnPrivacyStyle.setVisibility(View.GONE);
        }
        btnAutoToggle.setVisibility(mode == AiEraserCanvasView.MODE_PEOPLE ? View.GONE : View.VISIBLE);

        if (mode != AiEraserCanvasView.MODE_PEOPLE) {
            canvasView.clearDetectedPeople();
        } else if (triggerScan && getCurrentBitmap() != null && AiModelManager.isSuiteReady(this) && !isBusy) {
            runPassersByScan();
        }
        updateFloatingHint();
        updateActionButtons();
    }

    private void applyPrivacyModeUi() {
        cancelPendingAutoErase();
        this.privacyModeActive = true;
        this.activeMode = AiEraserCanvasView.MODE_BRUSH;
        canvasView.clearDetectedPeople();
        canvasView.setMode(AiEraserCanvasView.MODE_BRUSH);
        canvasView.setBrushEraseMask(false);
        refreshBrushModeChips();

        styleModeTab(tabSmart, false);
        styleModeTab(tabPeople, false);
        styleModeTab(tabBrush, false);
        styleModeTab(tabPrivacy, true);

        brushSubBar.setVisibility(View.VISIBLE);
        if (btnPrivacyStyle != null) {
            btnPrivacyStyle.setVisibility(View.VISIBLE);
            refreshPrivacyStyleChip();
        }
        btnAutoToggle.setVisibility(View.GONE);
        updateFloatingHint();
        updateActionButtons();
    }

    private void refreshPrivacyStyleChip() {
        if (btnPrivacyStyle == null) return;
        btnPrivacyStyle.setText(privacyMosaicStyle ? "Mosaic" : "Blur");
        styleSmallToggleChip(btnPrivacyStyle, true, privacyMosaicStyle ? 0xFFC084FC : EliteUiComponents.COL_CYAN_ICE);
    }

    private void styleModeTab(TextView tv, boolean active) {
        if (tv == null) return;
        tv.setTypeface(active ? AppTypography.bold(this) : AppTypography.medium(this));
        tv.setTextColor(active ? EliteUiComponents.COL_INK : EliteUiComponents.COL_SECONDARY);
        if (active) {
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x403B82F6, 0x3667E8F9}
            );
            bg.setCornerRadius(dpInt(999));
            bg.setStroke(dpInt(1), 0x6667E8F9);
            tv.setBackground(bg);
        } else {
            tv.setBackground(null);
        }
    }

    private void refreshAutoToggleChip() {
        if (btnAutoToggle == null) return;
        btnAutoToggle.setText(autoEraseEnabled ? "Auto" : "Manual");
        btnAutoToggle.setTextColor(autoEraseEnabled ? EliteUiComponents.COL_CYAN_ICE : EliteUiComponents.COL_SECONDARY);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpInt(99));
        bg.setColor(autoEraseEnabled ? 0x2438BDF8 : 0x16FFFFFF);
        bg.setStroke(dpInt(1), autoEraseEnabled ? 0x5567E8F9 : 0x24FFFFFF);
        btnAutoToggle.setBackground(bg);
    }

    private void refreshUltraToggleChip() {
        if (btnUltraToggle == null) return;
        boolean ready = AiModelManager.isUltraReady(this);
        if (!ready) {
            useUltraDiffusion = false;
            btnUltraToggle.setText("Ultra ✦");
            btnUltraToggle.setTextColor(0xFFC4B5FD);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dpInt(99));
            bg.setColor(0x228B5CF6);
            bg.setStroke(dpInt(1), 0x44A78BFA);
            btnUltraToggle.setBackground(bg);
        } else if (useUltraDiffusion) {
            btnUltraToggle.setText("Ultra ✦");
            btnUltraToggle.setTextColor(Color.WHITE);
            GradientDrawable bg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFF3B82F6, 0xFF8B5CF6}
            );
            bg.setCornerRadius(dpInt(99));
            bg.setStroke(dpInt(1), 0xAA67E8F9);
            btnUltraToggle.setBackground(bg);
        } else {
            btnUltraToggle.setText("LaMa");
            btnUltraToggle.setTextColor(EliteUiComponents.COL_CYAN_ICE);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dpInt(99));
            bg.setColor(0x1EFFFFFF);
            bg.setStroke(dpInt(1), 0x38FFFFFF);
            btnUltraToggle.setBackground(bg);
        }
    }

    /**
     * Optical Obsidian Modal for Downloading / Managing the 1.23 GB Generative Diffusion Ultra Pack
     * (Realistic Vision 5.1 Inpainting INT8, resumable HTTP Range download).
     */
    private void showUltraEngineDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.78f);
        }

        boolean ready = AiModelManager.isUltraReady(this);
        long missing = AiModelManager.getMissingUltraBytes(this);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dpInt(18), dpInt(18), dpInt(18), dpInt(16));
        card.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                dp, 24f,
                EliteUiComponents.COL_SOLID_SURFACE_TOP, EliteUiComponents.COL_SOLID_SURFACE_BOT,
                0x52A78BFA, 0x22FFFFFF, 0x16FFFFFF
        ));

        TextView tvBadge = new TextView(this);
        tvBadge.setText(ready ? "ULTRA DIFFUSION INSTALLED" : "FLAGSHIP ENGINE · 1.23 GB");
        tvBadge.setTextSize(10.5f);
        tvBadge.setTypeface(AppTypography.monoSemiBold(this));
        tvBadge.setTextColor(ready ? EliteUiComponents.COL_LED_GREEN : 0xFFC4B5FD);
        tvBadge.setPadding(dpInt(10), dpInt(4), dpInt(10), dpInt(4));
        GradientDrawable bBg = new GradientDrawable();
        bBg.setCornerRadius(dpInt(99));
        bBg.setColor(ready ? 0x2632D583 : 0x288B5CF6);
        tvBadge.setBackground(bBg);
        tvBadge.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(tvBadge);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("Ultra Model");
        AppTypography.applyModalTitle(tvTitle);
        tvTitle.setPadding(0, dpInt(10), 0, dpInt(6));
        card.addView(tvTitle);

        TextView tvDesc = new TextView(this);
        tvDesc.setText("For background/object replacement, looks, and precision erasing. Realistic Vision 5.1 is ~1.23 GB and runs on-device.");
        AppTypography.applyBody(tvDesc);
        tvDesc.setPadding(0, 0, 0, dpInt(12));
        card.addView(tvDesc);

        final TextView tvProg = new TextView(this);
        tvProg.setText(ready
                ? "Model downloaded. Switch between LaMa and Ultra in the editor."
                : "You can pause the download and resume later.");
        tvProg.setTextSize(12f);
        tvProg.setTypeface(AppTypography.medium(this));
        tvProg.setTextColor(EliteUiComponents.COL_PLATINUM);
        tvProg.setPadding(0, 0, 0, dpInt(8));
        card.addView(tvProg);

        FrameLayout track = new FrameLayout(this);
        GradientDrawable trBg = new GradientDrawable();
        trBg.setCornerRadius(dpInt(99));
        trBg.setColor(0x24FFFFFF);
        track.setBackground(trBg);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(6));
        trLp.setMargins(0, 0, 0, dpInt(12));
        track.setLayoutParams(trLp);
        track.setVisibility(ready ? View.GONE : View.VISIBLE);

        final View fill = new View(this);
        GradientDrawable flBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF3B82F6, 0xFFA855F7}
        );
        flBg.setCornerRadius(dpInt(99));
        fill.setBackground(flBg);
        fill.setLayoutParams(new FrameLayout.LayoutParams(dpInt(6), FrameLayout.LayoutParams.MATCH_PARENT));
        track.addView(fill);
        card.addView(track);

        if (!ready) {
            final boolean alreadyDl = AiModelManager.isDownloadingUltra();
            final TextView btnDl = createPillBtn(
                    alreadyDl ? "Paused (running in background · shade)" : ("Download Ultra AI (" + AiModelManager.formatSizeMb(missing) + ")"),
                    true
            );
            LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpInt(46));
            dlLp.setMargins(0, 0, 0, dpInt(8));
            btnDl.setLayoutParams(dlLp);

            final AiModelManager.DownloadCallback ultraListener = new AiModelManager.DownloadCallback() {
                @Override
                public void onProgress(long downloadedBytes, long totalBytes, int speedKbSec, String stageText) {
                    if (isFinishing() || isDestroyed() || !dialog.isShowing()) return;
                    btnDl.setText("Paused (running in background · shade)");
                    float ratio = totalBytes > 0 ? Math.min(1f, (float) downloadedBytes / (float) totalBytes) : 0f;
                    int pct = Math.round(ratio * 100f);
                    String spd = speedKbSec > 0 ? (" · " + (speedKbSec >= 1024
                            ? String.format(Locale.US, "%.1f MB/s", speedKbSec / 1024.0)
                            : (speedKbSec + " KB/s"))) : "";
                    tvProg.setText(stageText + " · " + pct + "% ("
                            + AiModelManager.formatSizeMb(downloadedBytes) + " / "
                            + AiModelManager.formatSizeMb(totalBytes) + ")" + spd);
                    if (fill.getParent() instanceof View) {
                        int maxW = Math.max(1, ((View) fill.getParent()).getWidth());
                        ViewGroup.LayoutParams lp = fill.getLayoutParams();
                        lp.width = Math.max(dpInt(6), Math.round(maxW * ratio));
                        fill.setLayoutParams(lp);
                    }
                }

                @Override
                public void onComplete(boolean ok, String message) {
                    if (isFinishing() || isDestroyed()) return;
                    if (ok && AiModelManager.isUltraReady(AiEraserActivity.this)) {
                        useUltraDiffusion = true;
                        refreshUltraToggleChip();
                        updateActionButtons();
                        L10n.makeToast(AiEraserActivity.this, message, Toast.LENGTH_LONG).show();
                        if (dialog.isShowing()) dialog.dismiss();
                    } else if (dialog.isShowing()) {
                        long rem = AiModelManager.getMissingUltraBytes(AiEraserActivity.this);
                        btnDl.setText("Resume (" + AiModelManager.formatSizeMb(rem) + ")");
                        tvProg.setText(message);
                    }
                }
            };
            AiModelManager.addDownloadListener(ultraListener);
            dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(android.content.DialogInterface d) {
                    AiModelManager.removeDownloadListener(ultraListener);
                }
            });

            btnDl.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HapticEngine.playClick(AiEraserActivity.this, v);
                    if (AiModelManager.isDownloading()) {
                        ModelDownloadService.pauseDownload(AiEraserActivity.this);
                        btnDl.setText("Stopping...");
                        return;
                    }
                    btnDl.setText("Paused (running in background · shade)");
                    tvProg.setText("Starting background download service (you can minimize)...");
                    ModelDownloadService.startUltraDownload(AiEraserActivity.this);
                }
            });
            card.addView(btnDl);
        } else {
            TextView btnToggleNow = createPillBtn(
                    useUltraDiffusion ? "Switch to fast LaMa" : "Enable Ultra AI ✦", true);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpInt(44));
            tLp.setMargins(0, 0, 0, dpInt(8));
            btnToggleNow.setLayoutParams(tLp);
            btnToggleNow.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HapticEngine.playClick(AiEraserActivity.this, v);
                    useUltraDiffusion = !useUltraDiffusion;
                    refreshUltraToggleChip();
                    dialog.dismiss();
                }
            });
            card.addView(btnToggleNow);

            TextView btnDel = createPillBtn("Delete Ultra (free 1.23 GB)", false);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpInt(42));
            dLp.setMargins(0, 0, 0, dpInt(8));
            btnDel.setLayoutParams(dLp);
            btnDel.setTextColor(EliteUiComponents.COL_LED_RED);
            btnDel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    HapticEngine.playClick(AiEraserActivity.this, v);
                    AiModelManager.deleteUltraModels(AiEraserActivity.this);
                    useUltraDiffusion = false;
                    refreshUltraToggleChip();
                    L10n.makeToast(AiEraserActivity.this, "Ultra pack (1.23 GB) deleted", Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                }
            });
            card.addView(btnDel);
        }

        TextView btnClose = createPillBtn("Close", false);
        btnClose.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dpInt(42)));
        btnClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HapticEngine.playClick(AiEraserActivity.this, v);
                dialog.dismiss();
            }
        });
        card.addView(btnClose);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dpInt(14), dpInt(14), dpInt(14), dpInt(14));
        outer.addView(card);
        sv.addView(outer);

        dialog.setContentView(sv);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        L10n.show(dialog);
    }

    private void refreshBrushModeChips() {
        boolean trim = canvasView != null && canvasView.isBrushEraseMask();
        styleSmallToggleChip(btnBrushAdd, !trim, EliteUiComponents.COL_CYAN_ICE);
        styleSmallToggleChip(btnBrushTrim, trim, EliteUiComponents.COL_LED_AMBER);
    }

    private void styleSmallToggleChip(TextView tv, boolean active, int accentColor) {
        if (tv == null) return;
        tv.setTextColor(active ? accentColor : EliteUiComponents.COL_SECONDARY);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpInt(99));
        bg.setColor(active ? (accentColor & 0x00FFFFFF) | 0x26000000 : 0x14FFFFFF);
        bg.setStroke(dpInt(1), active ? ((accentColor & 0x00FFFFFF) | 0x66000000) : 0x22FFFFFF);
        tv.setBackground(bg);
    }

    private void updateFloatingHint() {
        if (tvFloatingHint == null) return;
        Bitmap cur = getCurrentBitmap();
        if (cur == null || (!privacyModeActive && !suiteReady)) {
            tvFloatingHint.setVisibility(View.GONE);
            return;
        }
        tvFloatingHint.setVisibility(View.VISIBLE);
        if (isBusy) {
            return;
        }
        if (canvasView != null && canvasView.isSplitCompareMode()) {
            tvFloatingHint.setText("Drag the divider to compare");
            return;
        }
        if (studioMode == AiPromptPresets.STUDIO_SCENE) {
            if (canvasView.hasMask()) {
                tvFloatingHint.setText("Choose a background. The subject in the green outline stays.");
            } else {
                tvFloatingHint.setText("Select the subject you want to keep");
            }
            return;
        } else if (studioMode == AiPromptPresets.STUDIO_REPLACE) {
            if (canvasView.hasMask()) {
                tvFloatingHint.setText("Choose a replacement preset or describe your own");
            } else {
                tvFloatingHint.setText("Select area to replace");
            }
            return;
        } else if (studioMode == AiPromptPresets.STUDIO_STYLE) {
            if (preserveFace) {
                tvFloatingHint.setText("Choose a look. Your face will be preserved.");
            } else {
                tvFloatingHint.setText("Choose a style or describe it");
            }
            return;
        }

        if (privacyModeActive) {
            if (canvasView.hasMask()) {
                tvFloatingHint.setText("Tap \"Hide\" to apply the effect");
            } else {
                tvFloatingHint.setText("Brush over what to hide");
            }
            return;
        }
        if (activeMode == AiEraserCanvasView.MODE_SMART) {
            if (canvasView.hasMask()) {
                tvFloatingHint.setText("Add another object or tap \"Erase\"");
            } else {
                tvFloatingHint.setText("Tap an object or draw a circle around it");
            }
        } else if (activeMode == AiEraserCanvasView.MODE_PEOPLE) {
            int total = canvasView.getTotalPeopleCount();
            int sel = canvasView.getSelectedPeopleCount();
            if (total == 0) {
                tvFloatingHint.setText("No people found. Try Smart Select.");
            } else {
                tvFloatingHint.setText("People found: " + total + " · To remove: " + sel + " (tap to toggle)");
            }
        } else {
            tvFloatingHint.setText(canvasView.isBrushEraseMask()
                    ? "Mask eraser: remove excess from selection"
                    : "Brush over unwanted object · 2 fingers to zoom");
        }
    }

    private void refreshModelPanel() {
        boolean ready = AiModelManager.isSuiteReady(this);
        suiteReady = ready;
        if (!ready) {
            long missing = AiModelManager.getMissingBytes(this);
            btnDownloadModel.setText("Download · " + AiModelManager.formatSizeMb(missing));
        } else {
            prewarmForCurrentImage();
        }
        updateFloatingHint();
        updateActionButtons();
    }

    private void startSuiteDownload() {
        if (AiModelManager.isDownloading()) {
            ModelDownloadService.pauseDownload(this);
            return;
        }
        btnDownloadModel.setText("Paused (running in background · shade)");
        if (suiteDownloadListener != null) {
            AiModelManager.removeDownloadListener(suiteDownloadListener);
        }
        suiteDownloadListener = new AiModelManager.DownloadCallback() {
            @Override
            public void onProgress(long downloadedBytes, long totalBytes, int speedKbSec, String stageText) {
                if (isFinishing() || isDestroyed()) return;
                float ratio = totalBytes > 0 ? Math.min(1f, (float) downloadedBytes / (float) totalBytes) : 0f;
                int pct = Math.round(ratio * 100f);
                String spd = speedKbSec > 0 ? (" · " + (speedKbSec >= 1024
                        ? String.format(Locale.US, "%.1f MB/s", speedKbSec / 1024.0)
                        : (speedKbSec + " KB/s"))) : "";
                tvModelStatus.setText(stageText + " · " + pct + "% ("
                        + AiModelManager.formatSizeMb(downloadedBytes) + " / "
                        + AiModelManager.formatSizeMb(totalBytes) + ")" + spd);
                if (modelProgressFill.getParent() instanceof View) {
                    int maxW = Math.max(1, ((View) modelProgressFill.getParent()).getWidth());
                    ViewGroup.LayoutParams lp = modelProgressFill.getLayoutParams();
                    lp.width = Math.max(dpInt(6), Math.round(maxW * ratio));
                    modelProgressFill.setLayoutParams(lp);
                }
            }

            @Override
            public void onComplete(boolean ok, String message) {
                if (isFinishing() || isDestroyed()) return;
                if (ok && AiModelManager.isSuiteReady(AiEraserActivity.this)) {
                    L10n.makeToast(AiEraserActivity.this, message, Toast.LENGTH_LONG).show();
                    refreshModelPanel();
                } else {
                    long missing = AiModelManager.getMissingBytes(AiEraserActivity.this);
                    btnDownloadModel.setText("Retry download (" + AiModelManager.formatSizeMb(missing) + ")");
                    tvModelStatus.setText(message);
                }
            }
        };
        AiModelManager.addDownloadListener(suiteDownloadListener);
        ModelDownloadService.startSuiteDownload(this);
    }

    /**
     * Quietly embeds the current photo into SlimSAM-77 & warms LaMa so Smart Tap responds in ~20ms!
     */
    private void prewarmForCurrentImage() {
        final Bitmap cur = getCurrentBitmap();
        final long key = currentBitmapKey;
        if (cur == null || !AiModelManager.isSuiteReady(this)) return;
        embeddingReady = false;
        tvStatusTelemetry.setText(cur.getWidth() + "×" + cur.getHeight() + " · ANALYZING SCENE...");
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    AiSmartSegmenter.ensureImageEmbedded(AiEraserActivity.this, cur, key);
                    AiEraserEngine.warmUp(AiEraserActivity.this);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed() || currentBitmapKey != key) return;
                            embeddingReady = true;
                            tvStatusTelemetry.setText(cur.getWidth() + "×" + cur.getHeight() + " · SMART SELECT READY");
                        }
                    });
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /**
     * Handles Vivo-style Tap OR Circle/Lasso/Slash in Smart Select mode.
     */
    private void handleSmartSelectionStroke(final List<float[]> strokePointsImg) {
        final Bitmap cur = getCurrentBitmap();
        final long key = currentBitmapKey;
        if (cur == null || isBusy || !AiModelManager.isSamReady(this)) return;

        cancelPendingAutoErase();
        isBusy = true;
        tvStatusTelemetry.setText("SMART OBJECT SELECTION...");
        tvFloatingHint.setText("Detecting object outline...");
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                final AiSmartSegmenter.SegmentResult seg =
                        AiSmartSegmenter.segmentStroke(AiEraserActivity.this, cur, key, strokePointsImg);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        if (isFinishing() || isDestroyed() || currentBitmapKey != key) {
                            if (seg.maskBitmap != null) seg.maskBitmap.recycle();
                            return;
                        }
                        if (!seg.ok || seg.maskBitmap == null) {
                            tvStatusTelemetry.setText(cur.getWidth() + "×" + cur.getHeight() + " · OBJECT NOT FOUND");
                            L10n.makeToast(AiEraserActivity.this,
                                    seg.error != null ? seg.error : "Try circling the object more accurately",
                                    Toast.LENGTH_SHORT).show();
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }
                        HapticEngine.playClick(AiEraserActivity.this);
                        canvasView.addSmartMask(seg.maskBitmap);
                        seg.maskBitmap.recycle();

                        tvStatusTelemetry.setText(String.format(Locale.US,
                                "%d×%d · OUTLINE IN %d ms (IoU %.0f%%)",
                                cur.getWidth(), cur.getHeight(), seg.elapsedMs, Math.min(99f, seg.iouScore * 100f)));
                        updateFloatingHint();
                        updateActionButtons();

                        if (studioMode == AiPromptPresets.STUDIO_ERASER && autoEraseEnabled) {
                            scheduleAutoErase(280L);
                        }
                    }
                });
            }
        });
    }

    /**
     * 1-tap auto-detection of main person/subject for Scene Swap via YOLOX + SlimSAM.
     */
    private void runAutoSubjectDetect(final boolean showEmptyToast) {
        final Bitmap cur = getCurrentBitmap();
        final long key = currentBitmapKey;
        if (cur == null || isBusy || !AiModelManager.isPeopleReady(this)) return;

        isBusy = true;
        tvStatusTelemetry.setText("FINDING MAIN SUBJECT...");
        tvFloatingHint.setText("Detecting person in photo (YOLOX + SlimSAM)...");
        tvFloatingHint.setVisibility(View.VISIBLE);
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                final AiSmartSegmenter.SubjectResult sub =
                        AiSmartSegmenter.detectMainSubject(AiEraserActivity.this, cur, key);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        if (isFinishing() || isDestroyed() || currentBitmapKey != key) {
                            if (sub.subjectMask != null && !sub.subjectMask.isRecycled()) {
                                sub.subjectMask.recycle();
                            }
                            return;
                        }
                        if (!sub.ok) {
                            tvStatusTelemetry.setText("SELECTION ERROR");
                            if (showEmptyToast) {
                                L10n.makeToast(AiEraserActivity.this,
                                        "Search error: " + sub.error, Toast.LENGTH_SHORT).show();
                            }
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }
                        if (sub.subjectMask == null) {
                            tvStatusTelemetry.setText(cur.getWidth() + "×" + cur.getHeight() + " · SELECT MANUALLY");
                            if (showEmptyToast) {
                                L10n.makeToast(AiEraserActivity.this,
                                        "No person found — tap the target object or circle it",
                                        Toast.LENGTH_SHORT).show();
                            }
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }
                        cachedFaceBoxImg = sub.faceBoxImg != null ? new RectF(sub.faceBoxImg) : null;
                        cachedFaceBitmapKey = key;
                        canvasView.setSmartMask(sub.subjectMask);
                        sub.subjectMask.recycle();
                        HapticEngine.playClick(AiEraserActivity.this);
                        tvStatusTelemetry.setText(String.format(Locale.US,
                                "%d×%d · PERSON SELECTED (%d ms)", cur.getWidth(), cur.getHeight(), sub.elapsedMs));
                        updateFloatingHint();
                        updateActionButtons();
                    }
                });
            }
        });
    }

    /**
     * Quietly locates the person's face region in STUDIO_STYLE mode for Face-Lock protection.
     */
    private void runBackgroundFaceDetect() {
        final Bitmap cur = getCurrentBitmap();
        final long key = currentBitmapKey;
        if (cur == null || !AiModelManager.isPeopleReady(this)) return;
        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final AiSmartSegmenter.SubjectResult sub =
                            AiSmartSegmenter.detectMainSubject(AiEraserActivity.this, cur, key);
                    if (sub.subjectMask != null && !sub.subjectMask.isRecycled()) {
                        sub.subjectMask.recycle();
                    }
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (isFinishing() || isDestroyed() || currentBitmapKey != key) return;
                            cachedFaceBoxImg = sub.faceBoxImg != null ? new RectF(sub.faceBoxImg) : null;
                            cachedFaceBitmapKey = key;
                            if (studioMode == AiPromptPresets.STUDIO_STYLE && preserveFace) {
                                canvasView.setFaceLockOverlayRect(cachedFaceBoxImg);
                            }
                        }
                    });
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /**
     * 1-tap "Passersby" scan using YOLOX-s INT8 + SlimSAM Decoder.
     */
    private void runPassersByScan() {
        final Bitmap cur = getCurrentBitmap();
        final long key = currentBitmapKey;
        if (cur == null || isBusy || !AiModelManager.isPeopleReady(this)) return;

        isBusy = true;
        tvStatusTelemetry.setText("SCANNING FOR PASSERSBY...");
        tvFloatingHint.setText("Finding all people in photo (YOLOX + SlimSAM)...");
        tvFloatingHint.setVisibility(View.VISIBLE);
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                final AiSmartSegmenter.PeopleScanResult scan =
                        AiSmartSegmenter.detectPassersBy(AiEraserActivity.this, cur, key);
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        if (isFinishing() || isDestroyed() || currentBitmapKey != key) {
                            for (AiSmartSegmenter.DetectedPerson p : scan.people) {
                                if (p.maskBitmap != null) p.maskBitmap.recycle();
                            }
                            return;
                        }
                        if (!scan.ok) {
                            L10n.makeToast(AiEraserActivity.this,
                                    "People scan error: " + scan.error, Toast.LENGTH_LONG).show();
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }
                        canvasView.setDetectedPeople(scan.people);
                        int total = scan.people.size();
                        int sel = canvasView.getSelectedPeopleCount();
                        tvStatusTelemetry.setText(String.format(Locale.US,
                                "PEOPLE: %d · PASSERSBY: %d (%d ms)", total, sel, scan.elapsedMs));
                        HapticEngine.playClick(AiEraserActivity.this);
                        updateFloatingHint();
                        updateActionButtons();
                    }
                });
            }
        });
    }

    private void scheduleAutoErase(long delayMs) {
        cancelPendingAutoErase();
        pendingAutoEraseRunnable = new Runnable() {
            @Override
            public void run() {
                pendingAutoEraseRunnable = null;
                if (!isFinishing() && !isDestroyed() && !isBusy && canvasView.hasMask()) {
                    onEraseClicked();
                }
            }
        };
        main.postDelayed(pendingAutoEraseRunnable, delayMs);
    }

    private void cancelPendingAutoErase() {
        if (pendingAutoEraseRunnable != null) {
            main.removeCallbacks(pendingAutoEraseRunnable);
            pendingAutoEraseRunnable = null;
        }
    }

    private void openImagePicker() {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        pick.setType("image/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(pick, "Choose photo"), REQ_PICK_IMAGE);
        } catch (Throwable t) {
            L10n.makeToast(this, "Could not open photo picker", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            loadImageFromUri(data.getData());
        }
    }

    private Uri extractImageUri(Intent intent) {
        if (intent == null) return null;
        String action = intent.getAction();
        if (Intent.ACTION_SEND.equals(action)) {
            Uri stream = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (stream != null) return stream;
            if (intent.getClipData() != null && intent.getClipData().getItemCount() > 0) {
                return intent.getClipData().getItemAt(0).getUri();
            }
        } else if (Intent.ACTION_EDIT.equals(action) || Intent.ACTION_VIEW.equals(action)) {
            return intent.getData();
        }
        return intent.getData();
    }

    private void loadImageFromUri(final Uri uri) {
        if (uri == null) return;
        cancelPendingAutoErase();
        isBusy = true;
        tvStatusTelemetry.setText("LOADING PHOTO...");
        emptyStateCard.setVisibility(View.GONE);
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final Bitmap decoded = decodeOrientedBitmap(uri);
                    if (decoded == null) {
                        throw new IllegalStateException("Could not decode image");
                    }
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            isBusy = false;
                            if (isFinishing() || isDestroyed()) {
                                decoded.recycle();
                                return;
                            }
                            clearAllBitmaps();
                            cachedFaceBoxImg = null;
                            cachedFaceBitmapKey = -1L;
                            AiSmartSegmenter.invalidateEmbeddingCache();
                            originalBitmap = decoded.copy(Bitmap.Config.ARGB_8888, false);
                            history.add(decoded);
                            historyIndex = 0;
                            currentBitmapKey = bitmapKeyGen.incrementAndGet();
                            canvasView.clearDetectedPeople();
                            canvasView.setFaceLockOverlayRect(null);
                            canvasView.setBitmaps(decoded, originalBitmap, true, false);
                            emptyStateCard.setVisibility(View.GONE);
                            tvStatusTelemetry.setText(decoded.getWidth() + " × " + decoded.getHeight());
                            updateFloatingHint();
                            updateActionButtons();
                            if (AiModelManager.isSuiteReady(AiEraserActivity.this)) {
                                if (studioMode == AiPromptPresets.STUDIO_SCENE) {
                                    runAutoSubjectDetect(false);
                                } else if (studioMode == AiPromptPresets.STUDIO_STYLE && preserveFace) {
                                    runBackgroundFaceDetect();
                                } else if (studioMode == AiPromptPresets.STUDIO_ERASER
                                        && activeMode == AiEraserCanvasView.MODE_PEOPLE) {
                                    runPassersByScan();
                                } else {
                                    prewarmForCurrentImage();
                                }
                            }
                        }
                    });
                } catch (final Throwable t) {
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            isBusy = false;
                            tvStatusTelemetry.setText("PHOTO ERROR");
                            if (history.isEmpty()) emptyStateCard.setVisibility(View.VISIBLE);
                            L10n.makeToast(AiEraserActivity.this,
                                    "Could not read photo: " + (t.getMessage() != null ? t.getMessage() : "unavailable"),
                                    Toast.LENGTH_LONG).show();
                            updateActionButtons();
                        }
                    });
                }
            }
        });
    }

    private Bitmap decodeOrientedBitmap(Uri uri) throws Exception {
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        InputStream exifStream = null;
        try {
            exifStream = getContentResolver().openInputStream(uri);
            if (exifStream != null) {
                ExifInterface exif = new ExifInterface(exifStream);
                orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        } catch (Throwable ignored) {
        } finally {
            if (exifStream != null) try { exifStream.close(); } catch (Throwable ignored) {}
        }

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        InputStream s1 = getContentResolver().openInputStream(uri);
        if (s1 == null) return null;
        try {
            BitmapFactory.decodeStream(s1, null, bounds);
        } finally {
            s1.close();
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        int sample = 1;
        int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxSide / sample > MAX_DECODE_SIDE) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        InputStream s2 = getContentResolver().openInputStream(uri);
        if (s2 == null) return null;
        Bitmap raw;
        try {
            raw = BitmapFactory.decodeStream(s2, null, opts);
        } finally {
            s2.close();
        }
        if (raw == null) return null;

        Bitmap rotated = applyExifRotation(raw, orientation);
        if (rotated != raw) raw.recycle();
        if (rotated.getConfig() != Bitmap.Config.ARGB_8888) {
            Bitmap conv = rotated.copy(Bitmap.Config.ARGB_8888, false);
            rotated.recycle();
            return conv;
        }
        return rotated;
    }

    private Bitmap applyExifRotation(Bitmap src, int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: m.postRotate(90f); break;
            case ExifInterface.ORIENTATION_ROTATE_180: m.postRotate(180f); break;
            case ExifInterface.ORIENTATION_ROTATE_270: m.postRotate(270f); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: m.postScale(-1f, 1f); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: m.postScale(1f, -1f); break;
            default: return src;
        }
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
    }

    private void onPrimaryCtaClicked() {
        if (studioMode == AiPromptPresets.STUDIO_ERASER) {
            if (privacyModeActive) {
                onPrivacyBlurClicked();
            } else {
                onEraseClicked();
            }
        } else {
            onStudioGenerateClicked();
        }
    }

    /**
     * Instant local CPU Privacy Blur / Pixel Mosaic over painted mask region (~15-35 ms,
     * requires zero AI model download and consumes zero Pro credits). Supports full Undo/Redo,
     * Before/After curtain, Save to Gallery, and instant Share.
     */
    private void onPrivacyBlurClicked() {
        if (isBusy) return;
        final Bitmap current = getCurrentBitmap();
        if (current == null) {
            openImagePicker();
            return;
        }
        if (!canvasView.hasMask()) {
            L10n.makeToast(this, "Brush over the area to hide", Toast.LENGTH_SHORT).show();
            return;
        }
        final Bitmap maskCopy = canvasView.copyMaskBitmap();
        if (maskCopy == null) return;
        final boolean useMosaic = privacyMosaicStyle;

        isBusy = true;
        canvasView.setProcessing(true);
        btnErase.setText(useMosaic ? "Mosaic..." : "Blurring...");
        tvStatusTelemetry.setText(useMosaic ? "Mosaic…" : "Blurring…");
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap outBmp = null;
                String err = null;
                try {
                    outBmp = applyPrivacyFilterToMask(current, maskCopy, useMosaic);
                } catch (Throwable t) {
                    err = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
                } finally {
                    maskCopy.recycle();
                }
                final Bitmap finalBmp = outBmp;
                final String finalErr = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        canvasView.setProcessing(false);
                        if (isFinishing() || isDestroyed()) {
                            if (finalBmp != null && !finalBmp.isRecycled()) finalBmp.recycle();
                            return;
                        }
                        if (finalBmp == null) {
                            tvStatusTelemetry.setText("PROCESSING ERROR");
                            L10n.makeToast(AiEraserActivity.this,
                                    "Blur error: " + (finalErr != null ? finalErr : "unknown"),
                                    Toast.LENGTH_SHORT).show();
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }
                        HapticEngine.playReactorIgnite(AiEraserActivity.this, true);
                        pushHistoryBitmap(finalBmp);
                        currentBitmapKey = bitmapKeyGen.incrementAndGet();
                        AiSmartSegmenter.invalidateEmbeddingCache();
                        canvasView.clearDetectedPeople();
                        canvasView.setBitmaps(finalBmp, originalBitmap, false, true);
                        tvStatusTelemetry.setText(useMosaic ? "Mosaic ready" : "Blur ready");
                        updateFloatingHint();
                        updateActionButtons();
                    }
                });
            }
        });
    }

    private static Bitmap applyPrivacyFilterToMask(Bitmap src, Bitmap mask, boolean mosaic) {
        int w = src.getWidth();
        int h = src.getHeight();
        Bitmap result = src.copy(Bitmap.Config.ARGB_8888, true);

        // Compute tight mask bounding box so we only process the painted area
        int[] maskPx = new int[w * h];
        mask.getPixels(maskPx, 0, w, 0, 0, w, h);
        int minX = w, minY = h, maxX = -1, maxY = -1;
        for (int y = 0; y < h; y++) {
            int rowOff = y * w;
            for (int x = 0; x < w; x++) {
                if (((maskPx[rowOff + x] >>> 24) & 0xFF) > 12) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < minX || maxY < minY) {
            return result;
        }

        int pad = Math.max(18, Math.min(w, h) / 36);
        int x0 = Math.max(0, minX - pad);
        int y0 = Math.max(0, minY - pad);
        int x1 = Math.min(w - 1, maxX + pad);
        int y1 = Math.min(h - 1, maxY + pad);
        int rw = x1 - x0 + 1;
        int rh = y1 - y0 + 1;

        int[] srcRegion = new int[rw * rh];
        src.getPixels(srcRegion, 0, rw, x0, y0, rw, rh);
        int[] fxRegion = new int[rw * rh];

        if (mosaic) {
            int block = Math.max(12, Math.min(w, h) / 44);
            for (int by = 0; by < rh; by += block) {
                int byEnd = Math.min(rh, by + block);
                for (int bx = 0; bx < rw; bx += block) {
                    int bxEnd = Math.min(rw, bx + block);
                    long sr = 0, sg = 0, sb = 0;
                    int cnt = 0;
                    for (int yy = by; yy < byEnd; yy++) {
                        int off = yy * rw;
                        for (int xx = bx; xx < bxEnd; xx++) {
                            int c = srcRegion[off + xx];
                            sr += (c >> 16) & 0xFF;
                            sg += (c >> 8) & 0xFF;
                            sb += c & 0xFF;
                            cnt++;
                        }
                    }
                    int avg = cnt > 0
                            ? (0xFF000000 | ((int) (sr / cnt) << 16) | ((int) (sg / cnt) << 8) | (int) (sb / cnt))
                            : 0xFF000000;
                    for (int yy = by; yy < byEnd; yy++) {
                        int off = yy * rw;
                        for (int xx = bx; xx < bxEnd; xx++) {
                            fxRegion[off + xx] = avg;
                        }
                    }
                }
            }
        } else {
            // Fast silky privacy blur: 10x bilinear downscale + upscale + 2-pass box smoothing
            int scaleDiv = Math.max(8, Math.min(18, Math.min(w, h) / 72));
            int sw = Math.max(2, rw / scaleDiv);
            int sh = Math.max(2, rh / scaleDiv);
            Bitmap crop = Bitmap.createBitmap(srcRegion, rw, rh, Bitmap.Config.ARGB_8888);
            Bitmap tiny = Bitmap.createScaledBitmap(crop, sw, sh, true);
            Bitmap smooth = Bitmap.createScaledBitmap(tiny, rw, rh, true);
            smooth.getPixels(fxRegion, 0, rw, 0, 0, rw, rh);
            crop.recycle();
            tiny.recycle();
            smooth.recycle();
        }

        // Composite blurred/mosaic pixels strictly through the soft painted mask alpha
        int[] outRegion = new int[rw * rh];
        result.getPixels(outRegion, 0, rw, x0, y0, rw, rh);
        for (int yy = 0; yy < rh; yy++) {
            int mRow = (y0 + yy) * w + x0;
            int rRow = yy * rw;
            for (int xx = 0; xx < rw; xx++) {
                int ma = (maskPx[mRow + xx] >>> 24) & 0xFF;
                if (ma <= 8) continue;
                int fx = fxRegion[rRow + xx];
                if (ma >= 245) {
                    outRegion[rRow + xx] = fx;
                } else {
                    int orig = outRegion[rRow + xx];
                    int inv = 255 - ma;
                    int r = (((fx >> 16) & 0xFF) * ma + ((orig >> 16) & 0xFF) * inv) / 255;
                    int g = (((fx >> 8) & 0xFF) * ma + ((orig >> 8) & 0xFF) * inv) / 255;
                    int b = ((fx & 0xFF) * ma + (orig & 0xFF) * inv) / 255;
                    outRegion[rRow + xx] = 0xFF000000 | (r << 16) | (g << 8) | b;
                }
            }
        }
        result.setPixels(outRegion, 0, rw, x0, y0, rw, rh);
        return result;
    }

    private void onStudioGenerateClicked() {
        if (isBusy) return;
        final Bitmap current = getCurrentBitmap();
        if (current == null) {
            openImagePicker();
            return;
        }
        if (!AiModelManager.isUltraReady(this)) {
            showUltraEngineDialog();
            return;
        }
        if (studioMode == AiPromptPresets.STUDIO_SCENE && !canvasView.hasMask()) {
            L10n.makeToast(this, "Tap \"Auto-person\" or select the subject to keep", Toast.LENGTH_SHORT).show();
            return;
        }
        if (studioMode == AiPromptPresets.STUDIO_REPLACE && !canvasView.hasMask()) {
            L10n.makeToast(this, "Tap or brush the area on the photo to replace", Toast.LENGTH_SHORT).show();
            return;
        }
        final int modeSnapshot = studioMode;
        final Bitmap maskCopy = (modeSnapshot == AiPromptPresets.STUDIO_STYLE) ? null : canvasView.copyMaskBitmap();
        if (modeSnapshot != AiPromptPresets.STUDIO_STYLE && maskCopy == null) return;

        AiPromptPresets.Preset[] presets = AiPromptPresets.getPresetsForMode(modeSnapshot);
        int pIdx = Math.max(0, Math.min(presets.length - 1, selectedPresetIdx[modeSnapshot]));
        AiPromptPresets.Preset preset = presets[pIdx];
        String userText = etPrompt != null ? etPrompt.getText().toString().trim() : "";
        savedPromptByMode[modeSnapshot] = userText;
        final String enPos = AiPromptPresets.buildClipPrompt(userText, modeSnapshot, preset);
        final String enNeg = AiPromptPresets.buildNegativePrompt(enPos, preset);
        final float strengthSnap = styleStrength;
        final boolean faceLockSnap = (modeSnapshot == AiPromptPresets.STUDIO_STYLE) && preserveFace;
        final long keySnap = currentBitmapKey;
        final RectF cachedFaceSnap = (cachedFaceBitmapKey == keySnap && cachedFaceBoxImg != null)
                ? new RectF(cachedFaceBoxImg) : null;

        isBusy = true;
        canvasView.setProcessing(true);
        btnErase.setText("Ultra generating ✦...");
        tvStatusTelemetry.setText("STUDIO · PREPARING SCENE...");
        tvFloatingHint.setText("Starting generative AI Studio...");
        tvFloatingHint.setVisibility(View.VISIBLE);
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                RectF faceBoxToUse = cachedFaceSnap;
                if (faceLockSnap && faceBoxToUse == null && AiModelManager.isPeopleReady(AiEraserActivity.this)) {
                    AiSmartSegmenter.SubjectResult sub =
                            AiSmartSegmenter.detectMainSubject(AiEraserActivity.this, current, keySnap);
                    if (sub.subjectMask != null && !sub.subjectMask.isRecycled()) {
                        sub.subjectMask.recycle();
                    }
                    if (sub.ok && sub.faceBoxImg != null) {
                        faceBoxToUse = new RectF(sub.faceBoxImg);
                    }
                }
                final RectF finalFaceFound = faceBoxToUse;
                final AiEraserEngine.EraseResult res = AiDiffusionUltraEngine.generateStudio(
                        AiEraserActivity.this,
                        current,
                        maskCopy,
                        modeSnapshot,
                        enPos,
                        enNeg,
                        strengthSnap,
                        faceLockSnap,
                        faceBoxToUse,
                        new AiDiffusionUltraEngine.ProgressListener() {
                            @Override
                            public void onStage(final String telemetryText, final String hintText) {
                                main.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (isFinishing() || isDestroyed()) return;
                                        tvStatusTelemetry.setText(telemetryText);
                                        tvFloatingHint.setText(hintText);
                                    }
                                });
                            }
                        }
                );
                if (maskCopy != null && !maskCopy.isRecycled()) {
                    maskCopy.recycle();
                }
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        canvasView.setProcessing(false);
                        if (isFinishing() || isDestroyed()) {
                            if (res.resultBitmap != null) res.resultBitmap.recycle();
                            return;
                        }
                        if (!res.ok || res.resultBitmap == null) {
                            tvStatusTelemetry.setText("AI STUDIO ERROR");
                            L10n.makeToast(AiEraserActivity.this,
                                    "Generation error: " + (res.errorMessage != null ? res.errorMessage : "unknown"),
                                    Toast.LENGTH_LONG).show();
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }

                        HapticEngine.playReactorIgnite(AiEraserActivity.this, true);

                        pushHistoryBitmap(res.resultBitmap);
                        currentBitmapKey = bitmapKeyGen.incrementAndGet();
                        cachedFaceBoxImg = finalFaceFound;
                        cachedFaceBitmapKey = (finalFaceFound != null) ? currentBitmapKey : -1L;
                        AiSmartSegmenter.invalidateEmbeddingCache();
                        canvasView.clearDetectedPeople();
                        // Hide the dashed Face-Lock guide once the finished generated photo is displayed!
                        canvasView.setFaceLockOverlayRect(null);
                        canvasView.setBitmaps(res.resultBitmap, originalBitmap, false, true);

                        String modeTag = modeSnapshot == AiPromptPresets.STUDIO_SCENE ? "SCENE"
                                : (modeSnapshot == AiPromptPresets.STUDIO_REPLACE ? "REPLACE" : "STYLE");
                        tvStatusTelemetry.setText(String.format(Locale.US,
                                "%d×%d · %s IN %.1f s · ULTRA ✦",
                                res.resultBitmap.getWidth(), res.resultBitmap.getHeight(),
                                modeTag, res.elapsedMs / 1000.0));
                        updateFloatingHint();
                        updateActionButtons();
                        prewarmForCurrentImage();
                    }
                });
            }
        });
    }

    private void onEraseClicked() {
        if (isBusy) return;
        Bitmap current = getCurrentBitmap();
        if (current == null) {
            openImagePicker();
            return;
        }
        if (!AiModelManager.isLamaReady(this)) {
            refreshModelPanel();
            L10n.makeToast(this, "Download AI models first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!canvasView.hasMask()) {
            L10n.makeToast(this, "Tap an object or circle it", Toast.LENGTH_SHORT).show();
            return;
        }

        final Bitmap maskCopy = canvasView.copyMaskBitmap();
        if (maskCopy == null) return;
        final Bitmap srcRef = current;
        final boolean runUltra = useUltraDiffusion && AiModelManager.isUltraReady(this);

        isBusy = true;
        canvasView.setProcessing(true);
        btnErase.setText(runUltra ? "Ultra generating..." : "LaMa removing...");
        tvStatusTelemetry.setText(runUltra ? "ULTRA AI · DIFFUSION 1.23 GB..." : "LaMa FFC PRO NEURAL ENGINE...");
        tvFloatingHint.setText(runUltra ? "Starting generative diffusion..." : "Restoring background...");
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                final AiEraserEngine.EraseResult res;
                if (runUltra) {
                    res = AiDiffusionUltraEngine.eraseUltra(
                            AiEraserActivity.this,
                            srcRef,
                            maskCopy,
                            new AiDiffusionUltraEngine.ProgressListener() {
                                @Override
                                public void onStage(final String telemetryText, final String hintText) {
                                    main.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            if (isFinishing() || isDestroyed()) return;
                                            tvStatusTelemetry.setText(telemetryText);
                                            tvFloatingHint.setText(hintText);
                                        }
                                    });
                                }
                            }
                    );
                } else {
                    res = AiEraserEngine.erase(AiEraserActivity.this, srcRef, maskCopy, 0);
                }
                maskCopy.recycle();
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        canvasView.setProcessing(false);
                        if (isFinishing() || isDestroyed()) {
                            if (res.resultBitmap != null) res.resultBitmap.recycle();
                            return;
                        }
                        if (!res.ok || res.resultBitmap == null) {
                            tvStatusTelemetry.setText("PROCESSING ERROR");
                            L10n.makeToast(AiEraserActivity.this,
                                    (runUltra ? "Ultra AI error: " : "LaMa error: ")
                                            + (res.errorMessage != null ? res.errorMessage : "unknown"),
                                    Toast.LENGTH_LONG).show();
                            updateFloatingHint();
                            updateActionButtons();
                            return;
                        }

                        HapticEngine.playReactorIgnite(AiEraserActivity.this, true);

                        pushHistoryBitmap(res.resultBitmap);
                        currentBitmapKey = bitmapKeyGen.incrementAndGet();
                        AiSmartSegmenter.invalidateEmbeddingCache();
                        canvasView.clearDetectedPeople();
                        canvasView.setBitmaps(res.resultBitmap, originalBitmap, false, true);

                        String engineTag = runUltra ? " · ULTRA ✦" : (res.clusterCount > 1 ? (" · " + res.clusterCount + " zones") : " · LaMa");
                        tvStatusTelemetry.setText(String.format(Locale.US,
                                "%d×%d · DONE IN %.2f s%s",
                                res.resultBitmap.getWidth(), res.resultBitmap.getHeight(),
                                res.elapsedMs / 1000.0, engineTag));
                        updateFloatingHint();
                        updateActionButtons();

                        // Immediately re-embed updated photo in background for next instant smart tap!
                        prewarmForCurrentImage();
                    }
                });
            }
        });
    }

    private void pushHistoryBitmap(Bitmap bmp) {
        while (history.size() - 1 > historyIndex) {
            Bitmap removed = history.remove(history.size() - 1);
            if (removed != null && removed != originalBitmap && !removed.isRecycled()) {
                removed.recycle();
            }
        }
        history.add(bmp);
        historyIndex = history.size() - 1;
        while (history.size() > MAX_HISTORY) {
            Bitmap oldest = history.remove(0);
            if (oldest != null && oldest != originalBitmap && !oldest.isRecycled()) {
                oldest.recycle();
            }
            historyIndex--;
        }
    }

    private void performUndo() {
        if (isBusy) return;
        if (canvasView != null && canvasView.isSplitCompareMode()) {
            canvasView.setSplitCompareMode(false);
        }
        if (canvasView != null && canvasView.canUndoMask()) {
            cancelPendingAutoErase();
            canvasView.undoMask();
            updateFloatingHint();
            updateActionButtons();
            return;
        }
        if (historyIndex <= 0) return;
        cancelPendingAutoErase();
        historyIndex--;
        Bitmap cur = getCurrentBitmap();
        currentBitmapKey = bitmapKeyGen.incrementAndGet();
        cachedFaceBoxImg = null;
        cachedFaceBitmapKey = -1L;
        AiSmartSegmenter.invalidateEmbeddingCache();
        canvasView.clearDetectedPeople();
        canvasView.setFaceLockOverlayRect(null);
        canvasView.setBitmaps(cur, originalBitmap, false, false);
        updateFloatingHint();
        updateActionButtons();
        if (studioMode == AiPromptPresets.STUDIO_STYLE && preserveFace) {
            runBackgroundFaceDetect();
        } else {
            prewarmForCurrentImage();
        }
    }

    private void performRedo() {
        if (isBusy) return;
        if (canvasView != null && canvasView.isSplitCompareMode()) {
            canvasView.setSplitCompareMode(false);
        }
        if (canvasView != null && canvasView.canRedoMask()) {
            cancelPendingAutoErase();
            canvasView.redoMask();
            updateFloatingHint();
            updateActionButtons();
            return;
        }
        if (historyIndex < 0 || historyIndex >= history.size() - 1) return;
        cancelPendingAutoErase();
        historyIndex++;
        Bitmap cur = getCurrentBitmap();
        currentBitmapKey = bitmapKeyGen.incrementAndGet();
        cachedFaceBoxImg = null;
        cachedFaceBitmapKey = -1L;
        AiSmartSegmenter.invalidateEmbeddingCache();
        canvasView.clearDetectedPeople();
        canvasView.setFaceLockOverlayRect(null);
        canvasView.setBitmaps(cur, originalBitmap, false, false);
        updateFloatingHint();
        updateActionButtons();
        if (studioMode == AiPromptPresets.STUDIO_STYLE && preserveFace) {
            runBackgroundFaceDetect();
        } else {
            prewarmForCurrentImage();
        }
    }

    private Bitmap getCurrentBitmap() {
        if (historyIndex >= 0 && historyIndex < history.size()) {
            return history.get(historyIndex);
        }
        return null;
    }

    private void clearAllBitmaps() {
        for (Bitmap b : history) {
            if (b != null && !b.isRecycled()) b.recycle();
        }
        history.clear();
        historyIndex = -1;
        if (originalBitmap != null && !originalBitmap.isRecycled()) {
            originalBitmap.recycle();
        }
        originalBitmap = null;
    }

    private void saveCurrentToGallery() {
        final Bitmap cur = getCurrentBitmap();
        if (cur == null || isBusy) return;
        isBusy = true;
        btnSave.setText("...");
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                String err = null;
                String savedName = "RerouteAI_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".jpg";
                try {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Images.Media.DISPLAY_NAME, savedName);
                    cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                    cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/RerouteAI");
                    cv.put(MediaStore.Images.Media.IS_PENDING, 1);

                    Uri itemUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                    if (itemUri == null) throw new IllegalStateException("MediaStore did not return a URI");
                    OutputStream os = getContentResolver().openOutputStream(itemUri);
                    if (os == null) throw new IllegalStateException("Failed to open write stream");
                    try {
                        cur.compress(Bitmap.CompressFormat.JPEG, 96, os);
                        os.flush();
                    } finally {
                        os.close();
                    }
                    cv.clear();
                    cv.put(MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(itemUri, cv, null, null);
                    ok = true;
                } catch (Throwable t) {
                    err = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
                }

                final boolean finalOk = ok;
                final String finalErr = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        btnSave.setText("Save");
                        updateActionButtons();
                        if (finalOk) {
                            HapticEngine.playReactorIgnite(AiEraserActivity.this, true);
                            L10n.makeToast(AiEraserActivity.this,
                                    "Saved to Gallery (Pictures/RerouteAI)", Toast.LENGTH_LONG).show();
                        } else {
                            L10n.makeToast(AiEraserActivity.this,
                                    "Save error: " + finalErr, Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
        });
    }

    private void shareCurrentPhoto() {
        final Bitmap cur = getCurrentBitmap();
        if (cur == null || isBusy) return;
        isBusy = true;
        updateActionButtons();

        worker.execute(new Runnable() {
            @Override
            public void run() {
                String err = null;
                try {
                    File outFile = ScreenshotProvider.getStudioShareFile(AiEraserActivity.this);
                    FileOutputStream fos = new FileOutputStream(outFile);
                    try {
                        cur.compress(Bitmap.CompressFormat.JPEG, 95, fos);
                        fos.flush();
                    } finally {
                        fos.close();
                    }
                } catch (Throwable t) {
                    err = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
                }

                final String finalErr = err;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        isBusy = false;
                        updateActionButtons();
                        if (finalErr != null) {
                            L10n.makeToast(AiEraserActivity.this, "Export error: " + finalErr, Toast.LENGTH_LONG).show();
                            return;
                        }
                        try {
                            Uri uri = ScreenshotProvider.getStudioShareUri();
                            Intent share = new Intent(Intent.ACTION_SEND);
                            share.setType("image/jpeg");
                            share.putExtra(Intent.EXTRA_STREAM, uri);
                            share.setClipData(ClipData.newRawUri("Reroute_Result.jpg", uri));
                            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(share, "Share photo"));
                        } catch (Throwable t) {
                            L10n.makeToast(AiEraserActivity.this, "No app available to share photo", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        });
    }

    private void refreshCompareChip() {
        if (btnCompare == null) return;
        boolean active = canvasView != null && canvasView.isSplitCompareMode();
        styleSmallToggleChip(btnCompare, active, EliteUiComponents.COL_CYAN_ICE);
        btnCompare.setText(active ? "Shade ✓" : "Before/After");
    }

    private void updateActionButtons() {
        boolean hasImg = getCurrentBitmap() != null;
        // Blur and mosaic run on the CPU, even before the optional model download.
        boolean localPrivacy = privacyModeActive && studioMode == AiPromptPresets.STUDIO_ERASER;
        modelDownloadPanel.setVisibility(suiteReady || localPrivacy ? View.GONE : View.VISIBLE);
        editorControlsPanel.setVisibility(hasImg && (suiteReady || localPrivacy) ? View.VISIBLE : View.GONE);
        studioModeBar.setVisibility(suiteReady ? View.VISIBLE : View.GONE);
        eraserModeBar.setVisibility(suiteReady && studioMode == AiPromptPresets.STUDIO_ERASER
                ? View.VISIBLE : View.GONE);
        openModels.setVisibility(!suiteReady && localPrivacy ? View.VISIBLE : View.GONE);
        usePrivacy.setEnabled(!isBusy);
        tvStatusTelemetry.setVisibility(hasImg || isBusy ? View.VISIBLE : View.GONE);
        btnShare.setVisibility(hasImg ? View.VISIBLE : View.GONE);
        btnSave.setVisibility(historyIndex > 0 ? View.VISIBLE : View.GONE);
        btnCompare.setVisibility(historyIndex > 0 ? View.VISIBLE : View.GONE);
        boolean hasMask = canvasView != null && canvasView.hasMask();
        boolean ultraReady = AiModelManager.isUltraReady(this);
        boolean canUndo = !isBusy && (historyIndex > 0 || (canvasView != null && canvasView.canUndoMask()));
        boolean canRedo = !isBusy && ((historyIndex >= 0 && historyIndex < history.size() - 1)
                || (canvasView != null && canvasView.canRedoMask()));
        boolean canCompare = !isBusy && hasImg && historyIndex > 0;
        boolean canSave = !isBusy && hasImg && historyIndex > 0;
        boolean canShare = !isBusy && hasImg;

        boolean canRunPrimary;
        if (studioMode == AiPromptPresets.STUDIO_ERASER) {
            canRunPrimary = privacyModeActive
                    ? (!isBusy && hasImg && hasMask)
                    : (!isBusy && hasImg && hasMask && AiModelManager.isLamaReady(this));
        } else if (!ultraReady) {
            // Allow tapping CTA to open Ultra AI download dialog directly!
            canRunPrimary = !isBusy && hasImg;
        } else if (studioMode == AiPromptPresets.STUDIO_STYLE) {
            canRunPrimary = !isBusy && hasImg;
        } else {
            canRunPrimary = !isBusy && hasImg && hasMask;
        }

        if (btnUndo != null) {
            btnUndo.setText(historyIndex > 0 ? ("↶ " + historyIndex) : "↶");
        }
        setEnabledAlpha(btnUndo, canUndo);
        setEnabledAlpha(btnRedo, canRedo);
        setEnabledAlpha(btnCompare, canCompare);
        if (!canCompare && canvasView != null && canvasView.isSplitCompareMode()) {
            canvasView.setSplitCompareMode(false);
        }
        refreshCompareChip();
        setEnabledAlpha(btnShare, canShare);
        setEnabledAlpha(btnSave, canSave);
        btnUltraToggle.setVisibility(studioMode == AiPromptPresets.STUDIO_ERASER && !privacyModeActive ? View.VISIBLE : View.GONE);
        setEnabledAlpha(btnClearMask, !isBusy && hasMask);
        setEnabledAlpha(btnAutoSubject, !isBusy && hasImg && AiModelManager.isPeopleReady(this));
        setEnabledAlpha(btnErase, canRunPrimary);

        if (!isBusy) {
            if (studioMode == AiPromptPresets.STUDIO_ERASER) {
                if (privacyModeActive) {
                    btnErase.setText(privacyMosaicStyle ? "Hide (Mosaic)" : "Hide (Blur)");
                } else if (activeMode == AiEraserCanvasView.MODE_PEOPLE) {
                    int sel = canvasView.getSelectedPeopleCount();
                    btnErase.setText(sel > 0 ? ("Erase passersby (" + sel + ")") : "Select a person");
                } else {
                    btnErase.setText("Erase object");
                }
            } else if (!ultraReady) {
                btnErase.setText("Download Ultra AI (1.23 GB) ✦");
            } else if (studioMode == AiPromptPresets.STUDIO_SCENE) {
                btnErase.setText(hasMask ? "Create scene ✦" : "Select person / subject");
            } else if (studioMode == AiPromptPresets.STUDIO_REPLACE) {
                btnErase.setText(hasMask ? "Replace area ✦" : "Select replacement area");
            } else {
                btnErase.setText("Redesign photo ✦");
            }
        }
    }

    private void setEnabledAlpha(View v, boolean enabled) {
        if (v == null) return;
        v.setEnabled(enabled);
        v.setAlpha(enabled ? 1f : 0.34f);
    }

    private TextView createCircleIconBtn(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(EliteUiComponents.COL_INK);
        tv.setTypeface(AppTypography.bold(this));
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0x20FFFFFF);
        bg.setStroke(dpInt(1), 0x26FFFFFF);
        tv.setBackground(bg);
        tv.setLayoutParams(new LinearLayout.LayoutParams(dpInt(36), dpInt(36)));
        tv.setClickable(true);
        EliteUiComponents.attachPressPhysics(tv, 0.92f);
        return tv;
    }

    private TextView createMiniChip(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(11.8f);
        tv.setTypeface(AppTypography.semiBold(this));
        tv.setTextColor(EliteUiComponents.COL_PLATINUM);
        tv.setPadding(dpInt(10), dpInt(6), dpInt(10), dpInt(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpInt(99));
        bg.setColor(0x1AFFFFFF);
        bg.setStroke(dpInt(1), 0x24FFFFFF);
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dpInt(6), 0);
        tv.setLayoutParams(lp);
        tv.setClickable(true);
        EliteUiComponents.attachPressPhysics(tv, 0.95f);
        return tv;
    }

    private TextView createPillBtn(String text, boolean primary) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setTextSize(13.5f);
        tv.setTypeface(primary ? AppTypography.bold(this) : AppTypography.semiBold(this));
        tv.setTextColor(primary ? EliteUiComponents.COL_CTA_INK : EliteUiComponents.COL_INK);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpInt(999));
        if (primary) {
            bg.setColor(EliteUiComponents.COL_CTA_BG);
        } else {
            bg.setColor(0x20FFFFFF);
            bg.setStroke(dpInt(1), 0x2CFFFFFF);
        }
        tv.setBackground(bg);
        tv.setClickable(true);
        EliteUiComponents.attachPressPhysics(tv, 0.96f);
        return tv;
    }

    private void styleOpticalSeekBar(SeekBar sb) {
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setShape(GradientDrawable.RECTANGLE);
        trackBg.setCornerRadius(dpInt(99));
        trackBg.setColor(0x28FFFFFF);
        trackBg.setSize(0, dpInt(4));

        GradientDrawable progFill = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{EliteUiComponents.COL_SAPPHIRE, EliteUiComponents.COL_CYAN_ICE}
        );
        progFill.setShape(GradientDrawable.RECTANGLE);
        progFill.setCornerRadius(dpInt(99));
        progFill.setSize(0, dpInt(4));

        ClipDrawable clipProg = new ClipDrawable(progFill, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{trackBg, clipProg});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        layers.setLayerGravity(0, Gravity.CENTER_VERTICAL);
        layers.setLayerGravity(1, Gravity.CENTER_VERTICAL);
        layers.setLayerHeight(0, dpInt(4));
        layers.setLayerHeight(1, dpInt(4));
        sb.setProgressDrawable(layers);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setSize(dpInt(18), dpInt(18));
        thumb.setColor(0xFFF6F8FC);
        thumb.setStroke(dpInt(2), EliteUiComponents.COL_CYAN_ICE);
        sb.setThumb(thumb);
        sb.setPadding(dpInt(10), 0, dpInt(10), 0);
    }

    private int dpInt(float v) {
        return (int) (v * dp + 0.5f);
    }
}
