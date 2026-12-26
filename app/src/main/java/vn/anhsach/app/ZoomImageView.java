package vn.anhsach.app;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageView;

/** ImageView hỗ trợ phóng to bằng hai ngón (pinch), nhấn đúp để phóng, và kéo khi đã phóng. */
public class ZoomImageView extends ImageView {

    private final Matrix matrix = new Matrix();
    private final float[] m = new float[9];
    private float minScale = 1f, maxScale = 5f;
    private boolean ready = false;
    private final ScaleGestureDetector scaleDet;
    private final GestureDetector tapDet;
    private Runnable onTap;

    public void setOnTap(Runnable r) { this.onTap = r; }

    public ZoomImageView(Context c) {
        super(c);
        setScaleType(ScaleType.MATRIX);
        scaleDet = new ScaleGestureDetector(c, new ScaleListener());
        tapDet = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                float cur = scale();
                float target = cur > minScale * 1.5f ? minScale : minScale * 3f;
                float factor = target / cur;
                matrix.postScale(factor, factor, e.getX(), e.getY());
                fixTranslation();
                setImageMatrix(matrix);
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (onTap != null) onTap.run();
                return true;
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                matrix.postTranslate(-dx, -dy);
                fixTranslation();
                setImageMatrix(matrix);
                return true;
            }
        });
    }

    private float scale() { matrix.getValues(m); return m[Matrix.MSCALE_X]; }

    @Override protected void onLayout(boolean c, int l, int t, int r, int b) {
        super.onLayout(c, l, t, r, b);
        if (!ready && getDrawable() != null) fit();
    }

    @Override public void setImageDrawable(Drawable d) {
        super.setImageDrawable(d);
        ready = false;
        if (getWidth() > 0) fit();
    }

    private void fit() {
        Drawable d = getDrawable();
        if (d == null || getWidth() == 0) return;
        int dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) return;
        float s = Math.min((float) getWidth() / dw, (float) getHeight() / dh);
        minScale = s; maxScale = s * 6f;
        matrix.reset();
        matrix.postScale(s, s);
        matrix.postTranslate((getWidth() - dw * s) / 2f, (getHeight() - dh * s) / 2f);
        setImageMatrix(matrix);
        ready = true;
    }

    private void fixTranslation() {
        matrix.getValues(m);
        float s = m[Matrix.MSCALE_X];
        Drawable d = getDrawable();
        if (d == null) return;
        RectF rect = new RectF(0, 0, d.getIntrinsicWidth(), d.getIntrinsicHeight());
        matrix.mapRect(rect);
        float dx = 0, dy = 0;
        if (rect.width() <= getWidth()) dx = (getWidth() - rect.width()) / 2f - rect.left;
        else { if (rect.left > 0) dx = -rect.left; else if (rect.right < getWidth()) dx = getWidth() - rect.right; }
        if (rect.height() <= getHeight()) dy = (getHeight() - rect.height()) / 2f - rect.top;
        else { if (rect.top > 0) dy = -rect.top; else if (rect.bottom < getHeight()) dy = getHeight() - rect.bottom; }
        matrix.postTranslate(dx, dy);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        scaleDet.onTouchEvent(e);
        tapDet.onTouchEvent(e);
        return true;
    }

    private final class ScaleListener extends ScaleGestureDetector.SimpleOnScaleGestureListener {
        @Override public boolean onScale(ScaleGestureDetector det) {
            float factor = det.getScaleFactor();
            float cur = scale();
            float next = cur * factor;
            if (next < minScale) factor = minScale / cur;
            else if (next > maxScale) factor = maxScale / cur;
            matrix.postScale(factor, factor, det.getFocusX(), det.getFocusY());
            fixTranslation();
            setImageMatrix(matrix);
            return true;
        }
    }
}
