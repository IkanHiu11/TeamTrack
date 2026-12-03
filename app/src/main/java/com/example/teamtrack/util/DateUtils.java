package com.example.teamtrack.util;

import com.google.firebase.Timestamp;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Reusable date formatting and deadline calculation helpers.
 */
public final class DateUtils {

    private DateUtils() {
    }

    public static String formatDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "No deadline";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
        return sdf.format(timestamp.toDate());
    }

    public static String formatFullDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "Not set";
        }
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault());
        return sdf.format(timestamp.toDate());
    }

    public static boolean isOverdue(Timestamp deadline, String status) {
        if (deadline == null || Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
            return false;
        }
        Date todayStart = startOfDay(new Date());
        Date dueDayStart = startOfDay(deadline.toDate());
        return dueDayStart.before(todayStart);
    }

    public static String formatDeadlineStatus(Timestamp deadline, String status) {
        if (deadline == null) {
            return "No deadline";
        }
        if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status)) {
            return formatDate(deadline);
        }
        Date todayStart = startOfDay(new Date());
        Date dueDayStart = startOfDay(deadline.toDate());
        long diffDays = TimeUnit.MILLISECONDS.toDays(dueDayStart.getTime() - todayStart.getTime());

        if (diffDays < 0) {
            return formatDate(deadline) + " (" + Math.abs(diffDays) + "d overdue)";
        } else if (diffDays == 0) {
            return formatDate(deadline) + " (Due today)";
        } else if (diffDays == 1) {
            return formatDate(deadline) + " (Tomorrow)";
        }
        return formatDate(deadline);
    }

    public static Timestamp createEndOfDayTimestamp(int year, int monthZeroBased, int dayOfMonth) {
        Calendar cal = Calendar.getInstance();
        cal.set(year, monthZeroBased, dayOfMonth, 23, 59, 59);
        cal.set(Calendar.MILLISECOND, 0);
        return new Timestamp(cal.getTime());
    }

    public static Timestamp defaultDeadlineTimestamp() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, 7);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 0);
        return new Timestamp(cal.getTime());
    }

    private static Date startOfDay(Date date) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(date);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }
}
