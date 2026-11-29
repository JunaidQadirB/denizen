package android.text.style;

import android.text.TextPaint;
import android.view.View;

/** A clickable range (a link); LinkMovementMethod delivers clicks. */
public abstract class ClickableSpan extends CharacterStyle implements UpdateAppearance {
    public abstract void onClick(View widget);

    @Override
    public void updateDrawState(TextPaint ds) {
        ds.setColor(ds.linkColor);
        ds.setUnderlineText(true);
    }
}
