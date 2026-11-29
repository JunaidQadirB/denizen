package android.util;

import android.graphics.Path;

/**
 * Parses SVG path data (VectorDrawable's android:pathData) into a Path: the
 * commands M L H V C S Q T A Z in absolute and relative forms, with numbers
 * separated by commas, spaces, signs or a second decimal point.
 * @hide
 */
public final class PathParser {
    private PathParser() {}

    public static Path createPathFromPathData(String pathData) {
        Path path = new Path();
        new Reader(pathData).into(path);
        return path;
    }

    private static final class Reader {
        private final String s;
        private int i;
        private float cx, cy;        // current point
        private float sx, sy;        // subpath start
        private float ctrlX, ctrlY;  // last control point, for S and T
        private char last;

        Reader(String s) {
            this.s = s;
        }

        void into(Path p) {
            char cmd = 0;
            while (true) {
                skipSeparators();
                if (i >= s.length()) return;
                char c = s.charAt(i);
                if (Character.isLetter(c) && c != 'e' && c != 'E') {
                    cmd = c;
                    i++;
                } else if (cmd == 0) {
                    throw new IllegalArgumentException("Path data must start with a command: " + s);
                } else if (cmd == 'M') {
                    cmd = 'L';  // further pairs after a moveto are linetos
                } else if (cmd == 'm') {
                    cmd = 'l';
                }
                apply(p, cmd);
                last = cmd;
            }
        }

        private void apply(Path p, char cmd) {
            boolean rel = Character.isLowerCase(cmd);
            float ox = rel ? cx : 0;
            float oy = rel ? cy : 0;
            switch (Character.toUpperCase(cmd)) {
                case 'M': {
                    cx = ox + num();
                    cy = oy + num();
                    sx = cx;
                    sy = cy;
                    p.moveTo(cx, cy);
                    ctrlX = cx;
                    ctrlY = cy;
                    break;
                }
                case 'L':
                    cx = ox + num();
                    cy = oy + num();
                    p.lineTo(cx, cy);
                    ctrlX = cx;
                    ctrlY = cy;
                    break;
                case 'H':
                    cx = ox + num();
                    p.lineTo(cx, cy);
                    ctrlX = cx;
                    ctrlY = cy;
                    break;
                case 'V':
                    cy = oy + num();
                    p.lineTo(cx, cy);
                    ctrlX = cx;
                    ctrlY = cy;
                    break;
                case 'C': {
                    float x1 = ox + num(), y1 = oy + num(), x2 = ox + num(), y2 = oy + num();
                    cx = ox + num();
                    cy = oy + num();
                    p.cubicTo(x1, y1, x2, y2, cx, cy);
                    ctrlX = x2;
                    ctrlY = y2;
                    break;
                }
                case 'S': {
                    boolean prevCubic = "CcSs".indexOf(last) >= 0;
                    float x1 = prevCubic ? 2 * cx - ctrlX : cx;
                    float y1 = prevCubic ? 2 * cy - ctrlY : cy;
                    float x2 = ox + num(), y2 = oy + num();
                    cx = ox + num();
                    cy = oy + num();
                    p.cubicTo(x1, y1, x2, y2, cx, cy);
                    ctrlX = x2;
                    ctrlY = y2;
                    break;
                }
                case 'Q': {
                    float x1 = ox + num(), y1 = oy + num();
                    cx = ox + num();
                    cy = oy + num();
                    p.quadTo(x1, y1, cx, cy);
                    ctrlX = x1;
                    ctrlY = y1;
                    break;
                }
                case 'T': {
                    boolean prevQuad = "QqTt".indexOf(last) >= 0;
                    float x1 = prevQuad ? 2 * cx - ctrlX : cx;
                    float y1 = prevQuad ? 2 * cy - ctrlY : cy;
                    cx = ox + num();
                    cy = oy + num();
                    p.quadTo(x1, y1, cx, cy);
                    ctrlX = x1;
                    ctrlY = y1;
                    break;
                }
                case 'A': {
                    float rx = num(), ry = num(), rot = num();
                    boolean large = flag(), sweep = flag();
                    float x = ox + num(), y = oy + num();
                    arc(p, cx, cy, x, y, rx, ry, rot, large, sweep);
                    cx = x;
                    cy = y;
                    ctrlX = cx;
                    ctrlY = cy;
                    break;
                }
                case 'Z':
                    p.close();
                    cx = sx;
                    cy = sy;
                    ctrlX = cx;
                    ctrlY = cy;
                    break;
                default:
                    throw new IllegalArgumentException("Unknown path command '" + cmd + "' in " + s);
            }
        }

