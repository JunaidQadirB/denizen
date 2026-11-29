package work.aom.hello;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        TextView status = findViewById(R.id.status);
        status.setText("Running on ART, drawn by Core Text on macOS");
    }
}
