package android.widget;

import android.content.Context;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Displays text: android:text, textSize, textColor, textStyle. Lines break at
 * '\n' and wrap at spaces to the width the parent allows. No spans, ellipsis
 * or editing yet.
 */
public class TextView extends View {
    private static final float DEFAULT_TEXT_SIZE_SP = 14f;

    private CharSequence mText = "";
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<String> mLines = new ArrayList<>();

    public TextView(Context context) {
        super(context);
        mPaint.setTextSize(DEFAULT_TEXT_SIZE_SP * context.getResources().getDisplayMetrics().scaledDensity);
        mPaint.setColor(Color.BLACK);
    }

    public TextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        Resources res = context.getResources();
        mPaint.setTextSize(DEFAULT_TEXT_SIZE_SP * res.getDisplayMetrics().scaledDensity);
        mPaint.setColor(Color.BLACK);
        if (attrs instanceof XmlResourceParser) {
            XmlResourceParser xml = (XmlResourceParser) attrs;
            TypedValue v = new TypedValue();
            if (res.resolveAttribute(xml, Attrs.TEXT, v) && v.string != null) {
                mText = v.string;
            }
            if (res.resolveAttribute(xml, Attrs.TEXT_SIZE, v) && v.type == TypedValue.TYPE_DIMENSION) {
                mPaint.setTextSize(TypedValue.complexToDimension(v.data, res.getDisplayMetrics()));
            }
            if (res.resolveAttribute(xml, Attrs.TEXT_COLOR, v) && isColor(v.type)) {
                mPaint.setColor(v.data);
            }
            if (res.resolveAttribute(xml, Attrs.TEXT_STYLE, v)
                    && v.type >= TypedValue.TYPE_FIRST_INT && v.type <= TypedValue.TYPE_LAST_INT) {
                mPaint.setTypeface(Typeface.defaultFromStyle(v.data));
            }
        }
    }

    public TextView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs);
    }

    public CharSequence getText() { return mText; }

    public final void setText(CharSequence text) {
        mText = text == null ? "" : text;
        requestLayout();
        invalidate();
    }

    public final void setText(int resid) {
        setText(getContext().getResources().getText(resid));
    }

    /** Size in sp, as Android's single-argument setTextSize. */
    public void setTextSize(float size) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
    }

    public void setTextSize(int unit, float size) {
        mPaint.setTextSize(TypedValue.applyDimension(unit, size,
                getContext().getResources().getDisplayMetrics()));
        requestLayout();
        invalidate();
    }

    public float getTextSize() { return mPaint.getTextSize(); }

    public void setTextColor(int color) {
        mPaint.setColor(color);
        invalidate();
    }

    public final int getCurrentTextColor() { return mPaint.getColor(); }

    public void setTypeface(Typeface tf) {
        mPaint.setTypeface(tf);
        requestLayout();
        invalidate();
    }

    public Paint getPaint() { return mPaint; }

    private void breakLines(int maxWidth) {
        mLines.clear();
        for (String paragraph : mText.toString().split("\n", -1)) {
            if (maxWidth <= 0 || mPaint.measureText(paragraph) <= maxWidth) {
                mLines.add(paragraph);
                continue;
            }
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ", -1)) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && mPaint.measureText(candidate) > maxWidth) {
                    mLines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(candidate);
                }
            }
            mLines.add(line.toString());
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int hPad = mPaddingLeft + mPaddingRight;
        int vPad = mPaddingTop + mPaddingBottom;
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int maxTextWidth = widthMode == MeasureSpec.UNSPECIFIED
                ? 0 : Math.max(1, MeasureSpec.getSize(widthMeasureSpec) - hPad);
        breakLines(maxTextWidth);
        float textWidth = 0;
        for (String line : mLines) {
            textWidth = Math.max(textWidth, mPaint.measureText(line));
        }
        float lineHeight = mPaint.getFontMetrics(null);
        int desiredWidth = (int) Math.ceil(textWidth) + hPad;
        int desiredHeight = (int) Math.ceil(lineHeight * mLines.size()) + vPad;
        setMeasuredDimension(
                resolveSize(Math.max(desiredWidth, getSuggestedMinimumWidth()), widthMeasureSpec),
                resolveSize(Math.max(desiredHeight, getSuggestedMinimumHeight()), heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        Paint.FontMetrics fm = mPaint.getFontMetrics();
        float lineHeight = fm.descent - fm.ascent + fm.leading;
        float baseline = mPaddingTop - fm.ascent;
        for (String line : mLines) {
            canvas.drawText(line, mPaddingLeft, baseline, mPaint);
            baseline += lineHeight;
        }
    }
}
