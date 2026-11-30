package android.webkit;

/**
 * Service workers in WebViews. WKWebView runs a page's service workers itself; this
 * controller keeps the settings apps set and calls no client (requests are not intercepted).
 */
public abstract class ServiceWorkerController {
    private static ServiceWorkerController sInstance;

    public static ServiceWorkerController getInstance() {
        synchronized (ServiceWorkerController.class) {
            if (sInstance == null) {
                sInstance = new ServiceWorkerController() {
                    private final ServiceWorkerWebSettings mSettings = new ServiceWorkerWebSettings() {};
                    @Override public ServiceWorkerWebSettings getServiceWorkerWebSettings() { return mSettings; }
                    @Override public void setServiceWorkerClient(ServiceWorkerClient client) {}
                };
            }
            return sInstance;
        }
    }

    public abstract ServiceWorkerWebSettings getServiceWorkerWebSettings();
    public abstract void setServiceWorkerClient(ServiceWorkerClient client);
}
