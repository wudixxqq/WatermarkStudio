package com.zaka.watermark;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.IdentityHashMap;

/**
 * 内置水印字体：字体文件已按水印常用字集子集化并打包在 assets/fonts 下，
 * 无需联网或额外下载。首次使用时加载并缓存 Typeface，后续切换直接复用。
 * 若用户输入了极生僻字超出子集范围，绘制时自动回落到系统字体，避免缺字或乱码。
 */
public final class Fonts {

    public static final int DEFAULT = 0;

    private static final String[] NAMES = {
            "系统默认", "思源黑体", "思源宋体", "站酷快乐体", "马善政楷书", "站酷小薇体"
    };
    private static final String[] PATHS = {
            "",
            "fonts/NotoSansSC-Regular.otf",
            "fonts/NotoSerifSC-Regular.otf",
            "fonts/ZCOOLKuaiLe-Regular.ttf",
            "fonts/MaShanZheng-Regular.ttf",
            "fonts/ZCOOLXiaoWei-Regular.ttf"
    };

    private static Context appContext;
    private static final Typeface[] CACHE = new Typeface[PATHS.length];
    private static final Typeface[] BOLD_CACHE = new Typeface[PATHS.length];
    private static final boolean[] LOADED = new boolean[PATHS.length];
    /** 记录内置字体及其粗体副本，便于绘制时识别并开启缺字回落 */
    private static final IdentityHashMap<Typeface, Boolean> CUSTOM_BOLD = new IdentityHashMap<>();

    private Fonts() {
    }

    public static void init(Context context) {
        if (context == null || appContext != null) {
            return;
        }
        appContext = context.getApplicationContext();
        if (appContext == null) {
            appContext = context;
        }
    }

    public static int count() {
        return NAMES.length;
    }

    public static String name(int index) {
        if (index < 0 || index >= NAMES.length) {
            return NAMES[DEFAULT];
        }
        return NAMES[index];
    }

    public static boolean isBuiltIn(int index) {
        return index > 0 && index < PATHS.length;
    }

    /** 取字体；未选择内置字体或加载失败时回落到系统默认字体 */
    public static Typeface typeface(int index, boolean bold) {
        if (!isBuiltIn(index)) {
            return Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : 0);
        }
        Typeface base = load(index);
        if (base == null) {
            return Typeface.create(Typeface.DEFAULT, bold ? Typeface.BOLD : 0);
        }
        if (!bold) {
            return base;
        }
        if (BOLD_CACHE[index] == null) {
            Typeface b = Typeface.create(base, Typeface.BOLD);
            BOLD_CACHE[index] = b;
            CUSTOM_BOLD.put(b, Boolean.TRUE);
        }
        return BOLD_CACHE[index];
    }

    private static Typeface load(int index) {
        if (LOADED[index]) {
            return CACHE[index];
        }
        if (appContext == null) {
            return null;
        }
        LOADED[index] = true;
        try {
            Typeface tf = Typeface.createFromAsset(appContext.getAssets(), PATHS[index]);
            CACHE[index] = tf;
            if (tf != null) {
                CUSTOM_BOLD.put(tf, Boolean.FALSE);
            }
        } catch (Throwable ignored) {
            CACHE[index] = null;
        }
        return CACHE[index];
    }

    private static boolean isCustomTypeface(Typeface tf) {
        return tf != null && CUSTOM_BOLD.containsKey(tf);
    }

    private static Paint fallbackPaint(Paint src) {
        Paint fb = new Paint(src);
        Typeface tf = src.getTypeface();
        Boolean bold = CUSTOM_BOLD.get(tf);
        fb.setTypeface(Typeface.create(Typeface.DEFAULT,
                Boolean.TRUE.equals(bold) ? Typeface.BOLD : 0));
        return fb;
    }

    /** 测量文字宽度；内置字体缺字时按字符回落到系统字体测量 */
    public static float measureText(Paint p, String s) {
        if (p == null || s == null || s.length() == 0) {
            return 0f;
        }
        if (!isCustomTypeface(p.getTypeface()) || p.hasGlyph(s)) {
            return p.measureText(s);
        }
        float total = 0f;
        Paint fb = null;
        int i = 0;
        int n = s.length();
        while (i < n) {
            int cp = s.codePointAt(i);
            int len = Character.charCount(cp);
            String ch = s.substring(i, i + len);
            if (p.hasGlyph(ch)) {
                total += p.measureText(ch);
            } else {
                if (fb == null) {
                    fb = fallbackPaint(p);
                }
                total += fb.measureText(ch);
            }
            i += len;
        }
        return total;
    }

    /** 绘制文字；内置字体缺字时按字符回落到系统字体绘制，保持原对齐方式 */
    public static void drawText(Canvas canvas, String s, float x, float baseline, Paint p) {
        if (canvas == null || p == null || s == null || s.length() == 0) {
            return;
        }
        if (!isCustomTypeface(p.getTypeface()) || p.hasGlyph(s)) {
            canvas.drawText(s, x, baseline, p);
            return;
        }
        float total = measureText(p, s);
        Paint.Align align = p.getTextAlign();
        float cx = x;
        if (align == Paint.Align.CENTER) {
            cx -= total / 2f;
        } else if (align == Paint.Align.RIGHT) {
            cx -= total;
        }
        Paint main = new Paint(p);
        main.setTextAlign(Paint.Align.LEFT);
        Paint fb = null;
        int i = 0;
        int n = s.length();
        while (i < n) {
            int cp = s.codePointAt(i);
            int len = Character.charCount(cp);
            boolean has = p.hasGlyph(s.substring(i, i + len));
            int j = i + len;
            while (j < n) {
                int cp2 = s.codePointAt(j);
                int len2 = Character.charCount(cp2);
                if (p.hasGlyph(s.substring(j, j + len2)) != has) {
                    break;
                }
                j += len2;
            }
            String run = s.substring(i, j);
            Paint use;
            if (has) {
                use = main;
            } else {
                if (fb == null) {
                    fb = fallbackPaint(p);
                    fb.setTextAlign(Paint.Align.LEFT);
                }
                use = fb;
            }
            canvas.drawText(run, cx, baseline, use);
            cx += use.measureText(run);
            i = j;
        }
    }
}
