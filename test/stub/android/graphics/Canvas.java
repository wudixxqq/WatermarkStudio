package android.graphics;

import java.util.ArrayList;
import java.util.List;

/** JVM 冒烟测试用的极简桩件：统计绘制调用并记录绘制过的文字 */
public class Canvas {
    public int drawTextCalls = 0;
    public int drawBitmapCalls = 0;
    public int shapeCalls = 0;
    public final List<String> texts = new ArrayList<>();

    public void drawText(String text, float x, float y, Paint paint) {
        drawTextCalls++;
        texts.add(text);
        if (Float.isNaN(x) || Float.isNaN(y) || Float.isInfinite(x) || Float.isInfinite(y)) {
            throw new IllegalStateException("绘制坐标非法: " + x + "," + y);
        }
    }

    public void drawRoundRect(RectF rect, float rx, float ry, Paint paint) {
        checkRect(rect);
        shapeCalls++;
    }

    public void drawRect(RectF rect, Paint paint) {
        checkRect(rect);
        shapeCalls++;
    }

    public void drawBitmap(Bitmap bitmap, Rect src, RectF dst, Paint paint) {
        if (dst == null) {
            throw new IllegalStateException("bitmap 目标矩形为空");
        }
        checkRect(dst);
        drawBitmapCalls++;
    }

    public void drawCircle(float cx, float cy, float radius, Paint paint) {
        checkFinite(cx, cy, radius);
        shapeCalls++;
    }

    private void checkRect(RectF r) {
        if (r == null) {
            throw new IllegalStateException("矩形为空");
        }
        checkFinite(r.left, r.top, r.right, r.bottom);
    }

    private void checkFinite(float a, float b, float c) {
        if (Float.isNaN(a) || Float.isNaN(b) || Float.isNaN(c)
                || Float.isInfinite(a) || Float.isInfinite(b) || Float.isInfinite(c)) {
            throw new IllegalStateException("绘制坐标非法");
        }
    }

    private void checkFinite(float a, float b, float c, float d) {
        if (Float.isNaN(a) || Float.isNaN(b) || Float.isNaN(c) || Float.isNaN(d)
                || Float.isInfinite(a) || Float.isInfinite(b)
                || Float.isInfinite(c) || Float.isInfinite(d)) {
            throw new IllegalStateException("绘制坐标非法");
        }
    }

    public int save() {
        return 1;
    }

    public void restore() {
    }

    public void translate(float x, float y) {
    }

    public void scale(float sx, float sy) {
    }

    public void clipRect(float l, float t, float r, float b) {
    }
}
