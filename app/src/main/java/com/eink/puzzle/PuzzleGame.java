package com.eink.puzzle;

import java.util.Random;

/**
 * Logic thuần cho trò ghép hình trượt (sliding puzzle) cổ điển kiểu 15-puzzle.
 *
 * tiles[i] giữ giá trị của ô tại vị trí i (i = row * n + col).
 *  - Giá trị từ 1..(n*n-1) là các mảnh.
 *  - Giá trị 0 là ô trống.
 * Trạng thái thắng: tiles = [1, 2, ..., n*n-1, 0].
 */
public class PuzzleGame {

    private int n;
    private int[] tiles;
    private int blankIndex;       // vị trí ô trống
    private int moves;
    private final Random random = new Random();

    public PuzzleGame(int n) {
        reset(n);
    }

    public void reset(int n) {
        this.n = n;
        this.tiles = new int[n * n];
        for (int i = 0; i < n * n - 1; i++) {
            tiles[i] = i + 1;
        }
        tiles[n * n - 1] = 0;
        blankIndex = n * n - 1;
        moves = 0;
    }

    public int getSize() {
        return n;
    }

    public int getMoves() {
        return moves;
    }

    /** Giá trị tại (row, col); 0 nghĩa là ô trống. */
    public int valueAt(int row, int col) {
        return tiles[row * n + col];
    }

    public boolean isBlank(int row, int col) {
        return tiles[row * n + col] == 0;
    }

    /**
     * Xáo trộn bằng cách thực hiện nhiều bước đi hợp lệ ngẫu nhiên từ trạng thái
     * đã giải. Cách này LUÔN tạo ra thế cờ giải được (khác với hoán vị bừa).
     * Sau khi xáo, đặt lại bộ đếm bước về 0.
     */
    public void shuffle() {
        int steps = n * n * 40;        // đủ rối cho mọi cỡ bàn
        int lastBlank = -1;
        for (int s = 0; s < steps; s++) {
            int[] neighbors = neighborsOfBlank();
            int count = 0;
            int[] valid = new int[4];
            for (int nb : neighbors) {
                if (nb >= 0 && nb != lastBlank) {  // tránh đi lùi ngay lập tức
                    valid[count++] = nb;
                }
            }
            if (count == 0) {            // hiếm gặp; cho phép tất cả
                for (int nb : neighbors) {
                    if (nb >= 0) valid[count++] = nb;
                }
            }
            int target = valid[random.nextInt(count)];
            lastBlank = blankIndex;
            swap(blankIndex, target);
            blankIndex = target;
        }
        // Đảm bảo không vô tình ở trạng thái đã thắng
        if (isSolved()) {
            shuffle();
            return;
        }
        moves = 0;
    }

    /** Trả về 4 chỉ số hàng xóm của ô trống (trên, dưới, trái, phải); -1 nếu ngoài biên. */
    private int[] neighborsOfBlank() {
        int row = blankIndex / n;
        int col = blankIndex % n;
        int up = row > 0 ? (row - 1) * n + col : -1;
        int down = row < n - 1 ? (row + 1) * n + col : -1;
        int left = col > 0 ? row * n + (col - 1) : -1;
        int right = col < n - 1 ? row * n + (col + 1) : -1;
        return new int[]{up, down, left, right};
    }

    /**
     * Thử trượt ô tại (row, col) vào ô trống nếu chúng kề nhau.
     * @return true nếu có nước đi.
     */
    public boolean tryMove(int row, int col) {
        int index = row * n + col;
        if (index == blankIndex) return false;
        int br = blankIndex / n;
        int bc = blankIndex % n;
        boolean adjacent = (row == br && Math.abs(col - bc) == 1)
                || (col == bc && Math.abs(row - br) == 1);
        if (!adjacent) return false;
        swap(index, blankIndex);
        blankIndex = index;
        moves++;
        return true;
    }

    private void swap(int a, int b) {
        int t = tiles[a];
        tiles[a] = tiles[b];
        tiles[b] = t;
    }

    public boolean isSolved() {
        for (int i = 0; i < n * n - 1; i++) {
            if (tiles[i] != i + 1) return false;
        }
        return tiles[n * n - 1] == 0;
    }
}
