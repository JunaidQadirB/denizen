package android.preference;

import android.content.Context;
import android.content.Intent;
import android.content.res.Attrs;
import android.content.res.TypedArray;
import android.net.Uri;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;

/**
 * A ringtone choice, persisted as a URI string. There is no ringtone picker
 * here, so a click does nothing; the persisted value, the ringtone type and
 * the default/silent flags work as on Android.
 */
@Deprecated
public class RingtonePreference extends Preference implements PreferenceManager.OnActivityResultListener {
    private static final int TYPE_RINGTONE = 1;  // RingtoneManager.TYPE_RINGTONE
    private static final int[] ATTRS = View.sorted(Attrs.ringtoneType, Attrs.showDefault, Attrs.showSilent);

    private int mRingtoneType;
    private boolean mShowDefault;
    private boolean mShowSilent;

    public RingtonePreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        mRingtoneType = a.getIntAttr(Attrs.ringtoneType, TYPE_RINGTONE);
        mShowDefault = a.getBooleanAttr(Attrs.showDefault, true);
        mShowSilent = a.getBooleanAttr(Attrs.showSilent, true);
        a.recycle();
    }

    public RingtonePreference(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public RingtonePreference(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.ringtonePreferenceStyle);
    }

    public RingtonePreference(Context context) {
        this(context, null);
    }

    public int getRingtoneType() { return mRingtoneType; }
    public void setRingtoneType(int type) { mRingtoneType = type; }
    public boolean getShowDefault() { return mShowDefault; }
    public void setShowDefault(boolean showDefault) { mShowDefault = showDefault; }
    public boolean getShowSilent() { return mShowSilent; }
    public void setShowSilent(boolean showSilent) { mShowSilent = showSilent; }

    /** No picker to start: the click is a no-op. */
    @Override
    protected void onClick() {}

    /** Called with the picker's intent before it starts; there is no picker here, so never. */
    protected void onPrepareRingtonePickerIntent(Intent ringtonePickerIntent) {}

    protected void onSaveRingtone(Uri ringtoneUri) {
        persistString(ringtoneUri != null ? ringtoneUri.toString() : "");
    }

    protected Uri onRestoreRingtone() {
        String uriString = getPersistedString(null);
        return !TextUtils.isEmpty(uriString) ? Uri.parse(uriString) : null;
    }

    @Override
    protected Object onGetDefaultValue(TypedArray a, int index) {
        return a.getString(index);
    }

    @Override
    protected void onSetInitialValue(boolean restorePersistedValue, Object defaultValueObj) {
        String defaultValue = (String) defaultValueObj;
        // The default value is only persisted; nothing is shown for it.
        if (restorePersistedValue) return;
        if (!TextUtils.isEmpty(defaultValue)) onSaveRingtone(Uri.parse(defaultValue));
    }

    @Override
    protected void onAttachedToHierarchy(PreferenceManager preferenceManager) {
        super.onAttachedToHierarchy(preferenceManager);
        preferenceManager.registerOnActivityResultListener(this);
    }

    @Override
    public boolean onActivityResult(int requestCode, int resultCode, Intent data) {
        return false;
    }
}
