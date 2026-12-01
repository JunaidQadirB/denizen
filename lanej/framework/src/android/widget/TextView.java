package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.ClipboardManager;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextWatcher;
import android.text.InputFilter;
import android.text.TextUtils;
import android.text.method.KeyListener;
import android.text.method.TransformationMethod;
import android.graphics.drawable.Drawable;
import android.view.ActionMode;
import android.text.method.MovementMethod;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Displays text, and edits it when editable (EditText). Attributes follow
 * Android's order: the textAppearance style first, then the view's own
 * attributes; textColor may be a color state list. Lines break at '\n' and
 * wrap at spaces (long words break anywhere). Editing is a caret without a
 * selection: typing, Backspace/Delete, arrows, Home/End, Return (an editor
 * action on single-line fields), and Cmd+V/C/X on the whole field. The caret
 * does not blink, so an idle window uses no CPU. No spans, ellipsis or
 * compound drawables yet.
 */
public class TextView extends View {
    /** Called when an action is performed on the editor (Return on a single-line field). */
    public interface OnEditorActionListener {
        boolean onEditorAction(TextView v, int actionId, KeyEvent event);
    }

    /** How setText stores its argument. */
    public enum BufferType { NORMAL, SPANNABLE, EDITABLE }

    private static final int[] ATTRS = sorted(Attrs.textAppearance, Attrs.textSize,
            Attrs.typeface, Attrs.textStyle, Attrs.textColor, Attrs.textColorHint,
            Attrs.textColorLink, Attrs.gravity, Attrs.text, Attrs.hint, Attrs.maxLines,
            Attrs.lines, Attrs.singleLine, Attrs.inputType, Attrs.imeOptions, Attrs.textAllCaps,
            Attrs.fontFamily, Attrs.maxLength, Attrs.editable, Attrs.cursorVisible, Attrs.drawableLeft,
            Attrs.drawableTop, Attrs.drawableRight, Attrs.drawableBottom, Attrs.drawableStart, Attrs.drawableEnd,
            Attrs.drawablePadding, Attrs.ellipsize, Attrs.lineSpacingExtra, Attrs.lineSpacingMultiplier, Attrs.minLines,
            Attrs.digits);
    private static final int[] APPEARANCE_ATTRS = sorted(Attrs.textSize, Attrs.typeface,
            Attrs.textStyle, Attrs.textColor, Attrs.textColorHint, Attrs.textColorLink,
            Attrs.textAllCaps, Attrs.fontFamily);
    private static final int[] CURSOR_ATTRS = sorted(Attrs.colorControlActivated, Attrs.colorAccent);

    private CharSequence mText = "";
    private CharSequence mHint;
    private ColorStateList mTextColor = ColorStateList.valueOf(Color.BLACK);
    private ColorStateList mHintTextColor;
    private ColorStateList mLinkTextColor;
    private int mCurTextColor = Color.BLACK;
    private int mCurHintTextColor = 0x80000000;
    private final TextPaint mPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private int mGravity = Gravity.TOP | Gravity.START;
    private boolean mAllCaps;
    private boolean mSingleLine;
    private int mMaxLines = Integer.MAX_VALUE;
    private int mMinLines;
    private int mMaxLength = -1;
    private float mSpacingMult = 1f;
    private float mSpacingAdd;
    private int mInputType = InputType.TYPE_CLASS_TEXT;
    private int mImeOptions;
    private boolean mCursorVisible = true;
    private int mCursorColor;
    private MovementMethod mMovement;
    private OnEditorActionListener mEditorListener;
    private List<TextWatcher> mWatchers;
    private final boolean mEditable;
    private int mCursor;  // caret offset in mText (editable only)
    private int mScrollTextX;  // horizontal shift that keeps the caret visible on one line

    // Layout of the last measure: display text and line [start, end) offsets.
    private String mDisplay = "";
    private final List<int[]> mLines = new ArrayList<>();
    private int mLayoutWidth = -1;

    public TextView(Context context) {
        this(context, null);
    }

    public TextView(Context context, AttributeSet attrs) {
        this(context, attrs, Attrs.textViewStyle);
    }

    public TextView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public TextView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        mEditable = getDefaultEditable();
        Resources res = context.getResources();
        mPaint.setTextSize(14 * res.getDisplayMetrics().scaledDensity);

        TypedArray a = context.obtainStyledAttributes(attrs, ATTRS, defStyleAttr, defStyleRes);
        int appearance = a.getResourceIdAttr(Attrs.textAppearance, 0);
        TextStyle style = new TextStyle();
        if (appearance != 0) {
            TypedArray ap = context.getTheme().obtainStyledAttributes(appearance, APPEARANCE_ATTRS);
            style.read(ap);
            ap.recycle();
        }
        style.read(a);
        style.apply(this);

        mGravity = a.getIntAttr(Attrs.gravity, mGravity);
        mHint = a.getTextAttr(Attrs.hint);
        mSingleLine = a.getBooleanAttr(Attrs.singleLine, false);
        int lines = a.getIntAttr(Attrs.lines, -1);
        if (lines >= 0) {
            mMinLines = lines;
            mMaxLines = lines;
        }
        mMaxLines = a.getIntAttr(Attrs.maxLines, mMaxLines);
        mInputType = a.getIntAttr(Attrs.inputType, mEditable ? InputType.TYPE_CLASS_TEXT : 0);
        if (mEditable && a.hasAttr(Attrs.inputType)
                && (mInputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0
                && (mInputType & InputType.TYPE_MASK_CLASS) != 0 && !a.hasAttr(Attrs.singleLine)) {
            mSingleLine = true;  // Android: a text inputType without multiLine is one line
        }
        mImeOptions = a.getIntAttr(Attrs.imeOptions, 0);
        mMaxLength = a.getIntAttr(Attrs.maxLength, -1);
        mCursorVisible = a.getBooleanAttr(Attrs.cursorVisible, true);
        mDrawablePadding = a.getDimensionPixelSizeAttr(Attrs.drawablePadding, 0);
        setCompoundDrawablesWithIntrinsicBounds(
                a.hasAttr(Attrs.drawableStart) ? a.getDrawableAttr(Attrs.drawableStart) : a.getDrawableAttr(Attrs.drawableLeft),
                a.getDrawableAttr(Attrs.drawableTop),
                a.hasAttr(Attrs.drawableEnd) ? a.getDrawableAttr(Attrs.drawableEnd) : a.getDrawableAttr(Attrs.drawableRight),
                a.getDrawableAttr(Attrs.drawableBottom));
        int ell = a.getIntAttr(Attrs.ellipsize, 0);
        if (ell > 0 && ell <= 4) mEllipsize = TextUtils.TruncateAt.values()[ell - 1];
        mSpacingAdd = a.getDimensionAttr(Attrs.lineSpacingExtra, 0);
        mSpacingMult = a.getFloatAttr(Attrs.lineSpacingMultiplier, 1f);
        mMinLines = a.getIntAttr(Attrs.minLines, mMinLines);
        CharSequence digits = a.getTextAttr(Attrs.digits);
        if (digits != null) {
            // As Android: android:digits limits typing to those characters; inputType stays.
            mKeyListener = android.text.method.DigitsKeyListener.getInstance(digits.toString());
        }
        CharSequence text = a.getTextAttr(Attrs.text);
        a.recycle();

        TypedArray c = context.getTheme().obtainStyledAttributes(CURSOR_ATTRS);
        mCursorColor = c.getColorAttr(Attrs.colorControlActivated, c.getColorAttr(Attrs.colorAccent, 0));
        c.recycle();

        setText(text == null ? "" : text);
    }

