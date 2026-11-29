package android.appwidget;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Home-screen widgets. The Mac has no home screen hosting them: no widgets exist, none can be pinned. */
public class AppWidgetManager {
    public static final String ACTION_APPWIDGET_UPDATE = "android.appwidget.action.APPWIDGET_UPDATE";
    public static final String ACTION_APPWIDGET_DELETED = "android.appwidget.action.APPWIDGET_DELETED";
    public static final String ACTION_APPWIDGET_ENABLED = "android.appwidget.action.APPWIDGET_ENABLED";
    public static final String ACTION_APPWIDGET_DISABLED = "android.appwidget.action.APPWIDGET_DISABLED";
    public static final String ACTION_APPWIDGET_OPTIONS_CHANGED = "android.appwidget.action.APPWIDGET_UPDATE_OPTIONS";
    public static final String EXTRA_APPWIDGET_ID = "appWidgetId";
    public static final String EXTRA_APPWIDGET_IDS = "appWidgetIds";
    public static final String EXTRA_APPWIDGET_OPTIONS = "appWidgetOptions";
    public static final int INVALID_APPWIDGET_ID = 0;

    private static AppWidgetManager sInstance;

    /** @hide */
    public AppWidgetManager() {}

    public static synchronized AppWidgetManager getInstance(Context context) {
        if (sInstance == null) sInstance = new AppWidgetManager();
        return sInstance;
    }

    public int[] getAppWidgetIds(ComponentName provider) { return new int[0]; }
    public Bundle getAppWidgetOptions(int appWidgetId) { return new Bundle(); }
    public void updateAppWidget(int appWidgetId, RemoteViews views) {}
    public void updateAppWidget(int[] appWidgetIds, RemoteViews views) {}
    public void updateAppWidget(ComponentName provider, RemoteViews views) {}
    public void partiallyUpdateAppWidget(int appWidgetId, RemoteViews views) {}
    public void notifyAppWidgetViewDataChanged(int appWidgetId, int viewId) {}
    public void notifyAppWidgetViewDataChanged(int[] appWidgetIds, int viewId) {}
    public boolean isRequestPinAppWidgetSupported() { return false; }
    public boolean requestPinAppWidget(ComponentName provider, Bundle extras, PendingIntent successCallback) { return false; }
}
