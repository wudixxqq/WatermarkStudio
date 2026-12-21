package com.zaka.watermark;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 时间格式化（独立出来方便测试；坏模板自动回落） */
public final class TimeFmt {

    public static final String DEFAULT_PATTERN = "yyyy-MM-dd HH:mm:ss";

    private TimeFmt() {
    }

    public static String format(String pattern, long ts) {
        String p = (pattern == null || pattern.trim().length() == 0) ? DEFAULT_PATTERN : pattern.trim();
        try {
            return new SimpleDateFormat(p, Locale.CHINA).format(new Date(ts));
        } catch (Exception e) {
            return new SimpleDateFormat(DEFAULT_PATTERN, Locale.CHINA).format(new Date(ts));
        }
    }
}
