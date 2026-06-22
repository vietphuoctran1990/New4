package com.eink.puzzle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * View vẽ bàn ghép hình. Tối ưu cho e-ink:
 *  - Chỉ dùng đen/trắng, viền dày, không đổ bóng, không gradient.
 *  - KHÔNG có hoạt ảnh trượt: mỗi nước đi vẽ lại tức thì một lần -> tránh bóng mờ.
 *  - Chạm-để-đi (tap) thay vì kéo, giảm số lần làm tươi màn hình.
 */
public class PuzzleView extends View {

    public interface OnGameEventListener {
        void onMove(int moves);
        void onSolved(int moves);
    }

    private PuzzleGame game = new PuzzleGame(4);
    private boolean imageMode = false;
    private Bitmap sourceBitmap;          // ảnh gốc đã cắt vuông (có thể null)

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);

    private int boardLeft, boardTop, boardSize, cell;
    private OnGameEventListener listener;

    public PuzzleView(Context context) {
        super(context);
        init();
    }

    public PuzzleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setBackgroundColor(Color.WHITE);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.WHITE);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(Color.BLACK);
        borderPaint.setStrokeWidth(4f);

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

    /** Bắt đầu ván mới với cỡ bàn cho trước và xáo trộn. */
    public void newGame(int n) {
        game.reset(n);
        game.shuffle();
        invalidate();
    }

    public void setImageMode(boolean enabled) {
        this.imageMode = enabled;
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

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        computeBoard(w, h);
    }

    private void computeBoard(int w, int h) {
        boardSize = Math.min(w, h);
        int n = game.getSize();
        cell = boardSize / n;
        boardSize = cell * n;                 // bo tròn cho chia hết
        boardLeft = (w - boardSize) / 2;
        boardTop = (h - boardSize) / 2;
        textPaint.setTextSize(cell * 0.42f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (cell <= 0) computeBoard(getWidth(), getHeight());
        int n = game.getSize();

        // Khung ngoài dày
        Paint outer = new Paint(borderPaint);
        outer.setStrokeWidth(6f);
        canvas.drawRect(boardLeft, boardTop, boardLeft + boardSize, boardTop + boardSize, outer);

        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                int value = game.valueAt(row, col);
                int left = boardLeft + col * cell;
                int top = boardTop + row * cell;
                int right = left + cell;
                int bottom = top + cell;

                if (value == 0) {
                    // Ô trống: để trắng, không viền -> dễ nhận biết trên e-ink
                    continue;
                }

                if (imageMode && sourceBitmap != null) {
                    drawImageTile(canvas, value, left, top, right, bottom);
                } else {
                    drawNumberTile(canvas, value, left, top, right, bottom);
                }
            }
        }
    }

    private void drawNumberTile(Canvas canvas, int value, int left, int top, int right, int bottom) {
        canvas.drawRect(left, top, right, bottom, fillPaint);
        canvas.drawRect(left + 2, top + 2, right - 2, bottom - 2, borderPaint);
        float cx = (left + right) / 2f;
        float cy = (top + bottom) / 2f - (textPaint.ascent() + textPaint.descent()) / 2f;
        canvas.drawText(String.valueOf(value), cx, cy, textPaint);
    }

    private void drawImageTile(Canvas canvas, int value, int left, int top, int right, int bottom) {
        int n = game.getSize();
        // value 1..n*n-1 ánh xạ tới vị trí gốc (value-1) trên ảnh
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
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = event.getX();
            float y = event.getY();
            if (x < boardLeft || x >= boardLeft + boardSize
                    || y < boardTop || y >= boardTop + boardSize) {
                return true;
            }
            int col = (int) ((x - boardLeft) / cell);
            int row = (int) ((y - boardTop) / cell);
            if (game.tryMove(row, col)) {
                invalidate();
                if (listener != null) {
                    listener.onMove(game.getMoves());
                    if (game.isSolved()) {
                        listener.onSolved(game.getMoves());
                    }
                }
            }
            return true;
        }
        return true;
    }
}
