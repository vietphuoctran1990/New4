package com.eink.puzzle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * View vẽ bàn ghép hình. Tối ưu cho e-ink:
 *  - Chỉ dùng đen/trắng, viền dày, không đổ bóng, không gradient.
 *  - KHÔNG có hoạt ảnh trượt: mỗi nước đi vẽ lại tức thì một lần -> tránh bóng mờ.
 *  - Điều khiển bằng KÉO–GẠT (vuốt) từng miếng về phía ô trống.
 *
 * Bàn cờ dạng "lá cờ": một ô đỗ (ô trống) ở góc trên–trái, bên dưới là lưới ảnh n×n.
 */
public class PuzzleView extends View {

    public interface OnGameEventListener {
        void onMove(int moves);
        void onSolved(int moves);
    }

    private PuzzleGame game = new PuzzleGame(4);
    private boolean imageMode = false;
    private boolean colorMode = false;    // false = E-ink (đen/trắng), true = Màu
    private Bitmap sourceBitmap;          // ảnh gốc đã cắt vuông (có thể null)

    /** Bảng màu cho miếng số ở chế độ Màu (tương phản tốt, chữ trắng nổi rõ). */
    private static final int[] PALETTE = {
            0xFF1565C0, // xanh dương
            0xFF2E7D32, // xanh lá
            0xFFC62828, // đỏ
            0xFFF9A825, // vàng nghệ
            0xFF6A1B9A, // tím
            0xFF00838F, // xanh mòng két
            0xFFD84315, // cam đậm
            0xFFAD1457, // hồng
            0xFF283593, // chàm
            0xFF558B2F  // xanh cốm
    };

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint parkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private int boardLeft, boardTop, boardW, boardH, cell;
    private int touchSlop;
    private OnGameEventListener listener;

    // Trạng thái cử chỉ kéo–gạt
    private float downX, downY;
    private int downRow = -1, downCol = -1;

    public PuzzleView(Context context) {
        super(context);
        init(context);
    }

