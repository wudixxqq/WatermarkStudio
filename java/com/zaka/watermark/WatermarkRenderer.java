package com.zaka.watermark;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * 水印绘制核心：预览和成品走同一套计算，保证所见即所得。
 * 所有尺寸都按图片短边的比例计算，批量处理不同分辨率的图也长得一样。
 * 支持两块水印：主水印（时间 + 地点）和自定义水印（任意文字），位置各自独立。
 */
public final class WatermarkRenderer {

    private WatermarkRenderer() {
    }

    public static Paint newTextPaint(float textSize) {
        return newTextPaint(textSize, Fonts.DEFAULT, true);
    }

    public static Paint newTextPaint(float textSize, int font, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(Fonts.typeface(font, bold));
        p.setTextSize(textSize);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }

    public static float lineHeight(Paint p) {
        return p.getTextSize() * 1.32f;
    }

    /** 按最大宽度折行（中英文都按字符断，够用且不会溢出） */
    static List<String> wrap(Paint p, String s, float maxW) {
        List<String> out = new ArrayList<>();
        if (s == null || s.length() == 0) {
            return out;
        }
        if (maxW <= 0f || Fonts.measureText(p, s) <= maxW) {
            out.add(s);
            return out;
        }
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            line.append(ch);
            if (Fonts.measureText(p, line.toString()) > maxW && line.length() > 1) {
                line.setLength(line.length() - 1);
                out.add(line.toString());
                line = new StringBuilder();
                line.append(ch);
            }
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    /** 多行文本：先按换行拆段，每段再按宽度折行 */
    static List<String> wrapMultiline(Paint p, String text, float maxW) {
        List<String> out = new ArrayList<>();
        if (text == null || text.trim().length() == 0) {
            return out;
        }
        String[] parts = text.replace("\r", "").split("\n", -1);
        for (String part : parts) {
            String s = part.trim();
            if (s.length() > 0) {
                out.addAll(wrap(p, s, maxW));
            }
        }
        return out;
    }

    /** 主水印：时间一行 + 地点一行（各自折行） */
    public static List<String> buildLines(Paint p, WatermarkConfig cfg, String timeText, float maxW) {
        List<String> out = new ArrayList<>();
        if (timeText != null && timeText.trim().length() > 0) {
            out.addAll(wrap(p, timeText.trim(), maxW));
        }
        if (cfg.address != null && cfg.address.trim().length() > 0) {
            out.addAll(wrap(p, cfg.address.trim(), maxW));
        }
        return out;
    }

    /** 自定义水印：整段文字按换行 + 宽度排 */
    public static List<String> customLines(Paint p, WatermarkConfig cfg, float maxW) {
        return wrapMultiline(p, cfg.customText, maxW);
    }

    /** 主水印矩形 */
    public static RectF box(Paint p, List<String> lines, WatermarkConfig cfg, float w, float h) {
        return boxAt(p, lines, cfg.xRatio, cfg.yRatio, w, h);
    }

    /** 指定中心比例的文本块矩形，自动夹进画面 */
    public static RectF boxAt(Paint p, List<String> lines, float xRatio, float yRatio, float w, float h) {
        if (lines.isEmpty()) {
            return new RectF(0, 0, 0, 0);
        }
        float lh = lineHeight(p);
        float bw = 0f;
        for (String s : lines) {
            bw = Math.max(bw, Fonts.measureText(p, s));
        }
        float bh = lh * lines.size();
        float left = xRatio * w - bw / 2f;
        float top = yRatio * h - bh / 2f;
        float maxLeft = Math.max(0f, w - bw);
        float maxTop = Math.max(0f, h - bh);
        left = Math.max(0f, Math.min(left, maxLeft));
        top = Math.max(0f, Math.min(top, maxTop));
        return new RectF(left, top, left + bw, top + bh);
    }

    static float fontSize(WatermarkConfig cfg, float w, float h) {
        float base = Math.min(w, h);
        return Math.max(12f, cfg.sizeRatio * base);
    }

    /** 主水印绘制结果（预览用于命中测试） */
    public static RectF measure(WatermarkConfig cfg, String timeText, float w, float h) {
        return measure(cfg, timeText, w, h, cfg.startTime);
    }

    public static RectF measure(WatermarkConfig cfg, String timeText, float w, float h, long ts) {
        if (TargetStyles.isTarget(cfg.style)) {
            return TargetStyles.measure(cfg, timeText, ts, w, h);
        }
        int style = WatermarkStyles.clamp(cfg.style);
        if (style != WatermarkStyles.CLASSIC) {
            return WatermarkStyles.measureMain(cfg, timeText, w, h);
        }
        Paint p = newTextPaint(fontSize(cfg, w, h), cfg.font, true);
        List<String> lines = buildLines(p, cfg, timeText, w * 0.92f);
        return box(p, lines, cfg, w, h);
    }

    /** 自定义水印绘制结果（没内容时返回空矩形） */
    public static RectF measureCustom(WatermarkConfig cfg, float w, float h) {
        if (TargetStyles.isTarget(cfg.style)) {
            // 目标样式把自定义文字融合进模板主体，不再有独立的自定义块
            return new RectF();
        }
        int style = WatermarkStyles.clamp(cfg.style);
        if (style != WatermarkStyles.CLASSIC) {
            return WatermarkStyles.measureCustom(cfg, w, h);
        }
        Paint p = newTextPaint(fontSize(cfg, w, h), cfg.font, true);
        List<String> lines = customLines(p, cfg, w * 0.92f);
        return boxAt(p, lines, cfg.customX, cfg.customY, w, h);
    }

    public static void draw(Canvas canvas, float w, float h, WatermarkConfig cfg, String timeText) {
        draw(canvas, w, h, cfg, timeText, cfg.startTime);
    }

    public static void draw(Canvas canvas, float w, float h, WatermarkConfig cfg, String timeText, long ts) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (TargetStyles.isTarget(cfg.style)) {
            TargetStyles.draw(canvas, w, h, cfg, timeText, ts);
            return;
        }
        int style = WatermarkStyles.clamp(cfg.style);
        if (style != WatermarkStyles.CLASSIC) {
            WatermarkStyles.draw(canvas, w, h, cfg, timeText);
            return;
        }
        float fs = fontSize(cfg, w, h);
        Paint p = newTextPaint(fs, cfg.font, true);
        float lh = lineHeight(p);

        List<String> main = buildLines(p, cfg, timeText, w * 0.92f);
        if (!main.isEmpty()) {
            drawBlock(canvas, p, main, box(p, main, cfg, w, h), lh, cfg, fs);
        }

        List<String> custom = customLines(p, cfg, w * 0.92f);
        if (!custom.isEmpty()) {
            drawBlock(canvas, p, custom,
                    boxAt(p, custom, cfg.customX, cfg.customY, w, h), lh, cfg, fs);
        }
    }

