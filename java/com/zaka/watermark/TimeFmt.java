package com.zaka.watermark;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 时间格式化（独立出来方便测试；坏模板自动回落；统一去掉秒，只保留到时分） */
public final class TimeFmt {

    public static final String DEFAULT_PATTERN = "yyyy-MM-dd HH:mm";

    private TimeFmt() {
    }

    public static String format(String pattern, long ts) {
        String p = stripSeconds(pattern);
        if (p.length() == 0) {
            p = DEFAULT_PATTERN;
        }
        try {
            return new SimpleDateFormat(p, Locale.CHINA).format(new Date(ts));
        } catch (Exception e) {
            return new SimpleDateFormat(DEFAULT_PATTERN, Locale.CHINA).format(new Date(ts));
        }
    }

    /**
     * 去掉格式模板里的秒（s/S 以及紧随其后的「秒」字），并清掉残留的分隔符；
     * 年月日、时、分照常保留。引号内的字面量不处理。
     */
    public static String stripSeconds(String pattern) {
        if (pattern == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        boolean quoted = false;
        int n = pattern.length();
        for (int i = 0; i < n; i++) {
            char ch = pattern.charAt(i);
            if (ch == '\'') {
                if (quoted) {
                    quoted = false;
                    out.append(ch);
                } else if (i + 1 < n && pattern.charAt(i + 1) == '\'') {
                    out.append("''");
                    i++;
                } else {
                    quoted = true;
                    out.append(ch);
                }
                continue;
            }
            if (quoted) {
                out.append(ch);
                continue;
            }
            if (ch == 's' || ch == 'S') {
                while (i + 1 < n && pattern.charAt(i + 1) == ch) {
                    i++;
                }
                dropTrailingSeparator(out);
                if (i + 1 < n && pattern.charAt(i + 1) == '秒') {
                    i++;
                }
                continue;
            }
            out.append(ch);
        }
        return out.toString().trim();
    }

    private static void dropTrailingSeparator(StringBuilder out) {
        int len = out.length();
        while (len > 0) {
            char c = out.charAt(len - 1);
            if (c == ':' || c == '.' || c == '-' || c == '/' || c == ' ') {
                len--;
            } else {
                break;
            }
        }
        out.setLength(len);
    }
}
