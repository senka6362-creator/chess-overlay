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

        List<MoveHint> candidates = generateCandidateMoves(grid);
        if (candidates.isEmpty()) {
            lastGridKey = key;
            lastAnalysis = new Analysis(null, null, null);
            return lastAnalysis;
        }

        List<MoveHint> scored = new ArrayList<>();
        for (MoveHint mv : candidates) {
            scored.add(new MoveHint(mv.from, mv.to, "CANDIDATE", scoreMove(grid, mv)));
        }

        Collections.sort(scored, new Comparator<MoveHint>() {
            @Override
            public int compare(MoveHint a, MoveHint b) {
                return Integer.compare(b.score, a.score);
            }
        });

        MoveHint best = scored.get(0);
        MoveHint brilliant = new MoveHint(best.from, best.to, "BRILLIANT", best.score);
        MoveHint attack = new MoveHint(best.from, best.to, "ATTACK", best.score);
        MoveHint defense = new MoveHint(best.from, best.to, "DEFENSE", best.score);

        for (MoveHint mv : scored) {
            if (mv.to.r <= 3) {
                attack = new MoveHint(mv.from, mv.to, "ATTACK", mv.score);
                break;
            }
        }
        for (MoveHint mv : scored) {
            if (mv.to.r >= 4 && !(mv.from.r == best.from.r && mv.from.c == best.from.c && mv.to.r == best.to.r && mv.to.c == best.to.c)) {
                defense = new MoveHint(mv.from, mv.to, "DEFENSE", mv.score);
                break;
            }
        }

        lastGridKey = key;
        lastAnalysis = new Analysis(brilliant, attack, defense);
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
                int cx = clamp((int) (rect.left + (c + 0.5f) * cellW), 0, bmp.getWidth() - 1);
                int cy = clamp((int) (rect.top + (r + 0.5f) * cellH), 0, bmp.getHeight() - 1);
                int ex = clamp((int) (rect.left + (c + 0.16f) * cellW), 0, bmp.getWidth() - 1);
                int ey = clamp((int) (rect.top + (r + 0.16f) * cellH), 0, bmp.getHeight() - 1);

                float centerLum = luminance(bmp.getPixel(cx, cy));
                float edgeLum = luminance(bmp.getPixel(ex, ey));
                float diff = Math.abs(centerLum - edgeLum);

                if (diff > 22f) {
                    grid[r][c] = centerLum > edgeLum ? 'W' : 'B';
                }
            }
        }
        return grid;
    }

    private List<MoveHint> generateCandidateMoves(char[][] grid) {
        List<MoveHint> moves = new ArrayList<>();
        int[][] dirs = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1},
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1},
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
        };

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (grid[r][c] == 'W') {
                    for (int[] d : dirs) {
                        int nr = r + d[0];
                        int nc = c + d[1];
                        if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && grid[nr][nc] != 'W') {
                            moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                        }
                    }
                }
            }
        }
        return moves;
    }

    private int scoreMove(char[][] grid, MoveHint mv) {
        int score = 0;
        if (grid[mv.to.r][mv.to.c] == 'B') {
            score += 200;
        }
        double centerDist = Math.abs(mv.to.r - 3.5) + Math.abs(mv.to.c - 3.5);
        score += (int) ((7.0 - centerDist) * 18);
        score += (7 - mv.to.r) * 12;
        return score;
    }

    private float luminance(int color) {
        return 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color);
    }

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
