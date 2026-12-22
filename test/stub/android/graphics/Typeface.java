package android.graphics;

public class Typeface {
    public static final int DEFAULT = 0;
    public static final int BOLD = 1;

    public static Typeface create(int family, int style) {
        return new Typeface();
    }

    public static Typeface create(Typeface family, int style) {
        return new Typeface();
    }

    public static Typeface createFromAsset(android.content.res.AssetManager mgr, String path) {
        return new Typeface();
    }
}
