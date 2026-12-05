package de.stotv.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;

/** Softens a copy of the page while keeping the WebView and player surfaces untouched. */
final class MenuBackdrop extends ImageView {
    private static final int SAMPLE_STEP = 6;
    private static final int MAX_SAMPLE_WIDTH = 640;
    private int generation;

    MenuBackdrop(Context context) {
        super(context);
        setScaleType(ScaleType.FIT_XY);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void capture(Window window, View source) {
        int width = source.getWidth();
        int height = source.getHeight();
        if (Build.VERSION.SDK_INT < 26 || width < 1 || height < 1) return;

        int request = ++generation;
        int[] location = new int[2];
        source.getLocationInWindow(location);
        Rect region = new Rect(location[0], location[1], location[0] + width, location[1] + height);
        int sampleWidth = Math.max(1, Math.min(MAX_SAMPLE_WIDTH, width / SAMPLE_STEP));
        int sampleHeight = Math.max(1, Math.round(height * (sampleWidth / (float) width)));
        Bitmap frame = Bitmap.createBitmap(sampleWidth, sampleHeight, Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request(window, region, frame, result -> {
                if (result != PixelCopy.SUCCESS || request != generation || !isAttachedToWindow()) {
                    frame.recycle();
                    return;
                }
                soften(frame);
                setImageBitmap(frame);
            }, new Handler(Looper.getMainLooper()));
        } catch (IllegalArgumentException unavailable) {
            frame.recycle();
        }
    }

    void clear() {
        generation++;
        setImageDrawable(null);
    }

    private static void soften(Bitmap frame) {
        int width = frame.getWidth();
        int height = frame.getHeight();
        int[] source = new int[width * height];
        frame.getPixels(source, 0, width, 0, 0, width, height);
        int[] softened = source.clone();
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int red = 0;
                int green = 0;
                int blue = 0;
                for (int row = y - 1; row <= y + 1; row++) {
                    for (int column = x - 1; column <= x + 1; column++) {
                        int pixel = source[row * width + column];
                        red += (pixel >> 16) & 255;
                        green += (pixel >> 8) & 255;
                        blue += pixel & 255;
                    }
                }
                softened[y * width + x] = 0xFF000000 | ((red / 9) << 16) | ((green / 9) << 8) | (blue / 9);
            }
        }
        frame.setPixels(softened, 0, width, 0, 0, width, height);
    }
}
