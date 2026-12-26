package com.zaka.watermark;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** 纯 JVM 冒烟测试：跑真实的水印绘制代码（Android 绘图类用桩件替代） */
public class RenderTest {

    private static int pass = 0;
    private static int fail = 0;

    public static void main(String[] args) {
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
        String stamp = "2026-12-20 15:33:08";

        // 1. 大图默认配置，水印不越界
        WatermarkConfig cfg = new WatermarkConfig();
        cfg.address = "杭州市西湖区文三路 90 号";
        RectF b1 = WatermarkRenderer.measure(cfg, stamp, 4000, 3000);
        check("大图水印落在画面内",
                b1.left >= 0 && b1.top >= 0 && b1.right <= 4000 && b1.bottom <= 3000,
                b1.left + "," + b1.top + " → " + b1.right + "," + b1.bottom);
        check("大图水印有实际尺寸", b1.width() > 100 && b1.height() > 20,
                "w=" + b1.width() + " h=" + b1.height());
        check("大图水印宽度不超过画面 92%", b1.width() <= 4000 * 0.93f, "w=" + b1.width());

        // 2. 超长地址自动折行
        WatermarkConfig cfg2 = cfg.copy();
        cfg2.address = "浙江省杭州市西湖区文三路 90 号天堂软件园 A 座 12 楼 1201 会议室靠窗那个位置";
        Paint p2 = WatermarkRenderer.newTextPaint(0.045f * 600);
        List<String> lines2 = WatermarkRenderer.buildLines(p2, cfg2, stamp, 800 * 0.92f);
        check("长地址自动折成多行", lines2.size() >= 3, "行数=" + lines2.size());
        RectF b2 = WatermarkRenderer.measure(cfg2, stamp, 800, 600);
        check("800x600 大字号水印不越界",
                b2.left >= 0 && b2.top >= 0 && b2.right <= 800 && b2.bottom <= 600,
                b2.left + "," + b2.top + " → " + b2.right + "," + b2.bottom);

        // 3. 位置比例边界（左上角、右下角、超出范围）
        WatermarkConfig cfg3 = cfg.copy();
        cfg3.xRatio = 0f;
        cfg3.yRatio = 0f;
        RectF b3 = WatermarkRenderer.measure(cfg3, stamp, 1000, 1000);
        check("左上角贴边不越界", b3.left >= 0 && b3.top >= 0, b3.left + "," + b3.top);

        cfg3.xRatio = 1f;
        cfg3.yRatio = 1f;
        RectF b4 = WatermarkRenderer.measure(cfg3, stamp, 1000, 1000);
        check("右下角贴边不越界", b4.right <= 1000 && b4.bottom <= 1000, b4.right + "," + b4.bottom);

        cfg3.xRatio = -3f;
        cfg3.yRatio = 5f;
        RectF b5 = WatermarkRenderer.measure(cfg3, stamp, 1000, 1000);
        check("非法比例自动夹回画面", b5.left >= 0 && b5.top >= 0 && b5.right <= 1000 && b5.bottom <= 1000,
                b5.left + "," + b5.top + " → " + b5.right + "," + b5.bottom);

        // 4. 内容为空时不画东西
        WatermarkConfig cfg4 = cfg.copy();
        cfg4.address = "";
        Canvas c0 = new Canvas();
        WatermarkRenderer.draw(c0, 1000, 1000, cfg4, "");
        check("无内容时不落笔", c0.drawTextCalls == 0, "calls=" + c0.drawTextCalls);

        // 5. 正常绘制 = 行数 ×（阴影 + 描边 + 实心）三层
        Canvas c1 = new Canvas();
        WatermarkRenderer.draw(c1, 4000, 3000, cfg, stamp);
        Paint p1 = WatermarkRenderer.newTextPaint(0.035f * 3000);
        int lineCount = WatermarkRenderer.buildLines(p1, cfg, stamp, 4000 * 0.92f).size();
        check("绘制层数正确", c1.drawTextCalls == lineCount * 3,
                "lines=" + lineCount + " calls=" + c1.drawTextCalls);

        // 6. 不同分辨率下视觉比例一致（批量输出观感统一）
        WatermarkConfig cA = cfg.copy();
        RectF ba = WatermarkRenderer.measure(cA, stamp, 1000, 750);
        RectF bb = WatermarkRenderer.measure(cA, stamp, 4000, 3000);
        float ra = ba.height() / 750f;
        float rb = bb.height() / 3000f;
        check("大小图字高比例一致", Math.abs(ra - rb) < 0.01f, ra + " vs " + rb);

        // 7. 极小图 + 极端参数不崩
        try {
            WatermarkConfig c7 = cfg.copy();
            c7.sizeRatio = 0.09f;
            c7.alpha = 0;
            c7.stroke = true;
            c7.shadow = true;
            Canvas c7c = new Canvas();
            WatermarkRenderer.draw(c7c, 40, 30, c7, stamp);
            check("40x30 极小图不崩", true, "calls=" + c7c.drawTextCalls);
        } catch (Exception e) {
            check("40x30 极小图不崩", false, e.toString());
        }

        // 8. 时间格式模板：秒数统一移除，保留年月日与时分
        long t0 = 1797751988000L; // 2026-12-20 15:33:08 (UTC+8)
        check("默认格式去掉秒",
                "2026-12-20 15:33".equals(TimeFmt.format("yyyy-MM-dd HH:mm:ss", t0)),
                TimeFmt.format("yyyy-MM-dd HH:mm:ss", t0));
        check("默认配置模板不含秒",
                TimeFmt.format(new WatermarkConfig().timePattern, t0).equals("2026-12-20 15:33"),
                WatermarkConfig.class.cast(new WatermarkConfig()).timePattern);
        check("只有秒的模板也去掉秒",
                "2026-12-20 15:33".equals(TimeFmt.format("yyyy-MM-dd HH:mm:ss.SSS", t0)),
                TimeFmt.format("yyyy-MM-dd HH:mm:ss.SSS", t0));
        check("纯时分格式", "15:33".equals(TimeFmt.format("HH:mm:ss", t0)),
                TimeFmt.format("HH:mm:ss", t0));
        check("中文字面量秒也去掉",
                "2026年12月20日 15时33分".equals(TimeFmt.format("yyyy年MM月dd日 HH时mm分ss秒", t0)),
                TimeFmt.format("yyyy年MM月dd日 HH时mm分ss秒", t0));
        check("中文格式", TimeFmt.format("yyyy年MM月dd日 HH:mm", t0).startsWith("2026年12月20日"),
                TimeFmt.format("yyyy年MM月dd日 HH:mm", t0));
        check("空模板回落默认", TimeFmt.format("", t0).equals("2026-12-20 15:33"),
                TimeFmt.format("", t0));
        check("坏模板不抛异常", TimeFmt.format("yyyy-MM-dd 'oops", t0).length() > 0,
                TimeFmt.format("yyyy-MM-dd 'oops", t0));

        // 9. 自定义水印：位置独立、落在画面内
        WatermarkConfig cfg9 = cfg.copy();
        cfg9.customText = "打卡第 12 天";
        RectF bc = WatermarkRenderer.measureCustom(cfg9, 4000, 3000);
        check("自定义水印落在画面内",
                !bc.isEmpty() && bc.left >= 0 && bc.top >= 0 && bc.right <= 4000 && bc.bottom <= 3000,
                bc.left + "," + bc.top + " → " + bc.right + "," + bc.bottom);
        check("自定义水印有实际尺寸", bc.width() > 50 && bc.height() > 20,
                "w=" + bc.width() + " h=" + bc.height());

        cfg9.customY = 0.2f;
        RectF bcTop = WatermarkRenderer.measureCustom(cfg9, 4000, 3000);
        cfg9.customY = 0.8f;
        RectF bcBottom = WatermarkRenderer.measureCustom(cfg9, 4000, 3000);
        check("自定义水印位置可独立移动", bcBottom.top > bcTop.top + 500,
                bcTop.top + " → " + bcBottom.top);

        // 10. 两块水印都画：行数 × 三层
        cfg9.customText = "第 1 行\n第 2 行";
        Canvas c10 = new Canvas();
        WatermarkRenderer.draw(c10, 4000, 3000, cfg9, stamp);
        Paint p10 = WatermarkRenderer.newTextPaint(0.035f * 3000);
        int mainLines = WatermarkRenderer.buildLines(p10, cfg9, stamp, 4000 * 0.92f).size();
        int custLines = WatermarkRenderer.customLines(p10, cfg9, 4000 * 0.92f).size();
        check("两块水印都画出来", c10.drawTextCalls == (mainLines + custLines) * 3,
                "main=" + mainLines + " custom=" + custLines + " calls=" + c10.drawTextCalls);

        // 11. 自定义水印按换行分行
        cfg9.customText = "第一行\n第二行\n第三行";
        List<String> ml = WatermarkRenderer.customLines(p10, cfg9, 4000 * 0.92f);
        check("自定义水印按换行分行", ml.size() == 3, "行数=" + ml.size());

        // 12. 空自定义水印不占位、不绘制
        WatermarkConfig cfg12 = cfg.copy();
        cfg12.customText = "   ";
        check("空自定义水印不占位", WatermarkRenderer.measureCustom(cfg12, 1000, 1000).isEmpty(),
                "empty=" + WatermarkRenderer.measureCustom(cfg12, 1000, 1000).isEmpty());

        // 13. 文件名按修改后的时间，同秒重名自动加后缀
        String base = Naming.baseName(t0);
        check("文件名按修改时间", base.equals("20261220_153308"), base);
        Set<String> used = new HashSet<>();
        String n1 = Naming.unique(base, used);
        String n2 = Naming.unique(base, used);
        String n3 = Naming.unique(base, used);
        check("同秒重名自动加后缀",
                n1.equals(base) && n2.equals(base + "-2") && n3.equals(base + "-3"),
                n1 + " / " + n2 + " / " + n3);

        // 14. 经纬度微幅随机：不超半径、每张不同、0 米不动
        double lat0 = 30.2741, lon0 = 120.1551;
        Random rnd = new Random(7);
        double maxD = 0, maxD15 = 0;
        int distinct = 0;
        double lastLat = lat0;
        for (int i = 0; i < 500; i++) {
            double[] o = GeoJitter.offset(lat0, lon0, 80, rnd);
            double d = GeoJitter.distanceMeters(lat0, lon0, o[0], o[1]);
            maxD = Math.max(maxD, d);
            if (Math.abs(o[0] - lastLat) > 1e-9) {
                distinct++;
            }
            lastLat = o[0];
            double[] o2 = GeoJitter.offset(lat0, lon0, 15, rnd);
            maxD15 = Math.max(maxD15, GeoJitter.distanceMeters(lat0, lon0, o2[0], o2[1]));
        }
        check("抖动不超过设定半径", maxD <= 80.5, "max=" + Math.round(maxD * 10) / 10.0);
        check("幅度可调：15 米档更小", maxD15 <= 15.5 && maxD > 20, "max15=" + Math.round(maxD15 * 10) / 10.0);
        check("每张图坐标都不同", distinct > 450, "distinct=" + distinct);
        double[] zero = GeoJitter.offset(lat0, lon0, 0, rnd);
        check("半径 0 时坐标不变", zero[0] == lat0 && zero[1] == lon0, zero[0] + "," + zero[1]);
        check("没有坐标时不乱编", Double.isNaN(GeoJitter.offset(Double.NaN, 0, 80, rnd)[0]), "NaN 保留");

        // 15. 多套水印样式：变量替换、动态更新、边界与分辨率一致性
        testStyles();
        // 16. 目标应用移植样式（28 套）：内容、边界、比例与兼容性
        testTargetStyles();
        // 17. 内置字体选择：5 款内置中文字体 + 系统默认，实时切换与渲染兼容性
        testFonts();
        // 18. 批量时间递增：默认随机 4~8 分钟，自定义区间边界校验
        testBatchTime();
        // 19. 配置持久化：全量往返、损坏容错、旧数据兼容与重置
        testConfigStore();

        System.out.println("\n结果: " + pass + " 通过 / " + fail + " 失败");
        if (fail > 0) {
            System.exit(1);
        }
    }

