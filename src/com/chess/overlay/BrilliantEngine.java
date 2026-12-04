package com.chess.overlay;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class BrilliantEngine {

    public static class CellPos {
        public final int r;
        public final int c;

        public CellPos(int r, int c) {
            this.r = r;
            this.c = c;
        }
    }

    public static class MoveHint {
        public final CellPos from;
        public final CellPos to;
        public final String tag;
        public final int score;

        public MoveHint(CellPos from, CellPos to, String tag, int score) {
            this.from = from;
            this.to = to;
            this.tag = tag;
            this.score = score;
        }
    }

    public static class Analysis {
        public final MoveHint brilliantMove;
        public final MoveHint attackMove;
        public final MoveHint defenseMove;

        public Analysis(MoveHint brilliantMove, MoveHint attackMove, MoveHint defenseMove) {
            this.brilliantMove = brilliantMove;
            this.attackMove = attackMove;
            this.defenseMove = defenseMove;
        }
    }

    private String lastGridKey = "";
    private Analysis lastAnalysis = null;

    public Analysis analyzeFrame(Bitmap frame, RectF boardRect) {
        char[][] grid = extractOccupancyGrid(frame, boardRect);
        String key = gridSignature(grid);
        if (key.equals(lastGridKey) && lastAnalysis != null) {
            return lastAnalysis;
        }

        List<MoveHint> candidates = generateRealisticMoves(grid);
        if (candidates.isEmpty()) {
            lastGridKey = key;
            lastAnalysis = new Analysis(null, null, null);
            return lastAnalysis;
        }

        List<MoveHint> scored = new ArrayList<>();
        for (MoveHint mv : candidates) {
            scored.add(new MoveHint(mv.from, mv.to, "BEST", scoreMove(grid, mv)));
        }

        Collections.sort(scored, new Comparator<MoveHint>() {
            @Override
            public int compare(MoveHint a, MoveHint b) {
                return Integer.compare(b.score, a.score);
            }
        });

        MoveHint best = scored.get(0);
        MoveHint brilliant = new MoveHint(best.from, best.to, "BEST", best.score);

        lastGridKey = key;
        lastAnalysis = new Analysis(brilliant, null, null);
        return lastAnalysis;
    }

    private String gridSignature(char[][] grid) {
        StringBuilder sb = new StringBuilder(64);
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                sb.append(grid[r][c]);
            }
        }
        return sb.toString();
    }

    private char[][] extractOccupancyGrid(Bitmap bmp, RectF rect) {
        char[][] grid = new char[8][8];
        float cellW = rect.width() / 8f;
        float cellH = rect.height() / 8f;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                grid[r][c] = '.';
                float x0 = rect.left + c * cellW;
                float y0 = rect.top + r * cellH;

                float cornerAvg = (
                    sampleLum(bmp, x0 + cellW * 0.10f, y0 + cellH * 0.10f) +
                    sampleLum(bmp, x0 + cellW * 0.90f, y0 + cellH * 0.10f) +
                    sampleLum(bmp, x0 + cellW * 0.10f, y0 + cellH * 0.90f) +
                    sampleLum(bmp, x0 + cellW * 0.90f, y0 + cellH * 0.90f)
                ) * 0.25f;

                float midLum = sampleBoxLum(bmp, x0 + cellW * 0.32f, y0 + cellH * 0.30f, cellW * 0.36f, cellH * 0.36f);
                float baseLum = sampleBoxLum(bmp, x0 + cellW * 0.34f, y0 + cellH * 0.66f, cellW * 0.32f, cellH * 0.22f);

                float peakDelta = Math.max(Math.abs(midLum - cornerAvg), Math.abs(baseLum - cornerAvg));
                if (peakDelta < 34f) {
                    continue;
                }

                float strongLum = (Math.abs(midLum - cornerAvg) >= Math.abs(baseLum - cornerAvg)) ? midLum : baseLum;
                if (strongLum > cornerAvg + 20f) {
                    grid[r][c] = 'W';
                } else if (strongLum < cornerAvg - 20f) {
                    grid[r][c] = 'B';
                }
            }
        }
        return grid;
    }

    private List<MoveHint> generateRealisticMoves(char[][] grid) {
        List<MoveHint> moves = new ArrayList<>();
        int[][] knightJumps = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
        };
        int[][] diagDirs = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
        int[][] orthDirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (grid[r][c] != 'W') continue;

                // Пешка снизу вверх
                if (r > 0 && grid[r - 1][c] == '.') {
                    moves.add(new MoveHint(new CellPos(r, c), new CellPos(r - 1, c), "CANDIDATE", 0));
                    if (r == 6 && grid[r - 2][c] == '.') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(r - 2, c), "CANDIDATE", 0));
                    }
                }
                if (r > 0 && c > 0 && grid[r - 1][c - 1] == 'B') {
                    moves.add(new MoveHint(new CellPos(r, c), new CellPos(r - 1, c - 1), "CANDIDATE", 0));
                }
                if (r > 0 && c < 7 && grid[r - 1][c + 1] == 'B') {
                    moves.add(new MoveHint(new CellPos(r, c), new CellPos(r - 1, c + 1), "CANDIDATE", 0));
                }

                // Конь
                for (int[] j : knightJumps) {
                    int nr = r + j[0];
                    int nc = c + j[1];
                    if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && grid[nr][nc] != 'W') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                    }
                }

                // Для дальних фигур берем только первый шаг или взятие, чтобы не рисовать линии через всю доску впустую
                addShortOrCaptureRays(grid, moves, r, c, diagDirs);
                addShortOrCaptureRays(grid, moves, r, c, orthDirs);
            }
        }
        return moves;
    }

    private void addShortOrCaptureRays(char[][] grid, List<MoveHint> moves, int r, int c, int[][] dirs) {
        for (int[] d : dirs) {
            int nr = r + d[0];
            int nc = c + d[1];
            int steps = 0;
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && steps < 2) {
                char target = grid[nr][nc];
                if (target == '.') {
                    moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                } else {
                    if (target == 'B') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                    }
                    break;
                }
                nr += d[0];
                nc += d[1];
                steps++;
            }
        }
    }

    private int scoreMove(char[][] grid, MoveHint mv) {
        int score = 0;
        if (grid[mv.to.r][mv.to.c] == 'B') {
            score += 300;
        }
        if (mv.from.r == 6 && mv.to.r == 4 && (mv.to.c == 3 || mv.to.c == 4)) {
            score += 120;
        }
        double centerDist = Math.abs(mv.to.r - 3.5) + Math.abs(mv.to.c - 3.5);
        score += (int) ((7.0 - centerDist) * 22);
        score += (7 - mv.to.r) * 14;
        return score;
    }

    private float sampleBoxLum(Bitmap bmp, float x0, float y0, float w, float h) {
        int left = clamp((int) x0, 0, bmp.getWidth() - 1);
        int top = clamp((int) y0, 0, bmp.getHeight() - 1);
        int right = clamp((int) (x0 + w), left + 1, bmp.getWidth());
        int bottom = clamp((int) (y0 + h), top + 1, bmp.getHeight());

        float sum = 0f;
        int count = 0;
        int stepX = Math.max(1, (right - left) / 3);
        int stepY = Math.max(1, (bottom - top) / 3);

        for (int y = top; y < bottom; y += stepY) {
            for (int x = left; x < right; x += stepX) {
                sum += sampleLum(bmp, x, y);
                count++;
            }
        }
        return count > 0 ? sum / count : 0f;
    }

    private float sampleLum(Bitmap bmp, float x, float y) {
        int px = clamp((int) x, 0, bmp.getWidth() - 1);
        int py = clamp((int) y, 0, bmp.getHeight() - 1);
        int color = bmp.getPixel(px, py);
        return 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color);
    }

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
