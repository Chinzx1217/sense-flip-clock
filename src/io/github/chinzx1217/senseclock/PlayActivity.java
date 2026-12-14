package io.github.chinzx1217.senseclock;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import org.json.JSONObject;

/** The weather's picture on the widget was tapped: the animation plays over the home screen. This screen
 *  shows nothing and closes at once (a widget may start a screen, but not a window over other apps). */
public class PlayActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        JSONObject n = W.now(this);
        ClockWidget.heal(this);   // (the widget was tapped: the right time, and the weather asked for when it is old)
        if (!W.hasPlace(this) || n == null || !Overlay.allowed(this)) {
            // (no city yet, or not allowed over other apps yet: the app says what to do)
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else {
            W.save(W.p(this).edit().putLong("played", System.currentTimeMillis() / 60000));
            Overlay.play(this, n.optString("kind", "clouds"), null);
        }
        finish();
        overridePendingTransition(0, 0);
    }
}
