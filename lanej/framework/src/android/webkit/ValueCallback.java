package android.webkit;

/** Receives a value later, as evaluateJavascript's result. */
public interface ValueCallback<T> {
    void onReceiveValue(T value);
}