    private static void testStyles() {
        String stamp = "2026-12-20 15:33:08";
        String addr = "杭州市西湖区文三路";
        String custom1 = "打卡第 12 天\n周末散步";
        String stamp2 = "2027-01-01 08:00:00";
        String addr2 = "上海市浦东新区世纪大道";
        String custom2 = "第 3 天";
        int[][] dims = {{4000, 3000}, {1920, 1080}, {1000, 750}, {800, 600}, {1080, 1920}};

        check("样式总数不少于 8 套", WatermarkStyles.COUNT >= 8, "count=" + WatermarkStyles.COUNT);
        WatermarkConfig cp = new WatermarkConfig();
        cp.style = WatermarkStyles.CHECKIN;
        check("配置拷贝保留样式", cp.copy().style == WatermarkStyles.CHECKIN, "style=" + cp.copy().style);
        check("默认样式仍为经典", new WatermarkConfig().style == WatermarkStyles.CLASSIC,
                "style=" + new WatermarkConfig().style);

        for (int style = 1; style < WatermarkStyles.COUNT; style++) {
            String name = WatermarkStyles.name(style);
            WatermarkConfig sc = new WatermarkConfig();
            sc.style = style;
            sc.textColor = WatermarkStyles.defaultTextColor(style);
            sc.address = addr;
            sc.customText = custom1;

            boolean inBounds = true;
            StringBuilder bad = new StringBuilder();
            for (int[] d : dims) {
                int w = d[0];
                int h = d[1];
                RectF mb = WatermarkRenderer.measure(sc, stamp, w, h);
                RectF cb = WatermarkRenderer.measureCustom(sc, w, h);
                if (mb.isEmpty() || cb.isEmpty()) {
                    inBounds = false;
                    bad.append(w).append("x").append(h).append(" empty; ");
                    continue;
                }
                if (mb.left < -0.5f || mb.top < -0.5f || mb.right > w + 0.5f || mb.bottom > h + 0.5f) {
                    inBounds = false;
                    bad.append(w).append("x").append(h).append(" main=").append(mb.left).append(",").append(mb.top)
                            .append("→").append(mb.right).append(",").append(mb.bottom).append("; ");
                }
                if (cb.left < -0.5f || cb.top < -0.5f || cb.right > w + 0.5f || cb.bottom > h + 0.5f) {
                    inBounds = false;
                    bad.append(w).append("x").append(h).append(" custom=").append(cb.left).append(",").append(cb.top)
                            .append("→").append(cb.right).append(",").append(cb.bottom).append("; ");
                }
            }
            check("样式[" + name + "] 多分辨率不越界", inBounds, bad.length() == 0 ? "ok" : bad.toString());

            Canvas cs = new Canvas();
            WatermarkRenderer.draw(cs, 4000, 3000, sc, stamp);
            String joined = joinTexts(cs);
            check("样式[" + name + "] 时间变量替换准确", joined.contains(stamp), joined);
            check("样式[" + name + "] 地点变量替换准确", joined.contains(addr), joined);
            check("样式[" + name + "] 自定义变量替换准确",
                    cs.texts.contains("打卡第 12 天") && cs.texts.contains("周末散步"), joined);

            WatermarkConfig sc2 = sc.copy();
            sc2.address = addr2;
            sc2.customText = custom2;
            Canvas cs2 = new Canvas();
            WatermarkRenderer.draw(cs2, 4000, 3000, sc2, stamp2);
            String joined2 = joinTexts(cs2);
            check("样式[" + name + "] 变量动态更新",
                    joined2.contains(stamp2) && joined2.contains(addr2) && cs2.texts.contains(custom2)
                            && !joined2.contains(stamp) && !joined2.contains(addr),
                    joined2);

            RectF b1 = WatermarkRenderer.measure(sc, stamp, 1000, 750);
            RectF b2 = WatermarkRenderer.measure(sc, stamp, 4000, 3000);
            boolean sameRatio = Math.abs(b1.width() / 1000f - b2.width() / 4000f) < 0.005f
                    && Math.abs(b1.height() / 750f - b2.height() / 3000f) < 0.005f;
            check("样式[" + name + "] 预览与输出分辨率比例一致", sameRatio,
                    b1.width() + "x" + b1.height() + " vs " + b2.width() + "x" + b2.height());

            RectF c1 = WatermarkRenderer.measureCustom(sc, 1000, 750);
            RectF c2 = WatermarkRenderer.measureCustom(sc, 4000, 3000);
            boolean sameCustomRatio = Math.abs(c1.width() / 1000f - c2.width() / 4000f) < 0.005f
                    && Math.abs(c1.height() / 750f - c2.height() / 3000f) < 0.005f;
            check("样式[" + name + "] 自定义块分辨率比例一致", sameCustomRatio,
                    c1.width() + "x" + c1.height() + " vs " + c2.width() + "x" + c2.height());

            WatermarkConfig empty = sc.copy();
            empty.address = "";
            empty.customText = "";
            check("样式[" + name + "] 空自定义水印不占位",
                    WatermarkRenderer.measureCustom(empty, 1000, 1000).isEmpty(), "empty");
            Canvas cOnly = new Canvas();
            WatermarkRenderer.draw(cOnly, 1000, 750, empty, stamp);
            check("样式[" + name + "] 仅时间也能渲染", joinTexts(cOnly).contains(stamp), joinTexts(cOnly));

            try {
                WatermarkConfig tiny = sc.copy();
                tiny.address = "浙江省杭州市西湖区文三路 90 号天堂软件园 A 座 12 楼";
                Canvas tc = new Canvas();
                WatermarkRenderer.draw(tc, 40, 30, tiny, stamp);
                check("样式[" + name + "] 极小图不崩", tc.drawTextCalls > 0, "calls=" + tc.drawTextCalls);
            } catch (Exception e) {
                check("样式[" + name + "] 极小图不崩", false, e.toString());
            }
        }
    }

