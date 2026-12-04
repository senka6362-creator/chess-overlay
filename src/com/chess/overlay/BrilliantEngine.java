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

        List<MoveHint> candidates = generateMoves(grid);
        if (candidates.isEmpty()) {
            lastGridKey = key;
            lastAnalysis = new Analysis(null, null, null);
            return lastAnalysis;
        }

        List<MoveHint> scored = new ArrayList<>();
        for (MoveHint mv : candidates) {
            scored.add(new MoveHint(mv.from, mv.to, "BEST", evaluateMove(grid, mv)));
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

                float midLum = sampleBoxLum(bmp, x0 + cellW * 0.30f, y0 + cellH * 0.28f, cellW * 0.40f, cellH * 0.40f);
                float baseLum = sampleBoxLum(bmp, x0 + cellW * 0.32f, y0 + cellH * 0.65f, cellW * 0.36f, cellH * 0.24f);

                float peakDelta = Math.max(Math.abs(midLum - cornerAvg), Math.abs(baseLum - cornerAvg));
                if (peakDelta < 36f) {
                    continue;
                }

                float strongLum = (Math.abs(midLum - cornerAvg) >= Math.abs(baseLum - cornerAvg)) ? midLum : baseLum;
                if (strongLum > cornerAvg + 22f) {
                    grid[r][c] = 'W';
                } else if (strongLum < cornerAvg - 22f) {
                    grid[r][c] = 'B';
                }
            }
        }
        return grid;
    }

    private List<MoveHint> generateMoves(char[][] grid) {
        List<MoveHint> moves = new ArrayList<>();
        int[][] knightJumps = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
        };
        int[][] kingSteps = {
            {-1, -1}, {-1, 0}, {-1, 1},
            {0, -1},           {0, 1},
            {1, -1},  {1, 0},  {1, 1}
        };
        int[][] diagDirs = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
        int[][] orthDirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                if (grid[r][c] != 'W') continue;

                // Пешка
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
                    if (inBounds(nr, nc) && grid[nr][nc] != 'W') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                    }
                }

                // Король
                for (int[] s : kingSteps) {
                    int nr = r + s[0];
                    int nc = c + s[1];
                    if (inBounds(nr, nc) && grid[nr][nc] != 'W') {
                        moves.add(new MoveHint(new CellPos(r, c), new CellPos(nr, nc), "CANDIDATE", 0));
                    }
                }

                // Линии и диагонали
                addRayMoves(grid, moves, r, c, diagDirs);
                addRayMoves(grid, moves, r, c, orthDirs);
            }
        }
        return moves;
    }

    private void addRayMoves(char[][] grid, List<MoveHint> moves, int r, int c, int[][] dirs) {
        for (int[] d : dirs) {
            int nr = r + d[0];
            int nc = c + d[1];
            while (inBounds(nr, nc)) {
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

    private int evaluateMove(char[][] grid, MoveHint mv) {
        char[][] next = cloneGrid(grid);
        char moving = next[mv.from.r][mv.from.c];
        char captured = next[mv.to.r][mv.to.c];

        next[mv.from.r][mv.from.c] = '.';
        next[mv.to.r][mv.to.c] = moving;

        int score = 0;

        // Взятие фигуры противника
        if (captured == 'B') {
            score += 340;
        }

        // Развитие с задних рядов и контроль центра
        if (mv.from.r >= 6 && mv.to.r <= 5) {
            score += 85;
        }
        if (mv.from.r == 6 && mv.to.r == 4 && (mv.to.c == 3 || mv.to.c == 4)) {
            score += 130;
        }
        if ((mv.to.r == 3 || mv.to.r == 4) && (mv.to.c == 3 || mv.to.c == 4)) {
            score += 75;
        } else if (mv.to.r >= 2 && mv.to.r <= 5 && mv.to.c >= 2 && mv.to.c <= 5) {
            score += 35;
        }

        // Штраф за подставление фигуры под удар вражеской пешки или фигуры рядом
        if (isAttackedByEnemy(next, mv.to.r, mv.to.c)) {
            score -= (captured == 'B') ? 160 : 280;
        }

        // Штраф, если оставили свою фигуру на старом месте под прямой атакой
        if (isAttackedByEnemy(next, mv.from.r, mv.from.c)) {
            score -= 60;
        }

        // Не тянем короля в центр в начале/середине игры
        if (mv.from.r == 7 && mv.from.c == 4 && (mv.to.r < 6 || (mv.to.c >= 3 && mv.to.c <= 5))) {
            score -= 140;
        }

        return score;
    }

    private boolean isAttackedByEnemy(char[][] grid, int r, int c) {
        // Вражеская пешка бьёт сверху вниз по диагоналям (r + 1, c - 1) и (r + 1, c + 1)
        if (inBounds(r + 1, c - 1) && grid[r + 1][c - 1] == 'B') return true;
        if (inBounds(r + 1, c + 1) && grid[r + 1][c + 1] == 'B') return true;

        // Конь противника
        int[][] knightJumps = {
            {-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
            {1, -2}, {1, 2}, {2, -1}, {2, 1}
        };
        for (int[] j : knightJumps) {
            int nr = r + j[0];
            int nc = c + j[1];
            if (inBounds(nr, nc) && grid[nr][nc] == 'B') return true;
        }

        // Прямые линии и диагонали с фигурой противника
        int[][] allDirs = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1},
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
        };
        for (int[] d : allDirs) {
            int nr = r + d[0];
            int nc = c + d[1];
            while (inBounds(nr, nc)) {
                char ch = grid[nr][nc];
                if (ch == 'B') return true;
                if (ch != '.') break;
                nr += d[0];
                nc += d[1];
            }
        }
        return false;
    }

    private char[][] cloneGrid(char[][] src) {
        char[][] copy = new char[8][8];
        for (int r = 0; r < 8; r++) {
            System.arraycopy(src[r], 0, copy[r], 0, 8);
        }
        return copy;
    }

    private boolean inBounds(int r, int c) {
        return r >= 0 && r < 8 && c >= 0 && c < 8;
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
