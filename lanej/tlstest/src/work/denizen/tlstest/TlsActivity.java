package work.denizen.tlstest;

import android.app.Activity;
import android.net.http.X509TrustManagerExtensions;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.DefaultHttpClient;
import org.apache.http.util.EntityUtils;

/**
 * Runs HTTPS checks on a background thread and logs each as "tls: <name>: ok|FAIL ...", then a
 * summary line. Internet checks run unless -Ddenizen.tlstest.offline=1. With
 * -Ddenizen.tlstest.local=https://localhost:PORT/ and -Ddenizen.tlstest.ca=<PEM file>, checks
 * against a local server whose certificate that CA issued (build-j2.sh starts one).
 */
public class TlsActivity extends Activity {
    private static final int TIMEOUT_MS = 15000;

    private final Handler mMain = new Handler(Looper.getMainLooper());
    private TextView mText;
    private int mPassed;
    private int mFailed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mText = new TextView(this);
        mText.setTextSize(12);
        mText.setPadding(16, 16, 16, 16);
        mText.setText("TLS checks running...\n");
        ScrollView scroll = new ScrollView(this);
        scroll.addView(mText);
        setContentView(scroll);
        new Thread(this::runAll, "tls-checks").start();
    }

    private interface Check {
        String run() throws Exception;
    }

    private void check(String name, Check check) {
        String line;
        try {
            line = "tls: " + name + ": ok " + check.run();
            mPassed++;
        } catch (Throwable t) {
            line = "tls: " + name + ": FAIL " + t;
            mFailed++;
            t.printStackTrace();
        }
        show(line);
    }

    private void show(String line) {
        System.out.println(line);
        mMain.post(() -> mText.append(line + "\n"));
    }

    private void runAll() {
        String local = System.getProperty("denizen.tlstest.local");
        if (local != null) localChecks(local, System.getProperty("denizen.tlstest.ca"));
        if (!"1".equals(System.getProperty("denizen.tlstest.offline"))) internetChecks();
        show("tls: done: " + mPassed + " passed, " + mFailed + " failed");
    }

    // ---- against a local server (hermetic)

    private void localChecks(String url, String caPath) {
        check("local: default trust rejects a private CA", () -> {
            try {
                fetch(url, null);
            } catch (SSLHandshakeException e) {
                if (!(e.getCause() instanceof CertificateException)) throw new AssertionError("cause " + e.getCause(), e);
                return e.getMessage();
            }
            throw new AssertionError("connected");
        });
        check("local: a TrustManagerFactory from a KeyStore with the CA trusts it", () -> {
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);
            try (InputStream in = new FileInputStream(caPath)) {
                ks.setCertificateEntry("ca", CertificateFactory.getInstance("X.509").generateCertificate(in));
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, tmf.getTrustManagers(), null);
            String body = fetch(url, context);
            if (!body.contains("denizen local tls")) throw new AssertionError("body " + body);
            return "body " + body.trim();
        });
        check("local: SSLSocket, twice: the second connection resumes the session", () -> {
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(null, null);
            try (InputStream in = new FileInputStream(caPath)) {
                ks.setCertificateEntry("ca", CertificateFactory.getInstance("X.509").generateCertificate(in));
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ks);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, tmf.getTrustManagers(), null);
            URL u = new URL(url);
            String[] sessions = new String[2];
            for (int i = 0; i < 2; i++) {
                SSLSocket s = (SSLSocket) context.getSocketFactory().createSocket(u.getHost(), u.getPort());
                try {
                    s.setSoTimeout(TIMEOUT_MS);
                    s.getOutputStream().write(("GET " + u.getPath() + " HTTP/1.0\r\n\r\n").getBytes("US-ASCII"));
                    String reply = new String(readAll(s.getInputStream()), "UTF-8");  // reading takes in the session ticket
                    if (!reply.contains("denizen local tls")) throw new AssertionError("reply " + reply);
                    sessions[i] = s.getSession().toString();
                } finally {
                    s.close();
                }
            }
            if (!sessions[0].contains(", new") || !sessions[1].contains(", resumed")) {
                throw new AssertionError(sessions[0] + " then " + sessions[1]);
            }
            return sessions[1];
        });
        check("local: a trust-all X509TrustManager is honoured", () -> {
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, new TrustManager[] {new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String authType) {}
                @Override public void checkServerTrusted(X509Certificate[] chain, String authType) {}
                @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            }}, null);
            return "body " + fetch(url, context).trim();
        });
    }

    // ---- against the internet

    private void internetChecks() {
        check("HttpsURLConnection https://example.com", () -> {
            HttpsURLConnection c = open("https://example.com/", null);
            String body = read(c);
            if (c.getResponseCode() != 200 || !body.contains("Example Domain")) throw new AssertionError(c.getResponseCode() + " " + body);
            return c.getResponseCode() + ", " + body.length() + " bytes, " + c.getCipherSuite() + ", peer "
                    + ((X509Certificate) c.getServerCertificates()[0]).getSubjectX500Principal().getName();
        });
        check("HttpsURLConnection https://www.google.com", () -> {
            HttpsURLConnection c = open("https://www.google.com/", null);
            String body = read(c);
            if (c.getResponseCode() != 200 || !body.toLowerCase().contains("<html")) throw new AssertionError(c.getResponseCode() + " " + body);
            return c.getResponseCode() + ", " + body.length() + " bytes, " + c.getCipherSuite();
        });
        check("expired.badssl.com is rejected", () -> expectHandshakeFailure("https://expired.badssl.com/"));
        check("self-signed.badssl.com is rejected", () -> expectHandshakeFailure("https://self-signed.badssl.com/"));
        check("untrusted-root.badssl.com is rejected", () -> expectHandshakeFailure("https://untrusted-root.badssl.com/"));
        check("wrong.host.badssl.com fails hostname verification", () -> {
            try {
                fetch("https://wrong.host.badssl.com/", null);
            } catch (SSLPeerUnverifiedException e) {
                return e.getMessage();
            }
            throw new AssertionError("connected");
        });
        check("SSLSocket to example.com:443 (TLS 1.3, ALPN, SNI)", () -> {
            SSLSocket s = (SSLSocket) SSLContext.getDefault().getSocketFactory().createSocket("example.com", 443);
            try {
                s.setSoTimeout(TIMEOUT_MS);
                s.getClass().getMethod("setAlpnProtocols", byte[].class).invoke(s, (Object) new byte[] {
                        2, 'h', '2', 8, 'h', 't', 't', 'p', '/', '1', '.', '1'});
                s.startHandshake();
                String alpn = new String((byte[]) s.getClass().getMethod("getAlpnSelectedProtocol").invoke(s), "US-ASCII");
                OutputStream out = s.getOutputStream();
                String protocol = s.getSession().getProtocol();
                if (!alpn.equals("h2") && !alpn.equals("http/1.1")) throw new AssertionError("alpn " + alpn);
                if (alpn.equals("http/1.1")) {
                    out.write("GET / HTTP/1.1\r\nHost: example.com\r\nConnection: close\r\n\r\n".getBytes("US-ASCII"));
                    String reply = new String(readAll(s.getInputStream()), "UTF-8");
                    if (!reply.startsWith("HTTP/1.1 200")) throw new AssertionError(reply);
                }
                return protocol + ", " + s.getSession().getCipherSuite() + ", ALPN " + alpn;
            } finally {
                s.close();
            }
        });
        check("TrustManagerFactory default + X509TrustManagerExtensions", () -> {
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init((KeyStore) null);
            X509TrustManager tm = (X509TrustManager) tmf.getTrustManagers()[0];
            HttpsURLConnection c = open("https://www.google.com/", null);
            read(c);
            Certificate[] served = c.getServerCertificates();
            X509Certificate[] chain = new X509Certificate[served.length];
            for (int i = 0; i < served.length; i++) chain[i] = (X509Certificate) served[i];
            List<X509Certificate> verified = new X509TrustManagerExtensions(tm).checkServerTrusted(chain, "GENERIC", "www.google.com");
            return served.length + " served, " + verified.size() + " verified, root "
                    + verified.get(verified.size() - 1).getSubjectX500Principal().getName() + ", "
                    + tm.getAcceptedIssuers().length + " accepted issuers";
        });
        check("KeyStore AndroidCAStore lists the system roots", () -> {
            KeyStore ks = KeyStore.getInstance("AndroidCAStore");
            ks.load(null, null);
            String first = ks.aliases().nextElement();
            if (ks.size() < 50 || !first.startsWith("system:")) throw new AssertionError(ks.size() + " " + first);
            return ks.size() + " roots, e.g. " + first;
        });
        check("Apache HttpClient (org.apache.http.legacy) https://example.com", () -> {
            DefaultHttpClient client = new DefaultHttpClient();
            HttpResponse response = client.execute(new HttpGet("https://example.com/"));
            String body = EntityUtils.toString(response.getEntity());
            client.getConnectionManager().shutdown();
            if (response.getStatusLine().getStatusCode() != 200 || !body.contains("Example Domain")) {
                throw new AssertionError(response.getStatusLine() + " " + body);
            }
            return response.getStatusLine() + ", " + body.length() + " bytes";
        });
        check("a second request to example.com (pooled connection or resumed session)", () -> {
            HttpsURLConnection c = open("https://example.com/", null);
            String body = read(c);
            return c.getResponseCode() + ", " + body.length() + " bytes";
        });
    }

    private String expectHandshakeFailure(String url) throws Exception {
        try {
            fetch(url, null);
        } catch (SSLHandshakeException e) {
            if (!(e.getCause() instanceof CertificateException)) throw new AssertionError("cause " + e.getCause(), e);
            return e.getMessage();
        }
        throw new AssertionError("connected");
    }

    private static HttpsURLConnection open(String url, SSLContext context) throws IOException {
        HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(TIMEOUT_MS);
        c.setReadTimeout(TIMEOUT_MS);
        if (context != null) {
            c.setSSLSocketFactory(context.getSocketFactory());
            c.setHostnameVerifier((host, session) -> true);  // local: the certificate names localhost
        }
        return c;
    }

    private static String fetch(String url, SSLContext context) throws IOException {
        HttpsURLConnection c = open(url, context);
        try {
            return read(c);
        } finally {
            // Android's okhttp holds the socket of a body read to the end of the stream (an
            // HTTP/1.0 reply, as the local server's) until disconnect.
            c.disconnect();
        }
    }

    private static String read(HttpsURLConnection c) throws IOException {
        try (InputStream in = c.getInputStream()) {
            return new String(readAll(in), "UTF-8");
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }
}