    private static void testTargetStyles() {
        long t1 = 1797751988000L; // 2026-12-20 15:33:08 (UTC+8)
        long t2 = 1798761600000L; // 2027-01-01 08:00:00 (UTC+8)
        String stamp1 = "2026-12-20 15:33:08";
        String stamp2 = "2027-01-01 08:00:00";
        String addr = "上海市浦东新区世纪大道";
        String custom = "自定义测试";
        int[][] dims = {{4000, 3000}, {1920, 1080}, {1000, 750}, {800, 600}, {1080, 1920}};
        int[] noAddr = {6102, 6105, 6108, 6112, 6126, 6136};

        check("目标样式数量为 28", TargetStyles.count() == 28, "count=" + TargetStyles.count());
        for (int i = 0; i < TargetStyles.count(); i++) {
            int id = TargetStyles.idAt(i);
            String name = TargetStyles.name(id);
            WatermarkConfig sc = new WatermarkConfig();
            sc.style = id;
            sc.textColor = TargetStyles.defaultAccent(id);
            sc.address = addr;
            sc.customText = custom;

            boolean inBounds = true;
            StringBuilder bad = new StringBuilder();
            for (int[] d : dims) {
                int w = d[0];
                int h = d[1];
                RectF b = WatermarkRenderer.measure(sc, stamp1, w, h, t1);
                if (b.isEmpty() || b.left < -0.5f || b.top < -0.5f
                        || b.right > w + 0.5f || b.bottom > h + 0.5f) {
                    inBounds = false;
                    bad.append(w).append("x").append(h).append("=")
                            .append(b.left).append(",").append(b.top).append(",")
                            .append(b.right).append(",").append(b.bottom).append("; ");
                }
            }
            check("目标样式[" + id + " " + name + "] 多分辨率不越界", inBounds,
                    bad.length() == 0 ? "ok" : bad.toString());
            check("目标样式[" + id + "] 无独立自定义块",
                    WatermarkRenderer.measureCustom(sc, 1000, 750).isEmpty(), "empty");

            Canvas c1 = new Canvas();
            WatermarkRenderer.draw(c1, 4000, 3000, sc, stamp1, t1);
            String joined = joinTexts(c1);
            check("目标样式[" + id + "] 可渲染且含时间", c1.drawTextCalls > 0 && joined.length() > 0, joined);
            boolean hasTime = joined.contains("15:33") || joined.contains("2026") || joined.contains("12月20日");
            check("目标样式[" + id + "] 时间变量准确", hasTime, joined);
            check("目标样式[" + id + "] 自定义文字变量准确", joined.contains(custom), joined);
            boolean expectAddr = true;
            for (int n : noAddr) {
                if (n == id) {
                    expectAddr = false;
                }
            }
            if (expectAddr) {
                check("目标样式[" + id + "] 地点变量准确", joined.contains(addr), joined);
            }

            WatermarkConfig sc2 = sc.copy();
            sc2.address = "杭州市西湖区文三路";
            sc2.customText = "第二个标题";
            Canvas c2 = new Canvas();
            WatermarkRenderer.draw(c2, 4000, 3000, sc2, stamp2, t2);
            String joined2 = joinTexts(c2);
            boolean newTime = joined2.contains("08:00") || joined2.contains("2027") || joined2.contains("1月1日");
            check("目标样式[" + id + "] 变量动态更新",
                    newTime && joined2.contains("第二个标题") && !joined2.contains(custom),
                    joined2);

            RectF b1 = WatermarkRenderer.measure(sc, stamp1, 1000, 750, t1);
            RectF b2 = WatermarkRenderer.measure(sc, stamp1, 4000, 3000, t1);
            boolean ratio = Math.abs(b1.width() / 1000f - b2.width() / 4000f) < 0.005f
                    && Math.abs(b1.height() / 750f - b2.height() / 3000f) < 0.005f;
            check("目标样式[" + id + "] 预览与输出比例一致", ratio,
                    b1.width() + "x" + b1.height() + " vs " + b2.width() + "x" + b2.height());

            try {
                WatermarkConfig tiny = sc.copy();
                Canvas tc = new Canvas();
                WatermarkRenderer.draw(tc, 40, 30, tiny, stamp1, t1);
                check("目标样式[" + id + "] 极小图不崩", tc.drawTextCalls > 0, "calls=" + tc.drawTextCalls);
            } catch (Exception e) {
                check("目标样式[" + id + "] 极小图不崩", false, e.toString());
            }
        }
        // 785/1000 字体字号缩放：同一样式放大字号后块尺寸变大
        WatermarkConfig big = new WatermarkConfig();
        big.style = 6134;
        big.textColor = TargetStyles.defaultAccent(6134);
        big.address = addr;
        RectF normal = WatermarkRenderer.measure(big, stamp1, 1000, 750, t1);
        big.sizeRatio = 0.05f;
        RectF scaled = WatermarkRenderer.measure(big, stamp1, 1000, 750, t1);
        check("目标样式支持字号缩放", scaled.width() > normal.width() * 1.2f,
                normal.width() + " -> " + scaled.width());
        // Alpha 兼容：透明度为 0 时仍可渲染不崩
        WatermarkConfig zero = big.copy();
        zero.alpha = 0;
        Canvas zc = new Canvas();
        WatermarkRenderer.draw(zc, 1000, 750, zero, stamp1, t1);
        check("目标样式透明度为 0 可渲染", zc.drawTextCalls > 0, "calls=" + zc.drawTextCalls);
    }

