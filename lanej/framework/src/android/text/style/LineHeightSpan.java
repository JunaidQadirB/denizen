package android.text.style;

import android.graphics.Paint;
import android.text.TextPaint;

/** A paragraph span that changes its lines' height. */
public interface LineHeightSpan extends ParagraphStyle, WrapTogetherSpan {
    void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm);

    /** chooseHeight with the paint, for density-aware heights. */
    interface WithDensity extends LineHeightSpan {
        void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight,
                Paint.FontMetricsInt fm, TextPaint paint);
    }

    /** Lines of a fixed height, the extra space above the text. */
    class Standard implements LineHeightSpan {
        private final int mHeight;

        public Standard(int height) {
            if (height <= 0) throw new IllegalArgumentException("Height:" + height + "must be positive");
            mHeight = height;
        }

        public int getHeight() { return mHeight; }

        @Override
        public void chooseHeight(CharSequence text, int start, int end, int spanstartv, int lineHeight,
                Paint.FontMetricsInt fm) {
            int originHeight = fm.descent - fm.ascent;
            if (originHeight <= 0) return;
            float ratio = mHeight * 1.0f / originHeight;
            fm.descent = Math.round(fm.descent * ratio);
            fm.ascent = fm.descent - mHeight;
        }
    }
}
