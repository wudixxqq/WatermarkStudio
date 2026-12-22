package com.zaka.watermark;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * 内置水印样式。
 * <p>
 * 样式只改变版式与配色，内容仍来自现有变量规则：
 * 时间文本（由 timePattern 格式化后传入）、地点（cfg.address）、
 * 自定义文字（cfg.customText，支持换行）。位置、字号、透明度、颜色
 * 与经典样式共用同一份配置，预览和输出走同一套布局，保证所见即所得。
 * <p>
 * 所有尺寸都以图片短边推算出的字号 fs 为基准等比缩放，不写死像素，
 * 因此同一张图在预览分辨率与输出分辨率下观感一致；旋转在 ImageProcessor
 * 里先摆正再绘制，样式本身按实际宽高排版，不会拉伸变形。
 */
public final class WatermarkStyles {

    public static final int CLASSIC = 0;
    public static final int BUSINESS = 1;
    public static final int MAGAZINE = 2;
    public static final int FILM = 3;
    public static final int FRESH = 4;
    public static final int CHECKIN = 5;
    public static final int ENGINEERING = 6;
    public static final int BOLD = 7;
    public static final int POLAROID = 8;
    public static final int COUNT = 9;

    private static final String[] NAMES = {
            "经典", "简约商务", "杂志双栏", "复古胶片", "文艺清新",
            "打卡记录", "工程记录", "极简大字", "拍立得"
    };

    /** 每个样式的默认文字色，切换样式时由界面写入 cfg.textColor，之后仍可手动改色 */
    private static final int[] DEFAULT_TEXT_COLORS = {
            0xFFFFFFFF, 0xFFFFFFFF, 0xFF1F2937, 0xFF5B4A2E, 0xFF3A4A57,
            0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF2B2B2B
    };

    private static final int ALIGN_LEFT = 0;
    private static final int ALIGN_CENTER = 1;
    private static final int ALIGN_RIGHT = 2;

    /** 当前线程正在使用的字体，避免预览与批量导出并发时互相干扰 */
    private static final ThreadLocal<Integer> ACTIVE_FONT = new ThreadLocal<>();

    private WatermarkStyles() {
    }

    public static String name(int style) {
        return NAMES[clamp(style)];
    }

    public static int defaultTextColor(int style) {
        return DEFAULT_TEXT_COLORS[clamp(style)];
    }

    public static int clamp(int style) {
        return style < 0 || style >= COUNT ? CLASSIC : style;
    }

    // ------------------------------------------------------------------ 对外入口

    public static void draw(Canvas canvas, float w, float h, WatermarkConfig cfg, String timeText) {
        int style = clamp(cfg.style);
        if (style == CLASSIC || w <= 0 || h <= 0) {
            return;
        }
        Integer prev = ACTIVE_FONT.get();
        ACTIVE_FONT.set(cfg.font);
        try {
            Scene main = build(style, cfg, timeText, false, w, h);
            if (main != null) {
                render(canvas, main);
            }
            if (hasText(cfg.customText)) {
                Scene custom = build(style, cfg, null, true, w, h);
                if (custom != null) {
                    render(canvas, custom);
                }
            }
        } finally {
            if (prev == null) {
                ACTIVE_FONT.remove();
            } else {
                ACTIVE_FONT.set(prev);
            }
        }
    }

    public static RectF measureMain(WatermarkConfig cfg, String timeText, float w, float h) {
        int style = clamp(cfg.style);
        if (style == CLASSIC || w <= 0 || h <= 0) {
            return new RectF();
        }
        Integer prev = ACTIVE_FONT.get();
        ACTIVE_FONT.set(cfg.font);
        try {
            Scene sc = build(style, cfg, timeText, false, w, h);
            return sc == null ? new RectF() : new RectF(sc.bounds);
        } finally {
            if (prev == null) {
                ACTIVE_FONT.remove();
            } else {
                ACTIVE_FONT.set(prev);
            }
        }
    }

    public static RectF measureCustom(WatermarkConfig cfg, float w, float h) {
        int style = clamp(cfg.style);
        if (style == CLASSIC || w <= 0 || h <= 0) {
            return new RectF();
        }
        Integer prev = ACTIVE_FONT.get();
        ACTIVE_FONT.set(cfg.font);
        try {
            Scene sc = build(style, cfg, null, true, w, h);
            return sc == null ? new RectF() : new RectF(sc.bounds);
        } finally {
            if (prev == null) {
                ACTIVE_FONT.remove();
            } else {
                ACTIVE_FONT.set(prev);
            }
        }
    }

    /** 统一构建入口：内容超出画面时按比例缩小字号重排，避免溢出或变形 */
    private static Scene build(int style, WatermarkConfig cfg, String timeText,
                               boolean custom, float w, float h) {
        float fs = WatermarkRenderer.fontSize(cfg, w, h);
        Scene sc = null;
        for (int pass = 0; pass < 3; pass++) {
            sc = layout(style, cfg, timeText, custom, w, h, fs);
            if (sc == null || sc.isEmpty()) {
                return null;
            }
            float bw = sc.bounds.width();
            float bh = sc.bounds.height();
            float k = Math.min((w * 0.96f) / Math.max(bw, 1f), (h * 0.96f) / Math.max(bh, 1f));
            if (k >= 0.999f) {
                break;
            }
            fs = Math.max(2f, fs * k * 0.98f);
        }
        return sc;
    }

