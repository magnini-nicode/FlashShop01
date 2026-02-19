package cn.wolfcode.util;

import java.util.Calendar;
import java.util.Date;

public class DateUtil {
    public static boolean isLegalTime(Date startDate, int time){
        Calendar c =Calendar.getInstance();
        c.setTime(startDate);
        c.set(Calendar.HOUR_OF_DAY, time);

        long start = c.getTime().getTime();
        long now = System.currentTimeMillis();
        c.add(Calendar.HOUR_OF_DAY, 2);
        long end = c.getTime().getTime();
        return now >= start && now < end;
    }
}
