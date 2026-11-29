package android.app;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewRootImpl;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.xmlpull.v1.XmlPullParser;

/**
 * Runs one APK in this process: reads its manifest, creates the Application
 * and the launcher Activity, and drives the Activity stack on the main
 * thread. Every Activity shows in the app's one window. The aom-art launcher
 * calls main() after JNI_CreateJavaVM, with the APK on the class path.
 * @hide
 */
public final class ActivityThread implements ViewRootImpl.WindowCallback {
    private static final String TAG = "ActivityThread";
    private static final int WINDOW_WIDTH_DP = 480;
    private static final int WINDOW_HEIGHT_DP = 800;

    private static final int[] APP_ATTRS = View.sorted(Attrs.theme, Attrs.label, Attrs.name);
    private static final int[] SDK_ATTRS = View.sorted(Attrs.minSdkVersion, Attrs.targetSdkVersion);

    /** What the manifest says about one activity. */
    static final class ActivityInfo {
        String name;
        CharSequence label;
        int theme;
    }

    /** What the manifest says this process should run. */
    static final class Manifest {
        String packageName;
        String applicationClass;
        CharSequence applicationLabel;
        int applicationTheme;
        int targetSdk = 1;
        final Map<String, ActivityInfo> activities = new HashMap<>();
        String launcherActivity;
    }

    private static ActivityThread sCurrent;

    private final Manifest mManifest;
    private final ContextImpl mBase;
    private final Application mApp;
    private final ViewRootImpl mRoot = new ViewRootImpl();
    private final List<Activity> mStack = new ArrayList<>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private boolean mClosing;

    private ActivityThread(Manifest manifest, ContextImpl base, Application app) {
        mManifest = manifest;
        mBase = base;
        mApp = app;
    }

    /** The window of the running app (Toast draws there), or null before it opens. */
    public static ViewRootImpl currentViewRoot() {
        return sCurrent == null ? null : sCurrent.mRoot;
    }

    /** @hide The running thread; ContextImpl routes startActivity here. */
    static ActivityThread current() {
        return sCurrent;
    }

