package com.zaka.watermark;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.IOException;
import java.io.InputStream;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * 从目标应用（com.haoxg.camera 4.7.5）移植的 28 套内置水印样式。
 * <p>
 * 布局、字号（sp）、间距（dp）、配色、圆角、阴影、时钟字体和美术字图片
 * 均按目标应用 ImportedArtwork 的实现一比一换算；以短边 360dp 为基准，
 * 所有 dp/sp 按图片短边等比缩放，因此预览与输出、不同分辨率下观感一致。
 * 文字变量沿用现有规则：时间取自 cfg.startTime / 传入时间戳，地点取自
 * cfg.address，自定义文字取自 cfg.customText（可覆盖模板主文字）。
 */
public final class TargetStyles {

    private static final int INK = 0xFF22272C;
    private static final int WHITE = 0xFFFFFFFF;
    private static final String SEP = "：";

    private static final int[] IDS = {
            6101, 6102, 6103, 6105, 6108, 6110, 6112, 6114, 6120, 6121, 6124,
            6126, 6127, 6129, 6134, 6135, 6136, 6140, 6143, 6144, 6145, 6146,
            6147, 6150, 6151, 6155, 6156, 6158
    };
    private static final String[] NAMES = {
            "小时刻水印", "纯时间水印", "日期地点水印", "宝宝年龄水印", "纯日期水印",
            "自定义水印", "宝宝出生天数", "自定义标题", "工程水印", "考勤打卡", "大时刻水印",
            "每日心情水印", "秒表水印", "宝宝成长记录", "时间地点天气", "亓道经纬水印",
            "日历水印", "宝宝日记水印", "执勤水印", "国家电网水印", "疫情防控水印",
            "品牌水印", "电子时钟水印", "民情日记水印", "网格化管理·防疫", "物业水印",
            "环卫水印", "餐饮水印"
    };
    private static final int[] ACCENTS = {
            0xFFF7BC25, 0xFFFFC233, 0xFFFFC233, 0xFFFFC233, 0xFFF4BF27,
            0xFFFFC233, 0xFFFFC233, 0xFFF8C624, 0xFF0060FF, 0xFFFFC633, 0xFFFFC333,
            0xFFF7BB20, 0xFFFFC523, 0xFFF4875D, 0xFFFFFFFF, 0xFFFFEF40,
            0xFFD7211D, 0xFFF7DB5D, 0xFF373CBB, 0xFF296B62, 0xFF1A92CF,
            0xFFFFEF40, 0xFF6CD6FF, 0xFFE64525, 0xFF245BBB, 0xFF2888A6,
            0xFFEA6D4A, 0xFF6A4F1F
    };

    private static final String[] WEEKDAYS = {"sunday", "monday", "tuesday", "wednesday",
            "thursday", "friday", "saturday"};

    private static Context appContext;
    private static Typeface digitsTypeface;
    private static final Map<String, Bitmap> ART = new HashMap<>();

    private TargetStyles() {
    }

    /** 在 Application/Activity 启动时调用，用于加载目标应用的字体与美术字图片 */
    public static void init(Context context) {
        if (context == null || appContext != null) {
            return;
        }
        appContext = context.getApplicationContext();
        if (appContext == null) {
            appContext = context;
        }
        Fonts.init(context);
    }

    public static int count() {
        return IDS.length;
    }

    public static int idAt(int index) {
        return IDS[index];
    }

    public static boolean isTarget(int style) {
        for (int id : IDS) {
            if (id == style) {
                return true;
            }
        }
        return false;
    }