    private static Scene layout(int style, WatermarkConfig cfg, String timeText,
                                boolean custom, float w, float h, float fs) {
        float a = Math.max(0f, Math.min(1f, cfg.alpha / 255f));
        switch (style) {
            case BUSINESS:
                return custom
                        ? accentNote(cfg, w, h, fs, 0xFF4F8CFF, 0xD9101520, a)
                        : businessMain(cfg, timeText, w, h, fs, a);
            case MAGAZINE:
                return custom
                        ? magazineCustom(cfg, w, h, fs, a)
                        : magazineMain(cfg, timeText, w, h, fs, a);
            case FILM:
                return filmLayout(cfg, custom, timeText, w, h, fs, a);
            case FRESH:
                return custom
                        ? freshCustom(cfg, w, h, fs, a)
                        : freshMain(cfg, timeText, w, h, fs, a);
            case CHECKIN:
                return custom
                        ? accentNote(cfg, w, h, fs, 0xFF2F7BFF, 0xEB111724, a)
                        : checkinMain(cfg, timeText, w, h, fs, a);
            case ENGINEERING:
                return custom
                        ? accentNote(cfg, w, h, fs, 0xFFFFB020, 0xF2141A24, a)
                        : engineeringMain(cfg, timeText, w, h, fs, a);
            case BOLD:
                return custom
                        ? boldCustom(cfg, w, h, fs, a)
                        : boldMain(cfg, timeText, w, h, fs, a);
            case POLAROID:
                return polaroidLayout(cfg, custom, timeText, w, h, fs, a);
            default:
                return null;
        }
    }

    // ------------------------------------------------------------------ 具体样式

