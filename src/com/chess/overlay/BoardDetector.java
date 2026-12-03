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

    public Result detectBoard(Bitmap frame) {
        int w = frame.getWidth();
        int h = frame.getHeight();
        if (w < 160 || h < 160) {
            return updateState(false, null);
        }

        int step = Math.max(4, Math.min(w, h) / 140);
        int minSize = (int) (Math.min(w, h) * 0.35f);
        int maxSize = (int) (Math.min(w, h) * 0.96f);

        RectF bestRect = null;
        float bestScore = 0f;

        for (int size = minSize; size <= maxSize; size += step * 3) {
            float cell = size / 8f;
            if (cell < 14f) continue;

            for (int top = 0; top <= h - size; top += step * 2) {
                for (int left = 0; left <= w - size; left += step * 2) {
                    float score = scoreGrid8x8(frame, left, top, cell);
                    if (score > bestScore) {
                        bestScore = score;
                        bestRect = new RectF(left, top, left + size, top + size);
                    }
                }
            }
        }

        boolean isBoard = bestRect != null && bestScore >= 0.62f;
        return updateState(isBoard, isBoard ? bestRect : null);
    }

    private float scoreGrid8x8(Bitmap bmp, float left, float top, float cell) {
        int alternatingPairs = 0;
        int totalPairs = 0;
        float contrastSum = 0f;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                float lumA = sampleCellLuminance(bmp, left + c * cell, top + r * cell, cell);
                if (c < 7) {
                    float lumB = sampleCellLuminance(bmp, left + (c + 1) * cell, top + r * cell, cell);
                    totalPairs++;
                    float diff = Math.abs(lumA - lumB);
                    if (diff > 18f) {
                        alternatingPairs++;
                        contrastSum += Math.min(diff / 90f, 1.5f);
                    }
                }
                if (r < 7) {
                    float lumC = sampleCellLuminance(bmp, left + c * cell, top + (r + 1) * cell, cell);
                    totalPairs++;
                    float diff = Math.abs(lumA - lumC);
                    if (diff > 18f) {
                        alternatingPairs++;
                        contrastSum += Math.min(diff / 90f, 1.5f);
                    }
                }
            }
        }

        if (totalPairs == 0) return 0f;
        float altRatio = (float) alternatingPairs / (float) totalPairs;
        float avgContrast = contrastSum / (float) totalPairs;
        return altRatio * 0.7f + Math.min(avgContrast, 1f) * 0.3f;
    }

    private float sampleCellLuminance(Bitmap bmp, float x0, float y0, float cell) {
        float[] offsets = {0.22f, 0.78f};
        float sum = 0f;
        int count = 0;
        for (float oy : offsets) {
            for (float ox : offsets) {
                int px = clamp((int) (x0 + cell * ox), 0, bmp.getWidth() - 1);
                int py = clamp((int) (y0 + cell * oy), 0, bmp.getHeight() - 1);
                int color = bmp.getPixel(px, py);
                float lum = 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color);
                sum += lum;
                count++;
            }
        }
        return count > 0 ? sum / count : 0f;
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
