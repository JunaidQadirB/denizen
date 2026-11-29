package android.speech;

import java.util.ArrayList;
import java.util.List;

/** Which languages a recognizer handles, on device or online. */
public final class RecognitionSupport {
    RecognitionSupport() {}

    public List<String> getInstalledOnDeviceLanguages() { return new ArrayList<>(); }
    public List<String> getPendingOnDeviceLanguages() { return new ArrayList<>(); }
    public List<String> getSupportedOnDeviceLanguages() { return new ArrayList<>(); }
    public List<String> getOnlineLanguages() { return new ArrayList<>(); }
}
