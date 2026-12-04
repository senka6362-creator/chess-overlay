package com.chess.overlay;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RectF;

public class BoardDetector {

    public static class Result {
        public final boolean found;
        public final boolean justDetected;
        public final RectF boardRect;

        public Result(boolean found, boolean justDetected, RectF boardRect) {
            this.found = found;
            this.justDetected = justDetected;
            this.boardRect = boardRect;
        }
    }

    private boolean wasFoundLastFrame = false;
    private RectF cachedRect = null;
    private int framesSinceFullScan = 0;

    public Result detectBoard(Bitmap frame) {
        int w = frame.getWidth();
        int h = frame.getHeight();
        if (w < 120 || h < 120) {
            cachedRect = null;
            return updateState(false, null);
        }

        if (cachedRect != null && framesSinceFullScan < 10) {
            framesSinceFullScan++;
            float cell = cachedRect.width() / 8f;
            if (cell >= 10f && scoreGrid8x8(frame, cachedRect.left, cachedRect.top, cell) >= 0.58f) {
                return updateState(true, new RectF(cachedRect));
            }
        }

        framesSinceFullScan = 0;

        int targetShort = 360;
        float scale = Math.min(1f, (float) targetShort / (float) Math.min(w, h));
        int sw = Math.max(120, Math.round(w * scale));
        int sh = Math.max(120, Math.round(h * scale));

        Bitmap small = (scale < 0.99f)
            ? Bitmap.createScaledBitmap(frame, sw, sh, false)
            : frame;

        RectF bestSmall = null;
        float bestScore = 0f;

        int minSize = (int) (Math.min(sw, sh) * 0.36f);
        int maxSize = (int) (Math.min(sw, sh) * 0.96f);
        int sizeStep = Math.max(8, (maxSize - minSize) / 10);
        int posStep = Math.max(6, Math.min(sw, sh) / 28);

        for (int size = minSize; size <= maxSize; size += sizeStep) {
            float cell = size / 8f;
            if (cell < 9f) continue;

            for (int top = 0; top <= sh - size; top += posStep) {
                for (int left = 0; left <= sw - size; left += posStep) {
                    float score = scoreGridFast(small, left, top, cell);
                    if (score > bestScore) {
                        bestScore = score;
                        bestSmall = new RectF(left, top, left + size, top + size);
                    }
                }
            }
        }

        if (small != frame) {
            small.recycle();
        }

        boolean isBoard = bestSmall != null && bestScore >= 0.60f;
        if (!isBoard) {
            cachedRect = null;
            return updateState(false, null);
        }

        float invScale = 1f / scale;
        RectF fullRect = new RectF(
            bestSmall.left * invScale,
            bestSmall.top * invScale,
            bestSmall.right * invScale,
            bestSmall.bottom * invScale
        );
        cachedRect = new RectF(fullRect);
        return updateState(true, fullRect);
    }

    private float scoreGridFast(Bitmap bmp, float left, float top, float cell) {
        int alt = 0;
        int pairs = 0;
        float contrast = 0f;

        for (int r = 0; r < 8; r += 2) {
            for (int c = 0; c < 8; c += 2) {
                float a = lumCenter(bmp, left + c * cell, top + r * cell, cell);
                if (c + 1 < 8) {
                    float b = lumCenter(bmp, left + (c + 1) * cell, top + r * cell, cell);
                    pairs++;
                    float d = Math.abs(a - b);
                    if (d > 16f) {
                        alt++;
                        contrast += Math.min(d / 80f, 1.5f);
                    }
                }
                if (r + 1 < 8) {
                    float e = lumCenter(bmp, left + c * cell, top + (r + 1) * cell, cell);
                    pairs++;
                    float d = Math.abs(a - e);
                    if (d > 16f) {
                        alt++;
                        contrast += Math.min(d / 80f, 1.5f);
                    }
                }
            }
        }

        if (pairs == 0) return 0f;
        return ((float) alt / (float) pairs) * 0.72f + Math.min(contrast / (float) pairs, 1f) * 0.28f;
    }

    private float scoreGrid8x8(Bitmap bmp, float left, float top, float cell) {
        int alt = 0;
        int pairs = 0;
        float contrast = 0f;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                float a = lumCenter(bmp, left + c * cell, top + r * cell, cell);
                if (c < 7) {
                    float b = lumCenter(bmp, left + (c + 1) * cell, top + r * cell, cell);
                    pairs++;
                    float d = Math.abs(a - b);
                    if (d > 16f) {
                        alt++;
                        contrast += Math.min(d / 80f, 1.5f);
                    }
                }
                if (r < 7) {
                    float e = lumCenter(bmp, left + c * cell, top + (r + 1) * cell, cell);
                    pairs++;
                    float d = Math.abs(a - e);
                    if (d > 16f) {
                        alt++;
                        contrast += Math.min(d / 80f, 1.5f);
                    }
                }
            }
        }

        if (pairs == 0) return 0f;
        return ((float) alt / (float) pairs) * 0.72f + Math.min(contrast / (float) pairs, 1f) * 0.28f;
    }

    private float lumCenter(Bitmap bmp, float x0, float y0, float cell) {
        int px = clamp((int) (x0 + cell * 0.5f), 0, bmp.getWidth() - 1);
        int py = clamp((int) (y0 + cell * 0.5f), 0, bmp.getHeight() - 1);
        int color = bmp.getPixel(px, py);
        return 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color);
    }

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private Result updateState(boolean found, RectF rect) {
        boolean justDetected = found && !wasFoundLastFrame;
        wasFoundLastFrame = found;
        return new Result(found, justDetected, rect);
    }
}
