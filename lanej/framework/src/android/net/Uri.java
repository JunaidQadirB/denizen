package android.net;

import android.os.Parcel;
import android.os.Parcelable;
import java.io.File;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * An immutable URI reference, parsed leniently as Android does: scheme, then
 * either an opaque part or //authority/path?query, then #fragment. Getters
 * return decoded values; getEncoded* return them as written.
 */
public final class Uri implements Parcelable, Comparable<Uri> {
    public static final Uri EMPTY = new Uri("");
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    private final String mUri;
    private final String mScheme;
    private final String mSsp;       // everything between "scheme:" and "#", encoded
    private final String mAuthority;  // encoded, null when absent
    private final String mPath;       // encoded, never null for hierarchical URIs
    private final String mQuery;      // encoded, null when absent
    private final String mFragment;   // encoded, null when absent

    private Uri(String uri) {
        mUri = uri;
        int hash = uri.indexOf('#');
        mFragment = hash >= 0 ? uri.substring(hash + 1) : null;
        String rest = hash >= 0 ? uri.substring(0, hash) : uri;
        int colon = schemeEnd(rest);
        mScheme = colon > 0 ? rest.substring(0, colon) : null;
        mSsp = colon > 0 ? rest.substring(colon + 1) : rest;
        if (mScheme != null && !mSsp.startsWith("/")) {
            mAuthority = null;
            mPath = null;
            mQuery = null;
            return;
        }
        String hier = mSsp;
        int q = hier.indexOf('?');
        mQuery = q >= 0 ? hier.substring(q + 1) : null;
        if (q >= 0) hier = hier.substring(0, q);
        if (hier.startsWith("//")) {
            int slash = hier.indexOf('/', 2);
            mAuthority = slash >= 0 ? hier.substring(2, slash) : hier.substring(2);
            mPath = slash >= 0 ? hier.substring(slash) : "";
        } else {
            mAuthority = null;
            mPath = hier;
        }
    }

