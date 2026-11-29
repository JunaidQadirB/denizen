package android.hardware.input;

import android.os.Handler;
import android.view.InputDevice;

/** Input devices: the Mac's pointer and keyboard, which do not come and go. */
public final class InputManager {
    /** Told when input devices are added, removed or changed. */
    public interface InputDeviceListener {
        void onInputDeviceAdded(int deviceId);
        void onInputDeviceRemoved(int deviceId);
        void onInputDeviceChanged(int deviceId);
    }

    /** @hide */
    public InputManager() {}

    public InputDevice getInputDevice(int id) { return InputDevice.getDevice(id); }
    public int[] getInputDeviceIds() { return InputDevice.getDeviceIds(); }
    public void registerInputDeviceListener(InputDeviceListener listener, Handler handler) {}
    public void unregisterInputDeviceListener(InputDeviceListener listener) {}
}
