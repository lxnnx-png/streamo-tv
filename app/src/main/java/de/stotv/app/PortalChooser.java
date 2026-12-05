package de.stotv.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class PortalChooser extends FrameLayout {
    private static final int PAPER = Color.WHITE;
    private static final int FOCUS_DURATION_MS = 165;
    private final int background;
    private final LinearLayout row;
    private final FrameLayout track;
    private final TextView addButton, removeButton, language, caption;
    private final View glow;
    private final Consumer<WebsiteShortcut> removeWebsite;
    private final List<Choice> choices = new ArrayList<>();
    private final SparseArray<View> carouselCards = new SparseArray<>();
    private View focusedCard;
    private int selected, queuedDirection;
    private ValueAnimator swipe;
    private FrameLayout intro;

    PortalChooser(Context context, String seriesHome, List<WebsiteShortcut> shortcuts,
                  Consumer<String> open, Consumer<WebsiteShortcut> openShortcut,
                  Runnable addWebsite, Consumer<WebsiteShortcut> removeWebsite, Runnable chooseLanguage) {
        super(context);
        this.removeWebsite = removeWebsite;
        background = context.getColor(R.color.streamo_background);
        setBackgroundColor(background);
        LinearLayout shell = new LinearLayout(context);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setClipChildren(false);
        shell.setClipToPadding(false);
        shell.setPadding(dp(52), dp(30), dp(52), dp(26));
        addView(shell, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(brand(context, 38, 21), new LinearLayout.LayoutParams(0, -2, 1));
        removeButton = menuButton(context.getString(R.string.remove_site), this::requestRemoval);
        addButton = menuButton(context.getString(R.string.add_shortcut), addWebsite);
        language = menuButton("DE / EN", chooseLanguage);
        language.setContentDescription(context.getString(R.string.language) + " · DE / EN");
        for (TextView button : new TextView[]{removeButton, addButton, language}) {
            header.addView(button, new LinearLayout.LayoutParams(-2, dp(40)));
        }
        shell.addView(header);

        LinearLayout main = new LinearLayout(context);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.setClipChildren(false);
        shell.addView(main, new LinearLayout.LayoutParams(-1, 0, 1));

        row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        track = new FrameLayout(context);
        track.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft && isCarousel()) {
                if (swipe != null) {
                    queuedDirection = 0;
                    swipe.end();
                }
                setCarouselCardWidths();
                positionCards(0, 0);
            }
        });
        FrameLayout cardArea = new FrameLayout(context);
        glow = new View(context);
        GradientDrawable light = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x46E4E8F4, 0x1FE4E8F4, 0x00E4E8F4});
        light.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        light.setGradientRadius(dp(140));
        glow.setBackground(light);
        glow.setScaleY(.58f);
        cardArea.addView(glow, new LayoutParams(dp(280), dp(280), Gravity.CENTER));
        row.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                positionGlow(false));
        cardArea.addView(row, new LayoutParams(-1, -1));
        cardArea.addView(track, new LayoutParams(-1, -1));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(150));
        main.addView(cardArea, rowParams);
        caption = text(context, "", 20, 0xFFDADADA, false);
        caption.setGravity(Gravity.CENTER);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        main.addView(caption, new LinearLayout.LayoutParams(-1, dp(36)));

        choices.add(new Choice("S.to", context.getString(R.string.series), R.drawable.portal_sto, () -> open.accept(seriesHome)));
        choices.add(new Choice("Filmo", context.getString(R.string.films), R.drawable.portal_filmo, () -> open.accept(UrlPolicy.FILMO_HOME)));
        choices.add(new Choice("AniWorld", "Anime", R.drawable.portal_aniworld, () -> open.accept(UrlPolicy.ANIWORLD_HOME)));
        for (WebsiteShortcut shortcut : shortcuts) choices.add(shortcutChoice(shortcut, openShortcut));

        LinearLayout footer = new LinearLayout(context);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        TextView help = text(context, context.getString(R.string.controls), 14, 0xFFCCCCCC, false);
        footer.addView(help, new LinearLayout.LayoutParams(0, -2, 1));
        shell.addView(footer);
        renderCards();
    }

    void focusFirstCard() {
        focusedCard.requestFocus();
    }

    void addShortcut(WebsiteShortcut shortcut, Consumer<WebsiteShortcut> open) {
        choices.add(shortcutChoice(shortcut, open));
        selected = choices.size() - 1;
        renderCards();
        focusFirstCard();
    }

    void removeShortcut(WebsiteShortcut shortcut) {
        stopSwipe();
        choices.removeIf(choice -> choice.shortcut == shortcut);
        selected = isCarousel() ? Math.min(selected, choices.size() - 1) : 0;
        renderCards();
        focusFirstCard();
    }

    private void requestRemoval() {
        WebsiteShortcut shortcut = choices.get(selected).shortcut;
        if (shortcut != null) removeWebsite.accept(shortcut);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (isCarousel() && track.hasFocus()
                && (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) moveCarousel(key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
            return true;
        }
        if (swipe != null && event.getAction() == KeyEvent.ACTION_DOWN) {
            queuedDirection = 0;
            swipe.end();
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean isCarousel() { return choices.size() > 3; }

    private void moveCarousel(int direction) {
        if (swipe != null) {
            queuedDirection = direction;
            return;
        }
        addCarouselCard(wrap(selected + 2 * direction));
        positionCards(0, direction);
        swipe = ValueAnimator.ofFloat(0f, direction);
        swipe.setDuration(235);
        swipe.setInterpolator(new PathInterpolator(.25f, .55f, .35f, 1f));
        swipe.addUpdateListener(animation -> positionCards((float) animation.getAnimatedValue(), direction));
        swipe.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (swipe != animation) return;
                swipe = null;
                int outgoing = wrap(selected - direction);
                selected = wrap(selected + direction);
                track.removeView(carouselCards.get(outgoing));
                carouselCards.remove(outgoing);
                positionCards(0, 0);
                focusCarouselCenter();
                int next = queuedDirection;
                queuedDirection = 0;
                if (next != 0 && track.hasFocus()) moveCarousel(next);
            }
        });
        swipe.start();
    }

    private int wrap(int index) {
        return (index + choices.size()) % choices.size();
    }

    private void stopSwipe() {
        if (swipe == null) return;
        ValueAnimator animation = swipe;
        swipe = null;
        queuedDirection = 0;
        animation.cancel();
    }

    private void renderCards() {
        stopSwipe();
        boolean carousel = isCarousel();
        row.removeAllViews();
        track.removeAllViews();
        carouselCards.clear();
        row.setVisibility(carousel ? GONE : VISIBLE);
        track.setVisibility(carousel ? VISIBLE : GONE);
        if (carousel) {
            positionGlow(false);
            for (int offset = -1; offset <= 1; offset++) addCarouselCard(wrap(selected + offset));
            positionCards(0, 0);
            focusedCard = carouselCards.get(selected);
            focusedCard.setFocusableInTouchMode(true);
            updateSelection();
            return;
        }
        View previous = null;
        for (int slot = 0; slot < 3; slot++) {
            Choice choice = choices.get(slot);
            View card = card(getContext(), choice, choice.open);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1f);
            if (slot > 0) params.leftMargin = dp(16);
            row.addView(card, params);
            card.setOnFocusChangeListener((view, focus) -> {
                if (!focus) return;
                styleLogo(focusedCard, false, true);
                styleLogo(view, true, true);
                focusedCard = view;
                selected = choices.indexOf(choice);
                updateSelection();
                positionGlow(true);
            });
            if (previous != null) {
                previous.setNextFocusRightId(card.getId());
                card.setNextFocusLeftId(previous.getId());
            }
            if (slot == selected) focusedCard = card;
            styleLogo(card, slot == selected, false);
            previous = card;
        }
        updateSelection();
        row.post(() -> positionGlow(false));
    }

    private void addCarouselCard(int index) {
        Choice choice = choices.get(index);
        View card = card(getContext(), choice, () -> {
            if (index == selected && swipe == null) choice.open.run();
            else if (index == wrap(selected - 1)) moveCarousel(-1);
            else if (index == wrap(selected + 1)) moveCarousel(1);
        });
        card.setFocusable(false);
        track.addView(card, new LayoutParams(carouselCardWidth(), -1));
        carouselCards.put(index, card);
    }

    private int carouselCardWidth() { return Math.max(1, Math.round(track.getWidth() * .35f)); }

    private void setCarouselCardWidths() {
        int width = carouselCardWidth();
        for (int i = 0; i < carouselCards.size(); i++) {
            View card = carouselCards.valueAt(i);
            card.setLayoutParams(new LayoutParams(width, -1));
        }
    }

    private void positionCards(float progress, int direction) {
        float width = track.getWidth();
        float start = (width - carouselCardWidth()) / 2f;
        int first = direction < 0 ? -2 : -1;
        int last = direction > 0 ? 2 : 1;
        for (int offset = first; offset <= last; offset++) {
            View card = carouselCards.get(wrap(selected + offset));
            if (card == null) continue;
            float position = offset - progress;
            float distance = Math.abs(position);
            float scale = 1.10f - .24f * Math.min(1f, distance);
            card.setTranslationX(start + position * width / 3f);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setAlpha(Math.max(0f, 1f - .42f * distance - .90f * Math.max(0f, distance - 1f)));
        }
    }

    private void focusCarouselCenter() {
        View previous = focusedCard;
        focusedCard = carouselCards.get(selected);
        focusedCard.setFocusableInTouchMode(true);
        updateSelection();
        focusFirstCard();
        if (previous != focusedCard) previous.setFocusable(false);
    }

    private void positionGlow(boolean animate) {
        if (focusedCard == null) return;
        float offset = isCarousel() ? 0f
                : focusedCard.getLeft() + focusedCard.getWidth() / 2f - row.getWidth() / 2f;
        glow.animate().cancel();
        if (animate) {
            glow.animate().translationX(offset).setDuration(310)
                    .setInterpolator(new PathInterpolator(.22f, .8f, .24f, 1f)).start();
        } else {
            glow.setTranslationX(offset);
        }
    }

    private void styleLogo(View logo, boolean selected, boolean animate) {
        float scale = selected ? 1.10f : .86f;
        float opacity = selected ? 1f : .58f;
        logo.animate().cancel();
        if (animate) {
            logo.animate().alpha(opacity).scaleX(scale).scaleY(scale)
                    .setDuration(FOCUS_DURATION_MS).start();
        } else {
            logo.setAlpha(opacity);
            logo.setScaleX(scale);
            logo.setScaleY(scale);
        }
    }

    private void updateSelection() {
        caption.setText(choices.get(selected).category);
        boolean removable = choices.get(selected).shortcut != null;
        removeButton.setVisibility(removable ? VISIBLE : GONE);
        addButton.setNextFocusDownId(focusedCard.getId());
        language.setNextFocusDownId(focusedCard.getId());
        removeButton.setNextFocusDownId(focusedCard.getId());
        focusedCard.setNextFocusUpId(addButton.getId());
    }

    private TextView menuButton(String label, Runnable action) {
        TextView button = text(getContext(), label, 13, 0xFFBBBBBB, true);
        button.setId(View.generateViewId());
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(10), 0, dp(10), 0);
        GradientDrawable highlight = new GradientDrawable();
        highlight.setColor(0xFF303030);
        highlight.setCornerRadius(dp(7));
        highlight.setStroke(dp(2), PAPER);
        button.setOnFocusChangeListener((view, focus) -> {
            button.setTextColor(focus ? PAPER : 0xFFBBBBBB);
            button.setBackground(focus ? highlight : null);
        });
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private static Choice shortcutChoice(WebsiteShortcut shortcut, Consumer<WebsiteShortcut> open) {
        return new Choice(shortcut.name, UrlPolicy.host(shortcut.url), 0, () -> open.accept(shortcut), shortcut);
    }

    private static final class Choice {
        final String label, category;
        final int logo;
        final Runnable open;
        final WebsiteShortcut shortcut;

        Choice(String label, String category, int logo, Runnable open) {
            this(label, category, logo, open, null);
        }

        Choice(String label, String category, int logo, Runnable open, WebsiteShortcut shortcut) {
            this.label = label;
            this.category = category;
            this.logo = logo;
            this.open = open;
            this.shortcut = shortcut;
        }
    }

    void playIntro() {
        dismissIntro();
        FrameLayout overlay = new FrameLayout(getContext());
        overlay.setBackgroundColor(background);
        overlay.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout wordmark = brand(getContext(), 76, 43);
        LayoutParams centered = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(wordmark, centered);
        intro = overlay;
        addView(overlay, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        wordmark.setAlpha(0f);
        wordmark.setScaleX(.9f);
        wordmark.setScaleY(.9f);
        wordmark.setTranslationY(dp(8));
        wordmark.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(290).setInterpolator(new DecelerateInterpolator()).start();
        overlay.animate().alpha(0f).setStartDelay(560).setDuration(245).withEndAction(() -> {
            if (intro == overlay) dismissIntro();
        }).start();
    }

    void dismissIntro() {
        FrameLayout overlay = intro;
        if (overlay == null) return;
        intro = null;
        overlay.animate().cancel();
        removeView(overlay);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) dismissIntro();
        return super.onInterceptTouchEvent(event);
    }

    @Override protected void onDetachedFromWindow() {
        stopSwipe();
        super.onDetachedFromWindow();
    }

    private LinearLayout brand(Context context, int markSize, int textSize) {
        LinearLayout brand = new LinearLayout(context);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(context);
        mark.setImageResource(R.drawable.streamo_mark);
        brand.addView(mark, new LinearLayout.LayoutParams(dp(markSize), dp(markSize)));
        TextView name = text(context, context.getString(R.string.brand_name), textSize, PAPER, true);
        name.setPadding(dp(12), 0, 0, 0);
        brand.addView(name);
        return brand;
    }

    private View card(Context context, Choice choice, Runnable open) {
        FrameLayout card = new FrameLayout(context);
        card.setId(View.generateViewId());
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setClickable(true);
        card.setContentDescription(choice.label + ", " + choice.category);
        card.setOnClickListener(v -> open.run());

        View artwork;
        if (choice.logo != 0) {
            ImageView image = new ImageView(context);
            image.setImageResource(choice.logo);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            artwork = image;
        } else {
            TextView wordmark = text(context, choice.label, 23, PAPER, true);
            wordmark.setGravity(Gravity.CENTER);
            wordmark.setMaxLines(2);
            wordmark.setEllipsize(TextUtils.TruncateAt.END);
            artwork = wordmark;
        }
        artwork.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams art = new LayoutParams(-1, dp(66), Gravity.CENTER);
        art.setMargins(dp(24), 0, dp(24), 0);
        card.addView(artwork, art);
        return card;
    }

    private static TextView text(Context context, String value, int size, int color, boolean bold) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
