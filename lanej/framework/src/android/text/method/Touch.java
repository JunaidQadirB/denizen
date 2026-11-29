package android.text.method;

import android.text.Spannable;
import android.view.MotionEvent;
import android.widget.TextView;

/** Touch scrolling of text. */
public class Touch {
    private Touch() {}

    public static boolean onTouchEvent(TextView widget, Spannable buffer, MotionEvent event) { return false; }
    public static void scrollTo(TextView widget, android.text.Layout layout, int x, int y) {}
}