    /** Text appearance values gathered from a style and then the view's attributes. */
    private static final class TextStyle {
        float size = -1;
        int typefaceIndex = -1;
        int textStyle = -1;
        String fontFamily;
        ColorStateList color;
        ColorStateList hintColor;
        ColorStateList linkColor;
        Boolean allCaps;

        void read(TypedArray a) {
            if (a.hasAttr(Attrs.textSize)) size = a.getDimensionAttr(Attrs.textSize, size);
            if (a.hasAttr(Attrs.typeface)) typefaceIndex = a.getIntAttr(Attrs.typeface, -1);
            if (a.hasAttr(Attrs.textStyle)) textStyle = a.getIntAttr(Attrs.textStyle, -1);
            if (a.hasAttr(Attrs.fontFamily)) fontFamily = a.getStringAttr(Attrs.fontFamily);
            if (a.hasAttr(Attrs.textColor)) color = a.getColorStateListAttr(Attrs.textColor);
            if (a.hasAttr(Attrs.textColorHint)) hintColor = a.getColorStateListAttr(Attrs.textColorHint);
            if (a.hasAttr(Attrs.textColorLink)) linkColor = a.getColorStateListAttr(Attrs.textColorLink);
            if (a.hasAttr(Attrs.textAllCaps)) allCaps = a.getBooleanAttr(Attrs.textAllCaps, false);
        }

        void apply(TextView tv) {
            if (size >= 0) tv.mPaint.setTextSize(size);
            if (color != null) tv.mTextColor = color;
            if (hintColor != null) tv.mHintTextColor = hintColor;
            if (linkColor != null) tv.mLinkTextColor = linkColor;
            if (allCaps != null) tv.mAllCaps = allCaps;
            Typeface base = fontFamily != null ? Typeface.familyFor(fontFamily)
                    : typefaceIndex == 2 ? Typeface.SERIF
                    : typefaceIndex == 3 ? Typeface.MONOSPACE : Typeface.DEFAULT;
            tv.mPaint.setTypeface(Typeface.create(base, Math.max(0, textStyle)));
            tv.updateTextColors();
        }
    }

    /** EditText returns true. */
    protected boolean getDefaultEditable() {
        return false;
    }

    // ---------------------------------------------------------------- text

    public CharSequence getText() { return mText; }

    public Editable getEditableText() {
        return mText instanceof Editable ? (Editable) mText : null;
    }

    public int length() { return mText.length(); }

    public final void setText(CharSequence text) {
        setText(text, BufferType.NORMAL);
    }

    public void setText(CharSequence text, BufferType type) {
        CharSequence value = text == null ? "" : text;
        if (mMaxLength >= 0 && value.length() > mMaxLength) {
            value = value.subSequence(0, mMaxLength);
        }
        CharSequence old = mText;
        sendBeforeTextChanged(0, old.length(), value.length());
        if (mEditable || type == BufferType.EDITABLE) {
            mText = mEditableFactory.newEditable(value);
            applyFilters();
        } else {
            mText = value;
        }
        mCursor = mText.length();
        sendOnTextChanged(0, old.length(), value.length());
        onTextChanged(mText, 0, old.length(), value.length());
        textChanged();
    }

    public final void setText(int resid) {
        setText(getContext().getResources().getText(resid));
    }

    public final void setText(int resid, BufferType type) {
        setText(getContext().getResources().getText(resid), type);
    }

    public final void setText(char[] text, int start, int len) {
        setText(new String(text, start, len));
    }

    public final void append(CharSequence text) {
        if (mText instanceof Editable) {
            replace(mText.length(), mText.length(), text);
        } else {
            setText(mText.toString() + text);
        }
    }

    public final void append(CharSequence text, int start, int end) {
        append(text.subSequence(start, end));
    }

    private void textChanged() {
        mLayoutWidth = -1;
        requestLayout();
        invalidate();
    }

    public CharSequence getHint() { return mHint; }

    public final void setHint(CharSequence hint) {
        mHint = hint;
        if (mText.length() == 0) textChanged();
    }

    public final void setHint(int resid) {
        setHint(getContext().getResources().getText(resid));
    }

    public void addTextChangedListener(TextWatcher watcher) {
        if (mWatchers == null) mWatchers = new ArrayList<>();
        mWatchers.add(watcher);
    }

    public void removeTextChangedListener(TextWatcher watcher) {
        if (mWatchers != null) mWatchers.remove(watcher);
    }

    private void sendBeforeTextChanged(int start, int before, int after) {
        if (mWatchers == null) return;
        for (TextWatcher w : new ArrayList<>(mWatchers)) w.beforeTextChanged(mText, start, before, after);
    }

    private void sendOnTextChanged(int start, int before, int after) {
        if (mWatchers == null) return;
        for (TextWatcher w : new ArrayList<>(mWatchers)) w.onTextChanged(mText, start, before, after);
        if (mText instanceof Editable) {
            for (TextWatcher w : new ArrayList<>(mWatchers)) w.afterTextChanged((Editable) mText);
        }
    }

