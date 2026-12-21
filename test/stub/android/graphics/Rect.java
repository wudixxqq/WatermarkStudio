package android.graphics;

/** JVM 冒烟测试用的极简 Rect 桩件 */
public class Rect {
    public int left, top, right, bottom;

    public Rect() {
    }

    public Rect(int l, int t, int r, int b) {
        left = l;
        top = t;
        right = r;
        bottom = b;
    }
}
