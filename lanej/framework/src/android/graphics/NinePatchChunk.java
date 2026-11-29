package android.graphics;

/**
 * The "npTc" chunk aapt2 writes into compiled 9-patch PNGs (Res_png_9patch,
 * big-endian): stretchable regions and content padding.
 * @hide
 */
public final class NinePatchChunk {
    public final int[] xDivs;
    public final int[] yDivs;
    public final Rect padding;

    private NinePatchChunk(int[] xDivs, int[] yDivs, Rect padding) {
        this.xDivs = xDivs;
        this.yDivs = yDivs;
        this.padding = padding;
    }

    /** The raw npTc chunk of a PNG, or null when it has none. */
    static byte[] find(byte[] png, int offset, int length) {
        int pos = offset + 8;  // PNG signature
        int end = offset + length;
        while (pos + 8 <= end) {
            int len = readInt(png, pos);
            if (len < 0 || pos + 12 + len > end) {
                return null;
            }
            if (png[pos + 4] == 'n' && png[pos + 5] == 'p' && png[pos + 6] == 'T' && png[pos + 7] == 'c') {
                byte[] chunk = new byte[len];
                System.arraycopy(png, pos + 8, chunk, 0, len);
                return chunk;
            }
            pos += 12 + len;
        }
        return null;
    }

    public static NinePatchChunk parse(byte[] chunk) {
        if (chunk == null || chunk.length < 32) {
            return null;
        }
        int numX = chunk[1] & 0xff;
        int numY = chunk[2] & 0xff;
        int numColors = chunk[3] & 0xff;
        // wasDeserialized, numXDivs, numYDivs, numColors, xDivsOffset, yDivsOffset,
        // paddingLeft, paddingRight, paddingTop, paddingBottom, colorsOffset: 32 bytes.
        Rect padding = new Rect(readInt(chunk, 12), readInt(chunk, 20), readInt(chunk, 16),
                readInt(chunk, 24));
        int base = 32;
        if (chunk.length < base + 4 * (numX + numY + numColors)) {
            return null;
        }
        int[] xDivs = new int[numX];
        int[] yDivs = new int[numY];
        for (int i = 0; i < numX; i++) xDivs[i] = readInt(chunk, base + 4 * i);
        for (int i = 0; i < numY; i++) yDivs[i] = readInt(chunk, base + 4 * (numX + i));
        return new NinePatchChunk(xDivs, yDivs, padding);
    }

    private static int readInt(byte[] b, int at) {
        return ((b[at] & 0xff) << 24) | ((b[at + 1] & 0xff) << 16) | ((b[at + 2] & 0xff) << 8)
                | (b[at + 3] & 0xff);
    }
}
