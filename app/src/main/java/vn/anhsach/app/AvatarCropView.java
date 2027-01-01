package vn.anhsach.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import java.io.ByteArrayOutputStream;

/** Khung chỉnh avatar: chụm để phóng to/thu nhỏ, kéo để di chuyển ảnh trong vòng tròn. */
public class AvatarCropView extends View {

    private Bitmap bmp;
    private final Matrix matrix = new Matrix();
    private final float[] m = new float[9];
    private float cx, cy, r;
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector scaleDet;
    private final GestureDetector moveDet;
    private boolean placed = false;

    public AvatarCropView(Context c) {
        super(c);
        dim.setColor(0xA6000000);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(Color.WHITE);
        stroke.setStrokeWidth(dp(2));
        scaleDet = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                if (bmp == null) return false;
                float factor = d.getScaleFactor();
                matrix.getValues(m);
                float sc = m[Matrix.MSCALE_X];
                float cover = Math.max((2 * r) / bmp.getWidth(), (2 * r) / bmp.getHeight());
                float maxSc = cover * 10f;
                if (sc * factor > maxSc) factor = maxSc / sc;   // chặn phóng quá lớn
                matrix.postScale(factor, factor, d.getFocusX(), d.getFocusY());
                clamp(); invalidate(); return true;
            }
        });
        moveDet = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                // Chỉ kéo khi đúng 1 ngón và không đang chụm, tránh giật khi zoom
                if (scaleDet.isInProgress() || e2.getPointerCount() > 1) return false;
                matrix.postTranslate(-dx, -dy); clamp(); invalidate(); return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (bmp == null) return false;
                // Nhấn đúp: phóng to gấp đôi tại điểm chạm, hoặc về kích thước phủ khung
                matrix.getValues(m);
                float sc = m[Matrix.MSCALE_X];
                float cover = Math.max((2 * r) / bmp.getWidth(), (2 * r) / bmp.getHeight());
                float factor = sc > cover * 1.8f ? cover / sc : 2f;
                matrix.postScale(factor, factor, e.getX(), e.getY());
                clamp(); invalidate(); return true;
            }
        });
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    public void setBitmap(Bitmap b) { bmp = b; placed = false; requestLayout(); invalidate(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        place();
    }

    private void place() {
        if (bmp == null || getWidth() == 0) return;
        cx = getWidth() / 2f;
        cy = getHeight() / 2f;
        r = Math.min(getWidth(), getHeight()) / 2f - dp(16);
        // Thu/phóng để ảnh phủ kín vòng tròn, căn giữa
        float cover = Math.max((2 * r) / bmp.getWidth(), (2 * r) / bmp.getHeight());
        matrix.reset();
        matrix.postScale(cover, cover);
        matrix.postTranslate(cx - bmp.getWidth() * cover / 2f, cy - bmp.getHeight() * cover / 2f);
        placed = true;
    }

    private void clamp() {
        if (bmp == null) return;
        matrix.getValues(m);
        float sc = m[Matrix.MSCALE_X];
        // Cho phép thu nhỏ để cả ảnh lọt vào vòng tròn (nhỏ hơn mức "phủ kín")
        float fit = Math.min((2 * r) / bmp.getWidth(), (2 * r) / bmp.getHeight());
        float minSc = fit * 0.5f;
        if (sc < minSc) { float f = minSc / sc; matrix.postScale(f, f, cx, cy); }
        RectF rect = new RectF(0, 0, bmp.getWidth(), bmp.getHeight());
        matrix.mapRect(rect);
        float dx, dy;
        // Trục X: nếu ảnh hẹp hơn đường kính -> canh giữa; nếu rộng hơn -> không để lộ mép trong khung
        if (rect.width() <= 2 * r) dx = cx - rect.centerX();
        else if (rect.left > cx - r) dx = (cx - r) - rect.left;
        else if (rect.right < cx + r) dx = (cx + r) - rect.right;
        else dx = 0;
        if (rect.height() <= 2 * r) dy = cy - rect.centerY();
        else if (rect.top > cy - r) dy = (cy - r) - rect.top;
        else if (rect.bottom < cy + r) dy = (cy + r) - rect.bottom;
        else dy = 0;
        matrix.postTranslate(dx, dy);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bmp == null) return;
        if (!placed) place();
        canvas.drawColor(0xFF101010);
        canvas.drawBitmap(bmp, matrix, bmpPaint);
        // làm mờ vùng ngoài vòng tròn (lỗ tròn dùng hướng ngược + fill winding)
        Path p = new Path();
        p.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        p.addCircle(cx, cy, r, Path.Direction.CCW);
        canvas.drawPath(p, dim);
        canvas.drawCircle(cx, cy, r, stroke);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        scaleDet.onTouchEvent(e);
        moveDet.onTouchEvent(e);
        return true;
    }

    /** Xuất đúng phần trong vòng tròn thành PNG tròn (nền trong) cạnh `size`px. */
    public byte[] exportPng(int size) {
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Path clip = new Path();
        clip.addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW);
        c.clipPath(clip);
        Matrix exp = new Matrix(matrix);
        float s = size / (2 * r);
        exp.postTranslate(-(cx - r), -(cy - r));
        exp.postScale(s, s);
        c.drawBitmap(bmp, exp, bmpPaint);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        out.compress(Bitmap.CompressFormat.PNG, 100, bos);
        out.recycle();
        return bos.toByteArray();
    }
}
