package com.ab25cq.plotter;

/** Positions in preview pixels. A drag is always relative to its initial touch. */
final class GuideBounds {
    float left, top, right, bottom;
    private float width, height, minWidth, minHeight;
    private float startX, startY, startLeft, startTop, startRight, startBottom;
    private int horizontal, vertical;

    void layout(float w, float h, float density) {
        if (w <= 0 || h <= 0) {
            return;
        }
        minWidth = Math.min(w, 72 * density);
        minHeight = Math.min(h, 56 * density);
        float boxWidth = Math.min(w * 0.84f, 440 * density);
        float boxHeight = Math.min(h * 0.52f, Math.min(146 * density, boxWidth * 0.36f));
        float centerX = w / 2;
        float centerY = h / 2;
        if (width > 0 && height > 0) {
            boxWidth = (right - left) * w / width;
            boxHeight = (bottom - top) * h / height;
            centerX = (left + right) * w / (2 * width);
            centerY = (top + bottom) * h / (2 * height);
        }
        width = w;
        height = h;
        boxWidth = clamp(boxWidth, minWidth, width);
        boxHeight = clamp(boxHeight, minHeight, height);
        left = clamp(centerX - boxWidth / 2, 0, width - boxWidth);
        top = clamp(centerY - boxHeight / 2, 0, height - boxHeight);
        right = left + boxWidth;
        bottom = top + boxHeight;
    }

    boolean begin(float x, float y, float hit) {
        if (x < left - hit || x > right + hit || y < top - hit || y > bottom + hit) {
            return false;
        }
        startX = x;
        startY = y;
        startLeft = left;
        startTop = top;
        startRight = right;
        startBottom = bottom;
        horizontal = edge(x, left, right, hit);
        vertical = edge(y, top, bottom, hit);
        return true;
    }

    private static int edge(float point, float low, float high, float hit) {
        float inset = Math.min(hit, (high - low) / 4);
        if (point <= low + inset) return -1;
        if (point >= high - inset) return 1;
        return 0;
    }

    void drag(float x, float y) {
        float dx = x - startX;
        float dy = y - startY;
        if (horizontal == 0 && vertical == 0) {
            dx = clamp(dx, -startLeft, width - startRight);
            dy = clamp(dy, -startTop, height - startBottom);
            left = startLeft + dx;
            top = startTop + dy;
            right = startRight + dx;
            bottom = startBottom + dy;
            return;
        }
        if (horizontal < 0) left = clamp(startLeft + dx, 0, startRight - minWidth);
        if (horizontal > 0) right = clamp(startRight + dx, startLeft + minWidth, width);
        if (vertical < 0) top = clamp(startTop + dy, 0, startBottom - minHeight);
        if (vertical > 0) bottom = clamp(startBottom + dy, startTop + minHeight, height);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
