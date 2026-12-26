package com.zaka.watermark;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 本地配置持久化：使用 SharedPreferences 按字段保存，实时 apply() 写入。
 * 读取时每个字段独立容错并做范围校验，缺失/损坏/旧版本数据都回落到默认值，
 * 保证升级或异常情况下不丢失其他配置、不崩溃。
 */
public final class ConfigStore {

    public static final String PREFS_NAME = "watermark_config";
    private static final int SCHEMA = 1;

    private ConfigStore() {
    }

    /** 读取配置到 cfg，返回界面上的「用原图拍摄时间」开关状态 */
    public static boolean load(Context ctx, WatermarkConfig cfg) {
        boolean useExif = false;
        if (ctx == null || cfg == null) {
            return useExif;
        }
        WatermarkConfig def = new WatermarkConfig();
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            cfg.timePattern = getString(sp, "time_pattern", def.timePattern);
            cfg.style = getInt(sp, "style", def.style);
            cfg.font = getInt(sp, "font", def.font);
            cfg.address = getString(sp, "address", def.address);
            cfg.customText = getString(sp, "custom_text", def.customText);
            cfg.xRatio = getFloat(sp, "x_ratio", def.xRatio);
            cfg.yRatio = getFloat(sp, "y_ratio", def.yRatio);
            cfg.customX = getFloat(sp, "custom_x", def.customX);
            cfg.customY = getFloat(sp, "custom_y", def.customY);
            cfg.textColor = getInt(sp, "text_color", def.textColor);
            cfg.alpha = getInt(sp, "alpha", def.alpha);
            cfg.sizeRatio = getFloat(sp, "size_ratio", def.sizeRatio);
            cfg.stroke = getBoolean(sp, "stroke", def.stroke);
            cfg.strokeColor = getInt(sp, "stroke_color", def.strokeColor);
            cfg.strokeWidthRatio = getFloat(sp, "stroke_width_ratio", def.strokeWidthRatio);
            cfg.shadow = getBoolean(sp, "shadow", def.shadow);
            cfg.writeExif = getBoolean(sp, "write_exif", def.writeExif);
            cfg.startTime = getLong(sp, "start_time", def.startTime);
            cfg.advanceMode = getInt(sp, "advance_mode", def.advanceMode);
            cfg.stepMinutes = getInt(sp, "step_minutes", def.stepMinutes);
            cfg.randMin = getInt(sp, "rand_min", def.randMin);
            cfg.randMax = getInt(sp, "rand_max", def.randMax);
            cfg.latitude = getDouble(sp, "latitude", def.latitude);
            cfg.longitude = getDouble(sp, "longitude", def.longitude);
            cfg.gpsJitter = getBoolean(sp, "gps_jitter", def.gpsJitter);
            cfg.gpsJitterMeters = getInt(sp, "gps_jitter_meters", def.gpsJitterMeters);
            useExif = getBoolean(sp, "use_exif", false);
        } catch (Throwable ignored) {
            // 极端情况下读取失败：保留当前内存中的默认值
        }
        sanitize(cfg);
        return useExif;
    }

    /** 保存全部配置；任何异常都不影响主流程 */
    public static void save(Context ctx, WatermarkConfig cfg, boolean useExif) {
        if (ctx == null || cfg == null) {
            return;
        }
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor e = sp.edit();
            e.putInt("schema", SCHEMA);
            e.putString("time_pattern", cfg.timePattern == null ? "" : cfg.timePattern);
            e.putInt("style", cfg.style);
            e.putInt("font", cfg.font);
            e.putString("address", cfg.address == null ? "" : cfg.address);
            e.putString("custom_text", cfg.customText == null ? "" : cfg.customText);
            e.putFloat("x_ratio", cfg.xRatio);
            e.putFloat("y_ratio", cfg.yRatio);
            e.putFloat("custom_x", cfg.customX);
            e.putFloat("custom_y", cfg.customY);
            e.putInt("text_color", cfg.textColor);
            e.putInt("alpha", cfg.alpha);
            e.putFloat("size_ratio", cfg.sizeRatio);
            e.putBoolean("stroke", cfg.stroke);
            e.putInt("stroke_color", cfg.strokeColor);
            e.putFloat("stroke_width_ratio", cfg.strokeWidthRatio);
            e.putBoolean("shadow", cfg.shadow);
            e.putBoolean("write_exif", cfg.writeExif);
            e.putLong("start_time", cfg.startTime);
            e.putInt("advance_mode", cfg.advanceMode);
            e.putInt("step_minutes", cfg.stepMinutes);
            e.putInt("rand_min", cfg.randMin);
            e.putInt("rand_max", cfg.randMax);
            e.putLong("latitude", Double.doubleToRawLongBits(cfg.latitude));
            e.putLong("longitude", Double.doubleToRawLongBits(cfg.longitude));
            e.putBoolean("gps_jitter", cfg.gpsJitter);
            e.putInt("gps_jitter_meters", cfg.gpsJitterMeters);
            e.putBoolean("use_exif", useExif);
            e.apply();
        } catch (Throwable ignored) {
            // 存储不可用时忽略，保证应用正常使用
        }
    }

    /** 清空已保存配置，下次读取即回到默认值 */
    public static void reset(Context ctx) {
        if (ctx == null) {
            return;
        }
        try {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        } catch (Throwable ignored) {
        }
    }

    private static void sanitize(WatermarkConfig c) {
        WatermarkConfig def = new WatermarkConfig();
        if (!(c.style >= 0 && c.style < WatermarkStyles.COUNT) && !TargetStyles.isTarget(c.style)) {
            c.style = def.style;
        }
        if (c.font < 0 || c.font >= Fonts.count()) {
            c.font = def.font;
        }
        if (c.timePattern == null) {
            c.timePattern = def.timePattern;
        }
        if (c.address == null) {
            c.address = "";
        }
        if (c.customText == null) {
            c.customText = "";
        }
        c.xRatio = clamp01(c.xRatio, def.xRatio);
        c.yRatio = clamp01(c.yRatio, def.yRatio);
        c.customX = clamp01(c.customX, def.customX);
        c.customY = clamp01(c.customY, def.customY);
        c.alpha = clamp(c.alpha, 20, 255);
        c.sizeRatio = clampF(c.sizeRatio, 0.015f, 0.090f, def.sizeRatio);
        c.strokeWidthRatio = clampF(c.strokeWidthRatio, 0.02f, 0.50f, def.strokeWidthRatio);
        c.advanceMode = (c.advanceMode == 0 || c.advanceMode == 1) ? c.advanceMode : def.advanceMode;
        c.stepMinutes = clamp(c.stepMinutes, 0, 999);
        c.randMin = clamp(c.randMin, 0, 999);
        c.randMax = clamp(c.randMax, 0, 999);
        if (c.randMax < c.randMin) {
            int t = c.randMax;
            c.randMax = c.randMin;
            c.randMin = t;
        }
        c.gpsJitterMeters = clamp(c.gpsJitterMeters, 0, 500);
        if (c.startTime <= 0) {
            c.startTime = System.currentTimeMillis();
        }
    }

    private static float clamp01(float v, float def) {
        if (Float.isNaN(v) || Float.isInfinite(v)) {
            return def;
        }
        return Math.max(0f, Math.min(1f, v));
    }

    private static float clampF(float v, float min, float max, float def) {
        if (Float.isNaN(v) || Float.isInfinite(v)) {
            return def;
        }
        return Math.max(min, Math.min(max, v));
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int getInt(SharedPreferences sp, String key, int def) {
        try {
            return sp.getInt(key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static float getFloat(SharedPreferences sp, String key, float def) {
        try {
            return sp.getFloat(key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static long getLong(SharedPreferences sp, String key, long def) {
        try {
            return sp.getLong(key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static double getDouble(SharedPreferences sp, String key, double def) {
        try {
            long defBits = Double.doubleToRawLongBits(def);
            return Double.longBitsToDouble(sp.getLong(key, defBits));
        } catch (Throwable t) {
            return def;
        }
    }

    private static boolean getBoolean(SharedPreferences sp, String key, boolean def) {
        try {
            return sp.getBoolean(key, def);
        } catch (Throwable t) {
            return def;
        }
    }

    private static String getString(SharedPreferences sp, String key, String def) {
        try {
            String v = sp.getString(key, def);
            return v == null ? def : v;
        } catch (Throwable t) {
            return def;
        }
    }
}
