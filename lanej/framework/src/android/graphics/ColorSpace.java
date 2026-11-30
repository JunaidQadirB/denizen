package android.graphics;

/**
 * Color spaces (API 26). Bitmaps and drawing here are sRGB, so these are descriptions: Compose
 * names a space when it creates an ImageBitmap, and asks for sRGB nearly always.
 */
public abstract class ColorSpace {
    /** The color spaces Android names. */
    public enum Named {
        SRGB, LINEAR_SRGB, EXTENDED_SRGB, LINEAR_EXTENDED_SRGB, BT709, BT2020, DCI_P3, DISPLAY_P3, NTSC_1953,
        SMPTE_C, ADOBE_RGB, PRO_PHOTO_RGB, ACES, ACESCG, CIE_XYZ, CIE_LAB, BT2020_HLG, BT2020_PQ, OK_LAB
    }

    /** The kinds of color model. */
    public enum Model {
        RGB(3), XYZ(3), LAB(3), CMYK(4);

        private final int mComponentCount;

        Model(int componentCount) { mComponentCount = componentCount; }
        public int getComponentCount() { return mComponentCount; }
    }

    public static final float[] ILLUMINANT_D50 = {0.345704f, 0.358540f};
    public static final float[] ILLUMINANT_D65 = {0.31271f, 0.32902f};
    public static final int MIN_ID = -1;
    public static final int MAX_ID = 63;

    private static final ColorSpace[] NAMED = new ColorSpace[Named.values().length];

    private final String mName;
    private final Model mModel;
    private final int mId;

    ColorSpace(String name, Model model, int id) {
        mName = name;
        mModel = model;
        mId = id;
    }

    public static ColorSpace get(Named name) {
        synchronized (NAMED) {
            int i = name.ordinal();
            if (NAMED[i] == null) {
                if (name == Named.CIE_XYZ || name == Named.CIE_LAB || name == Named.OK_LAB) {
                    NAMED[i] = new Other(name.name(), name == Named.CIE_XYZ ? Model.XYZ : Model.LAB, i);
                } else {
                    NAMED[i] = new Rgb(name.name(), ILLUMINANT_D65, i, name == Named.SRGB ? Rgb.SRGB_TRANSFER : null);
                }
            }
            return NAMED[i];
        }
    }

    public static ColorSpace match(float[] toXYZD50, Rgb.TransferParameters function) { return get(Named.SRGB); }

    public String getName() { return mName; }
    public int getId() { return mId; }
    public Model getModel() { return mModel; }
    public int getComponentCount() { return mModel.getComponentCount(); }
    public boolean isSrgb() { return mId == Named.SRGB.ordinal(); }
    public boolean isWideGamut() { return false; }
    public float getMinValue(int component) { return 0f; }
    public float getMaxValue(int component) { return 1f; }
    public abstract float[] toXyz(float[] v);
    public abstract float[] fromXyz(float[] v);

    @Override
    public String toString() { return mName + " (id=" + mId + ", model=" + mModel + ")"; }

    /** An RGB color space. */
    public static class Rgb extends ColorSpace {
        static final TransferParameters SRGB_TRANSFER =
                new TransferParameters(1 / 1.055, 0.055 / 1.055, 1 / 12.92, 0.04045, 2.4);

        private final float[] mWhitePoint;
        private final TransferParameters mTransfer;

        Rgb(String name, float[] whitePoint, int id, TransferParameters transfer) {
            super(name, Model.RGB, id);
            mWhitePoint = whitePoint.clone();
            mTransfer = transfer;
        }

        public Rgb(String name, float[] toXYZ, TransferParameters function) {
            this(name, ILLUMINANT_D50, -1, function);
        }

        public Rgb(String name, float[] primaries, float[] whitePoint, TransferParameters function) {
            this(name, whitePoint, -1, function);
        }

        public Rgb(String name, float[] primaries, float[] whitePoint, double gamma) {
            this(name, whitePoint, -1, new TransferParameters(1, 0, 0, 0, gamma));
        }

        public float[] getWhitePoint() { return mWhitePoint.clone(); }
        public float[] getPrimaries() { return new float[] {0.640f, 0.330f, 0.300f, 0.600f, 0.150f, 0.060f}; }
        public float[] getTransform() {
            return new float[] {0.436066f, 0.222488f, 0.013916f, 0.385147f, 0.716873f, 0.097076f, 0.143066f, 0.060608f, 0.714096f};
        }
        public TransferParameters getTransferParameters() { return mTransfer; }
        @Override public float[] toXyz(float[] v) { return v; }
        @Override public float[] fromXyz(float[] v) { return v; }

        /** The parameters of an ICC parametric transfer curve. */
        public static class TransferParameters {
            public final double a, b, c, d, e, f, g;

            public TransferParameters(double a, double b, double c, double d, double g) {
                this(a, b, c, d, 0, 0, g);
            }

            public TransferParameters(double a, double b, double c, double d, double e, double f, double g) {
                this.a = a;
                this.b = b;
                this.c = c;
                this.d = d;
                this.e = e;
                this.f = f;
                this.g = g;
            }
        }
    }

    private static final class Other extends ColorSpace {
        Other(String name, Model model, int id) { super(name, model, id); }
        @Override public float[] toXyz(float[] v) { return v; }
        @Override public float[] fromXyz(float[] v) { return v; }
    }
}
