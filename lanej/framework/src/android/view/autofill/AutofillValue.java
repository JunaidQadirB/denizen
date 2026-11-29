package android.view.autofill;

/** A value autofill puts into a view: text, a toggle, a list index or a date. */
public final class AutofillValue {
    private static final int TEXT = 1;
    private static final int TOGGLE = 2;
    private static final int LIST = 3;
    private static final int DATE = 4;

    private final int mType;
    private final Object mValue;

    private AutofillValue(int type, Object value) {
        mType = type;
        mValue = value;
    }

    public static AutofillValue forText(CharSequence value) { return value == null ? null : new AutofillValue(TEXT, value); }
    public static AutofillValue forToggle(boolean value) { return new AutofillValue(TOGGLE, value); }
    public static AutofillValue forList(int value) { return new AutofillValue(LIST, value); }
    public static AutofillValue forDate(long value) { return new AutofillValue(DATE, value); }

    public boolean isText() { return mType == TEXT; }
    public boolean isToggle() { return mType == TOGGLE; }
    public boolean isList() { return mType == LIST; }
    public boolean isDate() { return mType == DATE; }

    public CharSequence getTextValue() {
        if (!isText()) throw new IllegalStateException("value is not text: " + this);
        return (CharSequence) mValue;
    }

    public boolean getToggleValue() {
        if (!isToggle()) throw new IllegalStateException("value is not a toggle: " + this);
        return (Boolean) mValue;
    }

    public int getListValue() {
        if (!isList()) throw new IllegalStateException("value is not a list index: " + this);
        return (Integer) mValue;
    }

    public long getDateValue() {
        if (!isDate()) throw new IllegalStateException("value is not a date: " + this);
        return (Long) mValue;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AutofillValue && ((AutofillValue) o).mType == mType
                && java.util.Objects.equals(((AutofillValue) o).mValue.toString(), mValue.toString());
    }

    @Override
    public int hashCode() { return mType * 31 + mValue.toString().hashCode(); }

    @Override
    public String toString() { return "[type=" + mType + ", value=" + mValue + "]"; }
}
