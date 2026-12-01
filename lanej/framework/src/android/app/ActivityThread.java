package android.app;

import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.AssetManager;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.content.res.XmlResourceParser;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewRootImpl;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.xmlpull.v1.XmlPullParser;

/**
 * Runs one APK in this process: reads its manifest, creates the Application
 * and the launcher Activity, and drives the Activity stack on the main
 * thread. Every Activity shows in the app's one window. Also the app's
 * package manager (only this package is installed) and its broadcast bus
 * (receivers registered in this process). The denizen-art launcher calls main()
 * after JNI_CreateJavaVM, with the APK on the class path.
 * @hide
 */
public final class ActivityThread implements ViewRootImpl.WindowCallback {
    private static final String TAG = "ActivityThread";
    private static final int WINDOW_WIDTH_DP = 480;
    private static final int WINDOW_HEIGHT_DP = 800;

    private static final int[] MANIFEST_ATTRS = View.sorted(Attrs.versionCode, Attrs.versionName);
    private static final int[] APP_ATTRS = View.sorted(Attrs.theme, Attrs.label, Attrs.icon, Attrs.name);
    private static final int[] ACTIVITY_ATTRS = View.sorted(Attrs.theme, Attrs.label, Attrs.icon, Attrs.name,
            Attrs.launchMode, Attrs.screenOrientation, Attrs.configChanges, Attrs.parentActivityName,
            Attrs.enabled, Attrs.targetActivity);
    private static final int[] SDK_ATTRS = View.sorted(Attrs.minSdkVersion, Attrs.targetSdkVersion);
    private static final int[] META_ATTRS = View.sorted(Attrs.name, Attrs.value, Attrs.resource);
    private static final int[] NAME_ATTRS = {Attrs.name};
    private static final int[] PROVIDER_ATTRS = View.sorted(Attrs.name, Attrs.authorities, Attrs.exported,
            Attrs.enabled, Attrs.initOrder, Attrs.grantUriPermissions, Attrs.multiprocess);

    /** What the manifest says this process should run. */
    static final class Manifest {
        final PackageInfo pkg = new PackageInfo();
        final ApplicationInfo app = new ApplicationInfo();
        final Map<String, ActivityInfo> activities = new LinkedHashMap<>();
        final Map<String, android.content.pm.ServiceInfo> services = new LinkedHashMap<>();
        final Map<String, android.content.pm.ProviderInfo> providers = new LinkedHashMap<>();
        final Map<String, ActivityInfo> receivers = new LinkedHashMap<>();
        /** activity-alias name -> the activity it starts (android:targetActivity). */
        final Map<String, String> aliases = new LinkedHashMap<>();
        /** The shared libraries the app declares (<uses-library android:name>). */
        final java.util.Set<String> usesLibraries = new java.util.LinkedHashSet<>();
        String launcherActivity;

        /** The activity a component name starts: itself, or an alias's target. */
        ActivityInfo activity(String className) {
            String target = aliases.get(className);
            return activities.get(target != null ? target : className);
        }
    }

    private static ActivityThread sCurrent;
    private static DisplayMetrics sMetrics;

    private final Manifest mManifest;
    private final ContextImpl mBase;
    private Application mApp;
    private final ViewRootImpl mRoot = new ViewRootImpl();
    private final List<Activity> mStack = new ArrayList<>();
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Map<BroadcastReceiver, Object[]> mReceivers = new LinkedHashMap<>();  // {context, filter}
    private boolean mClosing;
    private int mPendingLaunches;  // startActivity calls posted but not yet run
    // Finished last activities kept until a pending launch replaces them (finish(), then startActivity()).
    private final List<Activity> mAwaitingReplacement = new ArrayList<>();

    private ActivityThread(Manifest manifest, ContextImpl base) {
        mManifest = manifest;
        mBase = base;
    }

    /** The window of the running app (Toast draws there), or null before it opens. */
    public static ViewRootImpl currentViewRoot() {
        return sCurrent == null ? null : sCurrent.mRoot;
    }

    /** @hide The running thread; ContextImpl routes startActivity, broadcasts and packages here. */
    static ActivityThread current() {
        return sCurrent;
    }

    public static Application currentApplication() {
        return sCurrent == null ? null : sCurrent.mApp;
    }

    /** @hide */
    public static ActivityThread currentActivityThread() { return sCurrent; }

    /** @hide */
    public Application getApplication() { return mApp; }

    public static String currentPackageName() {
        return sCurrent == null ? null : sCurrent.mManifest.pkg.packageName;
    }

    /**
     * args: [0] APK path, [1] the directory holding every app's data
     * (&lt;pkg&gt;/data inside), [2] the framework resources APK.
     */
    private static final String BOUNCY_CASTLE = "com.android.org.bouncycastle.jce.provider.BouncyCastleProvider";
    private static final String HARMONY_CRYPTO = "org.apache.harmony.security.provider.crypto.CryptoProvider";

