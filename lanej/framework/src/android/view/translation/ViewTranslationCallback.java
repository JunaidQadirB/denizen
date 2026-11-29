package android.view.translation;

import android.view.View;

/** Shows, hides and clears a view's on-device translation. */
public interface ViewTranslationCallback {
    boolean onShowTranslation(View view);
    boolean onHideTranslation(View view);
    boolean onClearTranslation(View view);
}
