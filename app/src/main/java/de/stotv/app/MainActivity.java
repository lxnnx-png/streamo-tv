package de.stotv.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Paint;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Message;
import android.os.SystemClock;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int BG = 0xFF171717;
    private static final int PANEL = 0xFA1C1C1C;
    private static final int CONTROL = 0xFF292929;
    private static final int BORDER = 0xFF4A4A4A;
    private static final int MUTED = 0xFFC1C1C1;
    private static final int ACCENT = 0xFFF0F0F0;
    private FrameLayout root, content, errorPanel, chrome, fullScreenHost;
    private PortalChooser portalChooser;
    private String openingPortal;
    private List<WebsiteShortcut> websiteShortcuts;
    private volatile String activeShortcut;
    private LinearLayout toolbar, browserDock;
    private MenuBackdrop menuBackdrop;
    private WebView web;
    private WebView playerWeb;
    private FrameLayout playerHolder;
    private String seriesProviderUrl, interceptedFilmoUrl, openedPlayerUrl;
    private boolean playerExpanded, playerProbePending;
    private float playerAspect = 16f / 9f;
    private boolean playerAspectKnown, playerAspectPending;
    private int playerLeft, playerTop, playerWidth, playerHeight;
    private final Runnable playerProbe = new Runnable() {
        @Override public void run() {
            if (web == null || isFinishing()) return;
            inspectEmbeddedPlayer();
            inspectVideoAspect();
            root.postDelayed(this, 800);
        }
    };
    private ProgressBar progress;
    private TextView status;
    private Button modeButton;
    private Cursor cursor;
    private View fullScreen;
    private WebChromeClient.CustomViewCallback fullScreenCallback;
    private SharedPreferences prefs;
    private volatile String home;
    private String navigationScript, playerScript, adFilterScript;
    private boolean pointerMode, failed, keyboardVisible, menuVisible, playerFocused;
    private boolean centerPending, centerHeld;
    private float pointerX, pointerY;
    private final Runnable holdCenter = () -> {
        if (centerPending) { centerHeld = true; togglePlayerFullscreen(); }
    };

    @Override protected void attachBaseContext(Context base) {
        String language = base.getSharedPreferences("tv", MODE_PRIVATE).getString("language", "de");
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(language));
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        immersive();
        prefs = getSharedPreferences("tv", MODE_PRIVATE);
        home = prefs.getString("home", UrlPolicy.IP_HOME);
        websiteShortcuts = WebsiteShortcut.read(prefs.getString("websiteShortcuts", "[]"));
        activeShortcut = state == null ? null : state.getString("activeShortcut");
        pointerMode = prefs.getBoolean("pointer", false);
        navigationScript = readAsset("tv-navigation.js");
        playerScript = readAsset("tv-player.js");
        adFilterScript = readAsset("tv-ad-filter.js");

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        content = new FrameLayout(this);
        root.addView(content, match());
        setContentView(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            Rect visible = new Rect();
            Point screen = new Point();
            root.getWindowVisibleDisplayFrame(visible);
            getWindowManager().getDefaultDisplay().getRealSize(screen);
            boolean wasVisible = keyboardVisible;
            keyboardVisible = screen.y - visible.bottom > dp(120);
            if (wasVisible && !keyboardVisible && web != null)
                js("document.activeElement && document.activeElement.blur()");
        });

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        web.setFocusable(true); web.setFocusableInTouchMode(true);
        content.addView(web, match());
        cursor = new Cursor();
        content.addView(cursor, match());
        cursor.setVisibility(pointerMode ? View.VISIBLE : View.GONE);

        // Keep the WebView attached and at full size even while Chromium presents a video surface.
        fullScreenHost = new FrameLayout(this);
        fullScreenHost.setBackgroundColor(Color.BLACK);
        fullScreenHost.setVisibility(View.GONE);
        root.addView(fullScreenHost, match());
        chrome = new FrameLayout(this);
        chrome.setVisibility(View.GONE);
        root.addView(chrome, match());
        buildBrowserMenu();
        updateStatus();

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUseWideViewPort(true);
        // Overview zoom can leave hardware video surfaces using the scaled inline dimensions.
        settings.setLoadWithOverviewMode(false);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new BrowserClient());
        web.setWebChromeClient(new BrowserChrome());
        web.setDownloadListener((url, agent, disposition, mime, length) ->
                toast(getString(R.string.downloads)));
        content.post(() -> {
            pointerX = content.getWidth() / 2f; pointerY = content.getHeight() / 2f;
            cursor.invalidate();
        });
        if (state == null || state.getBoolean("portalChooserOpen") || web.restoreState(state) == null) {
            showPortalChooser();
            if (state == null) portalChooser.playIntro();
        } else {
            web.requestFocus();
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_MAIN.equals(intent.getAction())) {
            showPortalChooser();
            portalChooser.playIntro();
        }
    }

    private void showPortalChooser() {
        if (portalChooser != null) {
            portalChooser.focusFirstCard();
            return;
        }
        cancelCenterHold();
        hideFullScreen();
        closeEmbeddedPlayer();
        setMenuVisible(false);
        openingPortal = null;
        activeShortcut = null;
        if (web.getUrl() != null) {
            web.stopLoading();
            web.loadUrl("about:blank");
        }
        content.setVisibility(View.INVISIBLE);
        portalChooser = new PortalChooser(this, home, websiteShortcuts, this::openPortal,
                this::openShortcut, this::addWebsiteDialog, this::confirmShortcutRemoval, this::chooseLanguage);
        root.addView(portalChooser, match());
        portalChooser.focusFirstCard();
    }

    private void chooseLanguage() {
        String current = prefs.getString("language", "de");
        Dialog dialog = new Dialog(this);
        LinearLayout panel = dialogPanel(getString(R.string.language));
        Button german = languageOption(dialog, "Deutsch", "de", R.drawable.flag_de, current);
        Button english = languageOption(dialog, "English", "en", R.drawable.flag_gb, current);
        panel.addView(german, menuRow(52, 16));
        panel.addView(english, menuRow(52, 8));
        addDialogActions(panel, dialog, null);
        showMenuDialog(dialog, panel, "en".equals(current) ? english : german);
    }

    private Button languageOption(Dialog dialog, String label, String code, int flag, String current) {
        boolean active = code.equals(current);
        Button option = menuAction(active ? getString(R.string.active_language, label) : label, () -> {
            dialog.dismiss();
            if (!active) {
                prefs.edit().putString("language", code).apply();
                recreate();
            }
        });
        option.setSelected(active);
        option.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        option.setCompoundDrawablesRelativeWithIntrinsicBounds(flag, 0, 0, 0);
        option.setCompoundDrawablePadding(dp(13));
        return option;
    }

    private void openPortal(String address) {
        openAddress(address, null);
    }

    private void openShortcut(WebsiteShortcut shortcut) {
        openAddress(shortcut.url, shortcut.url);
    }

    private void openAddress(String address, String shortcutScope) {
        if (portalChooser != null) {
            portalChooser.dismissIntro();
            root.removeView(portalChooser);
            portalChooser = null;
        }
        content.setVisibility(View.VISIBLE);
        setMenuVisible(false);
        openingPortal = address;
        activeShortcut = shortcutScope;
        web.loadUrl(address);
        web.requestFocus();
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toString(StandardCharsets.UTF_8.name());
        } catch (Exception e) { throw new IllegalStateException("TV-Navigation fehlt", e); }

    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void buildBrowserMenu() {
        menuBackdrop = new MenuBackdrop(this);
        chrome.addView(menuBackdrop, match());
        View shade = new View(this);
        shade.setBackgroundColor(0x39000000);
        shade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        chrome.addView(shade, match());

        browserDock = new LinearLayout(this);
        browserDock.setOrientation(LinearLayout.VERTICAL);
        browserDock.setPadding(dp(13), dp(10), dp(13), dp(9));
        browserDock.setBackground(rounded(0xFA151515, 22, 0xFF3D3D3D));
        browserDock.setElevation(dp(10));

        toolbar = new LinearLayout(this);
        modeButton = dockAction(pointerMode ? R.string.mouse_on : R.string.mouse_off,
                R.drawable.dock_pointer, this::toggleMode);
        modeButton.setSelected(pointerMode);
        Button[] actions = {
                modeButton,
                dockAction(R.string.reload, R.drawable.dock_reload, () -> { setMenuVisible(false); web.reload(); }),
                dockAction(R.string.fullscreen, R.drawable.dock_fullscreen, this::togglePlayerFullscreen),
                dockAction(R.string.providers, R.drawable.dock_services, this::showPortalChooser),
                dockAction(R.string.address, R.drawable.dock_address, this::addressDialog),
                dockAction(R.string.help, R.drawable.dock_help, this::help)
        };
        for (int i = 0; i < actions.length; i++) {
            Button action = actions[i];
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(0, -1, i == 2 ? 1.3f : 1f);
            if (i > 0) slot.setMarginStart(dp(4));
            toolbar.addView(action, slot);
        }
        browserDock.addView(toolbar, menuRow(65, 0));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
        browserDock.addView(progress, menuRow(2, 5));

        status = menuText("", 11, MUTED, false);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(4), 0, dp(4), 0);
        browserDock.addView(status, menuRow(-2, 3));

        int screenWidth = getResources().getConfiguration().screenWidthDp;
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(
                dp(Math.min(720, screenWidth - 48)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        position.bottomMargin = dp(26);
        chrome.addView(browserDock, position);
    }

    private Button dockAction(int label, int icon, Runnable action) {
        Button button = menuAction(getString(label), action);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(3), dp(9), dp(3), dp(5));
        button.setTextSize(12);
        button.setIncludeFontPadding(false);
        button.setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0);
        button.setCompoundDrawablePadding(dp(4));

        int[] pressed = {android.R.attr.state_pressed};
        int[] focused = {android.R.attr.state_focused};
        int[] selected = {android.R.attr.state_selected};
        StateListDrawable background = new StateListDrawable();
        background.addState(pressed, rounded(0xFFCFCFCF, 13, ACCENT));
        background.addState(focused, rounded(ACCENT, 13, ACCENT));
        background.addState(selected, rounded(0xFF303030, 13, 0xFF5C5C5C));
        background.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
        button.setBackground(background);
        ColorStateList colors = new ColorStateList(
                new int[][]{pressed, focused, selected, new int[0]}, new int[]{BG, BG, ACCENT, MUTED});
        button.setTextColor(colors);
        button.setCompoundDrawableTintList(colors);
        return button;
    }

    private Button button(String label, Runnable action) {
        Button button = menuAction(label, action);
        LinearLayout.LayoutParams spacing = new LinearLayout.LayoutParams(-2, dp(42));
        spacing.setMargins(dp(3), 0, dp(3), 0);
        button.setLayoutParams(spacing);
        return button;
    }

    private Button menuAction(String label, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(dp(8), dp(2), dp(8), dp(2));
        button.setMaxLines(2);
        button.setEllipsize(TextUtils.TruncateAt.END);
        button.setStateListAnimator(null);
        button.setBackgroundTintList(null);
        button.setBackground(menuBackground(CONTROL, 9));
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private TextView menuText(String label, int size, int color, boolean medium) {
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return text;
    }

    private GradientDrawable rounded(int fill, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        shape.setStroke(dp(stroke == ACCENT ? 2 : 1), stroke);
        return shape;
    }

    private StateListDrawable menuBackground(int fill, int radius) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, rounded(0xFF565656, radius, ACCENT));
        states.addState(new int[]{android.R.attr.state_focused}, rounded(0xFF404040, radius, ACCENT));
        states.addState(new int[]{android.R.attr.state_selected}, rounded(0xFF353535, radius, 0xFF858585));
        states.addState(new int[0], rounded(fill, radius, BORDER));
        return states;
    }

    private LinearLayout.LayoutParams menuRow(int height, int margin) {
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
        row.topMargin = dp(margin);
        return row;
    }

    private LinearLayout dialogPanel(String title) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(18), dp(22), dp(18));
        panel.addView(menuText(title, 24, ACCENT, true));
        return panel;
    }

    private void addDialogActions(LinearLayout panel, Dialog dialog, Button primary) {
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.END);
        Button cancel = menuAction(getString(R.string.cancel), dialog::dismiss);
        cancel.setPadding(dp(16), 0, dp(16), 0);
        actions.addView(cancel, new LinearLayout.LayoutParams(-2, dp(44)));
        if (primary != null) {
            primary.setPadding(dp(16), 0, dp(16), 0);
            primary.setSelected(true);
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(-2, dp(44));
            slot.setMarginStart(dp(8));
            actions.addView(primary, slot);
        }
        panel.addView(actions, menuRow(-2, 18));
    }

    private void showMenuDialog(Dialog dialog, LinearLayout panel, View initialFocus) {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(rounded(PANEL, 16, BORDER));
        scroll.addView(panel);
        dialog.setContentView(scroll);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        initialFocus.requestFocus();
        dialog.show();
        int screenWidth = getResources().getConfiguration().screenWidthDp;
        window.setLayout(dp(Math.min(448, screenWidth - 40)), -2);
    }

    private void setMenuVisible(boolean visible) {
        boolean opening = visible && !menuVisible;
        if (opening) menuBackdrop.capture(getWindow(), root);

        menuVisible = visible;
        chrome.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) {
            if (opening) {
                browserDock.animate().cancel();
                browserDock.setTranslationY(dp(8));
                browserDock.setAlpha(.75f);
                browserDock.animate().translationY(0).alpha(1f).setDuration(150).start();
            }
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(web.getWindowToken(), 0);
            js("document.activeElement && document.activeElement.blur()");
            modeButton.requestFocus();
        } else {
            menuBackdrop.clear();
            browserDock.animate().cancel();
            if (fullScreen != null) fullScreen.requestFocus();
            else web.requestFocus();
        }
    }

    private void togglePlayerFullscreen() {
        setMenuVisible(false);
        if (fullScreen != null) { hideFullScreen(); return; }
        if (playerWeb != null) {
            playerExpanded = !playerExpanded;
            layoutPlayer();
            playerWeb.requestFocus();
            return;
        }
        web.evaluateJavascript("window.__tvPlayer ? window.__tvPlayer.toggle() : 'missing'", result -> {
            playerFocused = "\"entered\"".equals(result);
            js("window.__tvNav && window.__tvNav.clear()");
            if ("\"missing\"".equals(result)) toast(getString(R.string.missing));
            immersive();
        });
    }

    private void updateStatus() {
        String host = web == null ? UrlPolicy.host(home) : UrlPolicy.host(web.getUrl());
        status.setText((host.isEmpty() ? UrlPolicy.host(home) : host)
                + (pointerMode ? getString(R.string.mouse_hint) : getString(R.string.nav_hint))
                + getString(R.string.menu_hint));
    }

    private void toggleMode() {
        pointerMode = !pointerMode;
        prefs.edit().putBoolean("pointer", pointerMode).apply();
        modeButton.setText(pointerMode ? getString(R.string.mouse_on) : getString(R.string.mouse_off));
        modeButton.setSelected(pointerMode);
        cursor.setVisibility(pointerMode ? View.VISIBLE : View.GONE);
        js("window.__tvNav && window.__tvNav.clear()");
        updateStatus();
        setMenuVisible(false);
        toast(pointerMode ? getString(R.string.mouse_toast) : getString(R.string.nav_toast));
    }

    private void help() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.brand_name) + getString(R.string.remote))
                .setMessage(getString(R.string.help_body))
                .setPositiveButton(getString(R.string.lets_go), (d, w) -> web.requestFocus()).show();
    }

    private void addressDialog() {
        EditText input = new EditText(this);
        input.setSingleLine(true); input.setText(home); input.selectAll();
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        input.setPadding(dp(20), dp(14), dp(20), dp(14));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(getString(R.string.sto_address))
                .setMessage(getString(R.string.sto_note))
                .setView(input).setPositiveButton(getString(R.string.save), null)
                .setNeutralButton(getString(R.string.use_ip), (d, w) -> confirmIp())
                .setNegativeButton(getString(R.string.cancel), null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try {
                String url = UrlPolicy.normalize(input.getText().toString());
                if (url.startsWith("http:")) { dialog.dismiss(); confirmIp(); }
                else { setHome(url); dialog.dismiss(); }
            } catch (IllegalArgumentException e) { input.setError(getString(R.string.invalid_address)); }
        }));
        dialog.show();
    }

    private void addWebsiteDialog() {
        Dialog dialog = new Dialog(this);
        LinearLayout panel = dialogPanel(getString(R.string.add_site));
        EditText address = shortcutField(panel, R.string.https_address, "https://example.com",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, EditorInfo.IME_ACTION_NEXT);
        EditText name = shortcutField(panel, R.string.optional_name, null,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, EditorInfo.IME_ACTION_DONE);
        address.setNextFocusForwardId(name.getId());
        Button add = menuAction(getString(R.string.add), () -> {
            try {
                WebsiteShortcut shortcut = new WebsiteShortcut(name.getText().toString(), address.getText().toString());
                if (websiteShortcuts.stream().anyMatch(existing -> existing.url.equals(shortcut.url))) {
                    address.requestFocus();
                    address.setError(getString(R.string.duplicate));
                    return;
                }
                websiteShortcuts.add(shortcut);
                saveWebsiteShortcuts();
                dialog.dismiss();
                if (portalChooser != null) portalChooser.addShortcut(shortcut, this::openShortcut);
            } catch (IllegalArgumentException e) {
                address.requestFocus();
                address.setError(getString(R.string.invalid_address));
            }
        });
        addDialogActions(panel, dialog, add);
        showMenuDialog(dialog, panel, address);
    }

    private EditText shortcutField(LinearLayout panel, int label, String hint, int inputType, int imeAction) {
        EditText input = new EditText(this);
        input.setId(View.generateViewId());
        input.setSingleLine(true);
        input.setInputType(inputType);
        input.setImeOptions(imeAction);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED);
        input.setHint(hint);
        input.setTextSize(16);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setBackgroundTintList(null);
        input.setBackground(menuBackground(0xFF171717, 9));
        TextView title = menuText(getString(label), 14, MUTED, true);
        title.setLabelFor(input.getId());
        panel.addView(title, menuRow(-2, 12));
        panel.addView(input, menuRow(46, 4));
        return input;
    }

    private void confirmShortcutRemoval(WebsiteShortcut shortcut) {
        new AlertDialog.Builder(this).setTitle(getString(R.string.remove_title))
                .setMessage(getString(R.string.remove_question, shortcut.name))
                .setPositiveButton(getString(R.string.remove), (dialog, button) -> {
                    if (!websiteShortcuts.remove(shortcut)) return;
                    saveWebsiteShortcuts();
                    if (portalChooser != null) portalChooser.removeShortcut(shortcut);
                })
                .setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void saveWebsiteShortcuts() {
        prefs.edit().putString("websiteShortcuts", WebsiteShortcut.write(websiteShortcuts)).apply();
    }

    private void confirmIp() {
        new AlertDialog.Builder(this).setTitle(getString(R.string.ip_title))
                .setMessage(getString(R.string.ip_note))
                .setPositiveButton(getString(R.string.open_ip), (d, w) -> setHome(UrlPolicy.IP_HOME))
                .setNegativeButton(getString(R.string.cancel), null).show();
    }

    private void setHome(String url) {
        home = url;
        prefs.edit().putString("home", home).apply();
        openPortal(home);
    }

    private void js(String code) { web.evaluateJavascript(code, null); }

    private WebView activeWeb() {
        return playerWeb != null && playerWeb.hasFocus() ? playerWeb : web;
    }

    /* Fire TV's Amazon WebView can render a video in a nested iframe behind the page.
       Render the selected provider in its own WebView at the original frame's bounds. */
    private void inspectEmbeddedPlayer() {
        if (playerProbePending || !AdFilter.isContentSite(web.getUrl(), home)) return;
        playerProbePending = true;
        final String pageUrl = web.getUrl();
        boolean film = AdFilter.isFilmSite(pageUrl);
        if (!film && seriesProviderUrl == null) {
            playerProbePending = false;
            return;
        }
        String script = "(function(){var modal=Array.from(document.querySelectorAll('.modal.show,[role=dialog]')).some(function(e){var s=getComputedStyle(e),r=e.getBoundingClientRect();return s.display!=='none'&&s.visibility!=='hidden'&&r.width>0&&r.height>0});if(modal)return {modal:true};var f=document.querySelector('iframe[data-stotv-src]');"
                + "if(!f){f=Array.from(document.querySelectorAll('iframe')).find(function(e){"
                + "try{var u=new URL(e.src,location.href),r=e.getBoundingClientRect();"
                + "return r.width>100&&r.height>60&&("
                + (film ? "e.hasAttribute('data-provider-frame-iframe')&&u.protocol==='https:'"
                        : "e.id==='player-iframe'")
                + ");}catch(x){return false}})}"
                + "if(!f" + (film ? "||!f.getClientRects().length" : "") + ")return null;"
                + "var r=f.getBoundingClientRect();return {url:f.getAttribute('data-stotv-src')||f.src,"
                + "current:f.src,marked:f.hasAttribute('data-stotv-src'),x:r.x,y:r.y,w:r.width,h:r.height,vw:innerWidth,vh:innerHeight};})()";
        web.evaluateJavascript(script, result -> {
            playerProbePending = false;
            if (web == null || !pageUrl.equals(web.getUrl())) return;
            try {
                Object decoded = new JSONTokener(result).nextValue();
                if (!(decoded instanceof JSONObject)) { if (playerWeb != null) closeEmbeddedPlayer(); return; }
                JSONObject frame = (JSONObject) decoded;
                if (frame.optBoolean("modal")) { if (playerHolder != null) playerHolder.setVisibility(View.INVISIBLE); return; }
                if (frame.optBoolean("marked") && !"about:blank".equals(frame.optString("current"))) {
                    if (!film && java.util.Objects.equals(seriesProviderUrl, openedPlayerUrl)) seriesProviderUrl = null;
                    closeEmbeddedPlayer();
                    js("document.querySelectorAll('iframe[data-stotv-src]').forEach(function(f){f.removeAttribute('data-stotv-src')})");
                    return;
                }
                String frameUrl = frame.getString("url");
                if (film && !frameUrl.equals(openedPlayerUrl)
                        && !FilmoPlayback.usesOpenUrl(frameUrl, interceptedFilmoUrl)) return;
                String url = film ? frameUrl : seriesProviderUrl;
                if (url == null || !url.startsWith("https://") || AdFilter.blocksRequest(UrlPolicy.host(url))) return;
                float scaleX = (float) (web.getWidth() / frame.getDouble("vw"));
                float scaleY = (float) (web.getHeight() / frame.getDouble("vh"));
                playerLeft = Math.round((float) frame.getDouble("x") * scaleX);
                playerTop = Math.round((float) frame.getDouble("y") * scaleY);
                playerWidth = Math.max(1, Math.round((float) frame.getDouble("w") * scaleX));
                playerHeight = Math.max(1, Math.round((float) frame.getDouble("h") * scaleY));
                if (playerWeb != null && !url.equals(openedPlayerUrl)) closeEmbeddedPlayer();
                if (!playerAspectKnown) playerAspect = (float) playerWidth / playerHeight;
                if (playerWeb == null) {
                    if (film) interceptedFilmoUrl = null;
                    openEmbeddedPlayer(url, pageUrl, frameUrl);
                }
                if (playerWeb != null) layoutPlayer();
            } catch (Exception ignored) { /* A page may be changing while it is measured. */ }
        });
    }

    private void inspectVideoAspect() {
        if (playerWeb == null || playerAspectPending) return;
        playerAspectPending = true;
        WebView target = playerWeb;
        target.evaluateJavascript("(function(){var videos=Array.from(document.querySelectorAll('video'))"
                + ".filter(function(v){return v.videoWidth&&v.videoHeight&&v.getClientRects().length});"
                + "var v=videos.find(function(v){return !v.paused&&!v.ended})||videos[0];"
                + "return v?v.videoWidth/v.videoHeight:null})()", result -> {
            playerAspectPending = false;
            if (target != playerWeb || result == null || "null".equals(result)) return;
            try {
                float ratio = Float.parseFloat(result);
                if (ratio >= 0.5f && ratio <= 3f && (!playerAspectKnown || Math.abs(playerAspect - ratio) > 0.01f)) {
                    playerAspectKnown = true; playerAspect = ratio; layoutPlayer();
                }
            } catch (NumberFormatException ignored) { }
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void openEmbeddedPlayer(String url, String pageUrl, String frameUrl) {
        if (playerWeb != null) return;
        openedPlayerUrl = url;
        js("(function(){var u=" + JSONObject.quote(frameUrl)
                + ", f=document.querySelector("
                + JSONObject.quote(AdFilter.isFilmSite(pageUrl) ? "iframe[data-provider-frame-iframe]" : "iframe#player-iframe")
                + ");if(f&&f.src===u&&!f.hasAttribute('data-stotv-src'))"
                + "{f.setAttribute('data-stotv-src',u);f.src='about:blank';}})()");
        playerHolder = new FrameLayout(this);
        playerHolder.setBackgroundColor(Color.BLACK);
        playerWeb = new WebView(this);
        playerWeb.setBackgroundColor(Color.BLACK);
        WebSettings s = playerWeb.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true); s.setLoadWithOverviewMode(false);
        s.setSupportZoom(false); s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false);
        s.setSupportMultipleWindows(true); s.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(playerWeb, true);
        playerWeb.setWebViewClient(new FilteredClient() {
            private volatile String providerPage = AdFilter.isContentSite(url, home) ? null : url;

            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) return false;
                String next = request.getUrl().toString();
                if (AdFilter.isContentSite(next, home) && !next.equals(url)) return true;
                String current = providerPage != null ? providerPage : view.getUrl();
                if (AdFilter.isVoeMirrorNavigation(next, current) && "GET".equals(request.getMethod())) {
                    // Launch the exact mirror selected by VOE as a top-level page with its referrer.
                    providerPage = next;
                    view.post(() -> {
                        if (view == playerWeb && next.equals(providerPage))
                            view.loadUrl(next, Collections.singletonMap("Referer", current));
                    });
                    return true;
                }
                return !AdFilter.allowsPlayerNavigation(next, home, providerPage, request.isRedirect());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                // WebView does not route POST navigations through shouldOverrideUrlLoading.
                if (request.isForMainFrame() && "POST".equals(request.getMethod())
                        && !AdFilter.allowsPlayerNavigation(request.getUrl().toString(), home, providerPage, false))
                    return emptyResponse();
                return super.shouldInterceptRequest(view, request);
            }
            @Override public void onPageStarted(WebView view, String loaded, Bitmap icon) {
                if (loaded.startsWith("https://") && !AdFilter.isContentSite(loaded, home)) providerPage = loaded;
            }
            @Override public void onPageCommitVisible(WebView view, String loaded) {
                view.evaluateJavascript(adFilterScript, null);
            }
            @Override public void onPageFinished(WebView view, String loaded) {
                view.evaluateJavascript(adFilterScript, null);
                view.evaluateJavascript(navigationScript, null);
                view.evaluateJavascript(playerScript, null);
                CookieManager.getInstance().flush();
            }
        });
        playerWeb.setWebChromeClient(new BrowserChrome());
        playerHolder.addView(playerWeb, match());
        content.addView(playerHolder, new FrameLayout.LayoutParams(1, 1));
        cursor.bringToFront();
        layoutPlayer();
        if (AdFilter.isFilmSite(pageUrl)) {
            playerWeb.loadUrl(url);
        } else {
            android.net.Uri site = android.net.Uri.parse(pageUrl);
            playerWeb.loadUrl(url, Collections.singletonMap("Referer", site.getScheme() + "://" + site.getHost() + "/"));
        }
    }

    private void layoutPlayer() {
        if (playerWeb == null || playerHolder == null) return;
        if (playerExpanded) {
            playerHolder.setVisibility(View.VISIBLE);
            FrameLayout.LayoutParams outer = (FrameLayout.LayoutParams) playerHolder.getLayoutParams();
            if (outer.width != -1 || outer.height != -1 || outer.leftMargin != 0 || outer.topMargin != 0) playerHolder.setLayoutParams(match());
            int width = content.getWidth(), height = content.getHeight();
            if (width <= 0 || height <= 0) return;
            int videoWidth = Math.min(width, Math.round(height * playerAspect));
            int videoHeight = Math.min(height, Math.round(width / playerAspect));
            FrameLayout.LayoutParams inner = (FrameLayout.LayoutParams) playerWeb.getLayoutParams();
            if (inner.width != videoWidth || inner.height != videoHeight || inner.gravity != android.view.Gravity.CENTER)
                playerWeb.setLayoutParams(new FrameLayout.LayoutParams(videoWidth, videoHeight, android.view.Gravity.CENTER));
        } else {
            boolean visible = playerLeft < content.getWidth() && playerTop < content.getHeight()
                    && playerLeft + playerWidth > 0 && playerTop + playerHeight > 0;
            playerHolder.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
            FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) playerHolder.getLayoutParams();
            if (params.width != playerWidth || params.height != playerHeight || params.leftMargin != playerLeft || params.topMargin != playerTop) {
                FrameLayout.LayoutParams updated = new FrameLayout.LayoutParams(playerWidth, playerHeight);
                updated.leftMargin = playerLeft; updated.topMargin = playerTop;
                playerHolder.setLayoutParams(updated);
            }
            int videoWidth = Math.min(playerWidth, Math.round(playerHeight * playerAspect));
            int videoHeight = Math.min(playerHeight, Math.round(playerWidth / playerAspect));
            FrameLayout.LayoutParams inner = (FrameLayout.LayoutParams) playerWeb.getLayoutParams();
            if (inner.width != videoWidth || inner.height != videoHeight || inner.gravity != android.view.Gravity.CENTER)
                playerWeb.setLayoutParams(new FrameLayout.LayoutParams(videoWidth, videoHeight, android.view.Gravity.CENTER));
        }
    }

    private void closeEmbeddedPlayer() {
        if (playerWeb == null) return;
        playerWeb.stopLoading(); playerHolder.removeView(playerWeb); playerWeb.destroy();
        content.removeView(playerHolder); playerWeb = null; playerHolder = null; playerExpanded = false; playerAspectKnown = false; playerAspectPending = false;
        openedPlayerUrl = null;
    }

    private void move(String direction) {
        activeWeb().evaluateJavascript("window.__tvNav ? window.__tvNav.move(" + JSONObject.quote(direction)
                + ") : 'unavailable'", result -> {
            if ("\"unavailable\"".equals(result)) toast(getString(R.string.loading));
        });
    }

    private void select() {
        if (pointerMode) { tap(pointerX, pointerY); return; }
        WebView active = activeWeb();
        active.evaluateJavascript("window.__tvNav ? window.__tvNav.select() : null", value -> {
            try {
                Object decoded = new JSONTokener(value).nextValue();
                if (!(decoded instanceof JSONObject)) return;
                JSONObject p = (JSONObject) decoded;
                float x = (float) (p.getDouble("x") * active.getWidth() / p.getDouble("w"));
                float y = (float) (p.getDouble("y") * active.getHeight() / p.getDouble("h"));
                if (active == playerWeb) { x += playerHolder.getLeft() + playerWeb.getLeft(); y += playerHolder.getTop() + playerWeb.getTop(); }
                tap(x, y);
            } catch (Exception ignored) { toast(getString(R.string.use_mouse)); }
        });
    }

    private void tap(float x, float y) {
        WebView target = web;
        if (playerWeb != null && playerHolder.getVisibility() == View.VISIBLE) {
            int left = playerHolder.getLeft() + playerWeb.getLeft();
            int top = playerHolder.getTop() + playerWeb.getTop();
            if (x >= left && y >= top && x < left + playerWeb.getWidth() && y < top + playerWeb.getHeight()) {
                target = playerWeb; x -= left; y -= top; playerWeb.requestFocus();
            }
        }
        long now = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x, y, 0);
        target.dispatchTouchEvent(down); target.dispatchTouchEvent(up);
        down.recycle(); up.recycle();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (portalChooser != null) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) portalChooser.dismissIntro();
            return super.dispatchKeyEvent(event);
        }
        int key = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (key == KeyEvent.KEYCODE_MENU) {
            if (down && event.getRepeatCount() == 0) {
                cancelCenterHold(); setMenuVisible(!menuVisible);
            }
            return true;
        }
        boolean center = key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
        if (center && (centerPending || (!menuVisible && !keyboardVisible && (fullScreen != null || web.hasFocus() || (playerWeb != null && playerWeb.hasFocus()))))) {
            if (down && event.getRepeatCount() == 0) {
                centerPending = true; centerHeld = false;
                root.postDelayed(holdCenter, 700);
            } else if (!down) {
                root.removeCallbacks(holdCenter);
                boolean click = centerPending && !centerHeld && !event.isCanceled();
                centerPending = false;
                if (click) {
                    if (fullScreen == null) select();
                    else {
                        super.dispatchKeyEvent(new KeyEvent(event.getDownTime(), event.getEventTime(),
                                KeyEvent.ACTION_DOWN, key, 0));
                        super.dispatchKeyEvent(event);
                    }
                }
            }
            return true;
        }
        if (menuVisible && down && key == KeyEvent.KEYCODE_DPAD_DOWN && toolbar.hasFocus()) {
            setMenuVisible(false);
            return true;
        }
        if (fullScreen != null) return super.dispatchKeyEvent(event);
        // Let the system keyboard and native controls handle their own keys.
        if ((!web.hasFocus() && (playerWeb == null || !playerWeb.hasFocus())) || keyboardVisible) {
            return super.dispatchKeyEvent(event);
        }
        String direction = key == KeyEvent.KEYCODE_DPAD_UP ? "up" : key == KeyEvent.KEYCODE_DPAD_DOWN ? "down"
                : key == KeyEvent.KEYCODE_DPAD_LEFT ? "left" : key == KeyEvent.KEYCODE_DPAD_RIGHT ? "right" : null;
        if (direction != null) {
            if (down) {
                if (pointerMode) {
                    int step = dp(event.getRepeatCount() > 3 ? 28 : 14);
                    if (event.getRepeatCount() > 10 && (direction.equals("left") || direction.equals("right")))
                        web.scrollBy(0, direction.equals("left") ? -dp(80) : dp(80));
                    else {
                        if (direction.equals("up")) pointerY -= step;
                        if (direction.equals("down")) pointerY += step;
                        if (direction.equals("left")) pointerX -= step;
                        if (direction.equals("right")) pointerX += step;
                        if (pointerY < dp(8)) { pointerY = dp(8); web.scrollBy(0, -dp(60)); }
                        if (pointerY > web.getHeight() - dp(8)) { pointerY = web.getHeight() - dp(8); web.scrollBy(0, dp(60)); }
                        pointerX = Math.max(dp(8), Math.min(pointerX, web.getWidth() - dp(8)));
                        cursor.invalidate();
                    }
                } else move(direction);
            }
            return true;
        }
        if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || key == KeyEvent.KEYCODE_MEDIA_PLAY || key == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (down && event.getRepeatCount() == 0) activeWeb().evaluateJavascript("window.__tvNav && window.__tvNav.playPause()", null);
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        cancelCenterHold();
        if (portalChooser != null) { finish(); return; }
        if (menuVisible) { setMenuVisible(false); return; }
        if (fullScreen != null) { hideFullScreen(); return; }
        if (playerExpanded) { playerExpanded = false; layoutPlayer(); return; }
        if (playerWeb != null && playerWeb.hasFocus()) { web.requestFocus(); return; }
        if (playerFocused) {
            playerFocused = false; js("window.__tvPlayer && window.__tvPlayer.exit()"); return;
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(web.getWindowToken(), 0);
        if (keyboardVisible) { js("document.activeElement && document.activeElement.blur()"); return; }
        if (!web.hasFocus()) { web.requestFocus(); return; }
        if (web.canGoBack()) { web.goBack(); return; }
        showPortalChooser();
    }

    private void cancelCenterHold() {
        centerPending = false; root.removeCallbacks(holdCenter);
    }

    private void showError(String message) {
        if (errorPanel != null) content.removeView(errorPanel);
        errorPanel = new FrameLayout(this);
        errorPanel.setBackgroundColor(BG);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(40), dp(30), dp(40), dp(30));
        TextView title = new TextView(this); title.setText(getString(R.string.unreachable));
        title.setTextSize(26); title.setTextColor(ACCENT); box.addView(title);
        TextView detail = new TextView(this); detail.setText(message
                + getString(R.string.error_detail));
        detail.setTextColor(Color.WHITE); detail.setTextSize(17); detail.setPadding(0, dp(14), 0, dp(20)); box.addView(detail);
        Button retry = button(getString(R.string.retry), () -> web.reload()); box.addView(retry);
        box.addView(button(getString(R.string.change_address), this::addressDialog));
        errorPanel.addView(box, new FrameLayout.LayoutParams(-1, -2, android.view.Gravity.CENTER));
        content.addView(errorPanel, match()); retry.requestFocus();
    }

    private static class FilteredClient extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return AdFilter.blocksRequest(request.getUrl().getHost()) ? emptyResponse() : null;
        }

        static WebResourceResponse emptyResponse() {
            return new WebResourceResponse("text/plain", "UTF-8", 204, "No Content",
                    Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
        }
    }

    private class BrowserClient extends FilteredClient {
        private volatile int pageGeneration;
        private volatile boolean filmoPage;

        @Override public void onPageStarted(WebView view, String url, Bitmap icon) {
            pageGeneration++;
            filmoPage = AdFilter.isFilmSite(url);
            seriesProviderUrl = null;
            interceptedFilmoUrl = null;
            cancelCenterHold(); playerFocused = false;
            closeEmbeddedPlayer();
            if (fullScreen != null) hideFullScreen();
            failed = false;
            if (errorPanel != null) { content.removeView(errorPanel); errorPanel = null; }
            progress.setVisibility(View.VISIBLE); updateStatus();
        }
        @Override public void onPageFinished(WebView view, String url) {
            progress.setVisibility(View.INVISIBLE); updateStatus();
            if (openingPortal != null && url.equals(view.getUrl())
                    && allowsMainNavigation(url, openingPortal, false)) {
                openingPortal = null;
                view.clearHistory();
            }
            if (!failed && (url.startsWith("https://") || url.startsWith("http://"))) {
                js(adFilterScript);
                js(navigationScript);
                js(playerScript);
                CookieManager.getInstance().flush();
            }
        }
        @Override public void onPageCommitVisible(WebView view, String url) {
            js(adFilterScript);
        }
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            String scheme = request.getUrl().getScheme();
            String url = request.getUrl().toString();
            if (filmoPage && !request.isForMainFrame() && "GET".equals(request.getMethod())
                    && FilmoPlayback.isOpenUrl(url)) {
                // Filmo issues this URL for one use. Only the player WebView may make the network request.
                int generation = pageGeneration;
                view.post(() -> {
                    if (generation == pageGeneration) interceptedFilmoUrl = url;
                });
                return new WebResourceResponse("text/html", "UTF-8", new ByteArrayInputStream(new byte[0]));
            }
            if (!request.isForMainFrame() && AdFilter.isSeriesProviderEmbed(url, false)) {
                int generation = pageGeneration;
                view.post(() -> {
                    if (generation == pageGeneration) captureSeriesProvider(view, url);
                });
            }
            if (request.isForMainFrame() && ("http".equals(scheme) || "https".equals(scheme))
                    && !allowsMainNavigation(url, null, false))
                return emptyResponse();
            return super.shouldInterceptRequest(view, request);
        }
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            String url = request.getUrl().toString();
            if (!request.isForMainFrame()) {
                if (AdFilter.isSeriesProviderEmbed(url, request.isRedirect())) captureSeriesProvider(view, url);
                return false;
            }
            String current = openingPortal != null ? openingPortal : view.getUrl();
            return !allowsMainNavigation(url, current, request.hasGesture() && !request.isRedirect());
        }
        private void captureSeriesProvider(WebView view, String url) {
            String episode = view.getUrl();
            if (AdFilter.isSeriesSite(episode, home) && android.net.Uri.parse(episode).getPath().contains("/episode-")) {
                seriesProviderUrl = url;
            }
        }
        @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) {
                failed = true; progress.setVisibility(View.INVISIBLE);
                showError(getString(R.string.page_error, error.getErrorCode()));
            }
        }
        @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, android.webkit.WebResourceResponse response) {
            if (request.isForMainFrame() && response.getStatusCode() >= 400) {
                failed = true;
                showError(getString(R.string.http_error, response.getStatusCode()));
            }
        }
        // WebView's default certificate handling cancels invalid TLS connections.
    }

    private boolean allowsMainNavigation(String url, String current, boolean directClick) {
        String shortcut = activeShortcut;
        if (shortcut != null) return UrlPolicy.isShortcutSite(url, shortcut);
        return AdFilter.allowsSiteNavigation(url, home, current, directClick);
    }

    private class BrowserChrome extends WebChromeClient {
        @Override public void onProgressChanged(WebView view, int value) { progress.setProgress(value); }
        @Override public void onShowCustomView(View view, CustomViewCallback callback) {
            if (fullScreen != null) { callback.onCustomViewHidden(); return; }
            setMenuVisible(false);
            fullScreen = view; fullScreenCallback = callback;
            // Do not hide/detach the WebView: Chromium owns the underlying video compositor.
            view.setBackgroundColor(Color.BLACK);
            view.setFocusable(true); view.setFocusableInTouchMode(true);
            view.setScaleX(1f); view.setScaleY(1f);
            view.setTranslationX(0); view.setTranslationY(0);
            fullScreenHost.addView(view, match());
            fullScreenHost.setVisibility(View.VISIBLE);
            view.requestFocus(); fullScreenHost.requestLayout(); immersive();
            view.post(() -> { view.requestLayout(); view.invalidate(); });
        }
        @Override public void onHideCustomView() { hideFullScreen(); }
        @Override public boolean onCreateWindow(WebView view, boolean dialog, boolean userGesture, Message result) {
            return false;
        }
    }

    private void hideFullScreen() {
        if (fullScreen == null) return;
        View previous = fullScreen;
        WebChromeClient.CustomViewCallback callback = fullScreenCallback;
        fullScreen = null; fullScreenCallback = null;
        fullScreenHost.removeView(previous);
        fullScreenHost.setVisibility(View.GONE);
        if (callback != null) callback.onCustomViewHidden();
        setMenuVisible(false); immersive();
    }

    private class Cursor extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Cursor() { super(MainActivity.this); setFocusable(false); setClickable(false); }
        @Override protected void onDraw(Canvas canvas) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xAA171717);
            canvas.drawCircle(pointerX, pointerY, dp(10), paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(2)); paint.setColor(ACCENT);
            canvas.drawCircle(pointerX, pointerY, dp(10), paint);
            paint.setStyle(Paint.Style.FILL); canvas.drawCircle(pointerX, pointerY, dp(2), paint);
        }
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private FrameLayout.LayoutParams match() { return new FrameLayout.LayoutParams(-1, -1); }
    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("portalChooserOpen", portalChooser != null);
        out.putString("activeShortcut", activeShortcut);
        web.saveState(out);
        super.onSaveInstanceState(out);
    }
    @Override protected void onPause() {
        cancelCenterHold();
        if (portalChooser != null) portalChooser.dismissIntro();
        root.removeCallbacks(playerProbe);
        if (playerWeb != null) playerWeb.onPause();
        web.onPause();
        web.pauseTimers();
        CookieManager.getInstance().flush();
        super.onPause();
    }
    @Override protected void onResume() { super.onResume(); if (web != null) { web.onResume(); web.resumeTimers(); root.removeCallbacks(playerProbe); root.postDelayed(playerProbe, 800); } if (playerWeb != null) playerWeb.onResume(); immersive(); }
    @Override protected void onDestroy() {
        root.removeCallbacks(playerProbe);
        closeEmbeddedPlayer();
        hideFullScreen(); content.removeView(web); web.stopLoading(); web.destroy(); super.onDestroy();
    }
}
