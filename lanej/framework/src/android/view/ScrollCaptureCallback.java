package android.view;

import android.graphics.Rect;
import android.os.CancellationSignal;
import java.util.function.Consumer;

/** Lets a view take part in long screenshots; the Mac does not take them, so it is never called. */
public interface ScrollCaptureCallback {
    void onScrollCaptureSearch(CancellationSignal signal, Consumer<Rect> onReady);
    void onScrollCaptureStart(ScrollCaptureSession session, CancellationSignal signal, Runnable onReady);
    void onScrollCaptureImageRequest(ScrollCaptureSession session, CancellationSignal signal, Rect captureArea,
            Consumer<Rect> onComplete);
    void onScrollCaptureEnd(Runnable onReady);
}
