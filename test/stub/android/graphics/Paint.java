package android.graphics;

/** JVM 冒烟测试用的极简桩件：文字宽度按 中文1.0em / 西文0.52em 估算 */
public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final int SUBPIXEL_TEXT_FLAG = 128;
    public static final int FILTER_BITMAP_FLAG = 2;

    public enum Style {FILL, STROKE, FILL_AND_STROKE}

    public enum Align {LEFT, CENTER, RIGHT}

    public enum Join {MITER, ROUND, BEVEL}

    private float textSize = 12f;
    private Style style = Style.FILL;
    private Align align = Align.LEFT;
    private int color = 0xFF000000;
    private Typeface typeface;

    public Paint() {
    }

    public Paint(int flags) {
    }

    public Paint(Paint src) {
        textSize = src.textSize;
        style = src.style;
        align = src.align;
        color = src.color;
        typeface = src.typeface;
    }

    public void setTypeface(Typeface tf) {
        typeface = tf;
    }

    public Typeface getTypeface() {
        return typeface;
    }

    public boolean hasGlyph(String s) {
        return true;
    }

    public void setTextSize(float s) {
        textSize = s;
    }

    public float getTextSize() {
        return textSize;
    }

    public void setTextAlign(Align a) {
        align = a;
    }

    public Align getTextAlign() {
        return align;
    }

    public void setStyle(Style s) {
        style = s;
    }

    public Style getStyle() {
        return style;
    }

    public void setColor(int c) {
        color = c;
    }

    public void setAlpha(int a) {
    }

    public int getColor() {
        return color;
    }

    public void setShadowLayer(float radius, float dx, float dy, int c) {
    }

    public void clearShadowLayer() {
    }

    public void setStrokeWidth(float w) {
    }

    public void setStrokeJoin(Join j) {
    }

    public float ascent() {
        return -0.93f * textSize;
    }

    public float descent() {
        return 0.24f * textSize;
    }

    public float measureText(String s) {
        if (s == null) {
            return 0f;
        }
        float w = 0f;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            w += (ch > 0x2E80 ? 1.0f : 0.52f) * textSize;
        }
        return w;
    }
}