    /**
     * libcore lists BouncyCastle (2) before Harmony's Crypto provider (4). Looking up a default
     * (SecureRandom, for every UUID.randomUUID) walks the list and would build BouncyCastle's
     * provider, registering hundreds of algorithms, before the first frame. With the two swapped,
     * defaults come from Crypto, as before BouncyCastle was on the boot class path, and
     * BouncyCastle loads when an app asks for something only it has (AES/GCM, for one).
     */
    private static void preferLightSecurityProviders() {
        // Slot 1 is WolfSSL, which this runtime does not have: our TLS provider (OpenSSL, with
        // macOS's certificate trust) takes its place. The default socket factories, left empty,
        // come from its SSLContext "Default". Nothing native loads until TLS is used.
        String tls = java.security.Security.getProperty("security.provider.1");
        if (tls != null && !classExists(tls)) {
            java.security.Security.setProperty("security.provider.1", "com.android.internal.net.tls.DzTlsProvider");
            java.security.Security.setProperty("ssl.SocketFactory.provider", "");
            java.security.Security.setProperty("ssl.ServerSocketFactory.provider", "");
        }
        // The Android Keystore provider in the first free slot, by property: Security.addProvider
        // would build every provider in the list, BouncyCastle included, at startup.
        int slot = 1;
        while (java.security.Security.getProperty("security.provider." + slot) != null) slot++;
        java.security.Security.setProperty("security.provider." + slot, "com.android.internal.keystore.AndroidKeyStoreProvider");
        if (BOUNCY_CASTLE.equals(java.security.Security.getProperty("security.provider.2"))
                && HARMONY_CRYPTO.equals(java.security.Security.getProperty("security.provider.4"))) {
            java.security.Security.setProperty("security.provider.2", HARMONY_CRYPTO);
            java.security.Security.setProperty("security.provider.4", BOUNCY_CASTLE);
        }
    }

    private static final String APACHE_HTTP_LEGACY = "org.apache.http.legacy";