    /** Index of the scheme's ':' (a letter followed by letters, digits, '+', '-', '.'), or -1. */
    private static int schemeEnd(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ':') return i;
            boolean ok = Character.isLetter(c) || (i > 0 && (Character.isDigit(c) || c == '+' || c == '-' || c == '.'));
            if (!ok) return -1;
        }
        return -1;
    }

    public static Uri parse(String uriString) {
        if (uriString == null) throw new NullPointerException("uriString");
        return new Uri(uriString);
    }

    public static Uri fromFile(File file) {
        if (file == null) throw new NullPointerException("file");
        return new Builder().scheme("file").authority("").path(file.getAbsolutePath()).build();
    }

    public static Uri fromParts(String scheme, String ssp, String fragment) {
        return new Uri(scheme + ":" + encode(ssp, "@:/?&=+$,;") + (fragment == null ? "" : "#" + encode(fragment)));
    }

    public static Uri withAppendedPath(Uri baseUri, String pathSegment) {
        return baseUri.buildUpon().appendEncodedPath(pathSegment).build();
    }

    public String getScheme() { return mScheme; }
    public String getSchemeSpecificPart() { return decode(mSsp); }
    public String getEncodedSchemeSpecificPart() { return mSsp; }
    public boolean isHierarchical() { return mScheme == null || mSsp.startsWith("/"); }
    public boolean isOpaque() { return !isHierarchical(); }
    public boolean isRelative() { return mScheme == null; }
    public boolean isAbsolute() { return mScheme != null; }
    public String getAuthority() { return decode(mAuthority); }
    public String getEncodedAuthority() { return mAuthority; }
    public String getPath() { return decode(mPath); }
    public String getEncodedPath() { return mPath; }
    public String getQuery() { return decode(mQuery); }
    public String getEncodedQuery() { return mQuery; }
    public String getFragment() { return decode(mFragment); }
    public String getEncodedFragment() { return mFragment; }

    public String getUserInfo() {
        if (mAuthority == null) return null;
        int at = mAuthority.lastIndexOf('@');
        return at >= 0 ? decode(mAuthority.substring(0, at)) : null;
    }

    public String getHost() {
        if (mAuthority == null) return null;
        String host = mAuthority.substring(mAuthority.lastIndexOf('@') + 1);
        if (host.startsWith("[")) {
            int end = host.indexOf(']');
            return end > 0 ? host.substring(0, end + 1) : host;
        }
        int colon = host.lastIndexOf(':');
        return decode(colon >= 0 ? host.substring(0, colon) : host);
    }

    public int getPort() {
        if (mAuthority == null) return -1;
        String host = mAuthority.substring(mAuthority.lastIndexOf('@') + 1);
        int colon = host.lastIndexOf(':');
        if (colon < 0 || host.lastIndexOf(']') > colon) return -1;
        try {
            return Integer.parseInt(host.substring(colon + 1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public List<String> getPathSegments() {
        if (mPath == null) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        for (String s : mPath.split("/")) {
            if (!s.isEmpty()) out.add(decode(s));
        }
        return Collections.unmodifiableList(out);
    }

    public String getLastPathSegment() {
        List<String> segments = getPathSegments();
        return segments.isEmpty() ? null : segments.get(segments.size() - 1);
    }

    public Set<String> getQueryParameterNames() {
        if (isOpaque()) throw new UnsupportedOperationException("This isn't a hierarchical URI.");
        Set<String> names = new LinkedHashSet<>();
        if (mQuery == null) return Collections.unmodifiableSet(names);
        for (String pair : mQuery.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            names.add(decode(eq >= 0 ? pair.substring(0, eq) : pair));
        }
        return Collections.unmodifiableSet(names);
    }

    public List<String> getQueryParameters(String key) {
        if (isOpaque()) throw new UnsupportedOperationException("This isn't a hierarchical URI.");
        List<String> values = new ArrayList<>();
        if (mQuery == null) return values;
        for (String pair : mQuery.split("&")) {
            int eq = pair.indexOf('=');
            String name = decode(eq >= 0 ? pair.substring(0, eq) : pair);
            if (name.equals(key)) values.add(eq >= 0 ? decodeQuery(pair.substring(eq + 1)) : "");
        }
        return Collections.unmodifiableList(values);
    }

    public String getQueryParameter(String key) {
        List<String> values = getQueryParameters(key);
        return values.isEmpty() ? null : values.get(0);
    }

    public boolean getBooleanQueryParameter(String key, boolean defaultValue) {
        String flag = getQueryParameter(key);
        if (flag == null) return defaultValue;
        flag = flag.toLowerCase(Locale.ROOT);
        return !"false".equals(flag) && !"0".equals(flag);
    }

    public Uri normalizeScheme() {
        if (mScheme == null) return this;
        String lower = mScheme.toLowerCase(Locale.ROOT);
        return lower.equals(mScheme) ? this : parse(lower + mUri.substring(mScheme.length()));
    }

    public Builder buildUpon() {
        Builder b = new Builder().scheme(mScheme);
        if (isOpaque()) return b.encodedOpaquePart(mSsp).encodedFragment(mFragment);
        return b.encodedAuthority(mAuthority).encodedPath(mPath).encodedQuery(mQuery).encodedFragment(mFragment);
    }

    @Override public String toString() { return mUri; }
    @Override public boolean equals(Object o) { return o instanceof Uri && mUri.equals(((Uri) o).mUri); }
    @Override public int hashCode() { return mUri.hashCode(); }
    @Override public int compareTo(Uri other) { return mUri.compareTo(other.mUri); }

    // ---------------------------------------------------------------- encoding

    /** Percent-encodes everything but unreserved characters (A-Z a-z 0-9 _-!.~'()*). */
    public static String encode(String s) {
        return encode(s, null);
    }

    public static String encode(String s, String allow) {
        if (s == null) return null;
        StringBuilder sb = null;
        byte[] bytes;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || "_-!.~'()*".indexOf(c) >= 0 || (allow != null && allow.indexOf(c) >= 0);
            if (ok) {
                if (sb != null) sb.append(c);
                continue;
            }
            if (sb == null) sb = new StringBuilder(s.substring(0, i));
            int end = i + 1;
            if (Character.isHighSurrogate(c) && end < s.length()) end++;
            try {
                bytes = s.substring(i, end).getBytes("UTF-8");
            } catch (UnsupportedEncodingException e) {
                throw new AssertionError(e);
            }
            for (byte b : bytes) sb.append('%').append(HEX[(b >> 4) & 0xf]).append(HEX[b & 0xf]);
            i = end - 1;
        }
        return sb == null ? s : sb.toString();
    }

    /** Decodes %XX escapes (UTF-8); '+' stays '+'. */
    public static String decode(String s) {
        if (s == null) return null;
        if (s.indexOf('%') < 0) return s;
        try {
            return URLDecoder.decode(s.replace("+", "%2B"), "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return s;
        }
    }

    private static String decodeQuery(String s) {
        return decode(s.replace('+', ' '));
    }

    // ---------------------------------------------------------------- parcel

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel out, int flags) { out.writeString(mUri); }

    public static void writeToParcel(Parcel out, Uri uri) {
        out.writeString(uri == null ? null : uri.mUri);
    }

    public static final Creator<Uri> CREATOR = new Creator<Uri>() {
        @Override public Uri createFromParcel(Parcel in) {
            String s = in.readString();
            return s == null ? null : parse(s);
        }

        @Override public Uri[] newArray(int size) { return new Uri[size]; }
    };

    /** Builds a Uri from parts. */
    public static final class Builder {
        private String mScheme;
        private String mOpaque;
        private String mAuthority;
        private String mPath;
        private String mQuery;
        private String mFragment;

        public Builder() {}

        public Builder scheme(String scheme) { mScheme = scheme; return this; }
        public Builder opaquePart(String opaquePart) { mOpaque = encode(opaquePart, "@:/?&=+$,;"); return this; }
        public Builder encodedOpaquePart(String opaquePart) { mOpaque = opaquePart; return this; }
        public Builder authority(String authority) { mOpaque = null; mAuthority = encode(authority, "@:[]"); return this; }
        public Builder encodedAuthority(String authority) { mOpaque = null; mAuthority = authority; return this; }
        public Builder path(String path) { mOpaque = null; mPath = encode(path, "/"); return this; }
        public Builder encodedPath(String path) { mOpaque = null; mPath = path; return this; }

        public Builder appendPath(String newSegment) {
            return appendEncodedPath(encode(newSegment));
        }

        public Builder appendEncodedPath(String newSegment) {
            // AOSP's PathPart.appendEncodedSegment, exactly: an empty path becomes "/" + segment,
            // a path ending in '/' gets the segment, any other gets "/" + segment. (Appending "/"
            // to an empty path gives "//"; Capacitor's route matching depends on it.)
            mOpaque = null;
            String base = mPath == null ? "" : mPath;
            if (base.isEmpty()) mPath = "/" + newSegment;
            else if (base.endsWith("/")) mPath = base + newSegment;
            else mPath = base + "/" + newSegment;
            return this;
        }

        public Builder query(String query) { mOpaque = null; mQuery = encode(query, "&="); return this; }
        public Builder encodedQuery(String query) { mOpaque = null; mQuery = query; return this; }

        public Builder appendQueryParameter(String key, String value) {
            mOpaque = null;
            String pair = encode(key) + "=" + encode(value);
            mQuery = mQuery == null || mQuery.isEmpty() ? pair : mQuery + "&" + pair;
            return this;
        }

        public Builder clearQuery() { mQuery = null; return this; }
        public Builder fragment(String fragment) { mFragment = encode(fragment); return this; }
        public Builder encodedFragment(String fragment) { mFragment = fragment; return this; }

        public Uri build() {
            StringBuilder sb = new StringBuilder();
            if (mScheme != null) sb.append(mScheme).append(':');
            if (mOpaque != null) {
                sb.append(mOpaque);
            } else {
                if (mAuthority != null) sb.append("//").append(mAuthority);
                if (mPath != null) {
                    if (mAuthority != null && !mPath.isEmpty() && !mPath.startsWith("/")) sb.append('/');
                    sb.append(mPath);
                }
                if (mQuery != null) sb.append('?').append(mQuery);
            }
            if (mFragment != null) sb.append('#').append(mFragment);
            return new Uri(sb.toString());
        }

        @Override public String toString() { return build().toString(); }
    }
}
