package com.zaka.watermark;

import java.util.Set;

/** 输出文件命名：按修改后的时间命名，同一秒重复时自动加后缀 */
public final class Naming {

    public static final String PATTERN = "yyyyMMdd_HHmmss";

    private Naming() {
    }

    /** 基础名，例如 20261220_153308（文件名保留秒，避免批量生成重名） */
    public static String baseName(long ts) {
        String s = new java.text.SimpleDateFormat(PATTERN, java.util.Locale.CHINA)
                .format(new java.util.Date(ts));
        // 时间模板被改成奇怪格式时兜底，保证是合法文件名
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '/' || c == '\\' || c == ':' || c == '*' || c == '?' || c == '"'
                    || c == '<' || c == '>' || c == '|') {
                sb.append('-');
            } else {
                sb.append(c);
            }
        }
        String out = sb.toString().trim();
        return out.length() == 0 ? String.valueOf(ts) : out;
    }

    /**
     * 取一个本批次内不重复的文件名（不含扩展名）。
     * 重名时依次用 base-2、base-3…，并把结果记进 used。
     */
    public static String unique(String base, Set<String> used) {
        String name = base;
        int n = 2;
        while (used != null && used.contains(name)) {
            name = base + "-" + n;
            n++;
        }
        if (used != null) {
            used.add(name);
        }
        return name;
    }
}
