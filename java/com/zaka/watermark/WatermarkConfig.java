package com.zaka.watermark;

/** 水印配置（预览与输出共用） */
public class WatermarkConfig {

    /** 时间格式模板，SimpleDateFormat 语法（秒数会在格式化时统一移除） */
    public String timePattern = "yyyy-MM-dd HH:mm";

    /** 水印样式，取值见 WatermarkStyles，0 为经典样式 */
    public int style = WatermarkStyles.CLASSIC;

    /** 水印字体，取值见 Fonts，0 为系统默认 */
    public int font = Fonts.DEFAULT;

    /** 地点文字，空则不画 */
    public String address = "";

    /** 水印块中心点，相对图片宽高的比例 0~1 */
    public float xRatio = 0.5f;
    public float yRatio = 0.82f;

    /** 自定义水印文字，空则不画；支持换行 */
    public String customText = "";
    /** 自定义水印块中心点，比例 0~1，独立于主水印 */
    public float customX = 0.5f;
    public float customY = 0.13f;

    /** 文字颜色（不带 alpha） */
    public int textColor = 0xFFFFFFFF;

    /** 文字透明度 0~255 */
    public int alpha = 255;

    /** 字号占图片短边的比例 */
    public float sizeRatio = 0.035f;

    /** 描边 */
    public boolean stroke = true;
    public int strokeColor = 0xFF000000;
    public float strokeWidthRatio = 0.13f;

    /** 阴影 */
    public boolean shadow = true;

    /** 是否同步改写 EXIF */
    public boolean writeExif = true;

    /** 起始时间 */
    public long startTime = System.currentTimeMillis();

    /** 递增模式：0 固定步长，1 随机范围（默认 4~8 分钟随机） */
    public int advanceMode = 1;
    public int stepMinutes = 10;
    public int randMin = 4;
    public int randMax = 8;

    /** EXIF 用到的经纬度（NaN 表示没有） */
    public double latitude = Double.NaN;
    public double longitude = Double.NaN;

    /** 写入 EXIF 的经纬度是否做微幅随机偏移（每张图各偏一次） */
    public boolean gpsJitter = true;
    /** 偏移半径上限，单位米 */
    public int gpsJitterMeters = 80;

    /**
     * 计算下一张水印相对上一张递增的分钟数。
     * 随机模式下结果严格落在 [randMin, randMax] 闭区间内（两端都可能取到）；
     * randMin/randMax 传反时自动按大小顺序处理，负数按 0 处理。
     */
    public static int nextStepMinutes(int advanceMode, int stepMinutes, int randMin, int randMax,
                                      java.util.Random rnd) {
        if (advanceMode == 1) {
            int lo = Math.max(0, Math.min(randMin, randMax));
            int hi = Math.max(0, Math.max(randMin, randMax));
            java.util.Random r = rnd == null ? new java.util.Random() : rnd;
            return lo + r.nextInt(hi - lo + 1);
        }
        return Math.max(0, stepMinutes);
    }

    public WatermarkConfig copy() {
        WatermarkConfig c = new WatermarkConfig();
        c.style = style;
        c.font = font;
        c.timePattern = timePattern;
        c.address = address;
        c.customText = customText;
        c.customX = customX;
        c.customY = customY;
        c.xRatio = xRatio;
        c.yRatio = yRatio;
        c.textColor = textColor;
        c.alpha = alpha;
        c.sizeRatio = sizeRatio;
        c.stroke = stroke;
        c.strokeColor = strokeColor;
        c.strokeWidthRatio = strokeWidthRatio;
        c.shadow = shadow;
        c.writeExif = writeExif;
        c.startTime = startTime;
        c.advanceMode = advanceMode;
        c.stepMinutes = stepMinutes;
        c.randMin = randMin;
        c.randMax = randMax;
        c.latitude = latitude;
        c.longitude = longitude;
        c.gpsJitter = gpsJitter;
        c.gpsJitterMeters = gpsJitterMeters;
        return c;
    }
}
