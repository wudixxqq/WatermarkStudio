package android.graphics;

/** JVM 冒烟测试用的极简桩件（不参与 APK 构建） */
public class RectF {
    public float left, top, right, bottom;

    public RectF() {
    }

    public RectF(float l, float t, float r, float b) {
        left = l;
        top = t;
        right = r;
        bottom = b;
    }

    public RectF(RectF o) {
        left = o.left;
        top = o.top;
        right = o.right;
        bottom = o.bottom;
    }

    public float centerX() {
        return (left + right) / 2f;
    }

    public float centerY() {
        return (top + bottom) / 2f;
    }

    public float width() {
        return right - left;
    }

    public float height() {
        return bottom - top;
    }

    public void set(float l, float t, float r, float b) {
        left = l;
        top = t;
        right = r;
        bottom = b;
    }

    public void inset(float dx, float dy) {
        left += dx;
        top += dy;
        right -= dx;
        bottom -= dy;
    }

    public void setEmpty() {
        left = top = right = bottom = 0;
    }

    public boolean isEmpty() {
        return left >= right || top >= bottom;
    }

    public void set(RectF o) {
        left = o.left;
        top = o.top;
        right = o.right;
        bottom = o.bottom;
    }

    public boolean contains(float x, float y) {
        return x >= left && x <= right && y >= top && y <= bottom;
    }
}
