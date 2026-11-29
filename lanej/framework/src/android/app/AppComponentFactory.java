package android.app;

import android.content.BroadcastReceiver;
import android.content.ContentProvider;
import android.content.Intent;

/** Creates an app's components; an app may name its own in the manifest. */
public class AppComponentFactory {
    public AppComponentFactory() {}

    public ClassLoader instantiateClassLoader(ClassLoader cl, android.content.pm.ApplicationInfo aInfo) { return cl; }

    public Application instantiateApplication(ClassLoader cl, String className) throws ReflectiveOperationException {
        return (Application) cl.loadClass(className).getDeclaredConstructor().newInstance();
    }

    public Activity instantiateActivity(ClassLoader cl, String className, Intent intent) throws ReflectiveOperationException {
        return (Activity) cl.loadClass(className).getDeclaredConstructor().newInstance();
    }

    public BroadcastReceiver instantiateReceiver(ClassLoader cl, String className, Intent intent) throws ReflectiveOperationException {
        return (BroadcastReceiver) cl.loadClass(className).getDeclaredConstructor().newInstance();
    }

    public Service instantiateService(ClassLoader cl, String className, Intent intent) throws ReflectiveOperationException {
        return (Service) cl.loadClass(className).getDeclaredConstructor().newInstance();
    }

    public ContentProvider instantiateProvider(ClassLoader cl, String className) throws ReflectiveOperationException {
        return (ContentProvider) cl.loadClass(className).getDeclaredConstructor().newInstance();
    }
}
