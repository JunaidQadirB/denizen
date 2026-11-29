package android.transition;

import android.view.View;
import java.util.HashMap;
import java.util.Map;

/** The property values a transition captured from one view. */
public class TransitionValues {
    public View view;
    public final Map<String, Object> values = new HashMap<>();

    public TransitionValues() {}

    public TransitionValues(View view) { this.view = view; }
}