        private void skipSeparators() {
            while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == ',' || s.charAt(i) == '\n'
                    || s.charAt(i) == '\t' || s.charAt(i) == '\r')) {
                i++;
            }
        }

        /** One arc flag: a single 0 or 1, which SVG lets run into the next number. */
        private boolean flag() {
            skipSeparators();
            char c = s.charAt(i++);
            if (c != '0' && c != '1') throw new IllegalArgumentException("Bad arc flag in " + s);
            return c == '1';
        }

        private float num() {
            skipSeparators();
            int start = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            boolean dot = false;
            boolean exp = false;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isDigit(c)) {
                    i++;
                } else if (c == '.' && !dot && !exp) {
                    dot = true;
                    i++;
                } else if ((c == 'e' || c == 'E') && !exp) {
                    exp = true;
                    i++;
                    if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
                } else {
                    break;
                }
            }
            if (start == i) throw new IllegalArgumentException("Expected a number at " + i + " in " + s);
            return Float.parseFloat(s.substring(start, i));
        }
    }

    /** SVG's elliptical arc (endpoint form) as cubic curves of at most 90 degrees each. */
    static void arc(Path p, float x0, float y0, float x1, float y1, float rx, float ry, float angle,
            boolean large, boolean sweep) {
        if (rx == 0 || ry == 0) {
            p.lineTo(x1, y1);
            return;
        }
        rx = Math.abs(rx);
        ry = Math.abs(ry);
        double phi = Math.toRadians(angle);
        double cos = Math.cos(phi), sin = Math.sin(phi);
        double dx = (x0 - x1) / 2.0, dy = (y0 - y1) / 2.0;
        double x1p = cos * dx + sin * dy;
        double y1p = -sin * dx + cos * dy;
        double lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry);
        if (lambda > 1) {
            double sq = Math.sqrt(lambda);
            rx *= sq;
            ry *= sq;
        }
        double num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p;
        double den = rx * rx * y1p * y1p + ry * ry * x1p * x1p;
        double coef = (large == sweep ? -1 : 1) * Math.sqrt(Math.max(0, num / den));
        double cxp = coef * rx * y1p / ry;
        double cyp = -coef * ry * x1p / rx;
        double cx = cos * cxp - sin * cyp + (x0 + x1) / 2.0;
        double cy = sin * cxp + cos * cyp + (y0 + y1) / 2.0;
        double theta1 = angleBetween(1, 0, (x1p - cxp) / rx, (y1p - cyp) / ry);
        double delta = angleBetween((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry);
        if (!sweep && delta > 0) delta -= 2 * Math.PI;
        if (sweep && delta < 0) delta += 2 * Math.PI;
        int segments = (int) Math.ceil(Math.abs(delta) / (Math.PI / 2) - 1e-7);
        double step = delta / Math.max(1, segments);
        double t = 4.0 / 3.0 * Math.tan(step / 4);
        double a = theta1;
        for (int k = 0; k < Math.max(1, segments); k++) {
            double c1 = Math.cos(a), s1 = Math.sin(a);
            double c2 = Math.cos(a + step), s2 = Math.sin(a + step);
            double e1x = c1 - t * s1, e1y = s1 + t * c1;
            double e2x = c2 + t * s2, e2y = s2 - t * c2;
            p.cubicTo(map(cx, cos, sin, rx, ry, e1x, e1y, true), map(cy, cos, sin, rx, ry, e1x, e1y, false),
                    map(cx, cos, sin, rx, ry, e2x, e2y, true), map(cy, cos, sin, rx, ry, e2x, e2y, false),
                    map(cx, cos, sin, rx, ry, c2, s2, true), map(cy, cos, sin, rx, ry, c2, s2, false));
            a += step;
        }
    }

    private static float map(double c, double cos, double sin, double rx, double ry, double ux, double uy,
            boolean x) {
        return (float) (x ? c + cos * rx * ux - sin * ry * uy : c + sin * rx * ux + cos * ry * uy);
    }

    private static double angleBetween(double ux, double uy, double vx, double vy) {
        double a = Math.atan2(uy, ux);
        double b = Math.atan2(vy, vx);
        double d = b - a;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d;
    }
}
