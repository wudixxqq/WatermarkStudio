package android.graphics;

/** JVM 冒烟测试用的极简 Bitmap 桩件 */
public class Bitmap {
    public enum Config {ARGB_8888, RGB_565}

    public int getWidth() {
        return 0;
    }

    public int getHeight() {
        return 0;
    }

    public boolean isRecycled() {
        return false;
    }
}
