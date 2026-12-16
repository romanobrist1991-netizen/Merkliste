package ch.merkliste.app;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

/** Rechnet mit Terminen. Dieselben Regeln stehen in index.html unter LOGIK. Wochentage: 0 ist Sonntag. */
final class Dates {
    private Dates() {}

    private static int months(String rep) {
        switch (rep) {
            case "m": return 1;
            case "q": return 3;
            case "h": return 6;
            case "y": return 12;
            default: return 0;
        }
    }

    private static int days(String rep) {
        switch (rep) {
            case "w": return 7;
            case "w2": return 14;
            default: return 1;
        }
    }

    /** Der erste Termin nach "after". */
    static String nextAfter(String startText, String rep, String afterText, List<Integer> chosen) {
        LocalDate start = LocalDate.parse(startText), after = LocalDate.parse(afterText);
        List<Integer> ok = rep.equals("wd") ? Arrays.asList(1, 2, 3, 4, 5) : rep.equals("x") && !chosen.isEmpty() ? chosen : null;
        if (ok != null) {
            LocalDate day = (after.isBefore(start) ? start.minusDays(1) : after).plusDays(1);
            for (int i = 0; i < 7 && !ok.contains(day.getDayOfWeek().getValue() % 7); i++) day = day.plusDays(1);
            return day.toString();
        }
        if (start.isAfter(after)) return start.toString();
        int m = months(rep);
        if (m == 0) {
            long step = days(rep);
            return start.plusDays((ChronoUnit.DAYS.between(start, after) / step + 1) * step).toString();
        }
        long n = Math.max(0, ((after.getYear() - start.getYear()) * 12L + after.getMonthValue() - start.getMonthValue()) / m - 1);
        LocalDate day = start.plusMonths(n * m);
        while (!day.isAfter(after)) day = start.plusMonths(++n * m);
        return day.toString();
    }
}
