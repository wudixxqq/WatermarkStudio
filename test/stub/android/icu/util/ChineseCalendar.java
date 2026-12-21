package android.icu.util;

import java.util.Date;

/** JVM 冒烟测试用的极简农历桩件，固定返回九月十五 */
public class ChineseCalendar {
    public void setTime(Date date) {
    }

    public int get(int field) {
        if (field == 2) {
            return 8;
        }
        if (field == 5) {
            return 15;
        }
        return 0;
    }
}
