package android.app;

import android.content.res.AssetManager;
import android.content.res.Attrs;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import java.io.File;
import org.xmlpull.v1.XmlPullParser;

/**
 * Runs one APK in this process: reads its manifest, creates the Application
 * and the launcher Activity, and drives them on the main thread. The aom-art
 * launcher calls main() after JNI_CreateJavaVM, with the APK on the class path.
 * @hide
 */
public final class ActivityThread {
    private static final String TAG = "ActivityThread";
    private static final int DEFAULT_WIDTH = 480;
    private static final int DEFAULT_HEIGHT = 800;

    /** What the manifest says this process should run. */
    static final class Manifest {
        String packageName;
        String applicationClass;
        CharSequence applicationLabel;
        String launcherActivity;
        CharSequence activityLabel;
    }

    private ActivityThread() {}

    /** args: [0] APK path, [1] the directory holding every app's data (<pkg>/data inside). */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            throw new IllegalArgumentException("usage: ActivityThread <apk> <data-dir>");
        }
        Looper.prepareMainLooper();

        DisplayMetrics metrics = new DisplayMetrics();
        metrics.setToDefaults();
        metrics.widthPixels = DEFAULT_WIDTH;
        metrics.heightPixels = DEFAULT_HEIGHT;
        Resources resources = new Resources(new AssetManager(args[0]), metrics);
        Manifest manifest = readManifest(resources);
        if (manifest.launcherActivity == null) {
            throw new IllegalStateException("No MAIN/LAUNCHER activity in " + args[0]);
        }

        ClassLoader loader = ClassLoader.getSystemClassLoader();
        ContextImpl base = new ContextImpl(resources, manifest.packageName, loader,
                new File(args[1], manifest.packageName + "/data"));

        Application app = manifest.applicationClass == null
                ? new Application()
                : (Application) loader.loadClass(manifest.applicationClass).newInstance();
        base.setApplicationContext(app);
        app.attach(base);
        app.onCreate();

        Activity activity = (Activity) loader.loadClass(manifest.launcherActivity).newInstance();
        CharSequence title = manifest.activityLabel != null ? manifest.activityLabel
                : manifest.applicationLabel != null ? manifest.applicationLabel
                : manifest.packageName;
        activity.attach(base, app, title);
        activity.getViewRoot().open(title.toString(), DEFAULT_WIDTH, DEFAULT_HEIGHT, null);
        activity.performCreate(null);
        activity.performStart();
        activity.performResume();
        Log.i(TAG, "resumed " + manifest.launcherActivity);

        activity.getViewRoot().runUntilClosed();

        activity.performPause();
        activity.performStop();
        activity.performDestroy();
        app.onTerminate();
        Log.i(TAG, "destroyed " + manifest.launcherActivity);
    }

    static Manifest readManifest(Resources res) throws Exception {
        Manifest m = new Manifest();
        try (XmlResourceParser p = res.getAssets().openXmlResourceParser("AndroidManifest.xml")) {
            String currentActivity = null;
            CharSequence currentLabel = null;
            boolean inFilter = false;
            boolean hasMain = false;
            boolean hasLauncher = false;
            int type;
            while ((type = p.next()) != XmlPullParser.END_DOCUMENT) {
                if (type == XmlPullParser.START_TAG) {
                    String tag = p.getName();
                    if ("manifest".equals(tag)) {
                        m.packageName = p.getAttributeValue(null, "package");
                    } else if ("application".equals(tag)) {
                        m.applicationClass = className(m.packageName, stringAttr(res, p, Attrs.NAME));
                        m.applicationLabel = labelAttr(res, p);
                    } else if ("activity".equals(tag) || "activity-alias".equals(tag)) {
                        currentActivity = className(m.packageName, stringAttr(res, p, Attrs.NAME));
                        currentLabel = labelAttr(res, p);
                    } else if ("intent-filter".equals(tag)) {
                        inFilter = true;
                        hasMain = false;
                        hasLauncher = false;
                    } else if (inFilter && "action".equals(tag)) {
                        hasMain |= "android.intent.action.MAIN".equals(stringAttr(res, p, Attrs.NAME));
                    } else if (inFilter && "category".equals(tag)) {
                        hasLauncher |= "android.intent.category.LAUNCHER"
                                .equals(stringAttr(res, p, Attrs.NAME));
                    }
                } else if (type == XmlPullParser.END_TAG) {
                    String tag = p.getName();
                    if ("intent-filter".equals(tag)) {
                        inFilter = false;
                        if (hasMain && hasLauncher && m.launcherActivity == null) {
                            m.launcherActivity = currentActivity;
                            m.activityLabel = currentLabel;
                        }
                    } else if ("activity".equals(tag) || "activity-alias".equals(tag)) {
                        currentActivity = null;
                        currentLabel = null;
                    }
                }
            }
        }
        if (m.packageName == null) {
            throw new IllegalStateException("AndroidManifest.xml has no package");
        }
        return m;
    }

    private static String stringAttr(Resources res, XmlResourceParser p, int attr) {
        TypedValue v = new TypedValue();
        if (res.resolveAttribute(p, attr, v) && v.string != null) {
            return v.string.toString();
        }
        return null;
    }

    private static CharSequence labelAttr(Resources res, XmlResourceParser p) {
        TypedValue v = new TypedValue();
        if (res.resolveAttribute(p, Attrs.LABEL, v) && v.string != null) {
            return v.string;
        }
        return null;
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
}
