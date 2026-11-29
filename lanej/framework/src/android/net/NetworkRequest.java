package android.net;

/** What kind of network a caller wants: required capabilities and allowed transports. */
public class NetworkRequest {
    private final NetworkCapabilities mCapabilities;

    NetworkRequest(NetworkCapabilities nc) {
        mCapabilities = nc;
    }

    public boolean hasCapability(int capability) { return mCapabilities.hasCapability(capability); }
    public boolean hasTransport(int transport) { return mCapabilities.hasTransport(transport); }
    public int[] getCapabilities() { return mCapabilities.getCapabilities(); }
    public int[] getTransportTypes() { return mCapabilities.getTransportTypes(); }
    public NetworkSpecifier getNetworkSpecifier() { return null; }
    public boolean canBeSatisfiedBy(NetworkCapabilities nc) { return nc != null && mCapabilities.satisfiedBy(nc); }

    @Override
    public boolean equals(Object o) { return o instanceof NetworkRequest && ((NetworkRequest) o).mCapabilities.equals(mCapabilities); }

    @Override
    public int hashCode() { return mCapabilities.hashCode(); }

    public static class Builder {
        private final NetworkCapabilities mCapabilities = new NetworkCapabilities()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_TRUSTED)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);

        public Builder() {}

        public Builder addCapability(int capability) {
            mCapabilities.addCapability(capability);
            return this;
        }

        public Builder removeCapability(int capability) {
            mCapabilities.removeCapability(capability);
            return this;
        }

        public Builder addTransportType(int transport) {
            mCapabilities.addTransportType(transport);
            return this;
        }

        public Builder removeTransportType(int transport) {
            mCapabilities.removeTransportType(transport);
            return this;
        }

        public Builder clearCapabilities() {
            for (int c : mCapabilities.getCapabilities()) mCapabilities.removeCapability(c);
            return this;
        }

        public Builder setNetworkSpecifier(NetworkSpecifier specifier) { return this; }

        public NetworkRequest build() { return new NetworkRequest(new NetworkCapabilities(mCapabilities)); }
    }
}
