package android.service.quicksettings;

import android.graphics.drawable.Icon;

/** A Quick Settings tile's state. */
public final class Tile {
    public static final int STATE_UNAVAILABLE = 0;
    public static final int STATE_INACTIVE = 1;
    public static final int STATE_ACTIVE = 2;

    private int mState = STATE_UNAVAILABLE;
    private CharSequence mLabel;
    private CharSequence mSubtitle;
    private CharSequence mContentDescription;
    private Icon mIcon;

    Tile() {}

    public int getState() { return mState; }
    public void setState(int state) { mState = state; }
    public CharSequence getLabel() { return mLabel; }
    public void setLabel(CharSequence label) { mLabel = label; }
    public CharSequence getSubtitle() { return mSubtitle; }
    public void setSubtitle(CharSequence subtitle) { mSubtitle = subtitle; }
    public CharSequence getContentDescription() { return mContentDescription; }
    public void setContentDescription(CharSequence contentDescription) { mContentDescription = contentDescription; }
    public Icon getIcon() { return mIcon; }
    public void setIcon(Icon icon) { mIcon = icon; }
    public void updateTile() {}
}