    /** 画一个文字块：阴影层 + 描边层 + 实心层 */
    private static void drawBlock(Canvas canvas, Paint p, List<String> lines, RectF r,
                                  float lh, WatermarkConfig cfg, float fs) {
        int a = Math.max(0, Math.min(255, cfg.alpha));
        int color = (cfg.textColor & 0x00FFFFFF) | (a << 24);
        int strokeColor = (cfg.strokeColor & 0x00FFFFFF) | (a << 24);

        // 阴影层（一次画完，避免逐行重复）
        if (cfg.shadow) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setShadowLayer(fs * 0.16f, 0f, fs * 0.06f, 0xB0000000);
            for (int i = 0; i < lines.size(); i++) {
                Fonts.drawText(canvas, lines.get(i), r.centerX(), baseline(p, r.top, lh, i), p);
            }
            p.clearShadowLayer();
        }

        // 描边层
        if (cfg.stroke) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(fs * cfg.strokeWidthRatio);
            p.setColor(strokeColor);
            p.setStrokeJoin(Paint.Join.ROUND);
            for (int i = 0; i < lines.size(); i++) {
                Fonts.drawText(canvas, lines.get(i), r.centerX(), baseline(p, r.top, lh, i), p);
            }
        }

        // 实心层
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        for (int i = 0; i < lines.size(); i++) {
            Fonts.drawText(canvas, lines.get(i), r.centerX(), baseline(p, r.top, lh, i), p);
        }
    }

    private static float baseline(Paint p, float top, float lh, int index) {
        float centerY = top + lh * index + lh / 2f;
        return centerY - (p.ascent() + p.descent()) / 2f;
    }
}
