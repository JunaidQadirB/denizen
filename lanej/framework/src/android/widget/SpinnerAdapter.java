package android.widget;

import android.view.View;
import android.view.ViewGroup;

/** An Adapter whose items also have a drop-down view. */
public interface SpinnerAdapter extends Adapter {
    View getDropDownView(int position, View convertView, ViewGroup parent);
}
