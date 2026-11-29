package android.view.accessibility;

import java.util.Collections;
import java.util.List;

/** Accessibility state: always off here (no services run). */
public final class AccessibilityManager {
    /** Told when accessibility turns on or off. */
    public interface AccessibilityStateChangeListener {
        void onAccessibilityStateChanged(boolean enabled);
    }

    /** Told when touch exploration turns on or off. */
    public interface TouchExplorationStateChangeListener {
        void onTouchExplorationStateChanged(boolean enabled);
    }

    /** @hide */
    public AccessibilityManager() {}

    public boolean isEnabled() { return false; }
    public boolean isTouchExplorationEnabled() { return false; }
    public void sendAccessibilityEvent(AccessibilityEvent event) {}
    public void interrupt() {}
    public List<Object> getEnabledAccessibilityServiceList(int feedbackTypeFlags) { return Collections.emptyList(); }
    public boolean addAccessibilityStateChangeListener(AccessibilityStateChangeListener l) { return true; }
    public boolean removeAccessibilityStateChangeListener(AccessibilityStateChangeListener l) { return true; }
    public boolean addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener l) { return true; }
    public boolean removeTouchExplorationStateChangeListener(TouchExplorationStateChangeListener l) { return true; }
    public int getRecommendedTimeoutMillis(int originalTimeout, int uiContentFlags) { return originalTimeout; }
}
