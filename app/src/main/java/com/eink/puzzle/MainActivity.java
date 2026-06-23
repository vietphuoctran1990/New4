package com.eink.puzzle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.Locale;

/**
 * Màn hình chính của game ghép hình trượt cho thiết bị e-ink (Likebook Mars, Android 9).
 */
public class MainActivity extends Activity implements PuzzleView.OnGameEventListener {

    private static final int REQ_PICK_IMAGE = 1001;
    private static final int[] SIZES = {3, 4, 5};
    private static final String PREFS = "eink_puzzle_prefs";
    private static final String KEY_COLOR_MODE = "color_mode";

    private PuzzleView puzzle;
    private TextView txtMoves, txtTime;
    private Button btnSize, btnMode, btnTheme;
    private LinearLayout root;

    private int sizeIndex = 1;            // mặc định 4x4 (giống ảnh Sonic)
    private long startTime;
    private boolean timing = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (timing) {
                updateTime();
                handler.postDelayed(this, 1000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        root = findViewById(R.id.root_container);
        puzzle = findViewById(R.id.puzzle);
        txtMoves = findViewById(R.id.txtMoves);
        txtTime = findViewById(R.id.txtTime);
        btnSize = findViewById(R.id.btnSize);
        btnMode = findViewById(R.id.btnMode);
        btnTheme = findViewById(R.id.btnTheme);

        puzzle.setOnGameEventListener(this);

        findViewById(R.id.btnNew).setOnClickListener(v -> startNewGame());
        btnSize.setOnClickListener(v -> cycleSize());
        btnMode.setOnClickListener(v -> toggleMode());
        btnTheme.setOnClickListener(v -> toggleTheme());
        findViewById(R.id.btnPick).setOnClickListener(v -> pickImage());
        findViewById(R.id.btnRefresh).setOnClickListener(v -> einkFullRefresh());

        // Khôi phục chế độ hiển thị đã lưu (mặc định E-ink cho máy đọc sách)
        boolean colorMode = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean(KEY_COLOR_MODE, false);
        puzzle.setColorMode(colorMode);

        // Ảnh mặc định để chơi kiểu "Ảnh" ngay cả khi chưa chọn từ thư viện
        puzzle.setSourceBitmap(buildDefaultBitmap(600));

        updateSizeLabel();
        updateModeLabel();
        updateThemeLabel();
        startNewGame();
    }

    private void startNewGame() {
        puzzle.newGame(SIZES[sizeIndex]);
        txtMoves.setText(getString(R.string.moves) + ": 0");
        startTime = System.currentTimeMillis();
        timing = true;
        updateTime();
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 1000);
    }

    private void cycleSize() {
        sizeIndex = (sizeIndex + 1) % SIZES.length;
        updateSizeLabel();
        startNewGame();
    }

    private void toggleMode() {
        boolean toImage = !puzzle.isImageMode();
        if (toImage && !puzzle.hasBitmap()) {
            Toast.makeText(this, getString(R.string.pick_image), Toast.LENGTH_SHORT).show();
        }
        puzzle.setImageMode(toImage);
        updateModeLabel();
    }

    private void updateSizeLabel() {
        int n = SIZES[sizeIndex];
        btnSize.setText(getString(R.string.size) + ": " + n + "×" + n);
    }

    private void updateModeLabel() {
        String m = puzzle.isImageMode() ? getString(R.string.mode_image) : getString(R.string.mode_number);
        btnMode.setText(getString(R.string.mode) + ": " + m);
    }

    private void toggleTheme() {
        boolean toColor = !puzzle.isColorMode();
        puzzle.setColorMode(toColor);
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_COLOR_MODE, toColor)
                .apply();
        updateThemeLabel();
        if (!toColor) {
            // Khi quay về E-ink, chớp màn để xoá bóng mờ màu còn sót
            einkFullRefresh();
        }
    }

    private void updateThemeLabel() {
        String t = puzzle.isColorMode() ? getString(R.string.theme_color) : getString(R.string.theme_eink);
        btnTheme.setText(getString(R.string.theme) + ": " + t);
    }

    private void updateTime() {
        long sec = (System.currentTimeMillis() - startTime) / 1000;
        long mm = sec / 60;
        long ss = sec % 60;
        txtTime.setText(String.format(Locale.US, "%s: %02d:%02d", getString(R.string.time), mm, ss));
    }

    private void pickImage() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        startActivityForResult(Intent.createChooser(intent, getString(R.string.pick_image)), REQ_PICK_IMAGE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            Bitmap bmp = loadScaledBitmap(uri, 1024);
            if (bmp != null) {
                puzzle.setSourceBitmap(bmp);
                puzzle.setImageMode(true);
                updateModeLabel();
                startNewGame();
            } else {
                Toast.makeText(this, "Không đọc được ảnh", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /** Đọc ảnh từ Uri và thu nhỏ về tối đa maxDim để tiết kiệm bộ nhớ. */
    private Bitmap loadScaledBitmap(Uri uri, int maxDim) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream is = getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(is, null, bounds);
            if (is != null) is.close();

            int sample = 1;
            int max = Math.max(bounds.outWidth, bounds.outHeight);
            while (max / sample > maxDim) sample *= 2;

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            InputStream is2 = getContentResolver().openInputStream(uri);
            Bitmap bmp = BitmapFactory.decodeStream(is2, null, opts);
            if (is2 != null) is2.close();
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Tạo ảnh mặc định tương phản cao (đen/trắng) để chơi kiểu "Ảnh".
     * Vẽ các vòng tròn đồng tâm + lưới để dễ nhận biết khi bị xáo trộn.
     */
    private Bitmap buildDefaultBitmap(int s) {
        Bitmap bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Color.BLACK);
        p.setStrokeWidth(s * 0.02f);
        float cx = s / 2f, cy = s / 2f;
        for (int r = s / 12; r < s / 2; r += s / 12) {
            c.drawCircle(cx, cy, r, p);
        }
        // Hai đường chéo
        c.drawLine(0, 0, s, s, p);
        c.drawLine(s, 0, 0, s, p);
        // Chữ ở giữa
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.BLACK);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setFakeBoldText(true);
        tp.setTextSize(s * 0.16f);
        tp.setStyle(Paint.Style.FILL);
        // nền trắng cho chữ để nổi bật
        Paint bg = new Paint();
        bg.setColor(Color.WHITE);
        float ty = cy - (tp.ascent() + tp.descent()) / 2f;
        c.drawRect(cx - s * 0.30f, cy - s * 0.12f, cx + s * 0.30f, cy + s * 0.12f, bg);
        c.drawText("E-INK", cx, ty, tp);
        return bmp;
    }

    /**
     * Làm tươi toàn màn cho e-ink: chớp đen rồi trắng để xoá bóng mờ (ghosting).
     */
    private void einkFullRefresh() {
        root.setBackgroundColor(Color.BLACK);
        root.invalidate();
        handler.postDelayed(() -> {
            root.setBackgroundColor(Color.WHITE);
            root.invalidate();
            puzzle.invalidate();
        }, 120);
    }

    // ----- PuzzleView.OnGameEventListener -----

    @Override
    public void onMove(int moves) {
        txtMoves.setText(getString(R.string.moves) + ": " + moves);
    }

    @Override
    public void onSolved(int moves) {
        timing = false;
        handler.removeCallbacks(ticker);
        long sec = (System.currentTimeMillis() - startTime) / 1000;
        String timeStr = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60);
        new AlertDialog.Builder(this)
                .setTitle(R.string.win_title)
                .setMessage(getString(R.string.win_message, moves, timeStr))
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(ticker);
    }
}
