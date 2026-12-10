package local.treadftms;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pulls speed (km/h) and grade (%) out of iFit FitPro log lines. */
final class Log2 {
    private static final Pattern KPH = Pattern.compile("(?:Changed (?:Actual )?KPH(?: to)?|Kph changed(?: to)?):? *(-?\\d+(?:[.,]\\d+)?)");
    private static final Pattern GRADE = Pattern.compile("(?:Changed (?:Actual )?(?:Grade|INCLINE|Incline)(?: to)?|Grade changed(?: to)?):? *(-?\\d+(?:[.,]\\d+)?)");
    double kph = 0, grade = 0;
    void line(String s) {
        Matcher m = KPH.matcher(s);
        if (m.find()) kph = num(m.group(1));
        m = GRADE.matcher(s);
        if (m.find()) grade = num(m.group(1));
    }
    private static double num(String s) { return Double.parseDouble(s.replace(',', '.')); }
}
