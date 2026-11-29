package android.content.res;

import android.util.StateSet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

/** Colors chosen by drawable state, as Android's ColorStateList (a <selector> of colors). */
public class ColorStateList {
    private static final int[] ITEM_ATTRS = {Attrs.color, Attrs.alpha};  // sorted

    private final int[][] stateSpecs;
    private final int[] colors;
    private final int defaultColor;

    public ColorStateList(int[][] states, int[] colors) {
        this.stateSpecs = states;
        this.colors = colors;
        int def = colors.length > 0 ? colors[0] : 0xFF000000;
        for (int i = 0; i < states.length; i++) {
            if (states[i].length == 0) {
                def = colors[i];
                break;
            }
        }
        this.defaultColor = def;
    }

    public static ColorStateList valueOf(int color) {
        return new ColorStateList(new int[][] {StateSet.WILD_CARD}, new int[] {color});
    }

    public int getDefaultColor() { return defaultColor; }

    public boolean isStateful() {
        return stateSpecs.length > 1 || (stateSpecs.length == 1 && stateSpecs[0].length > 0);
    }

    public int getColorForState(int[] stateSet, int defaultColor) {
        for (int i = 0; i < stateSpecs.length; i++) {
            if (StateSet.stateSetMatches(stateSpecs[i], stateSet)) {
                return colors[i];
            }
        }
        return defaultColor;
    }

    public ColorStateList withAlpha(int alpha) {
        int[] c = new int[colors.length];
        for (int i = 0; i < c.length; i++) {
            c[i] = (colors[i] & 0x00FFFFFF) | (alpha << 24);
        }
        return new ColorStateList(stateSpecs, c);
    }

    /** Inflates a <selector> of <item android:color=... android:state_x=...>. */
    static ColorStateList inflate(Resources res, XmlResourceParser parser, Resources.Theme theme)
            throws XmlPullParserException, IOException {
        XmlBlock.Parser p = (XmlBlock.Parser) parser;
        int type;
        while ((type = p.next()) != XmlPullParser.START_TAG && type != XmlPullParser.END_DOCUMENT) {
            // Skip to the root element.
        }
        if (!"selector".equals(p.getName())) {
            throw new XmlPullParserException(p.getPositionDescription()
                    + ": invalid color state list tag " + p.getName());
        }
        List<int[]> specs = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        int depth = p.getDepth();
        while ((type = p.next()) != XmlPullParser.END_DOCUMENT
                && (type != XmlPullParser.END_TAG || p.getDepth() > depth)) {
            if (type != XmlPullParser.START_TAG || p.getDepth() > depth + 1
                    || !"item".equals(p.getName())) {
                continue;
            }
            TypedArray a = res.obtainAttributes(theme, p, ITEM_ATTRS);
            int color = a.getColor(0, 0xFFFF00FF);
            float alpha = a.getFloat(1, 1f);
            if (alpha != 1f) {
                int base = color >>> 24;
                color = (color & 0x00FFFFFF) | (Math.round(base * alpha) << 24);
            }
            specs.add(StateSet.extractStateSet(p));
            colors.add(color);
        }
        int[] c = new int[colors.size()];
        for (int i = 0; i < c.length; i++) c[i] = colors.get(i);
        return new ColorStateList(specs.toArray(new int[0][]), c);
    }
}
