package android.widget;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** The service a collection widget gets its items from. No widget host binds to it here. */
public abstract class RemoteViewsService extends Service {
    /** Gives a collection widget its items. */
    public interface RemoteViewsFactory {
        void onCreate();
        void onDataSetChanged();
        void onDestroy();
        int getCount();
        RemoteViews getViewAt(int position);
        RemoteViews getLoadingView();
        int getViewTypeCount();
        long getItemId(int position);
        boolean hasStableIds();
    }

    public RemoteViewsService() {}

    public abstract RemoteViewsFactory onGetViewFactory(Intent intent);

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
