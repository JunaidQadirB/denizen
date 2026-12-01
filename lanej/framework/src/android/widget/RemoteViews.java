package android.widget;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;

/**
 * A view tree described for another process (home-screen widgets, custom notifications). There
 * is no widget host on the Mac, so the actions are recorded and never applied.
 */
public class RemoteViews implements Parcelable {
    private final String mPackage;
    private final int mLayoutId;
    private final List<Object[]> mActions = new ArrayList<>();

    public RemoteViews(String packageName, int layoutId) {
        mPackage = packageName;
        mLayoutId = layoutId;
    }

    public String getPackage() { return mPackage; }
    public int getLayoutId() { return mLayoutId; }

    private void record(Object... action) { mActions.add(action); }

    public void setTextViewText(int viewId, CharSequence text) { record("text", viewId, text); }
    public void setProgressBar(int viewId, int max, int progress, boolean indeterminate) {
        record("progress", viewId, max, progress, indeterminate);
    }
    public void setViewVisibility(int viewId, int visibility) { record("visibility", viewId, visibility); }
    public void setImageViewResource(int viewId, int srcId) { record("image", viewId, srcId); }
    public void setImageViewUri(int viewId, Uri uri) { record("imageUri", viewId, uri); }
    public void setInt(int viewId, String methodName, int value) { record("int", viewId, methodName, value); }
    public void setBoolean(int viewId, String methodName, boolean value) { record("boolean", viewId, methodName, value); }
    public void setTextColor(int viewId, int color) { record("textColor", viewId, color); }
    public void setOnClickPendingIntent(int viewId, PendingIntent pendingIntent) { record("click", viewId, pendingIntent); }
    public void setOnClickFillInIntent(int viewId, Intent fillInIntent) { record("fillIn", viewId, fillInIntent); }
    public void setPendingIntentTemplate(int viewId, PendingIntent pendingIntentTemplate) { record("template", viewId, pendingIntentTemplate); }
    public void setEmptyView(int viewId, int emptyViewId) { record("empty", viewId, emptyViewId); }
    public void setRemoteAdapter(int viewId, Intent intent) { record("adapter", viewId, intent); }
    public void setRemoteAdapter(int viewId, RemoteCollectionItems items) { record("items", viewId, items); }

    @Override
    public int describeContents() { return 0; }

    @Override
    public void writeToParcel(Parcel dest, int flags) { dest.writeValue(this); }

    public static final Parcelable.Creator<RemoteViews> CREATOR = new Parcelable.Creator<RemoteViews>() {
        @Override
        public RemoteViews createFromParcel(Parcel source) { return (RemoteViews) source.readValue(null); }

        @Override
        public RemoteViews[] newArray(int size) { return new RemoteViews[size]; }
    };

    /** The items of a collection widget (ListView, GridView), given up front. */
    public static final class RemoteCollectionItems {
        private final long[] mIds;
        private final RemoteViews[] mViews;
        private final boolean mHasStableIds;
        private final int mViewTypeCount;

        RemoteCollectionItems(long[] ids, RemoteViews[] views, boolean hasStableIds, int viewTypeCount) {
            mIds = ids;
            mViews = views;
            mHasStableIds = hasStableIds;
            mViewTypeCount = viewTypeCount;
        }

        public int getItemCount() { return mIds.length; }
        public long getItemId(int position) { return mIds[position]; }
        public RemoteViews getItemView(int position) { return mViews[position]; }
        public boolean hasStableIds() { return mHasStableIds; }
        public int getViewTypeCount() { return mViewTypeCount; }

        public static final class Builder {
            private final List<Long> mIds = new ArrayList<>();
            private final List<RemoteViews> mViews = new ArrayList<>();
            private boolean mHasStableIds;
            private int mViewTypeCount;

            public Builder() {}

            public Builder addItem(long id, RemoteViews view) {
                mIds.add(id);
                mViews.add(view);
                return this;
            }

            public Builder setHasStableIds(boolean hasStableIds) { mHasStableIds = hasStableIds; return this; }
            public Builder setViewTypeCount(int viewTypeCount) { mViewTypeCount = viewTypeCount; return this; }

            public RemoteCollectionItems build() {
                long[] ids = new long[mIds.size()];
                for (int i = 0; i < ids.length; i++) ids[i] = mIds.get(i);
                return new RemoteCollectionItems(ids, mViews.toArray(new RemoteViews[0]), mHasStableIds,
                        Math.max(1, mViewTypeCount));
            }
        }
    }
}