    /** Replaces [start, end) of the editable text, honouring maxLength, with watcher callbacks. */
    private void replace(int start, int end, CharSequence with) {
        Editable e = (Editable) mText;
        if (mMaxLength >= 0) {
            int room = mMaxLength - (e.length() - (end - start));
            if (room <= 0 && with.length() > 0) return;
            if (with.length() > room) with = with.subSequence(0, room);
        }
        sendBeforeTextChanged(start, end - start, with.length());
        int before = e.length();
        e.replace(start, end, with);
        int inserted = e.length() - before + (end - start);  // what the filters let through
        mCursor = start + inserted;
        sendOnTextChanged(start, end - start, inserted);
        onTextChanged(mText, start, end - start, inserted);
        textChanged();
    }

    // ---------------------------------------------------------------- appearance

    public void setTextSize(float size) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
    }

    public void setTextSize(int unit, float size) {
        mPaint.setTextSize(TypedValue.applyDimension(unit, size,
                getContext().getResources().getDisplayMetrics()));
        textChanged();
    }

    public float getTextSize() { return mPaint.getTextSize(); }

    public void setTextColor(int color) {
        mTextColor = ColorStateList.valueOf(color);
        updateTextColors();
    }

    public void setTextColor(ColorStateList colors) {
        if (colors == null) throw new NullPointerException();
        mTextColor = colors;
        updateTextColors();
    }

    public final ColorStateList getTextColors() { return mTextColor; }
    public final int getCurrentTextColor() { return mCurTextColor; }
    public final ColorStateList getHintTextColors() { return mHintTextColor; }
    public final int getCurrentHintTextColor() { return mCurHintTextColor; }

    /** The text is saved with the view's state; state is not saved across launches here. */
    public void setFreezesText(boolean freezesText) { mFreezesText = freezesText; }
    public boolean getFreezesText() { return mFreezesText; }
    private boolean mFreezesText;

    public final void setHintTextColor(int color) {
        mHintTextColor = ColorStateList.valueOf(color);
        updateTextColors();
    }

    public final void setHintTextColor(ColorStateList colors) {
        mHintTextColor = colors;
        updateTextColors();
    }

    public final void setLinkTextColor(int color) { mLinkTextColor = ColorStateList.valueOf(color); }
    public final ColorStateList getLinkTextColors() { return mLinkTextColor; }

    public void setTextAppearance(int resId) {
        setTextAppearance(getContext(), resId);
    }

    public void setTextAppearance(Context context, int resId) {
        TypedArray ap = context.getTheme().obtainStyledAttributes(resId, APPEARANCE_ATTRS);
        TextStyle style = new TextStyle();
        style.read(ap);
        ap.recycle();
        if (style.size < 0) style.size = mPaint.getTextSize();
        if (style.typefaceIndex < 0 && style.fontFamily == null && style.textStyle < 0) {
            Typeface keep = mPaint.getTypeface();
            style.apply(this);
            mPaint.setTypeface(keep);
        } else {
            style.apply(this);
        }
        textChanged();
    }

    private void updateTextColors() {
        int[] state = getDrawableState();
        int color = mTextColor.getColorForState(state, mTextColor.getDefaultColor());
        int hint = mHintTextColor != null
                ? mHintTextColor.getColorForState(state, mHintTextColor.getDefaultColor())
                : (color & 0x00FFFFFF) | 0x61000000;
        if (color != mCurTextColor || hint != mCurHintTextColor) {
            mCurTextColor = color;
            mCurHintTextColor = hint;
            invalidate();
        }
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (mTextColor != null) updateTextColors();
        int[] state = getDrawableState();
        for (Drawable d : mCompound) if (d != null && d.isStateful() && d.setState(state)) invalidate();
    }

    public void setTypeface(Typeface tf) {
        mPaint.setTypeface(tf);
        textChanged();
    }

    public void setTypeface(Typeface tf, int style) {
        setTypeface(Typeface.create(tf, style));
    }

    public Typeface getTypeface() { return mPaint.getTypeface(); }
    public TextPaint getPaint() { return mPaint; }

    public void setGravity(int gravity) {
        if ((gravity & Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK) == 0) gravity |= Gravity.START;
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == 0) gravity |= Gravity.TOP;
        if (gravity != mGravity) {
            mGravity = gravity;
            invalidate();
        }
    }

    public int getGravity() { return mGravity; }

    public void setAllCaps(boolean allCaps) { mAllCaps = allCaps; textChanged(); }
    public boolean isAllCaps() { return mAllCaps; }

    public void setSingleLine() { setSingleLine(true); }

    public void setSingleLine(boolean singleLine) {
        mSingleLine = singleLine;
        textChanged();
    }

    public void setLines(int lines) { mMinLines = lines; mMaxLines = lines; mMinHeightInLines = true; textChanged(); }
    public void setMaxLines(int maxLines) { mMaxLines = maxLines; textChanged(); }
    public int getMaxLines() { return mMaxLines; }
    public void setMinLines(int minLines) { mMinLines = minLines; mMinHeightInLines = true; textChanged(); }
    public int getMinLines() { return mMinLines; }

    public void setLineSpacing(float add, float mult) {
        mSpacingAdd = add;
        mSpacingMult = mult;
        textChanged();
    }

    public void setHorizontallyScrolling(boolean whether) {}
    public void setTextIsSelectable(boolean selectable) {}
    public void setLinksClickable(boolean whether) {}
    public void setAutoLinkMask(int mask) {}
    public void setHighlightColor(int color) {}
    public void setShadowLayer(float radius, float dx, float dy, int color) {}
    public void setIncludeFontPadding(boolean includepad) {}
    public void setError(CharSequence error) {}
    public CharSequence getError() { return null; }

    public final void setMovementMethod(MovementMethod movement) { mMovement = movement; }
    public final MovementMethod getMovementMethod() { return mMovement; }

    public void setInputType(int type) {
        mInputType = type;
        if (mEditable) {
            mSingleLine = (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0;
        }
        textChanged();
    }

    public int getInputType() { return mInputType; }
    public void setImeOptions(int imeOptions) { mImeOptions = imeOptions; }
    public int getImeOptions() { return mImeOptions; }
    public void setOnEditorActionListener(OnEditorActionListener l) { mEditorListener = l; }

    public void onEditorAction(int actionCode) {
        if (mEditorListener != null && mEditorListener.onEditorAction(this, actionCode, null)) {
            return;
        }
        if (actionCode == EditorInfo.IME_ACTION_NEXT) {
            android.view.ViewRootImpl root = getViewRootImpl();
            if (root != null) root.moveFocus(true);
        }
    }

    public void setCursorVisible(boolean visible) { mCursorVisible = visible; invalidate(); }
    public int getLineHeight() { return Math.round(lineHeight()); }

    public int getLineCount() {
        return Math.max(1, mLines.size());
    }

    // ---------------------------------------------------------------- compound drawables, transformation, filters

    private final Drawable[] mCompound = new Drawable[4];  // left, top, right, bottom
    private int mDrawablePadding;
    private ColorStateList mCompoundTint;
    private TransformationMethod mTransformation;
    private InputFilter[] mFilters = new InputFilter[0];
    private TextUtils.TruncateAt mEllipsize;
    private KeyListener mKeyListener;
    private Editable.Factory mEditableFactory = Editable.Factory.getInstance();
    private ActionMode.Callback mSelectionCallback;
    private int mBatchEdit;

    /** Space a subclass draws at the start, before the text (CompoundButton's button). */
    int extraLeftPadding() { return 0; }

    private int cplBase() { return mPaddingLeft + extraLeftPadding() + (mCompound[0] != null ? mCompound[0].getBounds().width() + mDrawablePadding : 0); }
    /** Space a subclass draws at the end, after the text (CheckedTextView's check mark). */
    int extraRightPadding() { return 0; }

    private int cprBase() { return mPaddingRight + extraRightPadding() + (mCompound[2] != null ? mCompound[2].getBounds().width() + mDrawablePadding : 0); }
    private int cptBase() { return mPaddingTop + (mCompound[1] != null ? mCompound[1].getBounds().height() + mDrawablePadding : 0); }
    private int cpbBase() { return mPaddingBottom + (mCompound[3] != null ? mCompound[3].getBounds().height() + mDrawablePadding : 0); }
    public int getCompoundPaddingLeft() { return cplBase(); }
    public int getCompoundPaddingRight() { return cprBase(); }
    public int getCompoundPaddingTop() { return cptBase(); }
    public int getCompoundPaddingBottom() { return cpbBase(); }
    public int getCompoundPaddingStart() { return getCompoundPaddingLeft(); }
    public int getCompoundPaddingEnd() { return getCompoundPaddingRight(); }
    public int getTotalPaddingLeft() { return getCompoundPaddingLeft(); }
    public int getTotalPaddingRight() { return getCompoundPaddingRight(); }
    public int getTotalPaddingTop() { return getCompoundPaddingTop() + (mLines.isEmpty() ? 0 : textTop()); }
    public int getTotalPaddingBottom() { return getCompoundPaddingBottom(); }
    public int getTotalPaddingStart() { return getCompoundPaddingLeft(); }
    public int getTotalPaddingEnd() { return getCompoundPaddingRight(); }
    public int getCompoundDrawablePadding() { return mDrawablePadding; }
    public void setCompoundDrawablePadding(int pad) { mDrawablePadding = pad; textChanged(); }

    public void setCompoundDrawables(Drawable left, Drawable top, Drawable right, Drawable bottom) {
        Drawable[] d = {left, top, right, bottom};
        for (int i = 0; i < 4; i++) {
            if (mCompound[i] != null) mCompound[i].setCallback(null);
            mCompound[i] = d[i];
            if (d[i] != null) {
                d[i].setCallback(this);
                if (mCompoundTint != null) d[i].setTintList(mCompoundTint);
                if (d[i].isStateful()) d[i].setState(getDrawableState());
            }
        }
        textChanged();
    }

    public void setCompoundDrawablesRelative(Drawable start, Drawable top, Drawable end, Drawable bottom) {
        setCompoundDrawables(start, top, end, bottom);
    }

    public void setCompoundDrawablesWithIntrinsicBounds(Drawable left, Drawable top, Drawable right, Drawable bottom) {
        for (Drawable d : new Drawable[] {left, top, right, bottom}) {
            if (d != null) d.setBounds(0, 0, Math.max(0, d.getIntrinsicWidth()), Math.max(0, d.getIntrinsicHeight()));
        }
        setCompoundDrawables(left, top, right, bottom);
    }

    public void setCompoundDrawablesWithIntrinsicBounds(int left, int top, int right, int bottom) {
        setCompoundDrawablesWithIntrinsicBounds(res(left), res(top), res(right), res(bottom));
    }

    public void setCompoundDrawablesRelativeWithIntrinsicBounds(Drawable start, Drawable top, Drawable end, Drawable bottom) {
        setCompoundDrawablesWithIntrinsicBounds(start, top, end, bottom);
    }

    public void setCompoundDrawablesRelativeWithIntrinsicBounds(int start, int top, int end, int bottom) {
        setCompoundDrawablesWithIntrinsicBounds(start, top, end, bottom);
    }

    private Drawable res(int id) { return id == 0 ? null : getContext().getDrawable(id); }
    public Drawable[] getCompoundDrawables() { return mCompound.clone(); }
    public Drawable[] getCompoundDrawablesRelative() { return mCompound.clone(); }

    public void setCompoundDrawableTintList(ColorStateList tint) {
        mCompoundTint = tint;
        for (Drawable d : mCompound) if (d != null) d.setTintList(tint);
        invalidate();
    }

    public ColorStateList getCompoundDrawableTintList() { return mCompoundTint; }
    public void setCompoundDrawableTintMode(android.graphics.PorterDuff.Mode tintMode) {}
    public android.graphics.PorterDuff.Mode getCompoundDrawableTintMode() { return null; }

    private void drawCompound(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        int vspace = h - mPaddingTop - mPaddingBottom;
        int hspace = w - mPaddingLeft - mPaddingRight;
        for (int i = 0; i < 4; i++) {
            Drawable d = mCompound[i];
            if (d == null) continue;
            android.graphics.Rect b = d.getBounds();
            int dx, dy;
            switch (i) {
                case 0: dx = mPaddingLeft; dy = mPaddingTop + (vspace - b.height()) / 2; break;
                case 1: dx = mPaddingLeft + (hspace - b.width()) / 2; dy = mPaddingTop; break;
                case 2: dx = w - mPaddingRight - b.width(); dy = mPaddingTop + (vspace - b.height()) / 2; break;
                default: dx = mPaddingLeft + (hspace - b.width()) / 2; dy = h - mPaddingBottom - b.height(); break;
            }
            canvas.save();
            canvas.translate(dx - b.left, dy - b.top);
            d.draw(canvas);
            canvas.restore();
        }
    }

    public void setTransformationMethod(TransformationMethod method) { mTransformation = method; textChanged(); }
    public final TransformationMethod getTransformationMethod() { return mTransformation; }

    public void setFilters(InputFilter[] filters) {
        mFilters = filters == null ? new InputFilter[0] : filters.clone();
        applyFilters();
    }

    public InputFilter[] getFilters() { return mFilters; }
    public void setEllipsize(TextUtils.TruncateAt where) { mEllipsize = where; textChanged(); }
    public TextUtils.TruncateAt getEllipsize() { return mEllipsize; }
    public void setKeyListener(KeyListener input) {
        mKeyListener = input;
        if (input != null) mInputType = input.getInputType();
        applyFilters();
    }

    /**
     * The editable text's filters: the app's, then the key listener when it is also an
     * InputFilter (a NumberKeyListener), as Android's, so typed and pasted text both pass it.
     */
    private void applyFilters() {
        if (!(mText instanceof Editable)) return;
        InputFilter[] filters = mFilters;
        if (mKeyListener instanceof InputFilter) {
            filters = java.util.Arrays.copyOf(mFilters, mFilters.length + 1);
            filters[mFilters.length] = (InputFilter) mKeyListener;
        }
        ((Editable) mText).setFilters(filters);
    }
    public final KeyListener getKeyListener() { return mKeyListener; }
    public final void setEditableFactory(Editable.Factory factory) { mEditableFactory = factory; }
    public final void setSpannableFactory(android.text.Spannable.Factory factory) {}
    public void setRawInputType(int type) { mInputType = type; }
    public void setCustomSelectionActionModeCallback(ActionMode.Callback actionModeCallback) { mSelectionCallback = actionModeCallback; }
    public ActionMode.Callback getCustomSelectionActionModeCallback() { return mSelectionCallback; }
    public void setCustomInsertionActionModeCallback(ActionMode.Callback actionModeCallback) {}
    public void beginBatchEdit() { mBatchEdit++; }
    public void endBatchEdit() { if (mBatchEdit > 0) mBatchEdit--; }
    public float getLineSpacingExtra() { return mSpacingAdd; }
    public float getLineSpacingMultiplier() { return mSpacingMult; }
    public boolean getIncludeFontPadding() { return true; }
    public boolean getLinksClickable() { return true; }
    public final void setLinkTextColor(ColorStateList colors) { mLinkTextColor = colors; }
    public int getBreakStrategy() { return android.text.Layout.BREAK_STRATEGY_SIMPLE; }
    public void setBreakStrategy(int breakStrategy) {}
    public int getHyphenationFrequency() { return android.text.Layout.HYPHENATION_FREQUENCY_NONE; }
    public void setHyphenationFrequency(int hyphenationFrequency) {}
    public int getJustificationMode() { return 0; }
    public void setJustificationMode(int justificationMode) {}
    public java.util.Locale getTextLocale() { return mPaint.getTextLocale(); }
    public void setTextLocale(java.util.Locale locale) {}
    public android.os.LocaleList getTextLocales() { return mPaint.getTextLocales(); }
    public void setTextLocales(android.os.LocaleList locales) {}
    public android.text.TextDirectionHeuristic getTextDirectionHeuristic() { return android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR; }
    public int getTextDirection() { return 0; }
    public boolean isHorizontallyScrollable() { return false; }
    public void setFirstBaselineToTopHeight(int firstBaselineToTopHeight) {}
    public void setLastBaselineToBottomHeight(int lastBaselineToBottomHeight) {}
    public int getFirstBaselineToTopHeight() { return getBaseline(); }
    public int getLastBaselineToBottomHeight() { return 0; }
    public void setLineHeight(int lineHeight) {
        float natural = mPaint.getFontMetrics(null);
        if (lineHeight != Math.round(natural)) setLineSpacing(lineHeight - natural, 1f);
    }
    public boolean setFontVariationSettings(String fontVariationSettings) { return false; }
    public void setLetterSpacing(float letterSpacing) {}
    public float getLetterSpacing() { return 0f; }
    public void setTextScaleX(float size) {}
    public float getTextScaleX() { return 1f; }
    public void setElegantTextHeight(boolean elegant) {}
    public void setFontFeatureSettings(String fontFeatureSettings) {}
    public void setAutoSizeTextTypeWithDefaults(int autoSizeTextType) {}
    public void setAutoSizeTextTypeUniformWithConfiguration(int min, int max, int step, int unit) {}
    public void setAutoSizeTextTypeUniformWithPresetSizes(int[] presetSizes, int unit) {}
    public int getAutoSizeTextType() { return 0; }
    public int getAutoSizeStepGranularity() { return -1; }
    public int getAutoSizeMinTextSize() { return -1; }
    public int getAutoSizeMaxTextSize() { return -1; }
    public int[] getAutoSizeTextAvailableSizes() { return new int[0]; }
    public android.text.PrecomputedText.Params getTextMetricsParams() { return new android.text.PrecomputedText.Params(mPaint); }
    public void setTextMetricsParams(android.text.PrecomputedText.Params params) {}
    public android.view.textclassifier.TextClassifier getTextClassifier() { return android.view.textclassifier.TextClassifier.NO_OP; }
    public void setTextClassifier(android.view.textclassifier.TextClassifier textClassifier) {}
    public boolean onDragEvent(android.view.DragEvent event) { return false; }
    public boolean isTextSelectable() { return false; }
    public boolean isSuggestionsEnabled() { return false; }
    public boolean didTouchFocusSelect() { return false; }
    public void setSelectAllOnFocus(boolean selectAllOnFocus) {}
    public void setShowSoftInputOnFocus(boolean show) {}
    public void setHorizontallyScrolling(boolean whether, int unused) {}
    public void setMaxEms(int maxEms) {}
    public void setMinEms(int minEms) {}
    public void setEms(int ems) {}
    public void setMaxWidth(int maxPixels) { mMaxWidthPx = maxPixels; textChanged(); }
    public int getMaxWidth() { return mMaxWidthPx; }
    public void setMinWidth(int minPixels) { setMinimumWidth(minPixels); }
    public int getMinWidth() { return getMinimumWidth(); }
    public void setMaxHeight(int maxPixels) {}
    public void setMinHeight(int minPixels) { mMinHeightInLines = false; setMinimumHeight(minPixels); }

    /** The minimum height in pixels, or -1 while a minimum in lines applies (Android's default). */
    public int getMinHeight() {
        return !mMinHeightInLines || getMinimumHeight() > 0 ? getMinimumHeight() : -1;
    }

    /** Exactly this wide: the minimum and the maximum width. */
    public void setWidth(int pixels) {
        setMinimumWidth(pixels);
        setMaxWidth(pixels);
    }

    /** At least this tall (a maximum height is not applied here). */
    public void setHeight(int pixels) { setMinHeight(pixels); }

    private int mMaxWidthPx = Integer.MAX_VALUE;
    private boolean mMinHeightInLines = true;
    private CharSequence mImeActionLabel;
    private int mImeActionId;
    private android.os.LocaleList mImeHintLocales;

    /** The label and id for the keyboard's action key; there is no soft keyboard to show it on. */
    public void setImeActionLabel(CharSequence label, int actionId) {
        mImeActionLabel = label;
        mImeActionId = actionId;
    }

    public CharSequence getImeActionLabel() { return mImeActionLabel; }
    public int getImeActionId() { return mImeActionId; }
    public void setImeHintLocales(android.os.LocaleList hintLocales) { mImeHintLocales = hintLocales; }
    public android.os.LocaleList getImeHintLocales() { return mImeHintLocales; }

    /** Called after the text changes (subclasses override; AppCompat does). */
    protected void onTextChanged(CharSequence text, int start, int lengthBefore, int lengthAfter) {}

    /** Cut, copy, paste and select-all from a menu (android.R.id.cut/copy/paste/selectAll). */
    public boolean onTextContextMenuItem(int id) {
        switch (id) {
            case 0x01020020: return clipboardCommand(KeyEvent.KEYCODE_A + ('x' - 'a'));
            case 0x01020021: return clipboardCommand(KeyEvent.KEYCODE_A + ('c' - 'a'));
            case 0x01020022: return clipboardCommand(KeyEvent.KEYCODE_A + ('v' - 'a'));
            case 0x0102001f: setCursor(mText.length()); return true;
            default: return false;
        }
    }

    /** The current lines as a Layout (null before the first measure). */
    public final android.text.Layout getLayout() {
        if (mLines.isEmpty() && mLayoutWidth < 0) return null;
        int[][] lines = mLines.toArray(new int[0][]);
        android.text.Layout.Alignment align;
        switch (Gravity.getAbsoluteGravity(mGravity, 0) & Gravity.HORIZONTAL_GRAVITY_MASK) {
            case Gravity.CENTER_HORIZONTAL: align = android.text.Layout.Alignment.ALIGN_CENTER; break;
            case Gravity.RIGHT: align = android.text.Layout.Alignment.ALIGN_OPPOSITE; break;
            default: align = android.text.Layout.Alignment.ALIGN_NORMAL; break;
        }
        return android.text.StaticLayout.ofLines(mDisplay, mPaint, Math.max(0, mLayoutWidth), align, lines,
                mSpacingMult, mSpacingAdd);
    }

    // ---------------------------------------------------------------- selection (a caret)

    public int getSelectionStart() { return mEditable ? mCursor : -1; }
    public int getSelectionEnd() { return mEditable ? mCursor : -1; }

    /** @hide EditText's setSelection. */
    void setCursor(int offset) {
        if (offset < 0 || offset > mText.length()) {
            throw new IndexOutOfBoundsException("setSelection(" + offset + ") out of range "
                    + mText.length());
        }
        mCursor = offset;
        invalidate();
    }

    // ---------------------------------------------------------------- layout

    private boolean isPassword() {
        int cls = mInputType & InputType.TYPE_MASK_CLASS;
        int variation = mInputType & 0xff0;
        return cls == InputType.TYPE_CLASS_TEXT
                && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD || variation == 0xe0
                        || variation == 0x90)
                || (cls == InputType.TYPE_CLASS_NUMBER && variation == 0x10);
    }

    private String displayText(CharSequence source) {
        String s = source.toString();
        if (mTransformation != null && source == mText) {
            return mTransformation.getTransformation(source, this).toString();
        }
        if (mEditable && isPassword() && source == mText) {
            char[] dots = new char[s.length()];
            java.util.Arrays.fill(dots, '•');
            return new String(dots);
        }
        if (mAllCaps) {
            String upper = s.toUpperCase(Locale.getDefault());
            return upper.length() == s.length() ? upper : s;
        }
        return s;
    }

    private float lineHeight() {
        return mPaint.getFontMetrics(null) * mSpacingMult + mSpacingAdd;
    }

    /** Breaks the display text (or the hint) into lines no wider than maxWidth (0: no limit). */
    private void breakLines(int maxWidth) {
        boolean showHint = mText.length() == 0 && mHint != null;
        mDisplay = displayText(showHint ? mHint : mText);
        mLines.clear();
        String s = mDisplay;
        int n = s.length();
        int paraStart = 0;
        while (paraStart <= n) {
            int nl = s.indexOf('\n', paraStart);
            int paraEnd = nl < 0 ? n : nl;
            if (mSingleLine) {
                paraEnd = n;
            }
            if (mSingleLine || maxWidth <= 0 || width(paraStart, paraEnd) <= maxWidth) {
                mLines.add(new int[] {paraStart, paraEnd});
            } else {
                wrap(paraStart, paraEnd, maxWidth);
            }
            if (mSingleLine || nl < 0) break;
            paraStart = nl + 1;
        }
        if (mLines.size() > mMaxLines) {
            mLines.subList(mMaxLines, mLines.size()).clear();
        }
    }

    private void wrap(int start, int end, int maxWidth) {
        int lineStart = start;
        while (lineStart < end) {
            int lastBreak = -1;
            int i = lineStart;
            while (i < end) {
                if (width(lineStart, i + 1) > maxWidth && i > lineStart) break;
                if (mDisplay.charAt(i) == ' ') lastBreak = i;
                i++;
            }
            if (i >= end) {
                mLines.add(new int[] {lineStart, end});
                return;
            }
            if (lastBreak > lineStart) {
                mLines.add(new int[] {lineStart, lastBreak});
                lineStart = lastBreak + 1;
            } else {
                mLines.add(new int[] {lineStart, i});
                lineStart = i;
            }
        }
    }

    private float width(int start, int end) {
        return end <= start ? 0 : mPaint.measureText(mDisplay.substring(start, end));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int hPad = getCompoundPaddingLeft() + getCompoundPaddingRight();
        int vPad = getCompoundPaddingTop() + getCompoundPaddingBottom();
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int maxTextWidth = widthMode == MeasureSpec.UNSPECIFIED ? 0 : Math.max(1, widthSize - hPad);
        breakLines(maxTextWidth);
        float textWidth = 0;
        for (int[] line : mLines) {
            textWidth = Math.max(textWidth, width(line[0], line[1]));
        }
        int desiredWidth = (int) Math.ceil(textWidth) + hPad + (mEditable ? cursorWidth() : 0);
        int width = resolveSize(Math.max(desiredWidth, getSuggestedMinimumWidth()), widthMeasureSpec);
        if (widthMode != MeasureSpec.EXACTLY && width - hPad < maxTextWidth && !mSingleLine) {
            breakLines(Math.max(1, width - hPad));  // the narrower width we settled on
        }
        mLayoutWidth = width - hPad;
        int lineCount = Math.max(mLines.size(), Math.max(1, mMinLines));
        lineCount = Math.min(lineCount, Math.max(1, mMaxLines));
        int desiredHeight = (int) Math.ceil(lineHeight() * lineCount) + vPad;
        setMeasuredDimension(width,
                resolveSize(Math.max(desiredHeight, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        if (w - getCompoundPaddingLeft() - getCompoundPaddingRight() != mLayoutWidth) {
            breakLines(mSingleLine ? 0 : Math.max(1, w - getCompoundPaddingLeft() - getCompoundPaddingRight()));
            mLayoutWidth = w - getCompoundPaddingLeft() - getCompoundPaddingRight();
        }
    }

    @Override
    public int getBaseline() {
        Paint.FontMetrics fm = mPaint.getFontMetrics();
        return getCompoundPaddingTop() + textTop() + Math.round(-fm.ascent);
    }

    private int textTop() {
        int space = getHeight() - getCompoundPaddingTop() - getCompoundPaddingBottom();
        int block = (int) Math.ceil(lineHeight() * Math.max(1, mLines.size()));
        return Gravity.offsetY(mGravity, space, block);
    }

    private int cursorWidth() {
        return Math.max(1, Math.round(2 * getResources().getDisplayMetrics().density));
    }

    // ---------------------------------------------------------------- draw

    @Override
    protected void onDraw(Canvas canvas) {
        if (mLayoutWidth < 0) {
            breakLines(mSingleLine ? 0 : Math.max(1, getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight()));
        }
        drawCompound(canvas);
        boolean showHint = mText.length() == 0 && mHint != null;
        mPaint.setColor(showHint ? mCurHintTextColor : mCurTextColor);
        Paint.FontMetrics fm = mPaint.getFontMetrics();
        float lh = lineHeight();
        int space = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        float baseline = getCompoundPaddingTop() + textTop() - fm.ascent;
        boolean clip = mEditable && mSingleLine;
        if (clip) {
            canvas.save();
            canvas.clipRect(getCompoundPaddingLeft(), 0, getWidth() - getCompoundPaddingRight(), getHeight());
            keepCursorVisible(space);
        }
        for (int[] line : mLines) {
            String text = mDisplay.substring(line[0], line[1]);
            float w = mPaint.measureText(text);
            float x = getCompoundPaddingLeft() + (clip ? -mScrollTextX : Gravity.offsetX(mGravity, space, (int) Math.ceil(w)));
            canvas.drawText(text, x, baseline, mPaint);
            baseline += lh;
        }
        if (mEditable && mCursorVisible && isFocused()) {
            drawCursor(canvas, fm, lh, space, clip);
        }
        if (clip) canvas.restore();
    }

    private void keepCursorVisible(int space) {
        float cx = cursorX();
        if (cx - mScrollTextX > space - cursorWidth()) {
            mScrollTextX = (int) Math.ceil(cx - space + cursorWidth());
        } else if (cx - mScrollTextX < 0) {
            mScrollTextX = (int) Math.floor(cx);
        }
        if (mDisplay.length() == 0 || width(0, mDisplay.length()) <= space) mScrollTextX = 0;
    }

    /** Line index and x of the caret, relative to the text's left edge. */
    private int cursorLine() {
        if (mText.length() == 0) return 0;
        for (int i = 0; i < mLines.size(); i++) {
            int[] l = mLines.get(i);
            boolean last = i == mLines.size() - 1;
            if (mCursor >= l[0] && (mCursor < l[1] || (mCursor == l[1] && (last
                    || mLines.get(i + 1)[0] > l[1])))) {
                return i;
            }
        }
        return Math.max(0, mLines.size() - 1);
    }

    private float cursorX() {
        if (mText.length() == 0 || mLines.isEmpty()) return 0;
        int[] l = mLines.get(cursorLine());
        return width(l[0], Math.min(Math.max(mCursor, l[0]), l[1]));
    }

    private void drawCursor(Canvas canvas, Paint.FontMetrics fm, float lh, int space, boolean clip) {
        int lineIndex = cursorLine();
        float lineLeft = 0;
        if (!clip && !mLines.isEmpty() && mText.length() > 0) {
            int[] l = mLines.get(lineIndex);
            lineLeft = Gravity.offsetX(mGravity, space, (int) Math.ceil(width(l[0], l[1])));
        } else if (!clip) {
            lineLeft = Gravity.offsetX(mGravity, space, 0);
        }
        float x = getCompoundPaddingLeft() + lineLeft + cursorX() - (clip ? mScrollTextX : 0);
        float top = getCompoundPaddingTop() + textTop() + lh * lineIndex;
        Paint p = new Paint();
        p.setColor(mCursorColor != 0 ? mCursorColor : mCurTextColor);
        canvas.drawRect(x, top, x + cursorWidth(), top + (fm.descent - fm.ascent), p);
    }

    // ---------------------------------------------------------------- editing

    @Override
    public boolean onCheckIsTextEditor() { return mEditable; }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean handled = super.onTouchEvent(event);
        if (mEditable && event.getActionMasked() == MotionEvent.ACTION_UP && isEnabled()) {
            if (!isFocused()) requestFocus();
            mCursor = offsetForPosition(event.getX(), event.getY());
            invalidate();
            return true;
        }
        return handled || (mEditable && isEnabled());
    }

    /** The text offset nearest to a point in view coordinates. */
    public int getOffsetForPosition(float x, float y) {
        return offsetForPosition(x, y);
    }

    private int offsetForPosition(float x, float y) {
        if (mText.length() == 0 || mLines.isEmpty()) return 0;
        int line = (int) ((y - getCompoundPaddingTop() - textTop()) / lineHeight());
        line = Math.max(0, Math.min(mLines.size() - 1, line));
        int[] l = mLines.get(line);
        int space = getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        float left = getCompoundPaddingLeft() + (mEditable && mSingleLine ? -mScrollTextX
                : Gravity.offsetX(mGravity, space, (int) Math.ceil(width(l[0], l[1]))));
        float tx = x - left;
        int best = l[0];
        float bestDist = Math.abs(tx);
        for (int i = l[0] + 1; i <= l[1]; i++) {
            float d = Math.abs(width(l[0], i) - tx);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        return Math.min(best, mText.length());
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!mEditable || !isEnabled()) {
            return super.onKeyDown(keyCode, event);
        }
        Editable e = (Editable) mText;
        if (event.isMetaPressed() || event.isCtrlPressed()) {
            return clipboardCommand(keyCode);
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_DEL:
                if (mCursor > 0) replace(mCursor - 1, mCursor, "");
                return true;
            case KeyEvent.KEYCODE_FORWARD_DEL:
                if (mCursor < e.length()) replace(mCursor, mCursor + 1, "");
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (mCursor > 0) { mCursor--; invalidate(); }
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (mCursor < e.length()) { mCursor++; invalidate(); }
                return true;
            case KeyEvent.KEYCODE_MOVE_HOME:
            case KeyEvent.KEYCODE_DPAD_UP:
                if (mSingleLine || keyCode == KeyEvent.KEYCODE_MOVE_HOME) {
                    mCursor = keyCode == KeyEvent.KEYCODE_MOVE_HOME && !mSingleLine
                            ? mLines.isEmpty() ? 0 : mLines.get(cursorLine())[0] : 0;
                    invalidate();
                    return true;
                }
                return moveLine(-1);
            case KeyEvent.KEYCODE_MOVE_END:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (mSingleLine || keyCode == KeyEvent.KEYCODE_MOVE_END) {
                    mCursor = keyCode == KeyEvent.KEYCODE_MOVE_END && !mSingleLine
                            ? mLines.isEmpty() ? e.length() : mLines.get(cursorLine())[1] : e.length();
                    invalidate();
                    return true;
                }
                return moveLine(1);
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (mEditorListener != null
                        && mEditorListener.onEditorAction(this, EditorInfo.IME_NULL, event)) {
                    return true;
                }
                if (mSingleLine) {
                    int action = mImeOptions & EditorInfo.IME_MASK_ACTION;
                    onEditorAction(action == EditorInfo.IME_ACTION_UNSPECIFIED
                            ? EditorInfo.IME_ACTION_DONE : action);
                    return true;
                }
                insert("\n");
                return true;
            case KeyEvent.KEYCODE_TAB:
                return false;  // focus traversal (ViewRootImpl)
            default:
                int c = event.getUnicodeChar();
                if (c >= 0x20 && c != 0x7f) {
                    insert(new String(Character.toChars(c)));
                    return true;
                }
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (mEditable) {
            return keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_ESCAPE
                    && keyCode != KeyEvent.KEYCODE_TAB && keyCode != KeyEvent.KEYCODE_MENU;
        }
        return super.onKeyUp(keyCode, event);
    }

    private boolean moveLine(int delta) {
        int line = cursorLine() + delta;
        if (line < 0 || line >= mLines.size()) return true;
        float x = cursorX();
        int[] l = mLines.get(line);
        int best = l[0];
        for (int i = l[0]; i <= l[1]; i++) {
            if (width(l[0], i) <= x) best = i;
        }
        mCursor = best;
        invalidate();
        return true;
    }

    /** Inserts typed text at the caret, filtered by the input type. */
    private void insert(String s) {
        String accepted = acceptedChars(s);
        if (accepted.isEmpty()) return;
        replace(mCursor, mCursor, accepted);
    }

    private String acceptedChars(String s) {
        if (mKeyListener instanceof InputFilter) return s;  // the key listener filters (applyFilters)
        int cls = mInputType & InputType.TYPE_MASK_CLASS;
        if (cls != InputType.TYPE_CLASS_NUMBER && cls != InputType.TYPE_CLASS_PHONE) return s;
        StringBuilder out = new StringBuilder();
        for (char ch : s.toCharArray()) {
            boolean ok = Character.isDigit(ch);
            if (cls == InputType.TYPE_CLASS_PHONE) {
                ok |= "+*#()-./ N,;".indexOf(ch) >= 0;
            } else {
                ok |= (mInputType & InputType.TYPE_NUMBER_FLAG_DECIMAL) != 0 && (ch == '.' || ch == ',');
                ok |= (mInputType & InputType.TYPE_NUMBER_FLAG_SIGNED) != 0 && ch == '-';
            }
            if (ok) out.append(ch);
        }
        return out.toString();
    }

    /** Cmd+V pastes at the caret; Cmd+C and Cmd+X copy or cut the whole field (no selection yet). */
    private boolean clipboardCommand(int keyCode) {
        ClipboardManager cm = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return false;
        switch (keyCode) {
            case KeyEvent.KEYCODE_A + ('v' - 'a'): {
                CharSequence text = cm.getText();
                if (text != null) insert(mSingleLine ? text.toString().replace('\n', ' ') : text.toString());
                return true;
            }
            case KeyEvent.KEYCODE_A + ('c' - 'a'):
                if (!isPassword()) cm.setText(mText.toString());
                return true;
            case KeyEvent.KEYCODE_A + ('x' - 'a'):
                if (!isPassword()) {
                    cm.setText(mText.toString());
                    replace(0, mText.length(), "");
                }
                return true;
            default:
                return false;
        }
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previous) {
        if (gainFocus && mEditable) {
            mCursor = Math.min(mCursor, mText.length());
        }
        invalidate();
    }
}