    /**
     * Android's Apache HTTP client (org.apache.http, with commons-codec and commons-logging) is on
     * the class path of apps that declare it (<uses-library android:name="org.apache.http.legacy">)
     * or target API 27 or lower, as on Android 9 and later. Its jar is installed beside the boot
     * jars; it is added after the APK, so an app that bundles its own copy keeps it.
     */
    private static void addSharedLibraries(Manifest manifest, ClassLoader loader) {
        if (!manifest.usesLibraries.contains(APACHE_HTTP_LEGACY) && manifest.app.targetSdkVersion >= 28) return;
        File jar = null;
        String bootClassPath = System.getProperty("java.boot.class.path", "");
        for (String entry : bootClassPath.split(":")) {
            if (entry.endsWith("/denizen-framework.jar")) {
                jar = new File(new File(entry).getParentFile(), APACHE_HTTP_LEGACY + ".jar");
                break;
            }
        }
        if (jar == null || !jar.isFile()) {
            System.err.println("denizen-art: " + APACHE_HTTP_LEGACY + " is not installed (boot class path "
                    + bootClassPath + "); org.apache.http classes will be missing");
            return;
        }
        ((dalvik.system.BaseDexClassLoader) loader).addDexPath(jar.getPath());
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, ActivityThread.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            throw new IllegalArgumentException("usage: ActivityThread <apk> <data-dir> <framework-res.apk>");
        }
        Looper.prepareMainLooper();
        preferLightSecurityProviders();
        MacTimeZone.install();
        // An uncaught exception on a background thread stops the app, as on Android, and says
        // why: the trace to stderr (the log, when started from Finder), the reason in an alert.
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            System.err.println("denizen-art: uncaught exception in thread \"" + t.getName() + "\"");
            e.printStackTrace();
            nativeStopApp(describe(e));
            while (true) {
                try {
                    Thread.sleep(Long.MAX_VALUE);  // the main thread exits the process
                } catch (InterruptedException ignored) {
                    // keep waiting: this thread must not carry on after its exception
                }
            }
        });

        float scale = ViewRootImpl.screenBackingScale();
        DisplayMetrics metrics = new DisplayMetrics();
        sMetrics = metrics;
        metrics.density = scale;
        metrics.scaledDensity = scale;
        metrics.densityDpi = Math.round(DisplayMetrics.DENSITY_DEFAULT * scale);
        metrics.xdpi = metrics.ydpi = metrics.densityDpi;
        metrics.widthPixels = Math.round(WINDOW_WIDTH_DP * scale);
        metrics.heightPixels = Math.round(WINDOW_HEIGHT_DP * scale);
        sApkPath = args[0];
        AssetManager assets = new AssetManager(args[2], args[0]);
        assets.setConfiguration(metrics.densityDpi, Build.VERSION.SDK_INT, WINDOW_WIDTH_DP,
                WINDOW_HEIGHT_DP);
        Resources resources = new Resources(assets, metrics);
        resources.getConfiguration().setTo(configuration(metrics));
        Manifest manifest = readManifest(resources);
        String iconOut = System.getenv("DENIZEN_RENDER_ICON");
        if (iconOut != null) {  // install time: the launcher icon as a Mac app icon PNG, then quit
            try {
                renderIcon(resources, manifest, iconOut);
            } catch (Exception e) {
                // No usable icon: the installer keeps its default one. Never an alert here.
                Log.w(TAG, "launcher icon not rendered: " + e);
            }
            return;
        }
        CharSequence label = manifest.app.nonLocalizedLabel;
        nativeSetAppName(label != null && label.length() > 0 ? label.toString() : manifest.pkg.packageName);
        if (manifest.launcherActivity == null) {
            throw new IllegalStateException("No MAIN/LAUNCHER activity in " + args[0]);
        }
        // Absolute, as Android's app paths always are: apps build file:// URIs and database paths
        // from them and check them for separators.
        File appsDir = new File(args[1]).getAbsoluteFile();
        File dataDir = new File(appsDir, manifest.pkg.packageName + "/data");
        manifest.app.dataDir = dataDir.getPath();
        // The app's "external storage" (Environment.getExternalStorageDirectory) is beside its data, never the Mac's home.
        System.setProperty(android.os.Environment.EXTERNAL_DIR_PROPERTY, new File(appsDir, manifest.pkg.packageName + "/external").getPath());
        manifest.app.sourceDir = args[0];
        manifest.app.publicSourceDir = args[0];
        manifest.app.nativeLibraryDir = new File(dataDir, "lib").getPath();
        File apk = new File(args[0]);
        manifest.pkg.firstInstallTime = apk.lastModified();
        manifest.pkg.lastUpdateTime = apk.lastModified();

        ClassLoader loader = ClassLoader.getSystemClassLoader();
        addSharedLibraries(manifest, loader);
        int appTheme = manifest.app.theme != 0 ? manifest.app.theme : defaultTheme(manifest.app.targetSdkVersion);
        ContextImpl base = new ContextImpl(resources, manifest.pkg.packageName, loader, dataDir, args[0], appTheme);
        ActivityThread thread = new ActivityThread(manifest, base);
        sCurrent = thread;
        Application app = manifest.app.className == null
                ? new Application()
                : (Application) loader.loadClass(manifest.app.className).newInstance();
        thread.mApp = app;
        base.setApplicationContext(app);
        app.attach(base);
        installProviders(manifest, loader, app);
        app.onCreate();
        thread.run();
        app.onTerminate();
    }

    /**
     * As Android's installContentProviders: every enabled manifest provider, highest initOrder
     * first, created and attached (its onCreate runs) after Application.attach and before
     * Application.onCreate; then reachable through ContentResolver by its authorities. AndroidX
     * Startup's InitializationProvider runs its initializers here.
     */
    private static void installProviders(Manifest manifest, ClassLoader loader, Application app)
            throws ReflectiveOperationException {
        List<android.content.pm.ProviderInfo> providers = new ArrayList<>(manifest.providers.values());
        providers.sort((a, b) -> Integer.compare(b.initOrder, a.initOrder));
        for (android.content.pm.ProviderInfo info : providers) {
            if (!info.enabled) continue;
            android.content.ContentProvider provider =
                    (android.content.ContentProvider) loader.loadClass(info.name).newInstance();
            provider.attachInfo(app, info);
            android.content.ContentResolver.installProvider(info.authority, provider);
        }
    }

    /** The configuration AssetManager was given, as Resources.getConfiguration reports it. */
    private static android.content.res.Configuration configuration(DisplayMetrics metrics) {
        android.content.res.Configuration c = new android.content.res.Configuration();
        c.fontScale = 1f;
        c.densityDpi = metrics.densityDpi;
        c.screenWidthDp = WINDOW_WIDTH_DP;
        c.screenHeightDp = WINDOW_HEIGHT_DP;
        c.smallestScreenWidthDp = Math.min(WINDOW_WIDTH_DP, WINDOW_HEIGHT_DP);
        c.orientation = android.content.res.Configuration.ORIENTATION_PORTRAIT;
        c.touchscreen = android.content.res.Configuration.TOUCHSCREEN_FINGER;
        c.keyboard = android.content.res.Configuration.KEYBOARD_QWERTY;
        c.keyboardHidden = android.content.res.Configuration.KEYBOARDHIDDEN_NO;
        c.hardKeyboardHidden = android.content.res.Configuration.HARDKEYBOARDHIDDEN_NO;
        c.navigation = android.content.res.Configuration.NAVIGATION_NONAV;
        c.uiMode = android.content.res.Configuration.UI_MODE_TYPE_NORMAL
                | android.content.res.Configuration.UI_MODE_NIGHT_NO;
        c.screenLayout = android.content.res.Configuration.SCREENLAYOUT_SIZE_LARGE
                | android.content.res.Configuration.SCREENLAYOUT_LONG_YES
                | android.content.res.Configuration.SCREENLAYOUT_LAYOUTDIR_LTR
                | android.content.res.Configuration.SCREENLAYOUT_ROUND_NO;
        c.setLocales(android.os.LocaleList.getDefault());
        return c;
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
        String pkg = mManifest.pkg.packageName;
        Intent launch = Intent.makeMainActivity(new ComponentName(pkg, mManifest.launcherActivity));
        ActivityInfo info = mManifest.activities.get(mManifest.launcherActivity);
        mRoot.open(titleOf(info).toString(), WINDOW_WIDTH_DP, WINDOW_HEIGHT_DP);
        launch(info, launch, null, -1);
        mRoot.runUntilClosed();
        closeAll();
        stopAllServices();
    }

    ViewRootImpl viewRoot() { return mRoot; }

    private final android.view.WindowManager mWindowManager = new android.view.WindowManager() {
        private final android.view.Display mDisplay = new android.view.Display(sMetrics);

        @Override public android.view.Display getDefaultDisplay() { return mDisplay; }
        @Override public void addView(View view, android.view.ViewGroup.LayoutParams params) { mRoot.addPanel(view, params); }
        @Override public void updateViewLayout(View view, android.view.ViewGroup.LayoutParams params) { mRoot.updatePanel(view, params); }
        @Override public void removeView(View view) { mRoot.removePanel(view); }
        @Override public void removeViewImmediate(View view) { mRoot.removePanel(view); }
    };

    /** The app's WindowManager: the default display, and panels in the one window. */
    android.view.WindowManager windowManager() { return mWindowManager; }

    ApplicationInfo applicationInfo() { return mManifest.app; }

    /** finishAffinity(): every activity, top first. */
    void finishAll() {
        for (int i = mStack.size() - 1; i >= 0; i--) mStack.get(i).finish();
    }

    boolean isRoot(Activity a) {
        return !mStack.isEmpty() && mStack.get(0) == a;
    }

    private CharSequence titleOf(ActivityInfo info) {
        if (info.nonLocalizedLabel != null) return info.nonLocalizedLabel;
        if (mManifest.app.nonLocalizedLabel != null) return mManifest.app.nonLocalizedLabel;
        return mManifest.pkg.packageName;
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

    /**
     * LocalActivityManager: an activity created inside another (a TabActivity's tab). It is
     * created, started and resumed but not shown as the window; its decor view is the tab's
     * content. Not on the back stack: it lives and dies with its parent.
     */
    Activity embed(Intent intent, Activity parent) throws ReflectiveOperationException {
        ComponentName cn = intent.getComponent();
        ActivityInfo info = cn == null ? null : mManifest.activity(cn.getClassName());
        if (info == null) throw new ActivityNotFoundException("Unable to find explicit activity " + cn);
        Activity a = (Activity) mBase.getClassLoader().loadClass(info.name).newInstance();
        int theme = info.theme != 0 ? info.theme : mBase.themeResource();
        a.attach(mBase, this, mApp, intent, titleOf(info), theme);
        a.mParent = parent;
        a.performCreate(null);
        if (!a.isFinishing()) {
            a.performStart();
            a.performResume();
        }
        return a;
    }

    /** An embedded activity going away with its parent (or its tab). */
    void destroyEmbedded(Activity a) {
        a.performPause();
        a.performStop();
        a.performDestroy();
    }

    private void show(Activity a) {
        mRoot.setView(a.getDecor());
        mRoot.setTitle(a.getTitle());
        mRoot.focusFirstTouchFocusable();
        a.onWindowFocusChanged(true);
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
            if (android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN.equals(intent.getAction())) {
                // Android's Settings asks the user; no app can be a device admin here (see
                // DevicePolicyManager), so the request ends as if the user declined.
                if (caller != null && requestCode >= 0) {
                    mHandler.post(() -> caller.onActivityResult(requestCode, Activity.RESULT_CANCELED, null));
                }
                return;
            }
            throw new ActivityNotFoundException("No Activity found to handle " + intent);
        }
        final ActivityInfo info = mManifest.activity(cn.getClassName());
        if (info == null || !mManifest.pkg.packageName.equals(cn.getPackageName())) {
            throw new ActivityNotFoundException("Unable to find explicit activity class "
                    + cn.flattenToString() + "; have you declared this activity in your AndroidManifest.xml?");
        }
        // Delivered after the caller returns, as Android does.
        mPendingLaunches++;
        mHandler.post(() -> {
            mPendingLaunches--;
            if (mClosing) return;
            Activity previous = top();
            if (previous != null) {
                previous.onWindowFocusChanged(false);
                previous.performPause();
            }
            try {
                launch(info, new Intent(intent), caller, requestCode);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Unable to start activity " + cn.flattenToString(), e);
            }
            if (previous != null && top() != previous) previous.performStop();
            for (Activity finished : new ArrayList<>(mAwaitingReplacement)) destroy(finished);
            mAwaitingReplacement.clear();
        });
    }

    private static boolean openUrl(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://") && !url.startsWith("mailto:")) {
            return false;
        }
        nativeOpenUrl(url);
        return true;
    }

    /** The parent activity's class name for component, from the manifest, or null. */
    String parentActivityOf(ComponentName component) {
        if (component == null) return null;
        ActivityInfo info = mManifest.activity(component.getClassName());
        return info == null ? null : info.parentActivityName;
    }

    /** Finishes from and everything above the nearest instance of up's activity below it; false if none. */
    boolean navigateUpTo(Activity from, Intent up) {
        ComponentName cn = up.getComponent();
        int fromIndex = mStack.indexOf(from);
        if (cn == null || fromIndex < 0) return false;
        int target = -1;
        for (int i = fromIndex - 1; i >= 0; i--) {
            ComponentName c = mStack.get(i).getComponentName();
            if (c != null && c.getClassName().equals(cn.getClassName())) {
                target = i;
                break;
            }
        }
        if (target < 0) return false;
        for (int i = mStack.size() - 1; i > target; i--) mStack.get(i).finish();
        return true;
    }

    private Activity top() {
        return mStack.isEmpty() ? null : mStack.get(mStack.size() - 1);
    }

    private void destroy(Activity a) {
        a.performStop();
        a.performDestroy();
        Log.i(TAG, "destroyed " + a.getClass().getName());
    }

    /** finish(): pause, show the one below (restart, start, resume), stop and destroy. */
    void finishActivity(final Activity a) {
        mHandler.post(() -> {
            if (mClosing || !mStack.contains(a)) return;
            boolean wasTop = top() == a;
            mStack.remove(a);
            if (wasTop) {
                a.onWindowFocusChanged(false);
                a.performPause();
                Activity below = top();
                if (below == null) {
                    if (mPendingLaunches > 0) {
                        mAwaitingReplacement.add(a);  // stopped and destroyed once the new one shows
                        return;
                    }
                    destroy(a);
                    mRoot.close();  // the last activity: the app quits
                    return;
                }
                deliverResult(a, below);
                below.performRestart();
                below.performStart();
                below.performResume();
                show(below);
            }
            destroy(a);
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
            destroy(a);
        }
        mStack.clear();
        for (Activity finished : mAwaitingReplacement) destroy(finished);
        mAwaitingReplacement.clear();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        Activity a = top();
        if (a == null) return false;
        android.view.Window.Callback cb = a.getWindow().getCallback();
        return cb != null ? cb.dispatchKeyEvent(event) : a.dispatchKeyEvent(event);
    }

    @Override
    public void onWindowClosed() {
        // runUntilClosed returns next; closeAll() runs the lifecycle there.
    }

    // ---------------------------------------------------------------- broadcasts

    /** Sticky broadcasts the app sent, newest last; one per filterEquals Intent, as Android keeps. */
    private final List<Intent> mSticky = new ArrayList<>();

    /**
     * Registers receiver (when not null) and returns the first sticky broadcast the filter
     * matches, delivering every match to the receiver, as Android does. The battery's state and
     * the app's own sendStickyBroadcast calls are sticky.
     */
    Intent registerReceiver(Context context, BroadcastReceiver receiver, IntentFilter filter) {
        if (receiver != null) mReceivers.put(receiver, new Object[] {context, filter});
        List<Intent> matches = new ArrayList<>();
        if (filter != null && filter.hasAction(Intent.ACTION_BATTERY_CHANGED)) {
            matches.add(android.os.BatteryManager.stickyIntent());
        }
        if (filter != null) {
            synchronized (mSticky) {
                for (Intent i : mSticky) if (filter.matches(i)) matches.add(new Intent(i));
            }
        }
        if (receiver != null) {
            for (Intent delivered : matches) {
                mHandler.post(() -> {
                    if (mReceivers.containsKey(receiver)) receiver.onReceive(context, delivered);
                });
            }
        }
        return matches.isEmpty() ? null : matches.get(0);
    }

    void sendStickyBroadcast(Intent intent) {
        synchronized (mSticky) {
            mSticky.removeIf(i -> i.filterEquals(intent));
            mSticky.add(new Intent(intent));
        }
        sendBroadcast(intent);
    }

    void removeStickyBroadcast(Intent intent) {
        synchronized (mSticky) {
            mSticky.removeIf(i -> i.filterEquals(intent));
        }
    }

    void unregisterReceiver(BroadcastReceiver receiver) {
        if (mReceivers.remove(receiver) == null) {
            throw new IllegalArgumentException("Receiver not registered: " + receiver);
        }
    }

    /**
     * Delivers to every matching registered receiver of this process, after the caller returns;
     * an explicit broadcast (a component set) to a manifest receiver creates it and calls it, as
     * Android does for each delivery.
     */
    void sendBroadcast(Intent intent) {
        final Intent copy = new Intent(intent);
        ComponentName cn = copy.getComponent();
        ActivityInfo receiver = cn == null ? null : mManifest.receivers.get(cn.getClassName());
        if (receiver != null && receiver.enabled) {
            mHandler.post(() -> {
                try {
                    BroadcastReceiver r = (BroadcastReceiver) mBase.getClassLoader().loadClass(receiver.name).newInstance();
                    r.onReceive(mApp, copy);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException("Unable to instantiate receiver " + receiver.name, e);
                }
            });
            return;
        }
        mHandler.post(() -> {
            for (Map.Entry<BroadcastReceiver, Object[]> e : new ArrayList<>(mReceivers.entrySet())) {
                IntentFilter f = (IntentFilter) e.getValue()[1];
                if (f.matches(copy) && mReceivers.containsKey(e.getKey())) {
                    e.getKey().onReceive((Context) e.getValue()[0], copy);
                }
            }
        });
    }

    // ---------------------------------------------------------------- services

    private final Map<String, Service> mServices = new LinkedHashMap<>();
    private final Map<android.content.ServiceConnection, Object[]> mBindings = new LinkedHashMap<>();  // {name, service}

    private Service ensureService(Intent intent) {
        ComponentName cn = intent.getComponent();
        if (cn == null || mManifest.services.get(cn.getClassName()) == null) {
            Log.w(TAG, "No service in the manifest for " + intent);
            return null;
        }
        Service s = mServices.get(cn.getClassName());
        if (s == null) {
            try {
                s = (Service) mBase.getClassLoader().loadClass(cn.getClassName()).newInstance();
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("Unable to instantiate service " + cn.flattenToString(), e);
            }
            s.attach(mBase, this, mApp);
            mServices.put(cn.getClassName(), s);
            s.onCreate();
            Log.i(TAG, "created service " + cn.getClassName());
        }
        return s;
    }

    ComponentName startService(Intent intent) {
        final Intent copy = new Intent(intent);
        ComponentName cn = intent.getComponent();
        if (cn == null || mManifest.services.get(cn.getClassName()) == null) {
            Log.w(TAG, "No service in the manifest for " + intent);
            return null;
        }
        mHandler.post(() -> {
            Service s = ensureService(copy);
            if (s != null) s.onStartCommand(copy, 0, s.nextStartId());
        });
        return cn;
    }

    boolean stopService(Intent intent) {
        ComponentName cn = intent.getComponent();
        Service s = cn == null ? null : mServices.get(cn.getClassName());
        if (s == null) return false;
        stopService(s);
        return true;
    }

    void stopService(Service s) {
        if (mServices.values().remove(s)) {
            s.onDestroy();
            Log.i(TAG, "destroyed service " + s.getClass().getName());
        }
    }

    boolean bindService(Intent intent, android.content.ServiceConnection conn) {
        final Intent copy = new Intent(intent);
        ComponentName cn = intent.getComponent();
        if (cn == null || mManifest.services.get(cn.getClassName()) == null) return false;
        mHandler.post(() -> {
            Service s = ensureService(copy);
            if (s == null) return;
            android.os.IBinder binder = s.onBind(copy);
            mBindings.put(conn, new Object[] {cn, s, copy});
            if (binder != null) conn.onServiceConnected(cn, binder);
        });
        return true;
    }

    void unbindService(android.content.ServiceConnection conn) {
        Object[] b = mBindings.remove(conn);
        if (b == null) throw new IllegalArgumentException("Service not registered: " + conn);
        Service s = (Service) b[1];
        if (!mBindings.values().stream().anyMatch(x -> x[1] == s)) {
            s.onUnbind((Intent) b[2]);  // the last client gone, with the intent it bound with
            stopService(s);
        }
    }

    private void stopAllServices() {
        for (Service s : new ArrayList<>(mServices.values())) stopService(s);
    }

    // ---------------------------------------------------------------- packages

    private final PackageManager mPackageManager = new PackageManager() {
        private void check(String packageName) throws NameNotFoundException {
            if (!mManifest.pkg.packageName.equals(packageName)) throw new NameNotFoundException(packageName);
        }

        @Override
        public PackageInfo getPackageInfo(String packageName, int flags) throws NameNotFoundException {
            check(packageName);
            PackageInfo p = mManifest.pkg;
            p.applicationInfo = mManifest.app;
            if ((flags & GET_ACTIVITIES) != 0) {
                p.activities = mManifest.activities.values().toArray(new ActivityInfo[0]);
            }
            return p;
        }

        @Override
        public ApplicationInfo getApplicationInfo(String packageName, int flags) throws NameNotFoundException {
            check(packageName);
            return mManifest.app;
        }

        @Override
        public ActivityInfo getActivityInfo(ComponentName component, int flags) throws NameNotFoundException {
            check(component.getPackageName());
            ActivityInfo a = mManifest.activity(component.getClassName());
            if (a == null) throw new NameNotFoundException(component.flattenToString());
            return a;
        }

        @Override
        public android.content.pm.ServiceInfo getServiceInfo(ComponentName component, int flags) throws NameNotFoundException {
            check(component.getPackageName());
            android.content.pm.ServiceInfo s = mManifest.services.get(component.getClassName());
            if (s == null) throw new NameNotFoundException(component.flattenToString());
            return s;
        }

        @Override
        public android.content.pm.ProviderInfo getProviderInfo(ComponentName component, int flags)
                throws NameNotFoundException {
            check(component.getPackageName());
            android.content.pm.ProviderInfo p = mManifest.providers.get(component.getClassName());
            if (p == null) throw new NameNotFoundException(component.flattenToString());
            return p;
        }

        @Override
        public android.content.pm.ProviderInfo resolveContentProvider(String authority, int flags) {
            for (android.content.pm.ProviderInfo p : mManifest.providers.values()) {
                if (p.authority != null && java.util.Arrays.asList(p.authority.split(";")).contains(authority)) {
                    return p;
                }
            }
            return null;
        }

        @Override
        public ActivityInfo getReceiverInfo(ComponentName component, int flags) throws NameNotFoundException {
            check(component.getPackageName());
            ActivityInfo r = mManifest.receivers.get(component.getClassName());
            if (r == null) throw new NameNotFoundException(component.flattenToString());
            return r;
        }

        @Override
        public List<ResolveInfo> queryIntentActivities(Intent intent, int flags) {
            List<ResolveInfo> out = new ArrayList<>();
            ResolveInfo r = resolveActivity(intent, flags);
            if (r != null) out.add(r);
            return out;
        }

        @Override
        public ResolveInfo resolveActivity(Intent intent, int flags) {
            ComponentName cn = intent.getComponent();
            ActivityInfo a = cn == null ? null : mManifest.activity(cn.getClassName());
            if (a == null && Intent.ACTION_MAIN.equals(intent.getAction())) {
                a = mManifest.activities.get(mManifest.launcherActivity);
            }
            if (a == null) return null;
            ResolveInfo r = new ResolveInfo();
            r.activityInfo = a;
            return r;
        }

        @Override
        public Intent getLaunchIntentForPackage(String packageName) {
            if (!mManifest.pkg.packageName.equals(packageName)) return null;
            return Intent.makeMainActivity(new ComponentName(packageName, mManifest.launcherActivity));
        }

        @Override
        public Drawable getDrawable(String packageName, int resid, ApplicationInfo appInfo) {
            return resid == 0 ? null : mBase.getResources().getDrawable(resid, null);
        }

        @Override
        public CharSequence getApplicationLabel(ApplicationInfo info) {
            return info.nonLocalizedLabel != null ? info.nonLocalizedLabel : info.packageName;
        }

        @Override
        public Resources getResourcesForApplication(ApplicationInfo app) throws NameNotFoundException {
            check(app.packageName);
            return mBase.getResources();
        }
    };

    PackageManager packageManager() { return mPackageManager; }

    // ---------------------------------------------------------------- manifest

    /**
     * Draws the app's launcher icon (the launcher activity's, else the application's) as a
     * 1024px Mac app icon: an adaptive icon is masked to the Mac's rounded square on its
     * 824px grid; any other icon keeps its own shape inside that square. Writes a PNG.
     */
    static void renderIcon(Resources res, Manifest manifest, String out) throws Exception {
        ActivityInfo launcher = manifest.launcherActivity == null ? null : manifest.activities.get(manifest.launcherActivity);
        int id = launcher != null && launcher.icon != 0 ? launcher.icon : manifest.app.icon;
        if (id == 0) throw new IllegalStateException("no launcher icon in the manifest");
        android.graphics.drawable.Drawable d = res.getDrawable(id, null);
        int size = 1024;
        int inset = 100;  // Apple's grid: an 824px body in a 1024px canvas
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(size, size,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
        android.graphics.RectF body = new android.graphics.RectF(inset, inset, size - inset, size - inset);
        if (d instanceof android.graphics.drawable.AdaptiveIconDrawable) {
            android.graphics.Path mask = new android.graphics.Path();
            mask.addRoundRect(body, 185, 185, android.graphics.Path.Direction.CW);
            canvas.clipPath(mask);
        }
        d.setBounds(inset, inset, size - inset, size - inset);
        d.draw(canvas);
        try (java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos);
        }
    }

    static Manifest readManifest(Resources res) throws Exception {
        Manifest m = new Manifest();
        try (XmlResourceParser p = res.getAssets().openXmlResourceParser("AndroidManifest.xml")) {
            ActivityInfo current = null;
            android.content.pm.ComponentInfo component = null;  // the service, provider or receiver being read
            boolean inApplication = false;
            boolean inFilter = false;
            boolean hasMain = false;
            boolean hasLauncher = false;
            List<ActivityInfo> launchers = new ArrayList<>();  // MAIN/LAUNCHER activities and aliases, in order
            int type;
            while ((type = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.START_TAG) {
                    String tag = p.getName();
                    if ("manifest".equals(tag)) {
                        m.pkg.packageName = p.getAttributeValue(null, "package");
                        m.app.packageName = m.pkg.packageName;
                        m.app.processName = m.pkg.packageName;
                        TypedArray a = res.obtainAttributes(p, MANIFEST_ATTRS);
                        m.pkg.versionCode = a.getIntAttr(Attrs.versionCode, 0);
                        m.pkg.versionName = a.getStringAttr(Attrs.versionName);
                        a.recycle();
                    } else if ("uses-sdk".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, SDK_ATTRS);
                        m.app.minSdkVersion = a.getIntAttr(Attrs.minSdkVersion, 1);
                        m.app.targetSdkVersion = a.getIntAttr(Attrs.targetSdkVersion, m.app.minSdkVersion);
                        a.recycle();
                    } else if ("application".equals(tag)) {
                        inApplication = true;
                        TypedArray a = res.obtainAttributes(p, APP_ATTRS);
                        m.app.className = className(m.pkg.packageName, a.getStringAttr(Attrs.name));
                        m.app.name = m.app.className;
                        m.app.nonLocalizedLabel = a.getTextAttr(Attrs.label);
                        m.app.labelRes = a.getResourceIdAttr(Attrs.label, 0);
                        m.app.theme = a.getResourceIdAttr(Attrs.theme, 0);
                        m.app.icon = a.getResourceIdAttr(Attrs.icon, 0);
                        a.recycle();
                    } else if ("activity".equals(tag) || "activity-alias".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, ACTIVITY_ATTRS);
                        current = new ActivityInfo();
                        current.packageName = m.pkg.packageName;
                        current.applicationInfo = m.app;
                        current.name = className(m.pkg.packageName, a.getStringAttr(Attrs.name));
                        current.nonLocalizedLabel = a.getTextAttr(Attrs.label);
                        current.labelRes = a.getResourceIdAttr(Attrs.label, 0);
                        current.theme = a.getResourceIdAttr(Attrs.theme, 0);
                        current.icon = a.getResourceIdAttr(Attrs.icon, 0);
                        current.launchMode = a.getIntAttr(Attrs.launchMode, 0);
                        current.screenOrientation = a.getIntAttr(Attrs.screenOrientation, -1);
                        current.configChanges = a.getIntAttr(Attrs.configChanges, 0);
                        current.parentActivityName = className(m.pkg.packageName, a.getStringAttr(Attrs.parentActivityName));
                        current.enabled = a.getBooleanAttr(Attrs.enabled, true);
                        current.targetActivity = className(m.pkg.packageName, a.getStringAttr(Attrs.targetActivity));
                        a.recycle();
                        if ("activity-alias".equals(tag) && current.name != null && current.targetActivity != null) {
                            m.aliases.put(current.name, current.targetActivity);
                        } else if ("activity".equals(tag) && current.name != null) {
                            m.activities.put(current.name, current);
                        }
                    } else if ("uses-library".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, NAME_ATTRS);
                        String library = a.getStringAttr(Attrs.name);
                        a.recycle();
                        if (library != null) m.usesLibraries.add(library);
                    } else if ("service".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, APP_ATTRS);
                        android.content.pm.ServiceInfo s = new android.content.pm.ServiceInfo();
                        s.packageName = m.pkg.packageName;
                        s.applicationInfo = m.app;
                        s.name = className(m.pkg.packageName, a.getStringAttr(Attrs.name));
                        a.recycle();
                        if (s.name != null) m.services.put(s.name, s);
                        component = s;
                    } else if ("provider".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, PROVIDER_ATTRS);
                        android.content.pm.ProviderInfo pi = new android.content.pm.ProviderInfo();
                        pi.packageName = m.pkg.packageName;
                        pi.applicationInfo = m.app;
                        pi.name = className(m.pkg.packageName, a.getStringAttr(Attrs.name));
                        pi.authority = a.getStringAttr(Attrs.authorities);
                        pi.exported = a.getBooleanAttr(Attrs.exported, false);
                        pi.enabled = a.getBooleanAttr(Attrs.enabled, true);
                        pi.initOrder = a.getIntAttr(Attrs.initOrder, 0);
                        pi.grantUriPermissions = a.getBooleanAttr(Attrs.grantUriPermissions, false);
                        pi.multiprocess = a.getBooleanAttr(Attrs.multiprocess, false);
                        a.recycle();
                        if (pi.name != null) m.providers.put(pi.name, pi);
                        component = pi;
                    } else if ("receiver".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, PROVIDER_ATTRS);
                        ActivityInfo r = new ActivityInfo();
                        r.packageName = m.pkg.packageName;
                        r.applicationInfo = m.app;
                        r.name = className(m.pkg.packageName, a.getStringAttr(Attrs.name));
                        r.exported = a.getBooleanAttr(Attrs.exported, false);
                        r.enabled = a.getBooleanAttr(Attrs.enabled, true);
                        a.recycle();
                        if (r.name != null) m.receivers.put(r.name, r);
                        component = r;
                    } else if ("meta-data".equals(tag)) {
                        TypedArray a = res.obtainAttributes(p, META_ATTRS);
                        String name = a.getStringAttr(Attrs.name);
                        // A component's own meta-data, else the application's.
                        android.content.pm.PackageItemInfo owner = current != null ? current : component;
                        Bundle target;
                        if (owner != null) {
                            if (owner.metaData == null) owner.metaData = new Bundle();
                            target = owner.metaData;
                        } else if (inApplication) {
                            if (m.app.metaData == null) m.app.metaData = new Bundle();
                            target = m.app.metaData;
                        } else {
                            target = null;
                        }
                        if (target != null && name != null) {
                            int resource = a.getResourceIdAttr(Attrs.resource, 0);
                            if (resource != 0) target.putInt(name, resource);
                            else if (a.hasAttr(Attrs.value)) putMetaValue(target, name, a);
                        }
                        a.recycle();
                    } else if ("intent-filter".equals(tag)) {
                        inFilter = true;
                        hasMain = false;
                        hasLauncher = false;
                    } else if (inFilter && ("action".equals(tag) || "category".equals(tag))) {
                        TypedArray a = res.obtainAttributes(p, NAME_ATTRS);
                        String name = a.getStringAttr(Attrs.name);
                        a.recycle();
                        hasMain |= Intent.ACTION_MAIN.equals(name);
                        hasLauncher |= Intent.CATEGORY_LAUNCHER.equals(name);
                    }
                } else if (type == XmlPullParser.END_TAG) {
                    String tag = p.getName();
                    if ("intent-filter".equals(tag)) {
                        inFilter = false;
                        if (hasMain && hasLauncher && current != null) {
                            launchers.add(current);
                        }
                    } else if ("activity".equals(tag) || "activity-alias".equals(tag)) {
                        current = null;
                    } else if ("service".equals(tag) || "provider".equals(tag) || "receiver".equals(tag)) {
                        component = null;
                    } else if ("application".equals(tag)) {
                        inApplication = false;
                    }
                }
            }
            m.launcherActivity = launcherActivity(m, launchers);
        }
        if (m.pkg.packageName == null) {
            throw new IllegalStateException("AndroidManifest.xml has no package");
        }
        for (ActivityInfo info : m.activities.values()) {
            if (info.parentActivityName == null && info.metaData != null) {
                info.parentActivityName = className(m.pkg.packageName,
                        info.metaData.getString("android.support.PARENT_ACTIVITY"));
            }
        }
        return m;
    }

    /**
     * The activity the app starts with: the first enabled MAIN/LAUNCHER activity or
     * activity-alias (an alias starts its android:targetActivity). When every one is disabled
     * (apps that switch launcher icons at run time ship their aliases disabled and enable one
     * from code), the first one, as the launcher's default entry would start it.
     */
    private static String launcherActivity(Manifest m, List<ActivityInfo> launchers) {
        String fallback = null;
        for (ActivityInfo info : launchers) {
            String target = m.aliases.containsKey(info.name) ? m.aliases.get(info.name) : info.name;
            if (!m.activities.containsKey(target)) continue;
            if (info.enabled) return target;
            if (fallback == null) fallback = target;
        }
        return fallback;
    }

    /** A meta-data android:value: string, int, boolean or float, as PackageParser stores them. */
    private static void putMetaValue(Bundle target, String name, TypedArray a) {
        android.util.TypedValue v = a.peekValue(a.indexOfAttr(Attrs.value));
        if (v == null) return;
        if (v.type == android.util.TypedValue.TYPE_STRING) {
            target.putString(name, v.string == null ? null : v.string.toString());
        } else if (v.type == android.util.TypedValue.TYPE_INT_BOOLEAN) {
            target.putBoolean(name, v.data != 0);
        } else if (v.type == android.util.TypedValue.TYPE_FLOAT) {
            target.putFloat(name, Float.intBitsToFloat(v.data));
        } else if (v.type >= android.util.TypedValue.TYPE_FIRST_INT && v.type <= android.util.TypedValue.TYPE_LAST_INT) {
            target.putInt(name, v.data);
        }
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

    /** "Outer: message", plus the innermost cause when there is one (as the native side does). */
    private static String sApkPath;  // the running APK (main's first argument)

    private static String describe(Throwable e) {
        Throwable root = e;
        for (int depth = 0; depth < 16 && root.getCause() != null && root.getCause() != root; depth++) {
            root = root.getCause();
        }
        String text = root == e ? e.toString() : e + "\nCaused by: " + root;
        String nativeLib = shippedNativeLibrary(root);
        return nativeLib == null ? text
                : "This app uses Android native code (" + nativeLib + "), which Denizen cannot run yet.\n" + text;
    }

    /**
     * For an UnsatisfiedLinkError naming a library the APK ships (lib/<abi>/libX.so): that file
     * name. Lane J runs an app's Java and Kotlin code; Android native libraries do not load here.
     */
    private static String shippedNativeLibrary(Throwable t) {
        if (!(t instanceof UnsatisfiedLinkError) || t.getMessage() == null || sApkPath == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"lib([^\"/]+?)\\.(?:dylib|so)\"").matcher(t.getMessage());
        if (!m.find()) return null;
        String file = "lib" + m.group(1) + ".so";
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(sApkPath)) {
            java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.startsWith("lib/") && name.endsWith("/" + file)) return file;
            }
        } catch (java.io.IOException ignored) {
            // an unreadable APK: report the error as it is
        }
        return null;
    }

    private static native void nativeOpenUrl(String url);
    private static native void nativeSetAppName(String name);
    private static native void nativeStopApp(String reason);
}
