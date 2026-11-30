package android.app;

import android.content.Intent;
import android.os.Bundle;

/** A reply field on a notification action. Kept; notifications don't take replies here. */
public final class RemoteInput {
    public static final String RESULTS_CLIP_LABEL = "android.remoteinput.results";
    public static final int SOURCE_FREE_FORM_INPUT = 0;
    public static final int SOURCE_CHOICE = 1;
    public static final int EDIT_CHOICES_BEFORE_SENDING_AUTO = 0;
    public static final int EDIT_CHOICES_BEFORE_SENDING_DISABLED = 1;
    public static final int EDIT_CHOICES_BEFORE_SENDING_ENABLED = 2;

    private final String mResultKey;
    private final CharSequence mLabel;
    private final CharSequence[] mChoices;
    private final boolean mAllowFreeFormInput;
    private final Bundle mExtras;

    private RemoteInput(String resultKey, CharSequence label, CharSequence[] choices, boolean allowFreeForm,
            Bundle extras) {
        mResultKey = resultKey;
        mLabel = label;
        mChoices = choices;
        mAllowFreeFormInput = allowFreeForm;
        mExtras = extras;
    }

    public String getResultKey() { return mResultKey; }
    public CharSequence getLabel() { return mLabel; }
    public CharSequence[] getChoices() { return mChoices; }
    public boolean getAllowFreeFormInput() { return mAllowFreeFormInput; }
    public int getEditChoicesBeforeSending() { return EDIT_CHOICES_BEFORE_SENDING_AUTO; }
    public Bundle getExtras() { return mExtras; }

    public static Bundle getResultsFromIntent(Intent intent) { return null; }
    public static void addResultsToIntent(RemoteInput[] remoteInputs, Intent intent, Bundle results) {}
    public static int getResultsSource(Intent intent) { return SOURCE_FREE_FORM_INPUT; }
    public static void setResultsSource(Intent intent, int source) {}

    /** Builds a RemoteInput. */
    public static final class Builder {
        private final String mResultKey;
        private CharSequence mLabel;
        private CharSequence[] mChoices;
        private boolean mAllowFreeFormInput = true;
        private final Bundle mExtras = new Bundle();

        public Builder(String resultKey) {
            if (resultKey == null) throw new IllegalArgumentException("Result key can't be null");
            mResultKey = resultKey;
        }

        public Builder setLabel(CharSequence label) { mLabel = label; return this; }
        public Builder setChoices(CharSequence[] choices) { mChoices = choices; return this; }
        public Builder setAllowDataType(String mimeType, boolean doAllow) { return this; }
        public Builder setAllowFreeFormInput(boolean allow) { mAllowFreeFormInput = allow; return this; }
        public Builder setEditChoicesBeforeSending(int mode) { return this; }
        public Builder addExtras(Bundle extras) { if (extras != null) mExtras.putAll(extras); return this; }
        public Bundle getExtras() { return mExtras; }

        public RemoteInput build() {
            return new RemoteInput(mResultKey, mLabel, mChoices, mAllowFreeFormInput, mExtras);
        }
    }
}
