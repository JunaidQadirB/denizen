package work.denizen.hello;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/** The Intent's target: shows the extra; its Back button (or the Back key) finishes it. */
public class SecondActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.second);
        String who = getIntent().getStringExtra("name");
        TextView message = findViewById(R.id.message);
        message.setText("Intent extra: " + (who == null || who.isEmpty() ? "(none)" : who));
        findViewById(R.id.back).setOnClickListener(v -> {
            Log.i("J3", "back button clicked");
            finish();
        });
    }
}
