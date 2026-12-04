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
        float[][] centerLum = new float[8][8];
        float[][] borderLum = new float[8][8];

        float cellW = rect.width() / 8f;
        float cellH = rect.height() / 8f;

        float evenBgSum = 0f;
        int evenBgCount = 0;
        float oddBgSum = 0f;
        int oddBgCount = 0;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                float x0 = rect.left + c * cellW;
                float y0 = rect.top + r * cellH;

                float cLum = sampleBoxLum(bmp, x0 + cellW * 0.36f, y0 + cellH * 0.36f, cellW * 0.28f, cellH * 0.28f);
                float b1 = sampleLum(bmp, x0 + cellW * 0.12f, y0 + cellH * 0.12f);
                float b2 = sampleLum(bmp, x0 + cellW * 0.88f, y0 + cellH * 0.12f);
                float b3 = sampleLum(bmp, x0 + cellW * 0.12f, y0 + cellH * 0.88f);
                float b4 = sampleLum(bmp, x0 + cellW * 0.88f, y0 + cellH * 0.88f);
                float bLum = (b1 + b2 + b3 + b4) * 0.25f;

                centerLum[r][c] = cLum;
                borderLum[r][c] = bLum;

                if (((r + c) & 1) == 0) {
                    evenBgSum += bLum;
                    evenBgCount++;
                } else {
                    oddBgSum += bLum;
                    oddBgCount++;
                }
            }
        }

        float evenAvg = evenBgCount > 0 ? evenBgSum / evenBgCount : 210f;
        float oddAvg = oddBgCount > 0 ? oddBgSum / oddBgCount : 150f;

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                grid[r][c] = '.';
                float expectedBg = (((r + c) & 1) == 0) ? evenAvg : oddAvg;
                float diffFromSquare = Math.abs(centerLum[r][c] - borderLum[r][c]);
                float diffFromExpected = Math.abs(centerLum[r][c] - expectedBg);

                if (diffFromSquare > 26f && diffFromExpected > 22f) {
                    if (centerLum[r][c] > expectedBg + 14f) {
                        grid[r][c] = 'W';
                    } else if (centerLum[r][c] < expectedBg - 14f) {
                        grid[r][c] = 'B';
                    }
                }
            }
        }
        return grid;
    }

    private List<MoveHint> generateCandidateMoves(char[][] grid) {
        List<MoveHint> moves = new ArrayList<>();
        int[] pawnSteps = {-1, -2};
        int[] pawnCaps = {-1, 1};
        int[][] knightJumps = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
        };
        int[][] kingSteps = {
            {-1, -1}, {-1, 0}, {-1, 1},
            {0, -1},           {0, 1},
            {1, -1},  {1, 0},  {1, 1}
        };
        int[][] orthDirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        int[][] diagDirs = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (grid[r][c] != 'W') continue;

                if (r == 6) {
                    for (int step : pawnSteps) {
                        int nr = r + step;
                        if (nr >= 0 && grid[nr][c] == '.') {
                            if (step == -2 && grid[r - 1][c] != '.') continue;
                            moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, c), "CANDIDATE", 0));
                        }
                    }
                } else if (r > 0) {
                    if (grid[r - 1][c] == '.') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(r - 1, c), "CANDIDATE", 0));
                    }
                }

                if (r > 0) {
                    for (int dc : pawnCaps) {
                        int nc = c + dc;
                        if (nc >= 0 && nc < 8 && grid[r - 1][nc] == 'B') {
                            moves.add(new MoveHint(new CellPos(r, c), new CellPos(r - 1, nc), "CANDIDATE", 0));
                        }
                    }
                }

                for (int[] j : knightJumps) {
                    int nr = r + j[0];
                    int nc = c + j[1];
                    if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && grid[nr][nc] != 'W') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                    }
                }

                for (int[] s : kingSteps) {
                    int nr = r + s[0];
                    int nc = c + s[1];
                    if (nr >= 0 && nr < 8 && nc >= 0 && nc < 8 && grid[nr][nc] != 'W') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                    }
                }

                addRayMoves(grid, moves, r, c, orthDirs);
                addRayMoves(grid, moves, r, c, diagDirs);
            }
        }
        return moves;
    }

    private void addRayMoves(char[][] grid, List<MoveHint> moves, int r, int c, int[][] dirs) {
        for (int[] d : dirs) {
            int nr = r + d[0];
            int nc = c + d[1];
            while (nr >= 0 && nr < 8 && nc >= 0 && nc < 8) {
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
            }
        }
    }

    private int scoreMove(char[][] grid, MoveHint mv) {
        int score = 0;
        if (grid[mv.to.r][mv.to.c] == 'B') {
            score += 260;
        }
        if (mv.from.r == 6 && mv.to.r == 4 && (mv.to.c == 3 || mv.to.c == 4)) {
            score += 90;
        }
        double centerDist = Math.abs(mv.to.r - 3.5) + Math.abs(mv.to.c - 3.5);
        score += (int) ((7.0 - centerDist) * 20);
        score += (7 - mv.to.r) * 10;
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
