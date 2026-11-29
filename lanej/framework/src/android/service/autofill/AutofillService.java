package android.service.autofill;

import android.app.Service;
import android.content.Intent;
import android.os.CancellationSignal;
import android.os.IBinder;

/**
 * An app's autofill provider (a password manager). macOS's AutoFill does not call Android
 * providers, so the system never binds one here; the class exists for apps that ship one.
 */
public abstract class AutofillService extends Service {
    public static final String SERVICE_INTERFACE = "android.service.autofill.AutofillService";
    public static final String SERVICE_META_DATA = "android.autofill";

    public AutofillService() {}

    @Override
    public void onCreate() { super.onCreate(); }

    @Override
    public final IBinder onBind(Intent intent) { return null; }

    public void onConnected() {}

    public abstract void onFillRequest(FillRequest request, CancellationSignal cancellationSignal, FillCallback callback);

    public abstract void onSaveRequest(SaveRequest request, SaveCallback callback);

    public void onDisconnected() {}

    public void onSavedDatasetsInfoRequest(SavedDatasetsInfoCallback callback) {
        callback.onError(SavedDatasetsInfoCallback.ERROR_UNSUPPORTED);
    }
}
