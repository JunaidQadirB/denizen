package work.denizen.hello;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/** Exercises lane J3: onClick, OnClickListener, OnTouchListener, EditText, startActivity. */
public class MainActivity extends Activity {
    private static final String TAG = "J3";

    private EditText name;
    private TextView greeting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        SelfTest.run(this);
        crashIfAsked();
        TextView status = findViewById(R.id.status);
        status.setText("Running on ART, drawn by Core Text on macOS");
        name = findViewById(R.id.name);
        greeting = findViewById(R.id.greeting);

        findViewById(R.id.next).setOnClickListener(v -> {
            Log.i(TAG, "next clicked");
            startActivity(new Intent(this, SecondActivity.class)
                    .putExtra("name", name.getText().toString()));
        });

        final View dot = findViewById(R.id.dot);
        final TextView touch = findViewById(R.id.touch);
        findViewById(R.id.pad).setOnTouchListener((v, e) -> {
            int x = Math.round(e.getX());
            int y = Math.round(e.getY());
            dot.setVisibility(View.VISIBLE);
            dot.setTranslationX(x - dot.getWidth() / 2f);
            dot.setTranslationY(y - dot.getHeight() / 2f);
            String what = e.getAction() == MotionEvent.ACTION_DOWN ? "down"
                    : e.getAction() == MotionEvent.ACTION_MOVE ? "move" : "up";
            touch.setText("touch " + what + " at " + x + "," + y);
            if (e.getAction() != MotionEvent.ACTION_MOVE) {
                Log.i(TAG, "touch " + what + " at " + x + "," + y);
            }
            return true;
        });
    }

    /** android:onClick="greet" on the Greet button. */
    public void greet(View v) {
        String who = name.getText().toString().trim();
        String text = getString(R.string.greeting, who.isEmpty() ? "world" : who);
        greeting.setText(text);
        Log.i(TAG, "greet: " + text);
    }

    /** Test hook (-Ddenizen.test.crash=main|thread): an uncaught exception the user must be told about. */
    private void crashIfAsked() {
        String where = System.getProperty("denizen.test.crash");
        if ("main".equals(where)) {
            throw new IllegalStateException("test crash on the main thread");
        } else if ("thread".equals(where)) {
            new Thread(() -> {
                throw new IllegalStateException("test crash on a background thread");
            }, "crasher").start();
        }
    }
}
