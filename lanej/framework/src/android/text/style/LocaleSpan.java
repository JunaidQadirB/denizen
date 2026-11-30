package android.text.style;

import android.os.LocaleList;
import android.text.TextPaint;
import java.util.Locale;

/** Marks the language of a range (for shaping and line breaking). */
public class LocaleSpan extends MetricAffectingSpan {
    private final LocaleList mLocales;

    public LocaleSpan(Locale locale) { mLocales = new LocaleList(locale); }
    public LocaleSpan(LocaleList locales) { mLocales = locales; }

    public Locale getLocale() { return mLocales.size() > 0 ? mLocales.get(0) : null; }
    public LocaleList getLocales() { return mLocales; }
    @Override public void updateDrawState(TextPaint ds) { ds.setTextLocales(mLocales); }
    @Override public void updateMeasureState(TextPaint ds) { updateDrawState(ds); }
}
