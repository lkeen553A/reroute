package dev.reroute.app;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Opt-in confirmation dialog for GitHub Releases update checks. */
final class UpdateChoiceDialog {
    private final Activity host;
    private final boolean on;
    private final float density;

    UpdateChoiceDialog(Activity host, boolean on) {
        this.host = host;
        this.on = on;
        density = host.getResources().getDisplayMetrics().density;
    }

    private int dp(int value) { return Math.round(density * value); }

    private TextView text(String body, float size, int color, boolean strong) {
        TextView view = new TextView(host);
        view.setText(body);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(strong ? AppTypography.semiBold(host) : AppTypography.regular(host));
        view.setLineSpacing(dp(2), 1f);
        view.setIncludeFontPadding(false);
        return view;
    }

    private TextView button(String label, int fill, int ink) {
        TextView btn = text(label, 14f, ink, true);
        btn.setGravity(Gravity.CENTER);
        btn.setMinHeight(dp(48));
        btn.setPadding(dp(6), dp(10), dp(6), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(24));
        bg.setColor(fill);
        btn.setBackground(bg);
        btn.setClickable(true);
        EliteUiComponents.attachPressPhysics(btn, .97f);
        return btn;
    }

    void show(Runnable confirm, Runnable decline) {
        Dialog dialog = new Dialog(host);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.68f);
        ScrollView scroll = new ScrollView(host);
        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(18));
        card.setBackground(new EliteUiComponents.MachinedGlassDrawable(
                density, 24f, 0xff13191e, 0xff0c1014, 0x4834d399, 0x20ffffff, 0x14ffffff));
        LinearLayout header = new LinearLayout(host);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(new EliteUiComponents.MonochromeIconWell(host, EliteUiComponents.ICON_DOWNLOAD_UPDATE, 36, true));
        TextView title = text(on ? "Turn off update checks?" : "GitHub Releases updates", 18, 0xfff3f6f8, true);
        title.setPadding(dp(11), 0, 0, 0);
        title.setAccessibilityHeading(true);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(header);
        TextView intro = text(on
                ? "Reroute will stop checking GitHub Releases for new versions."
                : "Allow Reroute to check GitHub Releases for new versions in the background?",
                15, 0xffe4ece9, false);
        intro.setPadding(0, dp(16), 0, dp(9));
        card.addView(intro);
        TextView hint = text(on
                ? "Your settings stay untouched. You can re-enable update checks at any time."
                : "APK downloads start only when you tap Update. All local features work offline either way.",
                13, 0xffa4b4bc, false);
        card.addView(hint);
        if (!on) {
            LinearLayout toggle = new LinearLayout(host);
            toggle.setMinimumHeight(dp(48));
            toggle.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = text("What is sent?", 14, 0xff6ee7b7, true);
            TextView arrow = text("+", 20, 0xff6ee7b7, false);
            toggle.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            toggle.addView(arrow);
            card.addView(toggle);
            TextView details = text(
                    "Reroute fetches a small public release manifest from GitHub Releases (github.com/lkeen553A/reroute, with fallback to api.github.com) at most once per 24 hours. No installation ID, device fingerprint, usage statistics, or notification content is ever sent.\n\nYour preference stays strictly on your device and can be changed anytime in System → Privacy & permissions.",
                    13, 0xffc0cfd6, false);
            details.setVisibility(View.GONE);
            details.setPadding(0, 0, 0, dp(10));
            card.addView(details);
            toggle.setContentDescription(label.getText());
            toggle.setStateDescription("Collapsed");
            toggle.setOnClickListener(v -> {
                boolean expand = details.getVisibility() != View.VISIBLE;
                details.setVisibility(expand ? View.VISIBLE : View.GONE);
                arrow.setText(expand ? "−" : "+");
                toggle.setStateDescription(expand ? "Expanded" : "Collapsed");
            });
        }
        LinearLayout actions = new LinearLayout(host);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(0, dp(on ? 20 : 6), 0, 0);
        TextView skip = button(on ? "Cancel" : "Keep off", 0xff1e272e, 0xffedf4f2);
        TextView yes = button(on ? "Turn off" : "Allow", 0xff6ee7b7, 0xff062019);
        actions.addView(skip, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = dp(10);
        actions.addView(yes, lp);
        card.addView(actions);
        scroll.addView(card);
        dialog.setContentView(scroll);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnCancelListener(d -> decline.run());
        skip.setOnClickListener(v -> { dialog.dismiss(); decline.run(); });
        yes.setOnClickListener(v -> { dialog.dismiss(); confirm.run(); });
        dialog.show();
        int width = host.getWindowManager().getCurrentWindowMetrics().getBounds().width();
        window.setLayout(Math.min(dp(436), width - dp(32)), -2);
    }
}
