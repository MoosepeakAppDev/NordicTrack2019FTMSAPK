package local.treadftms;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.widget.TextView;

public class Main extends Activity {
    private final Handler handler = new Handler();
    private TextView view;
    private final Runnable refresh = new Runnable() {
        public void run() {
            view.setText("Treadmill FTMS (read only)\n\n" + Ftms.state + "\n\n" + Ftms.reading);
            handler.postDelayed(this, 1000);
        }
    };
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new TextView(this);
        view.setTextSize(28);
        view.setPadding(60, 60, 60, 60);
        setContentView(view);
        startService(new Intent(this, Ftms.class));
    }
    @Override protected void onResume() { super.onResume(); handler.post(refresh); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(refresh); }
}
