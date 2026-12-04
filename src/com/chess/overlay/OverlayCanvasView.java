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
    private boolean pulseBoard = false;

    private final Paint boardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bannerBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bannerTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public OverlayCanvasView(Context context) {
        super(context);

        boardPaint.setStyle(Paint.Style.STROKE);
        boardPaint.setStrokeWidth(4f);
        boardPaint.setColor(Color.argb(180, 0, 230, 118));

        bannerBgPaint.setStyle(Paint.Style.FILL);
        bannerBgPaint.setColor(Color.argb(215, 16, 18, 22));

        bannerTextPaint.setColor(Color.WHITE);
        bannerTextPaint.setTextSize(34f);
    }

    public void updateState(RectF rect, BrilliantEngine.Analysis newAnalysis, boolean justDetected) {
        this.boardRect = (rect != null) ? new RectF(rect) : null;
        this.analysis = newAnalysis;
        this.pulseBoard = justDetected;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (boardRect == null || boardRect.width() <= 0 || boardRect.height() <= 0) {
            return;
        }

        if (pulseBoard) {
            boardPaint.setColor(Color.argb(245, 255, 214, 0));
        } else {
            boardPaint.setColor(Color.argb(150, 0, 230, 118));
        }
        canvas.drawRect(boardRect, boardPaint);

        if (analysis == null) return;

        if (analysis.defenseMove != null) {
            drawMoveArrow(canvas, boardRect, analysis.defenseMove, Color.argb(195, 64, 156, 255), 10f);
        }
        if (analysis.attackMove != null) {
            drawMoveArrow(canvas, boardRect, analysis.attackMove, Color.argb(215, 255, 82, 82), 12f);
        }
        if (analysis.brilliantMove != null) {
            drawMoveArrow(canvas, boardRect, analysis.brilliantMove, Color.argb(240, 0, 230, 118), 15f);
            drawTopBanner(canvas, boardRect, analysis.brilliantMove);
        }
    }

    private void drawMoveArrow(Canvas canvas, RectF rect, BrilliantEngine.MoveHint mv, int color, float strokeWidth) {
        if (mv == null || mv.from == null || mv.to == null) return;
        if (mv.from.r == mv.to.r && mv.from.c == mv.to.c) return;

        float cellW = rect.width() / 8f;
        float cellH = rect.height() / 8f;

        float startX = rect.left + (mv.from.c + 0.5f) * cellW;
        float startY = rect.top + (mv.from.r + 0.5f) * cellH;
        float endX = rect.left + (mv.to.c + 0.5f) * cellW;
        float endY = rect.top + (mv.to.r + 0.5f) * cellH;

        float dx = endX - startX;
        float dy = endY - startY;
        float len = (float) Math.hypot(dx, dy);
        if (len < 4f) return;

        float headLen = Math.min(cellW * 0.42f, len * 0.45f);
        float ux = dx / len;
        float uy = dy / len;

        float lineEndX = endX - ux * (headLen * 0.65f);
        float lineEndY = endY - uy * (headLen * 0.65f);

        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeWidth(strokeWidth);
        linePaint.setColor(color);
        canvas.drawLine(startX, startY, lineEndX, lineEndY, linePaint);

        float perpX = -uy;
        float perpY = ux;
        float halfBase = headLen * 0.52f;

        Path head = new Path();
        head.moveTo(endX, endY);
        head.lineTo(lineEndX + perpX * halfBase, lineEndY + perpY * halfBase);
        head.lineTo(lineEndX - perpX * halfBase, lineEndY - perpY * halfBase);
        head.close();

        Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headPaint.setStyle(Paint.Style.FILL);
        headPaint.setColor(color);
        canvas.drawPath(head, headPaint);
    }

    private void drawTopBanner(Canvas canvas, RectF rect, BrilliantEngine.MoveHint best) {
        String text = best.tag + ": " + toSquare(best.from) + " -> " + toSquare(best.to);
        float left = rect.left;
        float top = Math.max(16f, rect.top - 58f);
        float width = Math.min(rect.width(), bannerTextPaint.measureText(text) + 32f);
        RectF bg = new RectF(left, top, left + width, top + 48f);
        canvas.drawRoundRect(bg, 12f, 12f, bannerBgPaint);
        canvas.drawText(text, left + 16f, top + 34f, bannerTextPaint);
    }

    private String toSquare(BrilliantEngine.CellPos pos) {
        char file = (char) ('a' + Math.max(0, Math.min(7, pos.c)));
        int rank = 8 - Math.max(0, Math.min(7, pos.r));
        return "" + file + rank;
    }
}
