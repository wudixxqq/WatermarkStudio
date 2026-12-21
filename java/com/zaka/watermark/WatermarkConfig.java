package com.zaka.watermark;

/** 水印配置（预览与输出共用） */
public class WatermarkConfig {

    /** 时间格式模板，SimpleDateFormat 语法 */
    public String timePattern = "yyyy-MM-dd HH:mm:ss";

    /** 水印样式，取值见 WatermarkStyles，0 为经典样式 */
    public int style = WatermarkStyles.CLASSIC;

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

    /** 递增模式：0 固定步长，1 随机范围 */
    public int advanceMode = 0;
    public int stepMinutes = 10;
    public int randMin = 5;
    public int randMax = 20;

    /** EXIF 用到的经纬度（NaN 表示没有） */
    public double latitude = Double.NaN;
    public double longitude = Double.NaN;

    /** 写入 EXIF 的经纬度是否做微幅随机偏移（每张图各偏一次） */
    public boolean gpsJitter = true;
    /** 偏移半径上限，单位米 */
    public int gpsJitterMeters = 80;

    public WatermarkConfig copy() {
        WatermarkConfig c = new WatermarkConfig();
        c.style = style;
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