    public PuzzleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        setBackgroundColor(Color.WHITE);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.WHITE);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(Color.BLACK);
        borderPaint.setStrokeWidth(4f);

        // Ô đỗ vẽ viền nét đứt để phân biệt với miếng ghép
        parkPaint.setStyle(Paint.Style.STROKE);
        parkPaint.setColor(Color.BLACK);
        parkPaint.setStrokeWidth(3f);
        parkPaint.setPathEffect(new DashPathEffect(new float[]{12f, 8f}, 0));

        textPaint.setColor(Color.BLACK);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
    }

    public void setOnGameEventListener(OnGameEventListener l) {
        this.listener = l;
    }

    public int getSize() {
        return game.getSize();
    }

    public boolean isImageMode() {
        return imageMode;
    }

    public int getMoves() {
        return game.getMoves();
    }

    /** Bắt đầu ván mới với cỡ ảnh n×n và xáo trộn. */
    public void newGame(int n) {
        game.reset(n);
        game.shuffle();
        requestLayoutBoard();
        invalidate();
    }

    public void setImageMode(boolean enabled) {
        this.imageMode = enabled;
        invalidate();
    }

    public boolean isColorMode() {
        return colorMode;
    }

    /** Bật chế độ Màu (cho điện thoại) hoặc tắt để về E-ink đen/trắng. */
    public void setColorMode(boolean enabled) {
        this.colorMode = enabled;
        setBackgroundColor(enabled ? 0xFFF5F5F5 : Color.WHITE);
        parkPaint.setColor(enabled ? 0xFF9E9E9E : Color.BLACK);
        invalidate();
    }

    /** Gán ảnh nguồn; ảnh sẽ được cắt thành hình vuông trước khi dùng. */
    public void setSourceBitmap(Bitmap bmp) {
        this.sourceBitmap = cropToSquare(bmp);
        invalidate();
    }

    public boolean hasBitmap() {
        return sourceBitmap != null;
    }

    private Bitmap cropToSquare(Bitmap bmp) {
        if (bmp == null) return null;
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        int s = Math.min(w, h);
        int x = (w - s) / 2;
        int y = (h - s) / 2;
        return Bitmap.createBitmap(bmp, x, y, s, s);
    }

    private void requestLayoutBoard() {
        if (getWidth() > 0 && getHeight() > 0) {
            computeBoard(getWidth(), getHeight());
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeBoard(w, h);
    }

    private void computeBoard(int w, int h) {
        int rows = game.getRows();
        int cols = game.getCols();
        int cw = w / cols;
        int ch = h / rows;
        cell = Math.min(cw, ch);
        boardW = cell * cols;
        boardH = cell * rows;
        boardLeft = (w - boardW) / 2;
        boardTop = (h - boardH) / 2;
        textPaint.setTextSize(cell * 0.42f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (cell <= 0) computeBoard(getWidth(), getHeight());
        int rows = game.getRows();
        int cols = game.getCols();

        // Khung ngoài dày bao quanh lưới ảnh (các hàng 1..n)
        Paint outer = new Paint(borderPaint);
        outer.setStrokeWidth(6f);
        outer.setColor(colorMode ? 0xFF37474F : Color.BLACK);
        int gridTop = boardTop + cell;
        canvas.drawRect(boardLeft, gridTop,
                boardLeft + cols * cell, boardTop + rows * cell, outer);

        // Ô đỗ (0,0) phía trên: viền nét đứt cho dễ nhận biết
        canvas.drawRect(boardLeft + 3, boardTop + 3,
                boardLeft + cell - 3, boardTop + cell - 3, parkPaint);

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                int value = game.valueAt(row, col);
                if (value == PuzzleGame.WALL || value == 0) {
                    continue;            // tường hoặc ô trống: bỏ qua
                }
                int left = boardLeft + col * cell;
                int top = boardTop + row * cell;
                int right = left + cell;
                int bottom = top + cell;

                if (imageMode && sourceBitmap != null) {
                    drawImageTile(canvas, value, left, top, right, bottom);
                } else {
                    drawNumberTile(canvas, value, left, top, right, bottom);
                }
            }
        }
    }

    private void drawNumberTile(Canvas canvas, int value, int left, int top, int right, int bottom) {
        float cx = (left + right) / 2f;
        float cy = (top + bottom) / 2f - (textPaint.ascent() + textPaint.descent()) / 2f;
        if (colorMode) {
            // Miếng màu, bo góc, chữ trắng
            fillPaint.setColor(PALETTE[(value - 1) % PALETTE.length]);
            float r = cell * 0.12f;
            RectF rect = new RectF(left + 3, top + 3, right - 3, bottom - 3);
            canvas.drawRoundRect(rect, r, r, fillPaint);
            fillPaint.setColor(Color.WHITE);
            textPaint.setColor(Color.WHITE);
        } else {
            // E-ink: nền trắng, viền đen, chữ đen
            canvas.drawRect(left, top, right, bottom, fillPaint);
            canvas.drawRect(left + 2, top + 2, right - 2, bottom - 2, borderPaint);
            textPaint.setColor(Color.BLACK);
        }
        canvas.drawText(String.valueOf(value), cx, cy, textPaint);
    }

    private void drawImageTile(Canvas canvas, int value, int left, int top, int right, int bottom) {
        int n = game.getSize();
        // value 1..n*n ánh xạ tới vị trí gốc (value-1) trên ảnh
        int srcIndex = value - 1;
        int srcRow = srcIndex / n;
        int srcCol = srcIndex % n;
        int seg = sourceBitmap.getWidth() / n;
        Rect src = new Rect(srcCol * seg, srcRow * seg, (srcCol + 1) * seg, (srcRow + 1) * seg);
        RectF dst = new RectF(left, top, right, bottom);
        canvas.drawBitmap(sourceBitmap, src, dst, bitmapPaint);
        canvas.drawRect(left + 1, top + 1, right - 1, bottom - 1, borderPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                int[] rc = cellAt(downX, downY);
                downRow = rc[0];
                downCol = rc[1];
                return true;

            case MotionEvent.ACTION_UP:
                handleGesture(event.getX(), event.getY());
                downRow = downCol = -1;
                return true;

            default:
                return true;
        }
    }

    /** Trả về {row, col} của ô tại (x,y) trên bàn, hoặc {-1,-1} nếu ngoài bàn. */
    private int[] cellAt(float x, float y) {
        if (x < boardLeft || x >= boardLeft + boardW
                || y < boardTop || y >= boardTop + boardH) {
            return new int[]{-1, -1};
        }
        int col = (int) ((x - boardLeft) / cell);
        int row = (int) ((y - boardTop) / cell);
        return new int[]{row, col};
    }

    private void handleGesture(float upX, float upY) {
        float dx = upX - downX;
        float dy = upY - downY;
        float adx = Math.abs(dx);
        float ady = Math.abs(dy);

        boolean moved = false;

        if (Math.max(adx, ady) >= touchSlop) {
            // Kéo–gạt: xác định hướng vuốt chủ đạo
            int dir;
            if (adx >= ady) {
                dir = dx > 0 ? PuzzleGame.DIR_RIGHT : PuzzleGame.DIR_LEFT;
            } else {
                dir = dy > 0 ? PuzzleGame.DIR_DOWN : PuzzleGame.DIR_UP;
            }
            // Ưu tiên gạt đúng miếng đã chạm; nếu không khớp thì gạt theo hướng
            if (downRow >= 0 && game.tryMoveTile(downRow, downCol, dir)) {
                moved = true;
            } else {
                moved = game.tryMoveDirection(dir);
            }
        } else if (downRow >= 0) {
            // Chạm nhẹ: trượt miếng vừa chạm nếu kề ô trống (tiện dụng)
            moved = game.tryMove(downRow, downCol);
        }

        if (moved) {
            invalidate();
            if (listener != null) {
                listener.onMove(game.getMoves());
                if (game.isSolved()) {
                    listener.onSolved(game.getMoves());
                }
            }
        }
    }
}