    public static String name(int style) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i] == style) {
                return NAMES[i];
            }
        }
        return "目标样式";
    }

    public static int defaultAccent(int style) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i] == style) {
                return ACCENTS[i];
            }
        }
        return 0xFFFFC233;
    }

    // ------------------------------------------------------------------ 对外入口

    public static void draw(Canvas canvas, float w, float h, WatermarkConfig cfg, String timeText, long ts) {
        Scene sc = build(styleOf(cfg), cfg, timeText, ts, w, h);
        if (sc == null || sc.root == null) {
            return;
        }
        drawNode(canvas, sc.root, sc.left, sc.top, sc.ctx);
    }

    public static RectF measure(WatermarkConfig cfg, String timeText, long ts, float w, float h) {
        Scene sc = build(styleOf(cfg), cfg, timeText, ts, w, h);
        if (sc == null || sc.root == null) {
            return new RectF();
        }
        return new RectF(sc.left, sc.top, sc.left + sc.root.w, sc.top + sc.root.h);
    }

    private static int styleOf(WatermarkConfig cfg) {
        return isTarget(cfg.style) ? cfg.style : 6101;
    }

    // ------------------------------------------------------------------ 构建

    private static final class Scene {
        Node root;
        Ctx ctx;
        float left;
        float top;
    }

    private static final class Ctx {
        final WatermarkConfig cfg;
        final long ts;
        final float w;
        final float h;
        final float u;
        final float alpha;
        final int accent;
        final String addr;
        final String custom;
        final String coords;

        Ctx(WatermarkConfig cfg, long ts, float w, float h) {
            this.cfg = cfg;
            this.ts = ts;
            this.w = w;
            this.h = h;
            float base = Math.max(1f, Math.min(w, h) / 360f);
            float scale = Math.max(0.15f, cfg.sizeRatio / 0.035f);
            this.u = base * scale;
            this.alpha = Math.max(0f, Math.min(1f, cfg.alpha / 255f));
            int rgb = cfg.textColor & 0x00FFFFFF;
            this.accent = 0xFF000000 | rgb;
            this.addr = clean(cfg.address);
            this.custom = cfg.customText == null ? "" : cfg.customText.trim();
            this.coords = formatCoords(cfg.latitude, cfg.longitude);
        }

        String date(String fmt) {
            return TimeFmt.format(fmt, ts);
        }

        String customOr(String def) {
            return custom.length() > 0 ? custom : def;
        }
    }

    private static Scene build(int style, WatermarkConfig cfg, String timeText, long ts, float w, float h) {
        if (w <= 0 || h <= 0) {
            return null;
        }
        Ctx c = new Ctx(cfg, ts, w, h);
        Node root = vbox(0, 3, 3);
        Node content = buildContent(style, c, root);
        if (content != null) {
            root.kids.add(content);
        }
        measureNode(root, c);
        Scene sc = new Scene();
        sc.ctx = c;
        sc.root = root;

        // 位置：沿用现有配置的中心比例，并夹进画面
        float bw = root.w;
        float bh = root.h;
        float left = cfg.xRatio * w - bw / 2f;
        float top = cfg.yRatio * h - bh / 2f;
        float maxLeft = Math.max(0f, w - bw);
        float maxTop = Math.max(0f, h - bh);
        sc.left = Math.max(0f, Math.min(left, maxLeft));
        sc.top = Math.max(0f, Math.min(top, maxTop));
        return sc;
    }

    /** 返回加入 root 的主体节点；root 自身为带 3dp 内边距的纵向容器 */
    private static Node buildContent(int style, Ctx c, Node root) {
        switch (style) {
            case 6101:
                return style1(c, false);
            case 6134:
                return style1(c, true);
            case 6102:
                return style2(c);
            case 6103:
                return style3(c);
            case 6105:
                return style5(c, false);
            case 6112:
                return style5(c, true);
            case 6108:
                return style8(c);
            case 6110:
                return style10(c);
            case 6114:
                return style14(c);
            case 6121:
                return style21(c);
            case 6124:
                return style24(c);
            case 6126:
                return style26(c);
            case 6127:
                return style27(c, false);
            case 6147:
                return style27(c, true);
            case 6129:
                return style29(c, false);
            case 6140:
                return style29(c, true);
            case 6135:
                return style35(c);
            case 6136:
                return style36(c);
            case 6146:
                return style46(c);
            default:
                return table(style, c, root);
        }
    }

    /** 1 小时刻 / 34 时间地点天气：大号时间 + 主题色竖线 + 日期星期 + 地点 */
    private static Node style1(Ctx c, boolean big) {
        Node wrap = vbox(0, 0, 0);
        Node row = hbox();
        addClock(row, c.date("HH:mm"), big ? 38 : 31, WHITE, c);
        addRect(row, 2, big ? 32 : 25, c.accent, 7, 7, c);
        Node col = vbox(0, 0, 0);
        addText(col, c.date("yyyy-MM-dd"), 14, WHITE, true, false, c);
        addText(col, c.date("EEEE"), 13, WHITE, false, false, c);
        row.kids.add(col);
        wrap.kids.add(row);
        addText(wrap, c.addr, 14, WHITE, false, false, c);
        addCustomLine(wrap, 14, c);
        return wrap;
    }

    private static void addCustomLine(Node box, float spSize, Ctx c) {
        if (box != null && has(c.custom) && !c.custom.isEmpty()) {
            addText(box, c.custom, spSize, WHITE, false, false, c);
        }
    }

    private static Node style2(Ctx c) {
        Node col = vbox(0, 0, 0);
        addClock(col, "◷ " + c.date("HH:mm"), 32, WHITE, c);
        addText(col, c.date("yyyy.MM.dd"), 15, WHITE, true, false, c);
        addCustomLine(col, 14, c);
        return col;
    }

    private static Node style3(Ctx c) {
        Node col = vbox(0, 0, 0);
        addText(col, c.date("yyyy.MM.dd"), 25, WHITE, true, false, c);
        if (has(c.addr)) {
            addText(col, "●  " + c.addr, 14, WHITE, true, false, c);
        }
        addCustomLine(col, 14, c);
        return col;
    }

    private static Node style5(Ctx c, boolean days) {
        Node col = vbox(0, 0, 0);
        baby(col, c, days ? "baby_2" : "baby_1", days);
        addText(col, c.date("yyyy.MM.dd"), 14, WHITE, true, false, c);
        return col;
    }

    /** 宝宝行：头像 + 昵称（自定义文字首行覆盖昵称，次行可填出生日期） */
    private static void baby(Node parent, Ctx c, String asset, boolean days) {
        String[] parts = c.cfg.customText == null ? new String[0] : c.cfg.customText.split("\n");
        String nick = parts.length > 0 && parts[0].trim().length() > 0 ? parts[0].trim() : "宝贝";
        String birth = parts.length > 1 ? parts[1].trim() : "";
        String age = ageText(birth, c.date("yyyy-MM-dd"), days);
        Node row = hbox();
        addImage(row, asset, 30, 28, c);
        addText(row, join(nick, age), 17, WHITE, true, false, c);
        parent.kids.add(row);
    }

    private static Node style8(Ctx c) {
        Node card = vbox(0x40372E24, 6, 3);
        card.centerH = true;
        card.stroke = c.accent;
        addClock(card, c.date("M月d日"), 30, WHITE, c);
        addText(card, c.date("yyyy   EEEE"), 13, WHITE, true, false, c);
        addCustomLine(card, 13, c);
        return card;
    }

    private static Node style10(Ctx c) {
        Node wrap = vbox(0, 0, 0);
        addText(wrap, c.custom, 17, WHITE, true, false, c);
        Node card = vbox(0x90252B31, 7, 4);
        card.stroke = c.accent;
        addText(card, c.date("yyyy.MM.dd HH:mm"), 17, WHITE, true, false, c);
        addText(card, c.addr, 14, WHITE, false, false, c);
        if (has(c.coords)) {
            addText(card, c.coords, 13, WHITE, false, false, c);
        }
        if (!card.kids.isEmpty()) {
            wrap.kids.add(card);
        }
        return wrap;
    }

    private static Node style14(Ctx c) {
        Node col = vbox(0, 0, 0);
        String title = c.customOr("自定义文字");
        addText(col, "“ " + title + " ”", 24, WHITE, true, false, c);
        addText(col, join(c.date("HH:mm"), c.date("yyyy.MM.dd")), 14, WHITE, true, false, c);
        addText(col, c.addr, 13, WHITE, false, false, c);
        return col;
    }

    private static Node style21(Ctx c) {
        Node col = vbox(0, 0, 0);
        Node row = hbox();
        Node tag = vbox(c.accent, 6, 2);
        addText(tag, "打卡", 19, INK, true, false, c);
        row.kids.add(tag);
        Node timeCol = vbox(WHITE, 6, 2);
        addClock(timeCol, c.date("HH:mm"), 23, 0xFF1450A3, c);
        row.kids.add(timeCol);
        col.kids.add(row);
        addText(col, c.addr, 14, WHITE, true, false, c);
        addText(col, c.date("yyyy.MM.dd EEEE"), 14, WHITE, false, false, c);
        addCustomLine(col, 14, c);
        return col;
    }

    private static Node style24(Ctx c) {
        Node col = vbox(0, 0, 0);
        col.centerH = true;
        addClock(col, c.date("HH:mm"), 48, WHITE, c);
        addText(col, c.date("yyyy年M月d日 EEEE"), 15, WHITE, true, false, c);
        addText(col, c.addr, 13, WHITE, false, false, c);
        addCustomLine(col, 13, c);
        return col;
    }

    private static Node style26(Ctx c) {
        Node col = vbox(0, 0, 0);
        col.centerH = true;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(c.ts);
        addImage(col, "mood_" + WEEKDAYS[cal.get(Calendar.DAY_OF_WEEK) - 1] + "_icon", 35, 35, c);
        addText(col, c.custom, 16, WHITE, true, false, c);
        addText(col, c.date("EEEE"), 19, WHITE, true, false, c);
        addText(col, c.date("yyyy.MM.dd HH:mm"), 11, WHITE, true, false, c);
        return col;
    }

    private static Node style27(Ctx c, boolean electric) {
        Node card = vbox(0xFF25292F, 12, 5);
        card.centerH = true;
        if (electric) {
            card.asset = "watermark_id47_board";
            card.imgBg = true;
        }
        addText(card, c.date("yyyy.MM.dd"), 14, WHITE, true, false, c);
        addClock(card, c.date("HH:mm"), 38, electric ? c.accent : WHITE, c);
        Node wrap = vbox(0, 0, 0);
        wrap.kids.add(card);
        // addFields：自定义文字、地点（排除时间）
        addText(wrap, c.customOr("定格这一刻"), 13, WHITE, false, false, c);
        addText(wrap, c.addr, 13, WHITE, false, false, c);
        return wrap;
    }

    private static Node style29(Ctx c, boolean diary) {
        Node card = vbox(diary ? 0xFFF8E897 : 0xCC34383D, 9, 6);
        int col = diary ? INK : WHITE;
        if (diary) {
            addText(card, c.customOr("宝宝日记"), 17, col, true, false, c);
        }
        Node row = hbox();
        addImage(row, "baby_1", 30, 28, c);
        String[] parts = c.cfg.customText == null ? new String[0] : c.cfg.customText.split("\n");
        String nick = diary ? "宝贝" : (parts.length > 0 && parts[0].trim().length() > 0 ? parts[0].trim() : "宝贝");
        String birth = diary ? "" : (parts.length > 1 ? parts[1].trim() : "");
        String age = ageText(birth, c.date("yyyy-MM-dd"), false);
        addText(row, join(nick, age), 17, col, true, false, c);
        card.kids.add(row);
        addText(card, c.date("yyyy.MM.dd EEEE HH:mm"), 12, col, false, false, c);
        addText(card, c.addr, 13, col, false, false, c);
        return card;
    }

    private static Node style35(Ctx c) {
        Node col = vbox(0, 0, 0);
        addText(col, c.customOr("现场拍照"), 34, WHITE, true, false, c);
        addText(col, c.coords, 13, WHITE, false, false, c);
        addText(col, c.addr, 13, WHITE, false, false, c);
        addText(col, c.date("yyyy-MM-dd HH:mm"), 13, WHITE, false, false, c);
        return col;
    }

    private static Node style36(Ctx c) {
        Node card = vbox(0xFFFFF7E5, 12, 5);
        card.centerH = true;
        addRect(card, -1, 3, c.accent, 0, 0, c); // 宽度撑满：特殊标记 -1
        addText(card, c.date("yyyy年M月"), 13, c.accent, true, false, c);
        addClock(card, c.date("d"), 40, c.accent, c);
        addText(card, c.date("EEEE"), 12, c.accent, true, false, c);
        String lunar = lunarText(c.ts);
        addText(card, lunar, 12, 0xFF756B5F, false, false, c);
        addCustomLine(card, 12, c);
        return card;
    }

    private static Node style46(Ctx c) {
        Node col = vbox(0, 0, 0);
        addText(col, c.customOr("宣传产品"), 21, WHITE, true, false, c);
        String focus = "联系方式：186********";
        Node pill = vbox(c.accent, 6, 3);
        addText(pill, focus, 14, INK, true, false, c);
        col.kids.add(pill);
        addText(col, c.date("yyyy.MM.dd HH:mm"), 14, WHITE, false, false, c);
        addText(col, c.addr, 13, WHITE, false, false, c);
        return col;
    }

    /** 43/55/56/58 以及 20/44/45/50/51 等表格卡片样式 */
    private static Node table(int style, Ctx c, Node root) {
        boolean dark = style == 6143 || style == 6155 || style == 6156 || style == 6158;
        int outerBg = dark ? c.accent : (style == 6150 ? 0xFFFFF1DF : 0xFFFAFAFA);
        int headerBg = style == 6143 ? 0xFFF8D849 : c.accent;
        int headerText = style == 6143 || style == 6150 ? INK : WHITE;
        int bodyText = dark ? WHITE : INK;

        Node card = vbox(outerBg, 0, 0);
        if (style == 6144) {
            card.stroke = c.accent;
        }
        Node head = vbox(headerBg, 9, 4);
        if (style == 6151) {
            addImage(head, "id51_watermark_logo", 64, 15, c);
        }
        if (style == 6156) {
            addImage(head, "star_id56", 28, 15, c);
        }
        if (style == 6158) {
            addImage(head, "hl_id58", 30, 22, c);
        }
        String heading = tableHeading(style, c);
        addText(head, heading, 19, headerText, true, false, c);
        card.kids.add(head);

        Node body = vbox(0, 9, 5);
        if (style == 6143 || style == 6155 || style == 6156) {
            addClock(body, c.date("HH:mm"), 30, bodyText, c);
        }
        switch (style) {
            case 6120:
                addField(body, "工程名称", c.customOr("工程记录"), true, 0, style, bodyText, c);
                addField(body, "拍摄时间", c.date("yyyy-MM-dd HH:mm"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6143:
                addField(body, "拍摄时间", c.date("yyyy-MM-dd HH:mm"), false, 2, style, bodyText, c);
                addField(body, "小标题", "工作记录", true, 0, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6144:
                addField(body, "工程名称", c.customOr("工程记录"), true, 0, style, bodyText, c);
                addField(body, "时间", c.date("yyyy-MM-dd"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6145:
                addField(body, "时间", c.date("yyyy-MM-dd HH:mm"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6150:
                addField(body, "时间", c.date("yyyy-MM-dd HH:mm"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6151:
                addField(body, "时间", c.date("yyyy-MM-dd EEEE HH:mm"), false, 2, style, bodyText, c);
                addField(body, "工作纪实", "网格员工作情况", true, 0, style, bodyText, c);
                addField(body, "网格员", "请输入名字", true, 0, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6155:
                addField(body, "时间", c.date("yyyy-MM-dd EEEE HH:mm"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6156:
                addField(body, "时间", c.date("yyyy-MM-dd EEEE HH:mm"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            case 6158:
                addField(body, "时间", c.date("yyyy-MM-dd HH:mm"), false, 2, style, bodyText, c);
                addField(body, "地点", c.addr, false, 3, style, bodyText, c);
                break;
            default:
                break;
        }
        card.kids.add(body);
        return card;
    }

    private static String tableHeading(int style, Ctx c) {
        switch (style) {
            case 6120:
                return "工程记录";
            case 6143:
                return c.customOr("执勤巡逻");
            case 6144:
                return "国家电网水印";
            case 6145:
                return c.customOr("猛干业绩");
            case 6150:
                return c.customOr("民情日记");
            case 6151:
                return c.customOr("健康监测");
            case 6155:
                return c.customOr("物业管理");
            case 6156:
                return c.customOr("顶着星星上岗，城市洁净换装");
            case 6158:
                return c.customOr("安心饮食 品质健康");
            default:
                return "工程记录";
        }
    }

    private static void addField(Node parent, String key, String value, boolean showKey,
                                 int type, int style, int color, Ctx c) {
        String v = clean(value);
        if (v.length() == 0) {
            return;
        }
        // 与目标 addFields 一致：43 及以上模板的地点统一带“地点：”
        boolean prefix = showKey || (style >= 6143 && type == 3);
        addText(parent, prefix ? key + SEP + v : v, 13, color, false, false, c);
    }

    // ------------------------------------------------------------------ 文字与变量规则

    private static String clean(String s) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        if (t.equals("NULL") || t.equals("暂无天气信息") || t.equals("点击此处，快捷输入")) {
            return "";
        }
        return t;
    }

    private static boolean has(String s) {
        return s != null && s.trim().length() > 0;
    }

    private static String join(String a, String b) {
        if (a == null) {
            a = "";
        }
        if (b == null) {
            b = "";
        }
        if (a.length() == 0) {
            return b;
        }
        return b.length() == 0 ? a : a + SEP + b;
    }

    private static String formatCoords(double lat, double lon) {
        if (Double.isNaN(lat) || Double.isNaN(lon)) {
            return "";
        }
        return String.format(Locale.US, "%.2f°%s  %.2f°%s",
                Math.abs(lat), lat >= 0 ? "N" : "S",
                Math.abs(lon), lon >= 0 ? "E" : "W");
    }

    /** 目标 CalendarText.age 的移植：出生日期到拍摄日期的天数 / 月数 / 岁数 */
    private static String ageText(String birth, String today, boolean days) {
        if (birth == null || !birth.matches("[0-9]{4}[-./][0-9]{1,2}[-./][0-9]{1,2}")) {
            return "";
        }
        try {
            SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
            parser.setLenient(false);
            TimeZone zone = TimeZone.getTimeZone("UTC");
            parser.setTimeZone(zone);
            String normalized = birth.replace('.', '-').replace('/', '-');
            ParsePosition pos = new ParsePosition(0);
            Date birthDate = parser.parse(normalized, pos);
            if (birthDate == null || pos.getIndex() != normalized.length()) {
                return "";
            }
            Date todayDate = parser.parse(today, new ParsePosition(0));
            if (todayDate == null || todayDate.before(birthDate)) {
                return "";
            }
            long diffDays = (todayDate.getTime() - birthDate.getTime()) / 86400000L;
            if (days) {
                return "出生第" + (diffDays + 1) + "天";
            }
            Calendar c1 = Calendar.getInstance(zone);
            Calendar c2 = Calendar.getInstance(zone);
            c1.setTime(birthDate);
            c2.setTime(todayDate);
            int months = ((c2.get(Calendar.YEAR) - c1.get(Calendar.YEAR)) * 12
                    + c2.get(Calendar.MONTH)) - c1.get(Calendar.MONTH);
            Calendar probe = (Calendar) c1.clone();
            probe.add(Calendar.MONTH, months);
            if (probe.after(c2)) {
                months--;
            }
            if (months == 0) {
                return diffDays + "天";
            }
            if (months < 12) {
                return months + "个月";
            }
            int rem = months % 12;
            return (months / 12) + "岁" + (rem == 0 ? "" : rem + "个月");
        } catch (Exception e) {
            return "";
        }
    }

    /** 目标 lunar(Date) 的移植，使用系统 ICU 中国农历 */
    private static String lunarText(long ts) {
        try {
            android.icu.util.ChineseCalendar cc = new android.icu.util.ChineseCalendar();
            cc.setTime(new Date(ts));
            String[] months = {"正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊"};
            String[] nums = {"一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};
            int d = cc.get(5);
            int m = cc.get(2);
            boolean leap = cc.get(22) == 1;
            String day;
            if (d <= 10) {
                day = "初" + nums[Math.max(0, Math.min(9, d - 1))];
            } else if (d < 20) {
                day = "十" + nums[Math.max(0, Math.min(9, d - 11))];
            } else if (d == 20) {
                day = "二十";
            } else if (d < 30) {
                day = "廿" + nums[Math.max(0, Math.min(9, d - 21))];
            } else {
                day = "三十";
            }
            int mi = ((m % 12) + 12) % 12;
            return (leap ? "闰" : "") + months[mi] + "月" + day;
        } catch (Throwable t) {
            return "";
        }
    }

    // ------------------------------------------------------------------ 绘制节点

    private static final class Node {
        static final int TEXT = 0;
        static final int IMG = 1;
        static final int VBOX = 2;
        static final int HBOX = 3;
        static final int RECT = 4;

        int kind;
        final List<Node> kids = new ArrayList<>();
        float padL, padT, padR, padB;
        int bg;
        int stroke;
        boolean centerH;
        String asset;
        boolean imgBg;

        // 子节点外边距
        float marL, marR, marT, marB;

        // 文本
        String text;
        float sp;
        int color;
        boolean bold;
        boolean clock;
        boolean shadow;

        // 图片 / 色块
        String rectColor;
        float wdp, hdp;
        int rectArgb;

        // 测量结果
        float w, h;
        float lineH;
        String[] lines;
        float[] lineW;
    }

    private static Node vbox(int bg, float pH, float pV) {
        Node n = new Node();
        n.kind = Node.VBOX;
        n.bg = bg;
        n.padL = n.padR = pH;
        n.padT = n.padB = pV;
        return n;
    }

    private static Node hbox() {
        Node n = new Node();
        n.kind = Node.HBOX;
        return n;
    }

    private static Node addText(Node box, String text, float sp, int color, boolean bold,
                                boolean clock, Ctx c) {
        if (text == null || text.length() == 0) {
            return null;
        }
        Node n = new Node();
        n.kind = Node.TEXT;
        n.text = text;
        n.sp = sp;
        n.color = color;
        n.bold = bold;
        n.clock = clock;
        n.shadow = color == WHITE;
        box.kids.add(n);
        return n;
    }

    private static void addClock(Node box, String text, float sp, int color, Ctx c) {
        addText(box, text, sp, color, true, true, c);
    }

    private static void addImage(Node box, String asset, float wdp, float hdp, Ctx c) {
        Node n = new Node();
        n.kind = Node.IMG;
        n.asset = asset;
        n.wdp = wdp;
        n.hdp = hdp;
        box.kids.add(n);
    }

    private static void addRect(Node box, float wdp, float hdp, int argb, float marH, float marH2, Ctx c) {
        Node n = new Node();
        n.kind = Node.RECT;
        n.wdp = wdp;
        n.hdp = hdp;
        n.rectArgb = argb;
        n.marL = marH;
        n.marR = marH2;
        box.kids.add(n);
    }

    private static Paint makePaint(Node n, float u, Ctx c) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        if (c.cfg.font != Fonts.DEFAULT) {
            // 用户选择了内置字体时，全部水印文字统一使用所选字体
            p.setTypeface(Fonts.typeface(c.cfg.font, n.bold));
        } else {
            Typeface digit = n.clock ? digitsTypeface() : null;
            if (digit != null) {
                p.setTypeface(digit);
            } else {
                p.setTypeface(Typeface.create(Typeface.DEFAULT, n.bold ? Typeface.BOLD : 0));
            }
        }
        p.setTextSize(n.sp * u);
        return p;
    }

    private static void measureNode(Node n, Ctx c) {
        float u = c.u;
        if (n.kind == Node.TEXT) {
            Paint p = makePaint(n, u, c);
            n.lineH = p.descent() - p.ascent();
            if (n.lineH <= 0f) {
                n.lineH = n.sp * u * 1.17f;
            }
            float maxContentW = Math.max(1f, 224f * u - 3f * u);
            List<String> all = new ArrayList<>();
            String[] parts = n.text.replace("\r", "").split("\n", -1);
            for (String part : parts) {
                if (part.length() == 0) {
                    continue;
                }
                all.addAll(WatermarkRenderer.wrap(p, part, maxContentW));
            }
            if (all.isEmpty()) {
                all.add("");
            }
            if (all.size() > 3) {
                all = new ArrayList<>(all.subList(0, 3));
                String last = all.get(2);
                while (last.length() > 1 && Fonts.measureText(p, last + "…") > maxContentW) {
                    last = last.substring(0, last.length() - 1);
                }
                all.set(2, last + "…");
            }
            n.lines = all.toArray(new String[0]);
            n.lineW = new float[n.lines.length];
            float maxW = 0f;
            for (int i = 0; i < n.lines.length; i++) {
                n.lineW[i] = Fonts.measureText(p, n.lines[i]);
                maxW = Math.max(maxW, n.lineW[i]);
            }
            n.w = maxW + 3f * u;
            n.h = n.lines.length * n.lineH + 3f * u;
        } else if (n.kind == Node.IMG) {
            n.w = n.wdp * u;
            n.h = n.hdp * u;
        } else if (n.kind == Node.RECT) {
            n.w = n.wdp < 0 ? 0f : n.wdp * u;
            n.h = n.hdp * u;
        } else if (n.kind == Node.VBOX) {
            float contentW = 0f;
            float contentH = 0f;
            for (Node k : n.kids) {
                measureNode(k, c);
                contentW = Math.max(contentW, k.w + (k.marL + k.marR) * u);
                contentH += (k.marT + k.marB) * u + k.h;
            }
            if (n.bg == 0xFFFFF7E5) { // 日历卡片的主题色横条需要撑满内容宽度
                for (Node k : n.kids) {
                    if (k.kind == Node.RECT && k.wdp < 0) {
                        k.w = contentW;
                    }
                }
            }
            n.w = contentW + (n.padL + n.padR) * u;
            n.h = contentH + (n.padT + n.padB) * u;
        } else if (n.kind == Node.HBOX) {
            float contentW = 0f;
            float contentH = 0f;
            for (Node k : n.kids) {
                measureNode(k, c);
                contentW += (k.marL + k.marR) * u + k.w;
                contentH = Math.max(contentH, (k.marT + k.marB) * u + k.h);
            }
            n.w = contentW + (n.padL + n.padR) * u;
            n.h = contentH + (n.padT + n.padB) * u;
        }
    }

    private static void drawNode(Canvas canvas, Node n, float x, float y, Ctx c) {
        float u = c.u;
        if (n.kind == Node.VBOX || n.kind == Node.HBOX) {
            boolean artBg = false;
            if (n.kind == Node.VBOX && n.imgBg && n.asset != null) {
                // 电子时钟底板：目标应用用美术字图片替换背景，这里优先绘制图片
                artBg = drawArtBackground(canvas, n, x, y, c);
            }
            if (n.bg != 0 && !artBg) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(withAlpha(n.bg, c.alpha));
                canvas.drawRoundRect(new RectF(x, y, x + n.w, y + n.h), 4f * u, 4f * u, p);
            }
            if (n.stroke != 0) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(u);
                p.setColor(withAlpha(n.stroke, c.alpha));
                canvas.drawRoundRect(new RectF(x, y, x + n.w, y + n.h), 4f * u, 4f * u, p);
            }
            if (n.kind == Node.VBOX) {
                float contentW = n.w - (n.padL + n.padR) * u;
                float cy = y + n.padT * u;
                for (Node k : n.kids) {
                    cy += k.marT * u;
                    float cx = x + n.padL * u + k.marL * u;
                    if (n.centerH) {
                        cx = x + n.padL * u + (contentW - k.w) / 2f;
                    }
                    if (k.kind == Node.RECT && k.wdp < 0) {
                        k.w = contentW;
                    }
                    drawNode(canvas, k, cx, cy, c);
                    cy += k.h + k.marB * u;
                }
            } else {
                float contentH = n.h - (n.padT + n.padB) * u;
                float cx = x + n.padL * u;
                for (Node k : n.kids) {
                    cx += k.marL * u;
                    float cy = y + n.padT * u + k.marT * u
                            + (contentH - (k.marT + k.marB) * u - k.h) / 2f;
                    drawNode(canvas, k, cx, cy, c);
                    cx += k.w + k.marR * u;
                }
            }
        } else if (n.kind == Node.RECT) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.FILL);
            p.setColor(withAlpha(n.rectArgb, c.alpha));
            if (n.h < 4f * u) {
                canvas.drawRect(new RectF(x, y, x + Math.max(n.w, 0f), y + n.h), p);
            } else {
                canvas.drawRect(new RectF(x, y, x + Math.max(n.w, 0f), y + n.h), p);
            }
        } else if (n.kind == Node.IMG) {
            Bitmap bm = art(n.asset);
            if (bm != null) {
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(Math.round(255f * c.alpha));
                canvas.drawBitmap(bm, (Rect) null, new RectF(x, y, x + n.w, y + n.h), p);
            }
        } else if (n.kind == Node.TEXT) {
            Paint p = makePaint(n, u, c);
            p.setColor(withAlpha(n.color, c.alpha));
            if (n.shadow) {
                p.setShadowLayer(u, 0f, u, withAlpha(0x99000000, c.alpha));
            }
            for (int i = 0; i < n.lines.length; i++) {
                float baseline = y + u - p.ascent() + i * n.lineH;
                Fonts.drawText(canvas, n.lines[i], x + u, baseline, p);
            }
        }
    }

    private static boolean drawArtBackground(Canvas canvas, Node n, float x, float y, Ctx c) {
        if (n.asset == null) {
            return false;
        }
        Bitmap bm = art(n.asset);
        if (bm == null) {
            return false;
        }
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setAlpha(Math.round(255f * c.alpha));
        canvas.drawBitmap(bm, (Rect) null, new RectF(x, y, x + n.w, y + n.h), p);
        return true;
    }

    private static int withAlpha(int argb, float factor) {
        int a = Math.round(((argb >>> 24) & 0xFF) * factor);
        if (a < 0) {
            a = 0;
        } else if (a > 255) {
            a = 255;
        }
        return (argb & 0x00FFFFFF) | (a << 24);
    }

    private static Bitmap art(String name) {
        if (name == null || appContext == null) {
            return null;
        }
        if (ART.containsKey(name)) {
            return ART.get(name);
        }
        try {
            InputStream is = appContext.getAssets().open("imported-mark/" + name + ".png");
            Bitmap bm = BitmapFactory.decodeStream(is);
            is.close();
            ART.put(name, bm);
            return bm;
        } catch (IOException e) {
            ART.put(name, null);
            return null;
        }
    }

    private static Typeface digitsTypeface() {
        if (digitsTypeface == null && appContext != null) {
            try {
                digitsTypeface = Typeface.createFromAsset(appContext.getAssets(), "imported-mark/digits.ttf");
            } catch (Throwable ignored) {
                digitsTypeface = null;
            }
        }
        return digitsTypeface;
    }

    static {
        // 延迟到首次绘制时再读 assets，避免无 Context 的单元测试报错
    }
}
