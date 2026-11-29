package android.webkit;

/** Intercepts service workers' requests. Service workers are not intercepted here. */
public class ServiceWorkerClient {
    public ServiceWorkerClient() {}

    public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) { return null; }
}
