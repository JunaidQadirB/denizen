package android.view.inputmethod;

import android.content.ClipDescription;
import android.net.Uri;

/** Rich content (an image) a keyboard commits. */
public final class InputContentInfo {
    private final Uri mContentUri;
    private final ClipDescription mDescription;
    private final Uri mLinkUri;

    public InputContentInfo(Uri contentUri, ClipDescription description) { this(contentUri, description, null); }

    public InputContentInfo(Uri contentUri, ClipDescription description, Uri linkUri) {
        mContentUri = contentUri;
        mDescription = description;
        mLinkUri = linkUri;
    }

    public Uri getContentUri() { return mContentUri; }
    public ClipDescription getDescription() { return mDescription; }
    public Uri getLinkUri() { return mLinkUri; }
    public void requestPermission() {}
    public void releasePermission() {}
}
