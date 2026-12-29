package dev.reroute.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Optional author support via DonationAlerts only, strictly independent of features and device IDs. */
final class AuthorSupport {
    private AuthorSupport() {}

    private static void openVerifiedUrl(Activity activity, String url) {
        Intent browser = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        browser.addCategory(Intent.CATEGORY_BROWSABLE);
        Intent selector = new Intent(Intent.ACTION_MAIN);
        selector.addCategory(Intent.CATEGORY_APP_BROWSER);
        browser.setSelector(selector);
        try {
            activity.startActivity(browser);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(activity, activity.getString(R.string.author_support_browser_missing), Toast.LENGTH_LONG).show();
        }
    }

    private static void openCommunityUrl(Activity activity, String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.addCategory(Intent.CATEGORY_BROWSABLE);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            openVerifiedUrl(activity, url);
        }
    }

    static void openTelegramChannel(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String tgUrl = AuthorSupportLink.verifiedTelegramChannel(
                activity.getString(R.string.community_telegram_url));
        if (!tgUrl.isEmpty()) {
            openCommunityUrl(activity, tgUrl);
        }
    }

    static void openGitHubRepo(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String ghUrl = AuthorSupportLink.verifiedProjectPage(
                activity.getString(R.string.community_github_url));
        if (!ghUrl.isEmpty()) {
            openCommunityUrl(activity, ghUrl);
        }
    }

    /** Subtle circular glass heart icon for the top header bar next to the status pill. */
    static View createHeaderHeartButton(final Activity activity, float dp, boolean modern) {
        if (!available(activity)) return null;

        if (!modern) {
            EliteUiComponents.MonochromeIconWell btn = new EliteUiComponents.MonochromeIconWell(
                    activity, EliteUiComponents.ICON_HEART, 32, false);
            btn.setContentDescription(activity.getString(R.string.author_support_title));
            btn.setClickable(true);
            btn.setFocusable(true);
            EliteUiComponents.attachPressPhysics(btn, 0.90f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(dp, 32), px(dp, 32));
            lp.setMargins(0, 0, px(dp, 6), 0);
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                HapticEngine.playClick(activity, v);
                showDialog(activity);
            });
            return btn;
        }

        LinearLayout circle = new LinearLayout(activity);
        circle.setOrientation(LinearLayout.HORIZONTAL);
        circle.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(dp, 999));
        bg.setColor(0x8813191D);
        bg.setStroke(Math.max(1, (int) (0.65f * dp + 0.5f)), 0x3834D399);
        circle.setBackground(bg);
        circle.setContentDescription(activity.getString(R.string.author_support_title));
        circle.setClickable(true);
        circle.setFocusable(true);
        EliteUiComponents.attachPressPhysics(circle, 0.92f);

        View glyph = new EliteUiComponents.PureGlyphView(
                activity, EliteUiComponents.ICON_HEART, 16, 0xDD6EE7B7);
        circle.addView(glyph, new LinearLayout.LayoutParams(px(dp, 16), px(dp, 16)));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(dp, 36), px(dp, 36));
        lp.setMarginEnd(px(dp, 8));
        circle.setLayoutParams(lp);
        circle.setOnClickListener(v -> {
            HapticEngine.playClick(activity, v);
            showDialog(activity);
        });
        return circle;
    }

    private static String donationUrl(Activity activity) {
        return AuthorSupportLink.verifiedDonationAlerts(activity.getString(R.string.author_support_donationalerts_url));
    }

    private static boolean available(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed()
                && !donationUrl(activity).isEmpty();
    }

    private static void addChoices(Activity activity, LinearLayout host, float dp, Resources text) {
        TextView intro = new TextView(activity);
        AppTypography.applyBody(intro);
        intro.setTextColor(EliteUiComponents.COL_INK);
        intro.setLineSpacing(px(dp, 2), 1f);
        intro.setText(text.getString(R.string.author_support_body));
        host.addView(intro);

        TextView terms = new TextView(activity);
        AppTypography.applyBody(terms);
        terms.setLineSpacing(px(dp, 2), 1f);
        terms.setText(text.getString(R.string.author_support_terms));
        terms.setPadding(0, px(dp, 7), 0, px(dp, 5));
        host.addView(terms);

        String ghUrl = AuthorSupportLink.verifiedProjectPage(text.getString(R.string.community_github_url));
        if (!ghUrl.isEmpty()) {
            addCommunityRow(activity, host, dp,
                    text.getString(R.string.community_github_title),
                    text.getString(R.string.community_github_summary),
                    ghUrl, true);
        }

        String donation = donationUrl(activity);
        if (!donation.isEmpty()) {
            addMethod(activity, host, dp, "DonationAlerts",
                    text.getString(R.string.author_support_donationalerts_methods), donation);
        }

        addCryptoCopyRow(activity, host, dp, "Bitcoin (BTC)",
                text.getString(R.string.author_support_crypto_btc));
        addCryptoCopyRow(activity, host, dp, "USDT (TRC20 · TRON)",
                text.getString(R.string.author_support_crypto_tron));
        addCryptoCopyRow(activity, host, dp, "TON (Toncoin / USDT-TON)",
                text.getString(R.string.author_support_crypto_ton));
        addCryptoCopyRow(activity, host, dp, "ETH / BNB / USDT (EVM)",
                text.getString(R.string.author_support_crypto_evm));
        addCryptoCopyRow(activity, host, dp, "Solana (SOL / USDC)",
                text.getString(R.string.author_support_crypto_sol));
    }

    private static void addCryptoCopyRow(Activity activity, LinearLayout host, float dp,
                                         String label, String address) {
        if (address == null || address.trim().isEmpty()) return;
        final String cleanAddr = address.trim();
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(dp, 14), px(dp, 10), px(dp, 14), px(dp, 10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF10171C);
        bg.setStroke(Math.max(1, Math.round(dp * .75f)), 0x26FFFFFF);
        bg.setCornerRadius(px(dp, 14));
        row.setBackground(bg);

        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        AppTypography.applyButtonLabel(title, 13.5f);
        title.setTextColor(0xFFF3F6F8);
        title.setText(label);
        labels.addView(title);

        TextView subtitle = new TextView(activity);
        AppTypography.applyCaption(subtitle);
        subtitle.setTypeface(AppTypography.monoSemiBold(activity));
        subtitle.setTextColor(EliteUiComponents.COL_SECONDARY);
        subtitle.setText(cleanAddr);
        subtitle.setSingleLine(true);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        subtitle.setPadding(0, px(dp, 2), px(dp, 8), 0);
        labels.addView(subtitle);
        row.addView(labels, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView copyBadge = new TextView(activity);
        copyBadge.setText("Copy");
        copyBadge.setTextSize(12f);
        copyBadge.setTypeface(AppTypography.medium(activity));
        copyBadge.setTextColor(0xFF6EE7B7);
        copyBadge.setPadding(px(dp, 10), px(dp, 5), px(dp, 10), px(dp, 5));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(px(dp, 999));
        badgeBg.setColor(0xFF152420);
        badgeBg.setStroke(Math.max(1, Math.round(dp * .65f)), 0xFF285E4C);
        copyBadge.setBackground(badgeBg);
        row.addView(copyBadge);

        row.setFocusable(true);
        row.setClickable(true);
        EliteUiComponents.attachPressPhysics(row, 0.97f);
        row.setOnClickListener(v -> {
            HapticEngine.playClick(activity, v);
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, cleanAddr));
                copyBadge.setText("Copied ✓");
                copyBadge.postDelayed(() -> copyBadge.setText("Copy"), 1600L);
                Toast.makeText(activity, label + " · " + activity.getString(R.string.author_support_crypto_copied),
                        Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(dp, 8);
        host.addView(row, lp);
    }

    private static void addMethod(Activity activity, LinearLayout host, float dp,
                                  String name, String description, String url) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(dp, 14), px(dp, 12), px(dp, 14), px(dp, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF152420);
        bg.setStroke(Math.max(1, Math.round(dp * .75f)), 0xFF285E4C);
        bg.setCornerRadius(px(dp, 16));
        row.setBackground(bg);
        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        AppTypography.applyButtonLabel(title, 15f);
        title.setTextColor(0xFFF3F6F8);
        title.setText(name);
        labels.addView(title);
        TextView subtitle = new TextView(activity);
        AppTypography.applyCaption(subtitle);
        subtitle.setTextColor(0xFFA7F3D0);
        subtitle.setText(description);
        subtitle.setPadding(0, px(dp, 2), 0, 0);
        labels.addView(subtitle);
        row.addView(labels, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView arrow = new TextView(activity);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arrow.setText("↗");
        arrow.setTextColor(0xFF6EE7B7);
        arrow.setTextSize(20f);
        row.addView(arrow);
        row.setFocusable(true);
        EliteUiComponents.attachPressPhysics(row, 0.97f);
        row.setOnClickListener(v -> {
            HapticEngine.playClick(activity, v);
            openVerifiedUrl(activity, url);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(dp, 10);
        host.addView(row, lp);
    }

    static void showDialog(final Activity activity) {
        if (!available(activity)) return;

        final float dp = activity.getResources().getDisplayMetrics().density;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setDimAmount(0.76f);
        }

        LinearLayout outer = new LinearLayout(activity);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(px(dp, 16), px(dp, 16), px(dp, 16), px(dp, 16));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(dp, 20), px(dp, 18), px(dp, 20), px(dp, 16));
        card.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                dp, 24f,
                EliteUiComponents.COL_SOLID_SURFACE_TOP, EliteUiComponents.COL_SOLID_SURFACE_BOT,
                0x3C34D399, 0x1EFFFFFF, 0x14FFFFFF
        ));

        TextView title = new TextView(activity);
        Resources text = activity.getResources();
        title.setText(text.getString(R.string.author_support_modal_title));
        AppTypography.applyModalTitle(title);
        card.addView(title);

        title.setPadding(0, 0, 0, px(dp, 10));
        addChoices(activity, card, dp, text);

        TextView close = new TextView(activity);
        close.setText("Close");
        close.setTextSize(12.5f);
        close.setTypeface(AppTypography.medium(activity));
        close.setTextColor(EliteUiComponents.COL_SECONDARY);
        close.setGravity(Gravity.CENTER);
        close.setPadding(px(dp, 12), px(dp, 8), px(dp, 12), px(dp, 4));
        close.setMinHeight(px(dp, 48));
        close.setClickable(true);
        close.setOnClickListener(v -> dialog.dismiss());
        card.addView(close);

        ScrollView sv = new ScrollView(activity);
        sv.setVerticalScrollBarEnabled(false);
        outer.addView(card);
        sv.addView(outer);
        dialog.setContentView(sv);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    static View createCard(Activity activity, float dp, boolean modern) {
        if (!available(activity)) return null;

        LinearLayout content = new LinearLayout(activity);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(px(dp, 16), px(dp, 14), px(dp, 16), px(dp, 16));

        Resources text = activity.getResources();
        addChoices(activity, content, dp, text);

        if (modern) {
            return ModernShellRenderer.createChromaticCollapsibleSheet(activity, dp,
                    EliteUiComponents.ICON_HEART, EliteUiComponents.PAL_EMERALD,
                    text.getString(R.string.author_support_title),
                    text.getString(R.string.author_support_summary), false, content);
        }

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        EliteUiComponents.MachinedGlassDrawable.attachSpatial(card, dp, EliteUiComponents.COL_CARD_RADIUS_DP, false);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, px(dp, 10));
        card.setLayoutParams(cardLp);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(px(dp, 16), px(dp, 13), px(dp, 16), px(dp, 13));
        header.addView(new EliteUiComponents.MonochromeIconWell(activity, EliteUiComponents.ICON_HEART, 34, false));
        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        labelsLp.setMargins(px(dp, 14), 0, px(dp, 8), 0);
        header.addView(labels, labelsLp);
        TextView title = new TextView(activity);
        AppTypography.applyRowTitle(title);
        title.setText(text.getString(R.string.author_support_title));
        labels.addView(title);
        TextView summary = new TextView(activity);
        AppTypography.applyBody(summary);
        summary.setText(text.getString(R.string.author_support_summary));
        labels.addView(summary);
        TextView arrow = new TextView(activity);
        AppTypography.applyRowTitle(arrow);
        arrow.setText("+");
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        header.addView(arrow);

        content.setVisibility(View.GONE);
        header.setFocusable(true);
        header.setClickable(true);
        header.setStateDescription("Collapsed");
        header.setOnClickListener(v -> {
            HapticEngine.playDockTick(activity, v);
            boolean expanded = content.getVisibility() != View.VISIBLE;
            content.setVisibility(expanded ? View.VISIBLE : View.GONE);
            arrow.setText(expanded ? "−" : "+");
            header.setStateDescription(expanded ? "Expanded" : "Collapsed");
        });
        card.addView(header);
        card.addView(content);
        return card;
    }

    /** Always-visible bottom community links card (Telegram @reroute_app + Official F-Droid Repo). */
    static View createCommunityFooter(final Activity activity, float dp, boolean modern) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;
        Resources res = activity.getResources();
        String ghUrl = AuthorSupportLink.verifiedProjectPage(res.getString(R.string.community_github_url));
        String tgUrl = AuthorSupportLink.verifiedTelegramChannel(res.getString(R.string.community_telegram_url));
        String fdroidUrl = AuthorSupportLink.verifiedProjectPage(res.getString(R.string.community_fdroid_url));
        if (ghUrl.isEmpty() && tgUrl.isEmpty() && fdroidUrl.isEmpty()) return null;

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(px(dp, 14), px(dp, 6), px(dp, 14), px(dp, 14));
        if (modern) {
            EliteUiComponents.MachinedGlassDrawable.attachSpatial(card, dp, 22f, false);
        } else {
            EliteUiComponents.MachinedGlassDrawable.attachSpatial(card, dp, EliteUiComponents.COL_CARD_RADIUS_DP, false);
        }
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, px(dp, 2), 0, px(dp, 10));
        card.setLayoutParams(cardLp);

        if (!ghUrl.isEmpty()) {
            addCommunityRow(activity, card, dp,
                    res.getString(R.string.community_github_title),
                    res.getString(R.string.community_github_summary),
                    ghUrl, true);
        }
        if (!tgUrl.isEmpty()) {
            addCommunityRow(activity, card, dp,
                    res.getString(R.string.community_telegram_title),
                    res.getString(R.string.community_telegram_summary),
                    tgUrl, false);
        }
        if (!fdroidUrl.isEmpty()) {
            addCommunityRow(activity, card, dp,
                    res.getString(R.string.community_fdroid_title),
                    res.getString(R.string.community_fdroid_summary),
                    fdroidUrl, false);
        }
        return card;
    }

    private static void addCommunityRow(Activity activity, LinearLayout host, float dp,
                                        String name, String description, String url, boolean accent) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(dp, 14), px(dp, 12), px(dp, 14), px(dp, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(accent ? 0xFF152420 : 0xFF12181D);
        bg.setStroke(Math.max(1, Math.round(dp * .75f)), accent ? 0xFF285E4C : 0x26FFFFFF);
        bg.setCornerRadius(px(dp, 16));
        row.setBackground(bg);

        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(activity);
        AppTypography.applyButtonLabel(title, 14.5f);
        title.setTextColor(0xFFF3F6F8);
        title.setText(name);
        labels.addView(title);

        TextView subtitle = new TextView(activity);
        AppTypography.applyCaption(subtitle);
        subtitle.setTextColor(accent ? 0xFFA7F3D0 : EliteUiComponents.COL_SECONDARY);
        subtitle.setText(description);
        subtitle.setPadding(0, px(dp, 2), 0, 0);
        labels.addView(subtitle);
        row.addView(labels, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView arrow = new TextView(activity);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        arrow.setText("↗");
        arrow.setTextColor(accent ? 0xFF6EE7B7 : EliteUiComponents.COL_SECONDARY);
        arrow.setTextSize(19f);
        row.addView(arrow);

        row.setFocusable(true);
        EliteUiComponents.attachPressPhysics(row, 0.97f);
        row.setOnClickListener(v -> {
            HapticEngine.playClick(activity, v);
            openCommunityUrl(activity, url);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(dp, 8);
        host.addView(row, lp);
    }

    private static int px(float dp, int value) {
        return Math.round(dp * value);
    }
}
