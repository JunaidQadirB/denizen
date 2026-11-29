package android.service.quicksettings;

import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

/** A Quick Settings tile's service. The Mac has no Quick Settings panel, so none is bound. */
public class TileService extends Service {
    public static final String ACTION_QS_TILE = "android.service.quicksettings.action.QS_TILE";

    private final Tile mTile = new Tile();

    public TileService() {}

    public void onTileAdded() {}
    public void onTileRemoved() {}
    public void onStartListening() {}
    public void onStopListening() {}
    public void onClick() {}
    public final Tile getQsTile() { return mTile; }
    public final boolean isLocked() { return false; }
    public final boolean isSecure() { return true; }
    public final void unlockAndRun(Runnable runnable) { runnable.run(); }
    public final void startActivityAndCollapse(Intent intent) { startActivity(intent); }
    public static final void requestListeningState(Context context, ComponentName component) {}

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