    /**
     * args: [0] APK path, [1] the directory holding every app's data
     * (&lt;pkg&gt;/data inside), [2] the framework resources APK.
     */
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            throw new IllegalArgumentException("usage: ActivityThread <apk> <data-dir> <framework-res.apk>");
        }
        Looper.prepareMainLooper();

        float scale = ViewRootImpl.screenBackingScale();
        DisplayMetrics metrics = new DisplayMetrics();
        metrics.density = scale;
        metrics.scaledDensity = scale;
        metrics.densityDpi = Math.round(DisplayMetrics.DENSITY_DEFAULT * scale);
        metrics.xdpi = metrics.ydpi = metrics.densityDpi;
        metrics.widthPixels = Math.round(WINDOW_WIDTH_DP * scale);
        metrics.heightPixels = Math.round(WINDOW_HEIGHT_DP * scale);
        AssetManager assets = new AssetManager(args[2], args[0]);
        assets.setConfiguration(metrics.densityDpi, Build.VERSION.SDK_INT, WINDOW_WIDTH_DP,
                WINDOW_HEIGHT_DP);
        Resources resources = new Resources(assets, metrics);
        Manifest manifest = readManifest(resources);
        if (manifest.launcherActivity == null) {
            throw new IllegalStateException("No MAIN/LAUNCHER activity in " + args[0]);
        }

        ClassLoader loader = ClassLoader.getSystemClassLoader();
        ContextImpl base = new ContextImpl(resources, manifest.packageName, loader,
                new File(args[1], manifest.packageName + "/data"),
                manifest.applicationTheme != 0 ? manifest.applicationTheme
                        : defaultTheme(manifest.targetSdk));
        Application app = manifest.applicationClass == null
                ? new Application()
                : (Application) loader.loadClass(manifest.applicationClass).newInstance();
        base.setApplicationContext(app);
        app.attach(base);

        ActivityThread thread = new ActivityThread(manifest, base, app);
        sCurrent = thread;
        app.onCreate();
        thread.run();
        app.onTerminate();
    }

    /** Android's Resources.selectDefaultTheme for an app that names no theme. */
    static int defaultTheme(int targetSdk) {
        if (targetSdk < 11) return Attrs.STYLE_Theme;
        if (targetSdk < 14) return Attrs.STYLE_Theme_Holo;
        if (targetSdk < 24) return Attrs.STYLE_Theme_DeviceDefault;
        return Attrs.STYLE_Theme_DeviceDefault_Light_DarkActionBar;
    }

    private void run() throws Exception {
        mRoot.setCallback(this);
        Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(new ComponentName(mManifest.packageName, mManifest.launcherActivity));
        ActivityInfo info = mManifest.activities.get(mManifest.launcherActivity);
        mRoot.open(titleOf(info).toString(), WINDOW_WIDTH_DP, WINDOW_HEIGHT_DP);
        launch(info, launch, null, -1);
        mRoot.runUntilClosed();
        closeAll();
    }

    ViewRootImpl viewRoot() { return mRoot; }

    boolean isRoot(Activity a) {
        return !mStack.isEmpty() && mStack.get(0) == a;
    }

    private CharSequence titleOf(ActivityInfo info) {
        if (info.label != null) return info.label;
        if (mManifest.applicationLabel != null) return mManifest.applicationLabel;
        return mManifest.packageName;
    }

    /** Creates an Activity and brings it to the front: create, start, resume, then show it. */
    private Activity launch(ActivityInfo info, Intent intent, Activity caller, int requestCode)
            throws ReflectiveOperationException {
        Activity a = (Activity) mBase.getClassLoader().loadClass(info.name).newInstance();
        int theme = info.theme != 0 ? info.theme : mBase.themeResource();
        a.attach(mBase, this, mApp, intent, titleOf(info), theme);
        a.mCaller = caller;
        a.mRequestCode = requestCode;
        mStack.add(a);
        a.performCreate(null);
        if (a.isFinishing()) {
            return a;  // finish() inside onCreate: finishActivity already queued its removal
        }
        a.performStart();
        a.performResume();
        show(a);
        Log.i(TAG, "resumed " + info.name);
        return a;
    }

    private void show(Activity a) {
        mRoot.setView(a.getDecor());
        mRoot.setTitle(a.getTitle());
        mRoot.focusFirstTouchFocusable();
    }

    void titleChanged(Activity a) {
        if (!mStack.isEmpty() && mStack.get(mStack.size() - 1) == a) {
            mRoot.setTitle(a.getTitle());
        }
    }

    /** startActivity: explicit Intents to this app's activities; ACTION_VIEW of a URL opens it on the Mac. */
    void startActivity(Activity caller, Intent intent, int requestCode) {
        ComponentName cn = intent.getComponent();
        if (cn == null) {
            if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null
                    && openUrl(intent.getData().toString())) {
                return;
            }
            throw new ActivityNotFoundException("No Activity found to handle " + intent);
        }
        final ActivityInfo info = mManifest.activities.get(cn.getClassName());
        if (info == null || !mManifest.packageName.equals(cn.getPackageName())) {
            throw new ActivityNotFoundException("Unable to find explicit activity class "
                    + cn.flattenToString() + "; have you declared this activity in your AndroidManifest.xml?");
        }
        // Delivered after the caller returns, as Android does.
        mHandler.post(() -> {
            if (mClosing) return;
            Activity previous = top();
            if (previous != null) previous.performPause();
            try {
                launch(info, new Intent(intent), caller, requestCode);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Unable to start activity " + cn.flattenToString(), e);
            }
            if (previous != null && top() != previous) previous.performStop();
        });
    }

    private static boolean openUrl(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://") && !url.startsWith("mailto:")) {
            return false;
        }
        nativeOpenUrl(url);
        return true;
    }

    private Activity top() {
        return mStack.isEmpty() ? null : mStack.get(mStack.size() - 1);
    }

    /** finish(): pause, show the one below (restart, start, resume), stop and destroy. */
    void finishActivity(final Activity a) {
        mHandler.post(() -> {
            if (mClosing || !mStack.contains(a)) return;
            boolean wasTop = top() == a;
            mStack.remove(a);
            if (wasTop) {
                a.performPause();
                Activity below = top();
                if (below == null) {
                    a.performStop();
                    a.performDestroy();
                    Log.i(TAG, "destroyed " + a.getClass().getName());
                    mRoot.close();  // the last activity: the app quits
                    return;
                }
                deliverResult(a, below);
                below.performRestart();
                below.performStart();
                below.performResume();
                show(below);
            }
            a.performStop();
            a.performDestroy();
            Log.i(TAG, "destroyed " + a.getClass().getName());
        });
    }

    private static void deliverResult(Activity finished, Activity below) {
        if (finished.mCaller == below && finished.mRequestCode >= 0) {
            below.onActivityResult(finished.mRequestCode, finished.mResultCode, finished.mResultData);
        }
    }

    /** The window closed: every activity, top first, gets onPause, onStop, onDestroy. */
    private void closeAll() {
        mClosing = true;
        for (int i = mStack.size() - 1; i >= 0; i--) {
            Activity a = mStack.get(i);
            if (i == mStack.size() - 1) a.performPause();
            a.performStop();
            a.performDestroy();
            Log.i(TAG, "destroyed " + a.getClass().getName());
        }
        mStack.clear();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        Activity a = top();
        return a != null && a.dispatchKeyEvent(event);
    }

    @Override
    public void onWindowClosed() {
        // runUntilClosed returns next; closeAll() runs the lifecycle there.
    }

    // ---------------------------------------------------------------- manifest

    static Manifest readManifest(Resources res) throws Exception {
        Manifest m = new Manifest();
        try (XmlResourceParser p = res.getAssets().openXmlResourceParser("AndroidManifest.xml")) {
            ActivityInfo current = null;
            boolean inFilter = false;
            boolean hasMain = false;
            boolean hasLauncher = false;
            int type;
            while ((type = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.START_TAG) {
                    String tag = p.getName();
                    if ("manifest".equals(tag)) {
                        m.packageName = p.getAttributeValue(null, "package");
                    } else if ("uses-sdk".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, SDK_ATTRS);
                        int min = a.getIntAttr(Attrs.minSdkVersion, 1);
                        m.targetSdk = a.getIntAttr(Attrs.targetSdkVersion, min);
                        a.recycle();
                    } else if ("application".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, APP_ATTRS);
                        m.applicationClass = className(m.packageName, a.getStringAttr(Attrs.name));
                        m.applicationLabel = a.getTextAttr(Attrs.label);
                        m.applicationTheme = a.getResourceIdAttr(Attrs.theme, 0);
                        a.recycle();
                    } else if ("activity".equals(tag) || "activity-alias".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, APP_ATTRS);
                        current = new ActivityInfo();
                        current.name = className(m.packageName, a.getStringAttr(Attrs.name));
                        current.label = a.getTextAttr(Attrs.label);
                        current.theme = a.getResourceIdAttr(Attrs.theme, 0);
                        a.recycle();
                        if ("activity".equals(tag) && current.name != null) {
                            m.activities.put(current.name, current);
                        }
                    } else if ("intent-filter".equals(tag)) {
                        inFilter = true;
                        hasMain = false;
                        hasLauncher = false;
                    } else if (inFilter && ("action".equals(tag) || "category".equals(tag))) {
                        TypedArray a = res.obtainAttributes(p, APP_ATTRS);
                        String name = a.getStringAttr(Attrs.name);
                        a.recycle();
                        hasMain |= Intent.ACTION_MAIN.equals(name);
                        hasLauncher |= Intent.CATEGORY_LAUNCHER.equals(name);
                    }
                } else if (type == XmlPullParser.END_TAG) {
                    String tag = p.getName();
                    if ("intent-filter".equals(tag)) {
                        inFilter = false;
                        if (hasMain && hasLauncher && m.launcherActivity == null && current != null
                                && m.activities.containsKey(current.name)) {
                            m.launcherActivity = current.name;
                        }
                    } else if ("activity".equals(tag) || "activity-alias".equals(tag)) {
                        current = null;
                    }
                }
            }
        }
        if (m.packageName == null) {
            throw new IllegalStateException("AndroidManifest.xml has no package");
        }
        return m;
    }

    /** Expands ".Foo" and "Foo" against the manifest package, as PackageManager does. */
    static String className(String pkg, String name) {
        if (name == null) {
            return null;
        }
        if (name.startsWith(".")) {
            return pkg + name;
        }
        return name.indexOf('.') < 0 ? pkg + "." + name : name;
    }

    private static native void nativeOpenUrl(String url);
}
