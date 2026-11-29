package android.graphics.drawable;

/** A drawable that can run an animation. */
public interface Animatable {
    void start();
    void stop();
    boolean isRunning();
}
