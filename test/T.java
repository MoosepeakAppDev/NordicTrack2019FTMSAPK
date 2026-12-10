package local.treadftms;
public class T { public static void main(String[] a){ Log2 l=new Log2();
 l.line("[12/10/2026 8:40:55 PM] [FitPro] Changed KPH to: 1.6"); check(l.kph==1.6);
 l.line("[x] [FitPro] Changed Grade to: -2.5"); check(l.grade==-2.5 && l.kph==1.6);
 l.line("[x] Changed Actual KPH to: 12,4"); check(l.kph==12.4); l.line("noise"); check(l.kph==12.4); System.out.println("PARSER OK"); }
 static void check(boolean b){ if(!b) throw new AssertionError(); } }
