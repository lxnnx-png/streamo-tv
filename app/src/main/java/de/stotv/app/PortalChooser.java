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
    private final TextView addButton, removeButton;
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
        TextView language = footerButton(context.getString(R.string.language) + " · DE / EN", chooseLanguage);
        header.addView(language, new LinearLayout.LayoutParams(-2, dp(36)));
        shell.addView(header);

        LinearLayout main = new LinearLayout(context);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.setClipChildren(false);
        shell.addView(main, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView title = text(context, context.getString(R.string.chooser_title), 38, PAPER, true);
        main.addView(title);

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
        cardArea.addView(row, new LayoutParams(-1, -1));
        cardArea.addView(track, new LayoutParams(-1, -1));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(182));
        rowParams.topMargin = dp(24);
        main.addView(cardArea, rowParams);

        choices.add(new Choice("S.to", context.getString(R.string.series), R.drawable.portal_sto, () -> open.accept(seriesHome)));
        choices.add(new Choice("Filmo", context.getString(R.string.films), R.drawable.portal_filmo, () -> open.accept(UrlPolicy.FILMO_HOME)));
        choices.add(new Choice("AniWorld", "Anime", R.drawable.portal_aniworld, () -> open.accept(UrlPolicy.ANIWORLD_HOME)));
        for (WebsiteShortcut shortcut : shortcuts) choices.add(shortcutChoice(shortcut, openShortcut));

        LinearLayout footer = new LinearLayout(context);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        TextView help = text(context, context.getString(R.string.controls), 14, 0xFFCCCCCC, false);
        footer.addView(help, new LinearLayout.LayoutParams(0, -2, 1));
        removeButton = footerButton(getContext().getString(R.string.remove_site), this::requestRemoval);
        LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(-2, dp(40));
        removeParams.rightMargin = dp(12);
        footer.addView(removeButton, removeParams);
        addButton = footerButton(getContext().getString(R.string.add_shortcut), addWebsite);
        footer.addView(addButton, new LinearLayout.LayoutParams(-2, dp(40)));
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
            for (int offset = -1; offset <= 1; offset++) addCarouselCard(wrap(selected + offset));
            positionCards(0, 0);
            focusedCard = carouselCards.get(selected);
            focusedCard.setFocusableInTouchMode(true);
            updateFooter();
            return;
        }
        View previous = null;
        for (int slot = 0; slot < 3; slot++) {
            Choice choice = choices.get(slot);
            View card = card(getContext(), choice, choice.open);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -1, 1f);
            if (slot > 0) params.leftMargin = dp(16);
            row.addView(card, params);
            card.setNextFocusDownId(addButton.getId());
            if (previous != null) {
                previous.setNextFocusRightId(card.getId());
                card.setNextFocusLeftId(previous.getId());
            }
            if (slot == 0) focusedCard = card;
            previous = card;
        }
        updateFooter();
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
            float scale = 1f - .20f * Math.min(1f, distance);
            card.setTranslationX(start + position * width / 3f);
            card.setScaleX(scale);
            card.setScaleY(scale);
            card.setAlpha(Math.max(0f, 1f - .23f * distance - .90f * Math.max(0f, distance - 1f)));
        }
    }

    private void focusCarouselCenter() {
        View previous = focusedCard;
        focusedCard = carouselCards.get(selected);
        focusedCard.setFocusableInTouchMode(true);
        updateFooter();
        focusFirstCard();
        if (previous != focusedCard) previous.setFocusable(false);
    }

    private void updateFooter() {
        boolean removable = choices.get(selected).shortcut != null;
        removeButton.setVisibility(removable ? VISIBLE : GONE);
        addButton.setNextFocusUpId(focusedCard.getId());
        removeButton.setNextFocusUpId(focusedCard.getId());
        focusedCard.setNextFocusDownId(removable ? removeButton.getId() : addButton.getId());
        addButton.setNextFocusLeftId(removable ? removeButton.getId() : View.NO_ID);
        removeButton.setNextFocusRightId(addButton.getId());
    }

    private TextView footerButton(String label, Runnable action) {
        TextView button = text(getContext(), label, 15, PAPER, true);
        button.setId(View.generateViewId());
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(14), 0, dp(14), 0);
        button.setBackground(tile(background, 0xFF535353, 1));
        button.setOnFocusChangeListener((view, focus) ->
                button.setBackground(tile(background, focus ? PAPER : 0xFF535353, focus ? 2 : 1)));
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
        card.setBackground(tile(background, 0xFF535353, 1));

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
        LayoutParams art = new LayoutParams(-1, dp(72), Gravity.CENTER_VERTICAL);
        art.setMargins(dp(30), 0, dp(30), dp(34));
        card.addView(artwork, art);

        TextView caption = text(context, choice.category, 16, PAPER, true);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        caption.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams captionParams = new LayoutParams(-1, -2, Gravity.START | Gravity.BOTTOM);
        captionParams.setMargins(dp(20), 0, dp(56), dp(19));
        card.addView(caption, captionParams);

        TextView arrow = text(context, "›", 25, PAPER, true);
        arrow.setGravity(Gravity.CENTER);
        arrow.setIncludeFontPadding(false);
        arrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams arrowParams = new LayoutParams(dp(34), dp(34), Gravity.END | Gravity.BOTTOM);
        arrowParams.setMargins(0, 0, dp(16), dp(13));
        FrameLayout affordance = new FrameLayout(context);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(PAPER);
        affordance.addView(arrow, new LayoutParams(-1, -1));
        TextView focusedArrow = text(context, "›", 25, background, true);
        focusedArrow.setGravity(Gravity.CENTER);
        focusedArrow.setIncludeFontPadding(false);
        focusedArrow.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        focusedArrow.setBackground(circle);
        focusedArrow.setAlpha(0f);
        affordance.addView(focusedArrow, new LayoutParams(-1, -1));
        card.addView(affordance, arrowParams);

        View outline = new View(context);
        outline.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        outline.setBackground(tile(Color.TRANSPARENT, PAPER, 3));
        outline.setAlpha(0f);
        card.addView(outline, new LayoutParams(-1, -1));
        card.setOnFocusChangeListener((view, focused) -> {
            float scale = focused ? 1.035f : 1f;
            outline.animate().alpha(focused ? 1f : 0f).setDuration(FOCUS_DURATION_MS).start();
            focusedArrow.animate().alpha(focused ? 1f : 0f).setDuration(FOCUS_DURATION_MS).start();
            artwork.animate().scaleX(scale).scaleY(scale).setDuration(FOCUS_DURATION_MS).start();
        });
        return card;
    }

    private GradientDrawable tile(int fill, int stroke, int width) {
        GradientDrawable tile = new GradientDrawable();
        tile.setColor(fill);
        tile.setCornerRadius(dp(18));
        tile.setStroke(dp(width), stroke);
        return tile;
    }

    private static TextView text(Context context, String value, int size, int color, boolean bold) {
        TextView text = new TextView(context);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
