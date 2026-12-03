package com.chess.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

public class OverlayCanvasView extends View {

    private RectF boardRect;
    private BrilliantEngine.Analysis analysis;
    private boolean showDetectedBanner = false;
    private long bannerHideAtMs = 0L;

    private final Paint bannerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bannerBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public OverlayCanvasView(Context context) {
        super(context);
        bannerPaint.setColor(Color.WHITE);
        bannerPaint.setTextSize(42f);
        bannerPaint.setFakeBoldText(true);

        bannerBgPaint.setColor(Color.argb(210, 20, 24, 32));

        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeWidth(10f);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);

        headPaint.setStyle(Paint.Style.FILL);
    }

    public void updateState(RectF rect, BrilliantEngine.Analysis newAnalysis, boolean justDetected) {
        this.boardRect = rect;
        this.analysis = newAnalysis;
        if (justDetected) {
            showDetectedBanner = true;
            bannerHideAtMs = System.currentTimeMillis() + 1200L;
        }
        if (showDetectedBanner && System.currentTimeMillis() >= bannerHideAtMs) {
            showDetectedBanner = false;
        }
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (showDetectedBanner) {
            if (System.currentTimeMillis() >= bannerHideAtMs) {
        showDetectedBanner = false;
            } else {
                String text = "Доска увидена";
                float textW = bannerPaint.measureText(text);
                float left = (getWidth() - textW) / 2f - 28f;
                float top = 90f;
                canvas.drawRoundRect(
                    left,
                    top,
                    left + textW + 56f,
                    top + 74f,
                    18f,
                    18f,
                    bannerBgPaint
                );
                canvas.drawText(text, left + 28f, top + 50f, bannerPaint);
                postInvalidateDelayed(100);
            }
        }

        if (boardRect == null || analysis == null) return;

        int atkColor = Color.parseColor(AppPrefs.getAtkColor(getContext()));
        int defColor = Color.parseColor(AppPrefs.getDefColor(getContext()));
        int brillColor = Color.parseColor(AppPrefs.getBrillColor(getContext()));

        if (analysis.attackMove != null) drawSimpleArrow(canvas, boardRect, analysis.attackMove, atkColor);
        if (analysis.defenseMove != null) drawSimpleArrow(canvas, boardRect, analysis.defenseMove, defColor);
        if (analysis.brilliantMove != null) drawSimpleArrow(canvas, boardRect, analysis.brilliantMove, brillColor);
    }

    private void drawSimpleArrow(Canvas canvas, RectF rect, BrilliantEngine.MoveHint mv, int colorInt) {
        float cellW = rect.width() / 8f;
        float cellH = rect.height() / 8f;

        float x1 = rect.left + (mv.from.c + 0.5f) * cellW;
        float y1 = rect.top + (mv.from.r + 0.5f) * cellH;
        float x2 = rect.left + (mv.to.c + 0.5f) * cellW;
        float y2 = rect.top + (mv.to.r + 0.5f) * cellH;

        float len = Math.max(1f, (float) Math.hypot(x2 - x1, y2 - y1));
        float ux = (x2 - x1) / len;
        float uy = (y2 - y1) / len;

        float sx = x1 + ux * (cellW * 0.22f);
        float sy = y1 + uy * (cellH * 0.22f);
        float ex = x2 - ux * (cellW * 0.22f);
        float ey = y2 - uy * (cellH * 0.22f);

        arrowPaint.setColor(colorInt);
        headPaint.setColor(colorInt);

        canvas.drawLine(sx, sy, ex, ey, arrowPaint);

        double angle = Math.atan2(ey - sy, ex - sx);
        float headLen = Math.min(cellW, cellH) * 0.32f;
        double spread = Math.PI / 6.0;

        float xL = (float) (ex - headLen * Math.cos(angle - spread));
        float yL = (float) (ey - headLen * Math.sin(angle - spread));
        float xR = (float) (ex - headLen * Math.cos(angle + spread));
        float yR = (float) (ey - headLen * Math.sin(angle + spread));

        Path headPath = new Path();
        headPath.moveTo(ex, ey);
        headPath.lineTo(xL, yL);
        headPath.lineTo(xR, yR);
        headPath.close();
        canvas.drawPath(headPath, headPaint);
    }
}
