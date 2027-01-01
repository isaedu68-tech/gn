package vn.anhsach.app;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;

import java.io.ByteArrayOutputStream;

/** Tạo ảnh đại diện hình tròn (PNG nền trong) từ một ảnh bất kỳ. */
public final class AvatarMaker {

    private AvatarMaker() {}

    /** Cắt vuông ở giữa, bo tròn, trả về PNG (có alpha) cạnh `size`px. */
    public static byte[] roundPng(Bitmap src, int size) {
        if (size <= 0) size = 640;

        // 1) Cắt vuông ở giữa
        int w = src.getWidth(), h = src.getHeight();
        int side = Math.min(w, h);
        int left = (w - side) / 2, top = (h - side) / 2;

        // 2) Vẽ vùng vuông đã cắt, thu về kích thước đích, bo tròn bằng shader
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);

        // Đưa ảnh nguồn (đã cắt) về đúng ô size x size qua shader + matrix
        Bitmap square = Bitmap.createBitmap(src, left, top, side, side);
        BitmapShader shader = new BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        float scale = (float) size / side;
        m.setScale(scale, scale);
        shader.setLocalMatrix(m);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(shader);
        float r = size / 2f;
        canvas.drawCircle(r, r, r, paint);

        if (square != src) square.recycle();

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        out.compress(Bitmap.CompressFormat.PNG, 100, bos);
        out.recycle();
        return bos.toByteArray();
    }
}