    private static void testFonts() {
        long t1 = 1797751988000L;
        String time = TimeFmt.format("yyyy-MM-dd HH:mm:ss", t1);
        String addr = "杭州市西湖区文三路";
        String custom = "打卡第 12 天";
        Fonts.init(new android.content.Context());

        check("内置字体数量为 5 款", Fonts.count() == 6, "count=" + Fonts.count() + "（含系统默认）");
        WatermarkConfig fc = new WatermarkConfig();
        fc.font = 3;
        check("配置拷贝保留字体", fc.copy().font == 3, "font=" + fc.copy().font);
        for (int f = 0; f < Fonts.count(); f++) {
            check("字体[" + Fonts.name(f) + "]可加载",
                    Fonts.typeface(f, false) != null && Fonts.typeface(f, true) != null, Fonts.name(f));
        }

        int[] styles = {WatermarkStyles.CLASSIC, WatermarkStyles.BUSINESS, WatermarkStyles.MAGAZINE,
                WatermarkStyles.FILM, WatermarkStyles.FRESH, WatermarkStyles.CHECKIN,
                WatermarkStyles.ENGINEERING, WatermarkStyles.BOLD, WatermarkStyles.POLAROID, 6101, 6127, 6129};
        for (int f = 0; f < Fonts.count(); f++) {
            boolean ok = true;
            String detail = "";
            for (int style : styles) {
                WatermarkConfig c = new WatermarkConfig();
                c.font = f;
                c.style = style;
                c.address = addr;
                c.customText = custom;
                c.startTime = t1;
                RectF b = WatermarkRenderer.measure(c, time, 4000, 3000, t1);
                if (b.isEmpty() || b.left < -0.5f || b.top < -0.5f
                        || b.right > 4000.5f || b.bottom > 3000.5f) {
                    ok = false;
                    detail += style + ":bounds;";
                }
                Canvas cv = new Canvas();
                WatermarkRenderer.draw(cv, 4000, 3000, c, time, t1);
                String joined = joinTexts(cv);
                if (cv.drawTextCalls == 0 || !joined.contains(time.contains("15:33") ? "15:33" : time)) {
                    ok = false;
                    detail += style + ":text;";
                }
                if (c.font != f || c.address != addr || !custom.equals(c.customText)) {
                    ok = false;
                    detail += style + ":mutated;";
                }
            }
            check("字体[" + Fonts.name(f) + "]全部样式可渲染且不改其他参数", ok,
                    detail.length() == 0 ? "ok" : detail);
        }

        // 字体切换后预览与输出比例仍一致
        WatermarkConfig f1 = new WatermarkConfig();
        f1.style = 6101;
        f1.font = 1;
        f1.address = addr;
        RectF small = WatermarkRenderer.measure(f1, time, 1000, 750, t1);
        RectF large = WatermarkRenderer.measure(f1, time, 4000, 3000, t1);
        check("切换字体后预览与输出比例一致",
                Math.abs(small.width() / 1000f - large.width() / 4000f) < 0.01f
                        && Math.abs(small.height() / 750f - large.height() / 3000f) < 0.01f,
                small.width() + " vs " + large.width());

        // 回归：所有目标样式的时间文字不再出现秒
        boolean noSeconds = true;
        String bad = "";
        for (int i = 0; i < TargetStyles.count(); i++) {
            int id = TargetStyles.idAt(i);
            WatermarkConfig c = new WatermarkConfig();
            c.style = id;
            c.textColor = TargetStyles.defaultAccent(id);
            c.address = addr;
            c.customText = custom;
            Canvas cv = new Canvas();
            WatermarkRenderer.draw(cv, 4000, 3000, c, time, t1);
            String joined = joinTexts(cv);
            if (joined.matches("(?s).*\\d{1,2}:\\d{2}:\\d{2}.*")) {
                noSeconds = false;
                bad += id + ";";
            }
        }
        check("全部样式时间显示不含秒", noSeconds, bad.length() == 0 ? "ok" : bad);
    }