    /** 简约商务：深色半透明卡片 + 左侧蓝色竖条，时间主、地点次 */
    private static Scene businessMain(WatermarkConfig cfg, String timeText,
                                      float w, float h, float fs, float a) {
        String time = trim(timeText);
        String addr = trim(cfg.address);
        if (!hasText(time) && !hasText(addr)) {
            return null;
        }
        float pad = fs * 0.72f;
        float barW = fs * 0.16f;
        float gap = fs * 0.50f;
        float indent = pad + barW + gap;
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - indent - pad);
        List<Row> rows = new ArrayList<>();
        addWrapped(rows, time, fs * 1.06f, true, ALIGN_LEFT, primary(cfg),
                hasText(addr) ? fs * 0.24f : 0f, contentMaxW, false, false, 0);
        addWrapped(rows, addr, fs * 0.62f, false, ALIGN_LEFT, secondary(cfg),
                0f, contentMaxW, false, false, 0);
        float contentW = rowsWidth(rows);
        float contentH = rowsHeight(rows);
        float cardW = indent + contentW + pad;
        float cardH = contentH + pad * 1.5f;
        RectF r = position(cardW, cardH, cfg.xRatio, cfg.yRatio, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.42f, fade(0xD9101520, a));
        RectF bar = new RectF(r.left + pad * 0.55f, r.top + pad * 0.75f,
                r.left + pad * 0.55f + barW, r.bottom - pad * 0.75f);
        sc.round(bar, barW / 2f, fade(0xFF4F8CFF, a));
        placeRows(sc, rows, r.left + indent, r.top + pad * 0.75f, contentW);
        sc.bounds.set(r);
        return sc;
    }

    /** 带左侧色条的便签卡片，供商务 / 打卡 / 工程三种样式的自定义水印共用 */
    private static Scene accentNote(WatermarkConfig cfg, float w, float h, float fs,
                                    int accentColor, int cardColor, float a) {
        if (!hasText(cfg.customText)) {
            return null;
        }
        float pad = fs * 0.62f;
        float barW = fs * 0.14f;
        float gap = fs * 0.42f;
        float indent = pad + barW + gap;
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - indent - pad);
        List<Row> rows = new ArrayList<>();
        addCustom(rows, cfg.customText, fs * 0.84f, false, ALIGN_LEFT,
                primary(cfg), 0f, contentMaxW, false, false, 0);
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = rowsWidth(rows);
        float contentH = rowsHeight(rows);
        float cardW = indent + contentW + pad;
        float cardH = contentH + pad * 1.3f;
        RectF r = position(cardW, cardH, cfg.customX, cfg.customY, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.38f, fade(cardColor, a));
        RectF bar = new RectF(r.left + pad * 0.55f, r.top + pad * 0.65f,
                r.left + pad * 0.55f + barW, r.bottom - pad * 0.65f);
        sc.round(bar, barW / 2f, fade(accentColor, a));
        placeRows(sc, rows, r.left + indent, r.top + pad * 0.65f, contentW);
        sc.bounds.set(r);
        return sc;
    }

    /** 杂志双栏：米白纸卡 + 顶部橙色细线，时间与地点用分隔线隔开 */
    private static Scene magazineMain(WatermarkConfig cfg, String timeText,
                                      float w, float h, float fs, float a) {
        String time = trim(timeText);
        String addr = trim(cfg.address);
        if (!hasText(time) && !hasText(addr)) {
            return null;
        }
        float pad = fs * 0.78f;
        float ruleH = fs * 0.09f;
        float ruleGap = fs * 0.36f;
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - pad * 2f);
        List<Row> timeRows = new ArrayList<>();
        addWrapped(timeRows, time, fs * 1.10f, true, ALIGN_LEFT, primary(cfg),
                0f, contentMaxW, false, false, 0);
        List<Row> addrRows = new ArrayList<>();
        addWrapped(addrRows, addr, fs * 0.60f, false, ALIGN_LEFT, secondary(cfg),
                0f, contentMaxW, false, false, 0);

        float timeW = rowsWidth(timeRows);
        float addrW = rowsWidth(addrRows);
        float timeH = rowsHeight(timeRows);
        float addrH = rowsHeight(addrRows);
        float contentW = Math.max(fs * 6f, Math.max(timeW, addrW));
        float dividerH = fs * 0.04f;
        float gap = fs * 0.34f;
        boolean both = !timeRows.isEmpty() && !addrRows.isEmpty();
        float contentH = timeH + addrH + (both ? gap * 2f + dividerH : 0f);
        float cardW = contentW + pad * 2f;
        float cardH = pad + ruleH + ruleGap + contentH + pad;
        RectF r = position(cardW, cardH, cfg.xRatio, cfg.yRatio, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.20f, fade(0xF4FFFFFF, a));
        sc.roundStroke(r, fs * 0.20f, fade(0xFFE2E6EC, a), fs * 0.035f);
        RectF rule = new RectF(r.left + pad, r.top + pad, r.left + pad + contentW, r.top + pad + ruleH);
        sc.round(rule, ruleH / 2f, fade(0xFFD9772B, a));

        float y = r.top + pad + ruleH + ruleGap;
        if (!timeRows.isEmpty()) {
            placeRows(sc, timeRows, r.left + pad, y, contentW);
            y += timeH;
        }
        if (both) {
            y += gap;
            sc.rect(r.left + pad, y, r.left + pad + contentW, y + dividerH, fade(0xFFD5D9E0, a));
            y += dividerH + gap;
        }
        if (!addrRows.isEmpty()) {
            placeRows(sc, addrRows, r.left + pad, y, contentW);
        }
        sc.bounds.set(r);
        return sc;
    }

    private static Scene magazineCustom(WatermarkConfig cfg, float w, float h, float fs, float a) {
        if (!hasText(cfg.customText)) {
            return null;
        }
        float pad = fs * 0.70f;
        float ruleH = fs * 0.08f;
        float ruleGap = fs * 0.30f;
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - pad * 2f);
        List<Row> rows = new ArrayList<>();
        addCustom(rows, cfg.customText, fs * 0.85f, false, ALIGN_LEFT,
                primary(cfg), 0f, contentMaxW, false, false, 0);
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = Math.max(fs * 4.8f, rowsWidth(rows));
        float contentH = rowsHeight(rows);
        float cardW = contentW + pad * 2f;
        float cardH = pad + ruleH + ruleGap + contentH + pad;
        RectF r = position(cardW, cardH, cfg.customX, cfg.customY, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.20f, fade(0xF4FFFFFF, a));
        sc.roundStroke(r, fs * 0.20f, fade(0xFFE2E6EC, a), fs * 0.035f);
        RectF rule = new RectF(r.left + pad, r.top + pad, r.left + pad + contentW, r.top + pad + ruleH);
        sc.round(rule, ruleH / 2f, fade(0xFFD9772B, a));
        placeRows(sc, rows, r.left + pad, r.top + pad + ruleH + ruleGap, contentW);
        sc.bounds.set(r);
        return sc;
    }

    /** 复古胶片：暖米色相纸 + 细边框 + 上下齿孔，文字居中 */
    private static Scene filmLayout(WatermarkConfig cfg, boolean custom, String timeText,
                                    float w, float h, float fs, float a) {
        float pad = fs * 0.80f;
        float band = fs * 0.56f;
        float contentMaxW = Math.max(fs * 2f, w * 0.88f - pad * 2f);
        List<Row> rows = new ArrayList<>();
        if (custom) {
            addCustom(rows, cfg.customText, fs * 0.88f, false, ALIGN_CENTER,
                    primary(cfg), 0f, contentMaxW, false, false, 0);
        } else {
            String time = trim(timeText);
            String addr = trim(cfg.address);
            if (!hasText(time) && !hasText(addr)) {
                return null;
            }
            addWrapped(rows, time, fs * 1.02f, true, ALIGN_CENTER, primary(cfg),
                    hasText(addr) ? fs * 0.20f : 0f, contentMaxW, false, false, 0);
            addWrapped(rows, addr, fs * 0.62f, false, ALIGN_CENTER, secondary(cfg),
                    0f, contentMaxW, false, false, 0);
        }
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = Math.max(fs * 6.8f, rowsWidth(rows));
        float contentH = rowsHeight(rows);
        float cardW = contentW + pad * 2f;
        float cardH = contentH + pad * 2f + band * 2f;
        float xr = custom ? cfg.customX : cfg.xRatio;
        float yr = custom ? cfg.customY : cfg.yRatio;
        RectF r = position(cardW, cardH, xr, yr, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.16f, fade(0xF2EFE3C8, a));
        sc.roundStroke(r, fs * 0.16f, fade(0xFFB89F6E, a), fs * 0.06f);

        // 胶片齿孔：沿上下两条边等距排布
        float holeW = fs * 0.20f;
        float holeH = fs * 0.14f;
        float pitch = fs * 0.46f;
        int count = Math.max(2, (int) Math.floor((cardW - pad) / pitch));
        float span = (count - 1) * pitch;
        float startCx = r.centerX() - span / 2f;
        float topCy = r.top + band / 2f;
        float botCy = r.bottom - band / 2f;
        int holeColor = fade(0x998A7551, a);
        for (int i = 0; i < count; i++) {
            float cx = startCx + i * pitch;
            sc.round(new RectF(cx - holeW / 2f, topCy - holeH / 2f, cx + holeW / 2f, topCy + holeH / 2f),
                    holeH * 0.3f, holeColor);
            sc.round(new RectF(cx - holeW / 2f, botCy - holeH / 2f, cx + holeW / 2f, botCy + holeH / 2f),
                    holeH * 0.3f, holeColor);
        }
        placeRows(sc, rows, r.left + pad, r.top + band + pad, contentW);
        sc.bounds.set(r);
        return sc;
    }

    /** 文艺清新：薄荷绿描边的圆角白卡，时间前带小圆点 */
    private static Scene freshMain(WatermarkConfig cfg, String timeText,
                                   float w, float h, float fs, float a) {
        String time = trim(timeText);
        String addr = trim(cfg.address);
        if (!hasText(time) && !hasText(addr)) {
            return null;
        }
        float pad = fs * 0.86f;
        float dotR = fs * 0.17f;
        float dotGap = fs * 0.42f;
        float indent = pad + dotR * 2f + dotGap;
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - indent - pad);
        List<Row> rows = new ArrayList<>();
        addWrapped(rows, time, fs * 1.00f, true, ALIGN_LEFT, primary(cfg),
                hasText(addr) ? fs * 0.20f : 0f, contentMaxW, false, false, 0);
        addWrapped(rows, addr, fs * 0.60f, false, ALIGN_LEFT, secondary(cfg),
                0f, contentMaxW, false, false, 0);
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = Math.max(fs * 5.2f, rowsWidth(rows));
        float contentH = rowsHeight(rows);
        float cardW = indent + contentW + pad;
        float cardH = contentH + pad * 2f;
        RectF r = position(cardW, cardH, cfg.xRatio, cfg.yRatio, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.90f, fade(0xEDFFFFFF, a));
        sc.roundStroke(r, fs * 0.90f, fade(0xFFBFE3D2, a), fs * 0.05f);
        float firstCenterY = r.top + pad + rows.get(0).size * 1.32f / 2f;
        sc.circle(r.left + pad + dotR, firstCenterY, dotR, fade(0xFF7BC8A4, a));
        placeRows(sc, rows, r.left + indent, r.top + pad, contentW);
        sc.bounds.set(r);
        return sc;
    }

    private static Scene freshCustom(WatermarkConfig cfg, float w, float h, float fs, float a) {
        if (!hasText(cfg.customText)) {
            return null;
        }
        float pad = fs * 0.82f;
        float contentMaxW = Math.max(fs * 2f, w * 0.88f - pad * 2f);
        List<Row> rows = new ArrayList<>();
        addCustom(rows, cfg.customText, fs * 0.86f, false, ALIGN_CENTER,
                primary(cfg), 0f, contentMaxW, false, false, 0);
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = Math.max(fs * 4.6f, rowsWidth(rows));
        float contentH = rowsHeight(rows);
        float lineGap = fs * 0.34f;
        float lineH = fs * 0.10f;
        float lineW = Math.min(contentW, Math.max(fs * 1.4f, contentW * 0.30f));
        float cardW = contentW + pad * 2f;
        float cardH = contentH + pad * 2f + lineGap + lineH;
        RectF r = position(cardW, cardH, cfg.customX, cfg.customY, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.80f, fade(0xEDFFFFFF, a));
        sc.roundStroke(r, fs * 0.80f, fade(0xFFBFE3D2, a), fs * 0.05f);
        placeRows(sc, rows, r.left + pad, r.top + pad, contentW);
        float ly = r.top + pad + contentH + lineGap;
        sc.round(new RectF(r.centerX() - lineW / 2f, ly, r.centerX() + lineW / 2f, ly + lineH),
                lineH / 2f, fade(0xFF7BC8A4, a));
        sc.bounds.set(r);
        return sc;
    }

    /** 打卡记录：深色卡片 + 蓝色标题栏“打卡记录”，大号时间 + 地点 */
    private static Scene checkinMain(WatermarkConfig cfg, String timeText,
                                     float w, float h, float fs, float a) {
        String time = trim(timeText);
        String addr = trim(cfg.address);
        if (!hasText(time) && !hasText(addr)) {
            return null;
        }
        float pad = fs * 0.80f;
        float radius = fs * 0.55f;
        float headerH = fs * 1.48f;
        float labelSize = fs * 0.66f;
        String label = "打卡记录";
        float labelW = measure(label, labelSize, true);
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - pad * 2f);
        List<Row> rows = new ArrayList<>();
        addWrapped(rows, time, fs * 1.14f, true, ALIGN_LEFT, primary(cfg),
                hasText(addr) ? fs * 0.20f : 0f, contentMaxW, false, false, 0);
        addWrapped(rows, addr, fs * 0.62f, false, ALIGN_LEFT, secondary(cfg),
                0f, contentMaxW, false, false, 0);
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = Math.max(fs * 6.4f, Math.max(rowsWidth(rows), labelW + fs * 2.2f));
        float contentH = rowsHeight(rows);
        float bodyTop = pad * 0.85f;
        float bodyBottom = pad * 0.90f;
        float cardW = contentW + pad * 2f;
        float cardH = headerH + bodyTop + contentH + bodyBottom;
        RectF r = position(cardW, cardH, cfg.xRatio, cfg.yRatio, w, h);

        Scene sc = new Scene();
        sc.round(r, radius, fade(0xEB111724, a));
        RectF header = new RectF(r.left, r.top, r.right, r.top + headerH);
        sc.roundClipped(r, header, radius, fade(0xFF2F7BFF, a));

        float labelCenterY = r.top + headerH / 2f;
        float baseline = centerBaseline(labelCenterY, labelSize);
        sc.text(label, r.left + pad, baseline, labelSize, ALIGN_LEFT, true,
                fade(0xFFFFFFFF, a), false, false, 0);
        sc.circle(r.right - pad, labelCenterY, fs * 0.14f, fade(0xFFFFFFFF, a));
        placeRows(sc, rows, r.left + pad, r.top + headerH + bodyTop, contentW);
        sc.bounds.set(r);
        return sc;
    }

    /** 工程记录：深色卡片 + 琥珀色竖条与“工程记录”标签，时间地点分层 */
    private static Scene engineeringMain(WatermarkConfig cfg, String timeText,
                                         float w, float h, float fs, float a) {
        String time = trim(timeText);
        String addr = trim(cfg.address);
        if (!hasText(time) && !hasText(addr)) {
            return null;
        }
        float pad = fs * 0.76f;
        float barW = fs * 0.18f;
        float gap = fs * 0.55f;
        float indent = pad + barW + gap;
        float contentMaxW = Math.max(fs * 2f, w * 0.90f - indent - pad);
        List<Row> rows = new ArrayList<>();
        addRow(rows, "工程记录", fs * 0.60f, true, ALIGN_LEFT, fade(0xFFFFB020, a), fs * 0.12f);
        addWrapped(rows, time, fs * 1.06f, true, ALIGN_LEFT, primary(cfg),
                hasText(addr) ? fs * 0.20f : 0f, contentMaxW, false, false, 0);
        addWrapped(rows, addr, fs * 0.62f, false, ALIGN_LEFT, secondary(cfg),
                0f, contentMaxW, false, false, 0);
        float contentW = Math.max(fs * 5.8f, rowsWidth(rows));
        float contentH = rowsHeight(rows);
        float cardW = indent + contentW + pad;
        float cardH = contentH + pad * 1.5f;
        RectF r = position(cardW, cardH, cfg.xRatio, cfg.yRatio, w, h);

        Scene sc = new Scene();
        sc.round(r, fs * 0.30f, fade(0xF2141A24, a));
        sc.roundStroke(r, fs * 0.30f, fade(0x55FFB020, a), fs * 0.05f);
        RectF bar = new RectF(r.left + pad * 0.55f, r.top + pad * 0.75f,
                r.left + pad * 0.55f + barW, r.bottom - pad * 0.75f);
        sc.round(bar, barW / 2f, fade(0xFFFFB020, a));
        placeRows(sc, rows, r.left + indent, r.top + pad * 0.75f, contentW);
        sc.bounds.set(r);
        return sc;
    }

    /** 极简大字：无底卡，放大时间，短横线装饰，地点小字跟随 */
    private static Scene boldMain(WatermarkConfig cfg, String timeText,
                                  float w, float h, float fs, float a) {
        float maxW = w * 0.88f;
        List<Row> timeRows = new ArrayList<>();
        addWrapped(timeRows, timeText, fs * 1.50f, true, ALIGN_CENTER, primary(cfg),
                0f, maxW, cfg.stroke, cfg.shadow, outlineColor(cfg));
        List<Row> addrRows = new ArrayList<>();
        addWrapped(addrRows, cfg.address, fs * 0.66f, false, ALIGN_CENTER, secondary(cfg),
                0f, maxW, cfg.stroke, cfg.shadow, outlineColor(cfg));
        return boldBlock(cfg, timeRows, addrRows, w, h, fs, a, cfg.xRatio, cfg.yRatio);
    }

    private static Scene boldCustom(WatermarkConfig cfg, float w, float h, float fs, float a) {
        if (!hasText(cfg.customText)) {
            return null;
        }
        List<Row> rows = new ArrayList<>();
        addCustom(rows, cfg.customText, fs * 1.05f, true, ALIGN_CENTER, primary(cfg),
                0f, w * 0.88f, cfg.stroke, cfg.shadow, outlineColor(cfg));
        return boldBlock(cfg, rows, new ArrayList<Row>(), w, h, fs, a, cfg.customX, cfg.customY);
    }

    private static Scene boldBlock(WatermarkConfig cfg, List<Row> topRows, List<Row> bottomRows,
                                   float w, float h, float fs, float a,
                                   float xRatio, float yRatio) {
        if (topRows.isEmpty() && bottomRows.isEmpty()) {
            return null;
        }
        float topW = rowsWidth(topRows);
        float bottomW = rowsWidth(bottomRows);
        float topH = rowsHeight(topRows);
        float bottomH = rowsHeight(bottomRows);
        float barH = fs * 0.12f;
        float barW = Math.max(fs * 1.2f, Math.min(fs * 2.4f, Math.max(topW, bottomW) * 0.32f));
        float gap1 = fs * 0.30f;
        float gap2 = fs * 0.28f;
        float contentW = Math.max(barW, Math.max(topW, bottomW));
        boolean hasBottom = !bottomRows.isEmpty();
        float totalH = topH + (topH > 0f ? gap1 : 0f) + barH
                + (hasBottom ? gap2 + bottomH : 0f);
        RectF r = position(contentW, totalH, xRatio, yRatio, w, h);

        Scene sc = new Scene();
        float y = r.top;
        if (topH > 0f) {
            placeRows(sc, topRows, r.left, y, contentW);
            y += topH + gap1;
        }
        RectF bar = new RectF(r.centerX() - barW / 2f, y, r.centerX() + barW / 2f, y + barH);
        sc.round(bar, barH / 2f, applyAlpha(cfg.textColor, Math.round(cfg.alpha * 0.90f)));
        y += barH;
        if (hasBottom) {
            y += gap2;
            placeRows(sc, bottomRows, r.left, y, contentW);
        }
        sc.bounds.set(r);
        return sc;
    }

    /** 拍立得：暖白相纸卡片、少量阴影、底部留白，深色文字居中 */
    private static Scene polaroidLayout(WatermarkConfig cfg, boolean custom, String timeText,
                                        float w, float h, float fs, float a) {
        float pad = fs * 0.80f;
        float bottomPad = fs * 1.05f;
        float contentMaxW = Math.max(fs * 2f, w * 0.86f - pad * 2f);
        List<Row> rows = new ArrayList<>();
        if (custom) {
            addCustom(rows, cfg.customText, fs * 0.78f, false, ALIGN_CENTER,
                    primary(cfg), 0f, contentMaxW, false, false, 0);
        } else {
            String time = trim(timeText);
            String addr = trim(cfg.address);
            if (!hasText(time) && !hasText(addr)) {
                return null;
            }
            addWrapped(rows, time, fs * 0.95f, true, ALIGN_CENTER, primary(cfg),
                    hasText(addr) ? fs * 0.16f : 0f, contentMaxW, false, false, 0);
            addWrapped(rows, addr, fs * 0.56f, false, ALIGN_CENTER, secondary(cfg),
                    0f, contentMaxW, false, false, 0);
        }
        if (rows.isEmpty()) {
            return null;
        }
        float contentW = Math.max(fs * (custom ? 4.2f : 6.0f), rowsWidth(rows));
        float contentH = rowsHeight(rows);
        float cardW = contentW + pad * 2f;
        float cardH = pad + contentH + bottomPad;
        float xr = custom ? cfg.customX : cfg.xRatio;
        float yr = custom ? cfg.customY : cfg.yRatio;
        RectF r = position(cardW, cardH, xr, yr, w, h);

        Scene sc = new Scene();
        float radius = fs * 0.16f;
        // 轻微投影，只作装饰，不计入可拖动范围
        RectF shadow = new RectF(r.left + fs * 0.10f, r.top + fs * 0.16f,
                r.right + fs * 0.10f, r.bottom + fs * 0.16f);
        sc.round(shadow, radius, fade(0x44000000, a));
        sc.round(r, radius, fade(0xFAFDFCF8, a));
        sc.roundStroke(r, radius, fade(0xFFE3DED4, a), fs * 0.04f);
        placeRows(sc, rows, r.left + pad, r.top + pad, contentW);
        sc.bounds.set(r);
        return sc;
    }

    // ------------------------------------------------------------------ 行模型与排版

    private static final class Row {
        String text;
        float size;
        float gapAfter;
        int align;
        boolean bold;
        int color;
        boolean outline;
        boolean shadow;
        int outlineColor;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean hasText(String s) {
        return s != null && s.trim().length() > 0;
    }

    private static void addWrapped(List<Row> rows, String text, float size, boolean bold, int align,
                                   int color, float gapAfter, float maxW,
                                   boolean outline, boolean shadow, int outlineColor) {
        if (!hasText(text)) {
            return;
        }
        Paint p = makePaint(size, bold, align);
        List<String> lines = WatermarkRenderer.wrap(p, text.trim(), maxW);
        for (int i = 0; i < lines.size(); i++) {
            Row r = new Row();
            r.text = lines.get(i);
            r.size = size;
            r.bold = bold;
            r.align = align;
            r.color = color;
            r.gapAfter = i == lines.size() - 1 ? gapAfter : 0f;
            r.outline = outline;
            r.shadow = shadow;
            r.outlineColor = outlineColor;
            rows.add(r);
        }
    }

    private static void addCustom(List<Row> rows, String text, float size, boolean bold, int align,
                                  int color, float gapAfter, float maxW,
                                  boolean outline, boolean shadow, int outlineColor) {
        if (!hasText(text)) {
            return;
        }
        Paint p = makePaint(size, bold, align);
        List<String> lines = WatermarkRenderer.wrapMultiline(p, text, maxW);
        for (int i = 0; i < lines.size(); i++) {
            Row r = new Row();
            r.text = lines.get(i);
            r.size = size;
            r.bold = bold;
            r.align = align;
            r.color = color;
            r.gapAfter = i == lines.size() - 1 ? gapAfter : 0f;
            r.outline = outline;
            r.shadow = shadow;
            r.outlineColor = outlineColor;
            rows.add(r);
        }
    }

    private static void addRow(List<Row> rows, String text, float size, boolean bold, int align,
                               int color, float gapAfter) {
        Row r = new Row();
        r.text = text;
        r.size = size;
        r.bold = bold;
        r.align = align;
        r.color = color;
        r.gapAfter = gapAfter;
        rows.add(r);
    }

    private static float rowsWidth(List<Row> rows) {
        float max = 0f;
        for (Row r : rows) {
            max = Math.max(max, measure(r.text, r.size, r.bold));
        }
        return max;
    }

    private static float rowsHeight(List<Row> rows) {
        float total = 0f;
        for (Row r : rows) {
            total += r.size * 1.32f + r.gapAfter;
        }
        return total;
    }

    private static void placeRows(Scene sc, List<Row> rows, float left, float top, float width) {
        float y = top;
        for (Row r : rows) {
            float lh = r.size * 1.32f;
            float baseline = y + lh / 2f - metricsCenter(r.size);
            float x;
            if (r.align == ALIGN_CENTER) {
                x = left + width / 2f;
            } else if (r.align == ALIGN_RIGHT) {
                x = left + width;
            } else {
                x = left;
            }
            sc.text(r.text, x, baseline, r.size, r.align, r.bold, r.color,
                    r.outline, r.shadow, r.outlineColor);
            y += lh + r.gapAfter;
        }
    }

    private static float metricsCenter(float size) {
        Paint m = new Paint();
        m.setTypeface(currentTypeface(false));
        m.setTextSize(size);
        return (m.ascent() + m.descent()) / 2f;
    }

    private static int currentFont() {
        Integer f = ACTIVE_FONT.get();
        return f == null ? Fonts.DEFAULT : f;
    }

    private static Typeface currentTypeface(boolean bold) {
        return Fonts.typeface(currentFont(), bold);
    }

    private static float centerBaseline(float centerY, float size) {
        return centerY - metricsCenter(size);
    }

    private static float measure(String s, float size, boolean bold) {
        return Fonts.measureText(makePaint(size, bold, ALIGN_LEFT), s);
    }

    private static Paint makePaint(float size, boolean bold, int align) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(currentTypeface(bold));
        p.setTextSize(size);
        p.setTextAlign(align == ALIGN_CENTER ? Paint.Align.CENTER
                : align == ALIGN_RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT);
        return p;
    }

    /** 按中心比例摆放并夹进画面，和经典样式的 boxAt 行为保持一致 */
    private static RectF position(float bw, float bh, float xRatio, float yRatio, float w, float h) {
        float left = xRatio * w - bw / 2f;
        float top = yRatio * h - bh / 2f;
        float maxLeft = Math.max(0f, w - bw);
        float maxTop = Math.max(0f, h - bh);
        left = Math.max(0f, Math.min(left, maxLeft));
        top = Math.max(0f, Math.min(top, maxTop));
        return new RectF(left, top, left + bw, top + bh);
    }

    // ------------------------------------------------------------------ 颜色

    private static int primary(WatermarkConfig cfg) {
        return applyAlpha(cfg.textColor, cfg.alpha);
    }

    private static int secondary(WatermarkConfig cfg) {
        return applyAlpha(cfg.textColor, Math.round(cfg.alpha * 0.76f));
    }

    private static int outlineColor(WatermarkConfig cfg) {
        return applyAlpha(cfg.strokeColor, cfg.alpha);
    }

    private static int applyAlpha(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    /** 固定配色乘以全局透明度，保证透明度滑块对所有样式生效 */
    private static int fade(int color, float alphaFactor) {
        int alpha = Math.round(((color >>> 24) & 0xFF) * alphaFactor);
        return applyAlpha(color, alpha);
    }

    // ------------------------------------------------------------------ 场景绘制

    private static final class Scene {
        static final int ROUND = 0;
        static final int ROUND_STROKE = 1;
        static final int ROUND_CLIP = 2;
        static final int RECT = 3;
        static final int CIRCLE = 4;

        final List<Shape> shapes = new ArrayList<>();
        final List<Text> texts = new ArrayList<>();
        final RectF bounds = new RectF();

        void round(RectF r, float radius, int color) {
            Shape s = new Shape();
            s.kind = ROUND;
            s.rect = new RectF(r);
            s.radius = radius;
            s.color = color;
            shapes.add(s);
        }

        void roundStroke(RectF r, float radius, int color, float width) {
            Shape s = new Shape();
            s.kind = ROUND_STROKE;
            s.rect = new RectF(r);
            s.radius = radius;
            s.color = color;
            s.strokeWidth = width;
            shapes.add(s);
        }

        void roundClipped(RectF full, RectF clip, float radius, int color) {
            Shape s = new Shape();
            s.kind = ROUND_CLIP;
            s.rect = new RectF(full);
            s.clip = new RectF(clip);
            s.radius = radius;
            s.color = color;
            shapes.add(s);
        }

        void rect(float l, float t, float r, float b, int color) {
            Shape s = new Shape();
            s.kind = RECT;
            s.rect = new RectF(l, t, r, b);
            s.color = color;
            shapes.add(s);
        }

        void circle(float cx, float cy, float radius, int color) {
            Shape s = new Shape();
            s.kind = CIRCLE;
            s.cx = cx;
            s.cy = cy;
            s.radius = radius;
            s.color = color;
            shapes.add(s);
        }

        void text(String text, float x, float baseline, float size, int align, boolean bold,
                  int color, boolean outline, boolean shadow, int outlineColor) {
            Text t = new Text();
            t.text = text;
            t.x = x;
            t.baseline = baseline;
            t.size = size;
            t.align = align;
            t.bold = bold;
            t.color = color;
            t.outline = outline;
            t.shadow = shadow;
            t.outlineColor = outlineColor;
            texts.add(t);
        }

        boolean isEmpty() {
            return shapes.isEmpty() && texts.isEmpty();
        }
    }

    private static final class Shape {
        int kind;
        RectF rect;
        RectF clip;
        float radius;
        float strokeWidth;
        float cx;
        float cy;
        int color;
    }

    private static final class Text {
        String text;
        float x;
        float baseline;
        float size;
        int align;
        boolean bold;
        int color;
        boolean outline;
        boolean shadow;
        int outlineColor;
    }

    private static void render(Canvas canvas, Scene sc) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (Shape s : sc.shapes) {
            p.clearShadowLayer();
            p.setColor(s.color);
            if (s.kind == Scene.ROUND) {
                p.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(s.rect, s.radius, s.radius, p);
            } else if (s.kind == Scene.ROUND_STROKE) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s.strokeWidth);
                canvas.drawRoundRect(s.rect, s.radius, s.radius, p);
            } else if (s.kind == Scene.ROUND_CLIP) {
                p.setStyle(Paint.Style.FILL);
                canvas.save();
                canvas.clipRect(s.clip.left, s.clip.top, s.clip.right, s.clip.bottom);
                canvas.drawRoundRect(s.rect, s.radius, s.radius, p);
                canvas.restore();
            } else if (s.kind == Scene.RECT) {
                p.setStyle(Paint.Style.FILL);
                canvas.drawRect(s.rect, p);
            } else if (s.kind == Scene.CIRCLE) {
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(s.cx, s.cy, s.radius, p);
            }
        }
        for (Text t : sc.texts) {
            Paint tp = makePaint(t.size, t.bold, t.align);
            if (t.shadow) {
                tp.setStyle(Paint.Style.FILL);
                tp.setColor(t.color);
                tp.setShadowLayer(t.size * 0.16f, 0f, t.size * 0.06f, 0xB0000000);
                Fonts.drawText(canvas, t.text, t.x, t.baseline, tp);
                tp.clearShadowLayer();
            }
            if (t.outline) {
                tp.setStyle(Paint.Style.STROKE);
                tp.setStrokeWidth(t.size * 0.13f);
                tp.setColor(t.outlineColor);
                tp.setStrokeJoin(Paint.Join.ROUND);
                Fonts.drawText(canvas, t.text, t.x, t.baseline, tp);
            }
            tp.setStyle(Paint.Style.FILL);
            tp.setColor(t.color);
            Fonts.drawText(canvas, t.text, t.x, t.baseline, tp);
        }
    }
}
