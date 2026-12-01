package android.net.http;

import com.android.internal.net.tls.DzTrustManager;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.List;
import javax.net.ssl.X509TrustManager;

/**
 * X509TrustManager extensions: the verified chain (leaf to trust anchor) for certificate
 * pinning, as OkHttp's certificate chain cleaner on Android uses it. Works with the platform's
 * trust manager, or any trust manager with the same checkServerTrusted(chain, authType, host)
 * method Android's has; others are rejected with IllegalArgumentException, as on Android.
 */
public class X509TrustManagerExtensions {
    private final DzTrustManager mPlatform;  // or null, with mCheckServerTrusted
    private final X509TrustManager mDelegate;
    private final Method mCheckServerTrusted;

    public X509TrustManagerExtensions(X509TrustManager tm) throws IllegalArgumentException {
        if (tm instanceof DzTrustManager) {
            mPlatform = (DzTrustManager) tm;
            mDelegate = null;
            mCheckServerTrusted = null;
            return;
        }
        if (tm == null) throw new IllegalArgumentException("tm == null");
        Method method;
        try {
            method = tm.getClass().getMethod("checkServerTrusted", X509Certificate[].class, String.class, String.class);
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException("Required method checkServerTrusted(X509Certificate[], String, String) "
                    + "missing from " + tm.getClass().getName());
        }
        if (!List.class.isAssignableFrom(method.getReturnType())) {
            throw new IllegalArgumentException("checkServerTrusted(X509Certificate[], String, String) of "
                    + tm.getClass().getName() + " does not return a List");
        }
        mPlatform = null;
        mDelegate = tm;
        mCheckServerTrusted = method;
    }

    @SuppressWarnings("unchecked")
    public List<X509Certificate> checkServerTrusted(X509Certificate[] chain, String authType, String host)
            throws CertificateException {
        if (mPlatform != null) return mPlatform.checkServerTrusted(chain, authType, host);
        try {
            return (List<X509Certificate>) mCheckServerTrusted.invoke(mDelegate, chain, authType, host);
        } catch (IllegalAccessException e) {
            throw new CertificateException("Failed to call checkServerTrusted", e);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CertificateException) throw (CertificateException) cause;
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            throw new CertificateException("checkServerTrusted failed", cause);
        }
    }

    /** No user-added CA store here: nothing is user-added. */
    public boolean isUserAddedCertificate(X509Certificate cert) {
        return false;
    }

    /** One trust configuration for every host (no network security config domains). */
    public boolean isSameTrustConfiguration(String hostname1, String hostname2) {
        return true;
    }
}