    private static void testBatchTime() {
        WatermarkConfig def = new WatermarkConfig();
        check("默认递增模式为随机范围", def.advanceMode == 1, "mode=" + def.advanceMode);
        check("默认随机范围 4~8 分钟", def.randMin == 4 && def.randMax == 8,
                def.randMin + "~" + def.randMax);
        WatermarkConfig cp = def.copy();
        check("配置拷贝保留随机范围",
                cp.advanceMode == 1 && cp.randMin == 4 && cp.randMax == 8,
                cp.advanceMode + " " + cp.randMin + "~" + cp.randMax);

        Random rnd = new Random(20261222L);
        boolean inRange = true;
        boolean hitMin = false;
        boolean hitMax = false;
        int badValue = -1;
        for (int i = 0; i < 10000; i++) {
            int v = WatermarkConfig.nextStepMinutes(1, 10, 4, 8, rnd);
            if (v < 4 || v > 8) {
                inRange = false;
                badValue = v;
                break;
            }
            if (v == 4) {
                hitMin = true;
            }
            if (v == 8) {
                hitMax = true;
            }
        }
        check("默认随机结果全部落在 4~8 分钟内", inRange, badValue == -1 ? "10000 次全部合法" : "越界=" + badValue);
        check("默认随机可覆盖上下边界", hitMin && hitMax, "hitMin=" + hitMin + " hitMax=" + hitMax);

        int[] ranges = {3, 7, 0, 5, 12, 12};
        for (int i = 0; i < ranges.length; i += 2) {
            int lo = ranges[i];
            int hi = ranges[i + 1];
            boolean ok = true;
            int bad = -1;
            for (int k = 0; k < 5000; k++) {
                int v = WatermarkConfig.nextStepMinutes(1, 10, lo, hi, rnd);
                if (v < lo || v > hi) {
                    ok = false;
                    bad = v;
                    break;
                }
            }
            check("自定义随机区间 [" + lo + "," + hi + "] 不越界", ok,
                    bad == -1 ? "5000 次全部合法" : "越界=" + bad);
        }

        // 区间上下限写反时自动纠正，结果仍落在较小值~较大值之间
        boolean swappedOk = true;
        for (int i = 0; i < 2000; i++) {
            int v = WatermarkConfig.nextStepMinutes(1, 10, 8, 4, rnd);
            if (v < 4 || v > 8) {
                swappedOk = false;
                break;
            }
        }
        check("随机区间写反也能自动纠正", swappedOk, "4~8");
        // 固定步长模式保持原行为
        check("固定步长模式仍按步长递增",
                WatermarkConfig.nextStepMinutes(0, 10, 4, 8, rnd) == 10, "10");
        // 模拟批量生成 500 张的累计时间戳，相邻差值均在区间内
        long t = 1797751988000L;
        long prev = t;
        boolean stepsOk = true;
        for (int i = 0; i < 500; i++) {
            int step = WatermarkConfig.nextStepMinutes(1, 10, 4, 8, rnd);
            t += step * 60000L;
            long diffMin = (t - prev) / 60000L;
            if (diffMin < 4 || diffMin > 8) {
                stepsOk = false;
                break;
            }
            prev = t;
        }
        check("批量 500 张时间戳相邻间隔均在 4~8 分钟内", stepsOk, "ok");
    }

