package android.hardware.camera2;

public class CameraAccessException extends android.util.AndroidException {
    public static final int CAMERA_IN_USE = 4;
    public static final int MAX_CAMERAS_IN_USE = 5;
    public static final int CAMERA_DISABLED = 1;
    public static final int CAMERA_DISCONNECTED = 2;
    public static final int CAMERA_ERROR = 3;
    private final int mReason;

    public CameraAccessException(int problem) { this(problem, (String) null); }
    public CameraAccessException(int problem, String message) { super(message); mReason = problem; }
    public CameraAccessException(int problem, String message, Throwable cause) { super(message, cause); mReason = problem; }
    public CameraAccessException(int problem, Throwable cause) { super(cause == null ? null : cause.toString(), cause); mReason = problem; }

    public final int getReason() { return mReason; }
}
