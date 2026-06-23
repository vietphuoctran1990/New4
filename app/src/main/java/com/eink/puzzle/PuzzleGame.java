package com.eink.puzzle;

import java.util.Random;

/**
 * Logic cho trò ghép hình trượt kiểu đồ chơi nhựa "huyền thoại 9x".
 *
 * Khác với 15-puzzle cổ điển: ảnh được chia thành ĐỦ n×n miếng (không thiếu góc),
 * và có THÊM một ô trống (ô "đỗ") nằm ở góc TRÊN–TRÁI, NGOÀI lưới ảnh.
 * Ví dụ ảnh 3×3 = 9 miếng thì ô trống là ô thứ 10 ở trên cùng bên trái.
 *
 * Bố cục lưới: rows = n+1 hàng, cols = n cột. Chỉ số i = row * cols + col.
 *   - (0,0)            : ô đỗ / ô trống (giá trị 0 khi trống).
 *   - (0, 1..n-1)      : ô "tường" không dùng (giá trị WALL) — không vẽ, không đi qua.
 *   - (1..n, 0..n-1)   : n×n miếng ảnh, giá trị 1..n*n.
 *
 * Trạng thái thắng: ô (0,0) trống, các miếng 1..n*n xếp đúng thứ tự ở các hàng 1..n.
 */
public class PuzzleGame {

    public static final int WALL = -1;

    // Hướng vuốt
    public static final int DIR_UP = 0;
    public static final int DIR_DOWN = 1;
    public static final int DIR_LEFT = 2;
    public static final int DIR_RIGHT = 3;

    private int n;                 // ảnh n×n
    private int rows;              // n + 1
    private int cols;             // n
    private int[] tiles;
    private int blankIndex;        // vị trí ô trống
    private int moves;
    private final Random random = new Random();

    public PuzzleGame(int n) {
        reset(n);
    }

    public void reset(int n) {
        this.n = n;
        this.rows = n + 1;
        this.cols = n;
        this.tiles = new int[rows * cols];

        // Hàng 0: ô đỗ ở (0,0), các ô còn lại là tường
        tiles[0] = 0;
        for (int c = 1; c < cols; c++) {
            tiles[c] = WALL;
        }
        // Hàng 1..n: các miếng ảnh 1..n*n theo thứ tự
        int v = 1;
        for (int r = 1; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                tiles[r * cols + c] = v++;
            }
        }
        blankIndex = 0;            // (0,0)
        moves = 0;
    }

    public int getSize() { return n; }
    public int getRows() { return rows; }
    public int getCols() { return cols; }
    public int getMoves() { return moves; }

    /** Giá trị tại (row, col): 0 = trống, WALL = ô không dùng, còn lại là miếng. */
    public int valueAt(int row, int col) { return tiles[row * cols + col]; }

    public boolean isBlank(int row, int col) { return tiles[row * cols + col] == 0; }

    public boolean isWall(int row, int col) { return tiles[row * cols + col] == WALL; }

    /** Chỉ số ô hàng xóm theo hướng dir, hoặc -1 nếu ngoài biên hoặc là tường. */
    private int neighbor(int index, int dir) {
        int r = index / cols;
        int c = index % cols;
        switch (dir) {
            case DIR_UP:    r--; break;
            case DIR_DOWN:  r++; break;
            case DIR_LEFT:  c--; break;
            case DIR_RIGHT: c++; break;
            default: return -1;
        }
        if (r < 0 || r >= rows || c < 0 || c >= cols) return -1;
        int idx = r * cols + c;
        if (tiles[idx] == WALL) return -1;
        return idx;
    }

    private static int opposite(int dir) {
        switch (dir) {
            case DIR_UP: return DIR_DOWN;
            case DIR_DOWN: return DIR_UP;
            case DIR_LEFT: return DIR_RIGHT;
            case DIR_RIGHT: return DIR_LEFT;
            default: return -1;
        }
    }

    /**
     * Xáo trộn bằng nhiều bước đi hợp lệ ngẫu nhiên từ trạng thái đã giải
     * -> LUÔN tạo ra thế giải được. Sau khi xáo, đặt lại bộ đếm bước.
     */
    public void shuffle() {
        int steps = rows * cols * 40;
        int lastBlank = -1;
        for (int s = 0; s < steps; s++) {
            int count = 0;
            int[] valid = new int[4];
            for (int d = 0; d < 4; d++) {
                int nb = neighbor(blankIndex, d);
                if (nb >= 0 && nb != lastBlank) {
                    valid[count++] = nb;
                }
            }
            if (count == 0) {
                for (int d = 0; d < 4; d++) {
                    int nb = neighbor(blankIndex, d);
                    if (nb >= 0) valid[count++] = nb;
                }
            }
            if (count == 0) break;     // an toàn (không xảy ra)
            int target = valid[random.nextInt(count)];
            lastBlank = blankIndex;
            swap(blankIndex, target);
            blankIndex = target;
        }
        if (isSolved()) {
            shuffle();
            return;
        }
        moves = 0;
    }

    /** Thử trượt miếng tại (row, col) vào ô trống nếu chúng kề nhau. */
    public boolean tryMove(int row, int col) {
        int index = row * cols + col;
        if (index < 0 || index >= tiles.length) return false;
        if (tiles[index] == WALL || index == blankIndex) return false;
        for (int d = 0; d < 4; d++) {
            if (neighbor(index, d) == blankIndex) {
                swap(index, blankIndex);
                blankIndex = index;
                moves++;
                return true;
            }
        }
        return false;
    }

    /**
     * Trượt đúng miếng tại (row, col) theo hướng dir vào ô trống.
     * Chỉ thành công nếu ô trống đúng là hàng xóm của miếng theo hướng đó.
     * Dùng cho thao tác "kéo gạt từng miếng".
     */
    public boolean tryMoveTile(int row, int col, int dir) {
        int index = row * cols + col;
        if (index < 0 || index >= tiles.length) return false;
        if (tiles[index] == WALL || index == blankIndex) return false;
        if (neighbor(index, dir) != blankIndex) return false;
        swap(index, blankIndex);
        blankIndex = index;
        moves++;
        return true;
    }

    /**
     * Trượt theo hướng vuốt dir: miếng nằm phía đối diện ô trống sẽ trượt theo
     * hướng dir để lấp vào ô trống. (Vuốt phải -> miếng bên trái ô trống đi sang phải.)
     */
    public boolean tryMoveDirection(int dir) {
        int src = neighbor(blankIndex, opposite(dir));
        if (src < 0) return false;
        swap(src, blankIndex);
        blankIndex = src;
        moves++;
        return true;
    }

    private void swap(int a, int b) {
        int t = tiles[a];
        tiles[a] = tiles[b];
        tiles[b] = t;
    }

    public boolean isSolved() {
        if (tiles[0] != 0) return false;
        int v = 1;
        for (int r = 1; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (tiles[r * cols + c] != v++) return false;
            }
        }
        return true;
    }
}