    private static void testConfigStore() {
        android.content.Context.clearAllPrefs();
        android.content.Context ctx = new android.content.Context();
        WatermarkConfig c = new WatermarkConfig();
        c.style = WatermarkStyles.CHECKIN;
        c.font = 2;
        c.timePattern = "yyyy年MM月dd日 HH:mm";
        c.address = "杭州市西湖区文三路 90 号";
        c.customText = "打卡第 12 天\n周末散步";
        c.xRatio = 0.25f;
        c.yRatio = 0.87f;
        c.customX = 0.72f;
        c.customY = 0.18f;
        c.textColor = 0xFFFFD400;
        c.alpha = 180;
        c.sizeRatio = 0.05f;
        c.stroke = false;
        c.shadow = false;
        c.strokeColor = 0xFF112233;
        c.strokeWidthRatio = 0.2f;
        c.writeExif = false;
        c.startTime = 1797751980000L;
        c.advanceMode = 0;
        c.stepMinutes = 15;
        c.randMin = 6;
        c.randMax = 9;
        c.latitude = 30.123456789;
        c.longitude = 120.987654321;
        c.gpsJitter = false;
        c.gpsJitterMeters = 123;
        ConfigStore.save(ctx, c, true);

        WatermarkConfig l = new WatermarkConfig();
        boolean useExif = ConfigStore.load(ctx, l);
        check("持久化：样式/字体", l.style == c.style && l.font == c.font,
                "style=" + l.style + " font=" + l.font);
        check("持久化：位置设置",
                Math.abs(l.xRatio - 0.25f) < 1e-6 && Math.abs(l.yRatio - 0.87f) < 1e-6
                        && Math.abs(l.customX - 0.72f) < 1e-6 && Math.abs(l.customY - 0.18f) < 1e-6,
                l.xRatio + "," + l.yRatio + " / " + l.customX + "," + l.customY);
        check("持久化：内容文本",
                l.timePattern.equals(c.timePattern) && l.address.equals(c.address)
                        && l.customText.equals(c.customText),
                l.timePattern + " | " + l.address + " | " + l.customText);
        check("持久化：外观参数",
                l.textColor == c.textColor && l.alpha == c.alpha
                        && Math.abs(l.sizeRatio - c.sizeRatio) < 1e-6
                        && l.stroke == c.stroke && l.shadow == c.shadow
                        && l.strokeColor == c.strokeColor
                        && Math.abs(l.strokeWidthRatio - c.strokeWidthRatio) < 1e-6,
                "color=" + Integer.toHexString(l.textColor) + " alpha=" + l.alpha);
        check("持久化：批量递增与 EXIF",
                l.advanceMode == 0 && l.stepMinutes == 15 && l.randMin == 6 && l.randMax == 9
                        && l.writeExif == false && useExif == true && l.startTime == c.startTime,
                l.advanceMode + " " + l.stepMinutes + " " + l.randMin + "-" + l.randMax
                        + " useExif=" + useExif);
        check("持久化：GPS 坐标与偏移",
                Math.abs(l.latitude - c.latitude) < 1e-9
                        && Math.abs(l.longitude - c.longitude) < 1e-9
                        && l.gpsJitter == false && l.gpsJitterMeters == 123,
                l.latitude + "," + l.longitude + " jitter=" + l.gpsJitterMeters);

        // 重置后回到默认值
        ConfigStore.reset(ctx);
        WatermarkConfig d = new WatermarkConfig();
        boolean useExif2 = ConfigStore.load(ctx, d);
        WatermarkConfig def = new WatermarkConfig();
        check("重置后恢复默认配置",
                d.style == def.style && d.font == def.font
                        && d.address.equals(def.address) && d.customText.equals(def.customText)
                        && d.advanceMode == def.advanceMode && d.randMin == 4 && d.randMax == 8
                        && d.alpha == def.alpha && Math.abs(d.xRatio - def.xRatio) < 1e-6
                        && useExif2 == false,
                "style=" + d.style + " font=" + d.font + " rand=" + d.randMin + "-" + d.randMax);

        // 损坏/非法字段独立容错：坏字段回落默认，其他合法字段仍能恢复
        android.content.SharedPreferences sp = ctx.getSharedPreferences(ConfigStore.PREFS_NAME,
                android.content.Context.MODE_PRIVATE);
        sp.edit()
                .putString("style", "bad")
                .putInt("font", 999)
                .putFloat("size_ratio", -1f)
                .putFloat("x_ratio", 9f)
                .putInt("alpha", 999)
                .putInt("rand_min", 50)
                .putInt("rand_max", 2)
                .putString("address", "杭州市西湖区文三路")
                .putString("custom_text", "损坏测试")
                .putInt("advance_mode", 7)
                .apply();
        WatermarkConfig bad = new WatermarkConfig();
        ConfigStore.load(ctx, bad);
        check("损坏字段回落且范围收敛",
                bad.style == def.style && bad.font == def.font
                        && Math.abs(bad.sizeRatio - 0.015f) < 1e-6
                        && bad.xRatio == 1f && bad.alpha == 255
                        && bad.randMin == 2 && bad.randMax == 50
                        && bad.advanceMode == 1,
                "style=" + bad.style + " font=" + bad.font + " size=" + bad.sizeRatio
                        + " x=" + bad.xRatio + " alpha=" + bad.alpha + " rand=" + bad.randMin + "-" + bad.randMax);
        check("损坏字段不影响其他合法配置",
                bad.address.equals("杭州市西湖区文三路") && bad.customText.equals("损坏测试"),
                bad.address + " | " + bad.customText);

        // 旧版本/缺失字段：只存了少量旧 key 时，其余按默认值补齐
        ConfigStore.reset(ctx);
        sp.edit()
                .putInt("style", WatermarkStyles.BUSINESS)
                .putString("address", "旧版地址")
                .putString("custom_text", "旧版自定义")
                .putInt("text_color", 0xFFFF6B4A)
                .apply();
        WatermarkConfig old = new WatermarkConfig();
        ConfigStore.load(ctx, old);
        check("旧版本数据向后兼容",
                old.style == WatermarkStyles.BUSINESS && old.address.equals("旧版地址")
                        && old.customText.equals("旧版自定义") && old.textColor == 0xFFFF6B4A
                        && old.font == def.font && old.advanceMode == def.advanceMode
                        && old.randMin == 4 && old.randMax == 8,
                "style=" + old.style + " font=" + old.font + " rand=" + old.randMin + "-" + old.randMax);
        ConfigStore.reset(ctx);
    }

    private static String joinTexts(Canvas c) {
        StringBuilder sb = new StringBuilder();
        for (String t : c.texts) {
            sb.append(t).append('|');
        }
        return sb.toString();
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            pass++;
            System.out.println("  PASS  " + name + "   [" + detail + "]");
        } else {
            fail++;
            System.out.println("  FAIL  " + name + "   [" + detail + "]");
        }
    }
}
