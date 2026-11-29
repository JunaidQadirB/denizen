package android.net;

/** A URI string (parsing beyond scheme is not implemented yet). */
public final class Uri {
    private final String uri;

    private Uri(String uri) {
        this.uri = uri;
    }

    public static Uri parse(String uriString) {
        return new Uri(uriString);
    }

    public String getScheme() {
        int colon = uri.indexOf(':');
        return colon > 0 ? uri.substring(0, colon) : null;
    }

    @Override
    public String toString() { return uri; }

    @Override
    public boolean equals(Object o) { return o instanceof Uri && uri.equals(((Uri) o).uri); }

    @Override
    public int hashCode() { return uri.hashCode(); }
}
