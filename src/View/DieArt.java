package View;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Draws a die in 3D, from above and a little from the front, with its shadow. There are no pictures of
 * dice: for every pixel a ray is followed until it meets the die, so the die can be shown in any
 * position while it rolls, and every throw is different.
 * <p>
 * The units: the edge of a die is 1.6, x goes right, y goes away from the player and z goes up.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class DieArt {

    /** The colours of a die: the body and the dots, as strength of light (not as screen colours). */
    enum Style {
        STEPS(new double[] {.86, .81, .70}, new double[] {.012, .011, .010}),
        MULTIPLIER(new double[] {.020, .018, .017}, new double[] {.86, .50, .13});

        private final double[] body;
        private final double[] dots;

        Style(double[] body, double[] dots) {
            this.body = body;
            this.dots = dots;
        }
    }

    private static final double HALF = .8;
    private static final double ROUND = .23;
    private static final double CORE = HALF - ROUND;
    /** No part of the die is farther than this from its middle. */
    private static final double REACH = 1.25;
    private static final double DOT = .142;
    private static final double DOT_PLACE = .385;

    private static final double TILT = Math.toRadians(66);
    private static final double SIN = Math.sin(TILT);
    private static final double COS = Math.cos(TILT);
    private static final double[] EYE = {0, -COS, SIN};
    private static final double[] LAMP_PLACE = {-2.9, 2.5, 7.4};
    private static final double[] LAMP = unit(-2.9, 2.5, 8.2);
    private static final double[] SMALL_LAMP = unit(4, -6, 4);
    /** From the strength of light to a screen colour. */
    private static final int[] SCREEN = new int[4097];

    static {
        for (int i = 0; i < SCREEN.length; i++) {
            double v = i / 4096.0;
            SCREEN[i] = (int) Math.round(255 * (v <= .0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - .055));
        }
    }

    private DieArt() {
    }

    // ------------------------------------------------------------------ the way of one throw

    /** One throw: the die comes in from a side, jumps lower and lower, and stops on its number. */
    static final class Throw {
        private final double fromX;
        private final double fromY;
        private final double[] axis;
        private final double angle;
        private final double[] last;

        /** @param side the direction that the die comes from, in degrees: 0 is right, 90 is the far side */
        Throw(int value, double side, Random random) {
            double a = Math.toRadians(side);
            fromX = .9 * Math.cos(a);
            fromY = .9 * Math.sin(a);
            axis = unit(Math.sin(a), -Math.cos(a), random.nextDouble() * .6 - .3);
            angle = 2 * Math.PI * (1.3 + .8 * random.nextDouble());
            last = resting(value, Math.toRadians(random.nextDouble() * 50 - 25));
        }

        /** @param t 0 is the start of the throw and 1 is its end */
        void paint(Graphics2D g, double x, double y, double unit, Style style, double t) {
            double left = 1 - Math.max(0, Math.min(1, t));
            double[] m = times(turn(axis, -angle * Math.pow(left, 1.7)), last);
            double jump = 1.5 * Math.abs(Math.cos(2.5 * Math.PI * Math.pow(1 - left, .85))) * Math.pow(left, 1.8);
            double far = left * left;
            DieArt.paint(g, x + fromX * far * unit, y - fromY * far * SIN * unit, unit, m, jump, style);
        }
    }

    /** @return the position of a die that lies on the table with this value up, turned around by an angle */
    static double[] resting(int value, double turned) {
        double quarter = Math.PI / 2;
        double[] m;
        switch (value) {
            case 2: m = turn(new double[] {1, 0, 0}, -quarter); break;
            case 3: m = turn(new double[] {0, 1, 0}, -quarter); break;
            case 4: m = turn(new double[] {0, 1, 0}, quarter); break;
            case 5: m = turn(new double[] {1, 0, 0}, quarter); break;
            case 6: m = turn(new double[] {1, 0, 0}, 2 * quarter); break;
            default: m = new double[] {1, 0, 0, 0, 1, 0, 0, 0, 1};
        }
        return times(turn(new double[] {0, 0, 1}, turned), m);
    }

    // ------------------------------------------------------------------ painting

    /**
     * @param x    the point of the table under the middle of the die
     * @param unit the pixels of one unit
     * @param m    how the die is turned
     * @param jump how high the lowest corner is over the table
     */
    static void paint(Graphics2D g, double x, double y, double unit, double[] m, double jump, Style style) {
        double low = 0;
        for (int i = 0; i < 8; i++) {
            low = Math.min(low, CORE * ((i & 1) == 0 ? m[6] : -m[6]) + CORE * ((i & 2) == 0 ? m[7] : -m[7])
                    + CORE * ((i & 4) == 0 ? m[8] : -m[8]));
        }
        double z = ROUND - low + jump;
        paintShadow(g, x, y, unit, m, z);
        double scale = Math.max(.1, g.getTransform().getScaleX());
        BufferedImage die = render(unit * scale, m, jump, style);
        AffineTransform at = AffineTransform.getTranslateInstance(x - die.getWidth() / scale / 2,
                y - z * COS * unit - die.getHeight() / scale / 2);
        at.scale(1 / scale, 1 / scale);
        g.drawImage(die, at, null);
    }

    /** The shadow of the eight corners on the table, softer when the die is higher. */
    private static void paintShadow(Graphics2D g, double x, double y, double unit, double[] m, double z) {
        int side = 128;
        double s = 26;
        double midX = -LAMP[0] / LAMP[2] * z;
        double midY = -LAMP[1] / LAMP[2] * z;
        java.util.List<double[]> points = new java.util.ArrayList<double[]>();
        double c = CORE + ROUND * .62;
        for (int i = 0; i < 8; i++) {
            double a = (i & 1) == 0 ? c : -c;
            double b = (i & 2) == 0 ? c : -c;
            double d = (i & 4) == 0 ? c : -c;
            double h = m[6] * a + m[7] * b + m[8] * d;
            points.add(new double[] {side / 2.0 + (m[0] * a + m[1] * b + m[2] * d - LAMP[0] / LAMP[2] * h) * s,
                    side / 2.0 - (m[3] * a + m[4] * b + m[5] * d - LAMP[1] / LAMP[2] * h) * SIN * s});
        }
        BufferedImage dark = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D d = dark.createGraphics();
        ZebraArt.smooth(d);
        d.setColor(java.awt.Color.BLACK);
        d.fill(around(points));
        d.dispose();
        blur(dark, (int) Math.round(s * (.10 + .11 * Math.max(0, z - HALF))));
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (.66 / (1 + .25 * Math.max(0, z - HALF)))));
        Object hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double size = side / s * unit;
        AffineTransform at = AffineTransform.getTranslateInstance(x + midX * unit - size / 2, y - midY * SIN * unit - size / 2);
        at.scale(unit / s, unit / s);
        g.drawImage(dark, at, null);
        g.setComposite(old);
        if (hint != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
        }
    }

    /** @return the smallest shape without dents that holds all the points */
    private static Path2D around(java.util.List<double[]> points) {
        double[] start = points.get(0);
        for (double[] p : points) {
            if (p[0] < start[0]) {
                start = p;
            }
        }
        Path2D.Double path = new Path2D.Double();
        path.moveTo(start[0], start[1]);
        double[] at = start;
        for (int n = 0; n < points.size(); n++) {
            double[] next = at == points.get(0) ? points.get(1) : points.get(0);
            for (double[] p : points) {
                double cross = (next[0] - at[0]) * (p[1] - at[1]) - (next[1] - at[1]) * (p[0] - at[0]);
                if (cross < 0) {
                    next = p;
                }
            }
            if (next == start) {
                break;
            }
            path.lineTo(next[0], next[1]);
            at = next;
        }
        path.closePath();
        return path;
    }

    /** Three soft passes in each direction over the alpha of a black picture. */
    private static void blur(BufferedImage image, int radius) {
        int n = image.getWidth();
        int[] a = image.getRGB(0, 0, n, n, null, 0, n);
        int[] b = new int[a.length];
        for (int i = 0; i < a.length; i++) {
            a[i] = (a[i] >>> 24) << 8;
        }
        for (int pass = 0; pass < 6 && radius > 0; pass++) {
            for (int line = 0; line < n; line++) {
                int sum = 0;
                for (int i = -radius; i < n; i++) {
                    sum += i + radius < n ? a[line * n + i + radius] : 0;
                    sum -= i - radius - 1 >= 0 ? a[line * n + i - radius - 1] : 0;
                    if (i >= 0) {
                        b[i * n + line] = sum / (2 * radius + 1); // and turns the picture for the other direction
                    }
                }
            }
            int[] swap = a;
            a = b;
            b = swap;
        }
        for (int i = 0; i < a.length; i++) {
            a[i] = (a[i] >> 8) << 24;
        }
        image.setRGB(0, 0, n, n, a, 0, n);
    }

    /** @return the die alone, with its middle in the middle of the picture */
    private static BufferedImage render(double unit, double[] m, double jump, Style style) {
        int n = (int) Math.ceil(2 * REACH * unit) + 2;
        int[] pixels = new int[n * n];
        double[] right = {m[0], m[1], m[2]};
        double[] up = {m[3] * SIN + m[6] * COS, m[4] * SIN + m[7] * COS, m[5] * SIN + m[8] * COS};
        double[] eye = {m[3] * EYE[1] + m[6] * EYE[2], m[4] * EYE[1] + m[7] * EYE[2], m[5] * EYE[1] + m[8] * EYE[2]};
        IntStream.range(0, n).parallel().forEach(row -> {
            double sy = (n / 2.0 - row - .5) / unit;
            double[] p = new double[3];
            for (int col = 0; col < n; col++) {
                double sx = (col + .5 - n / 2.0) / unit;
                double r2 = REACH * REACH - sx * sx - sy * sy;
                if (r2 > 0) {
                    double way = Math.sqrt(r2);
                    double end = -way;
                    double near = 9;
                    double at = way;
                    for (int i = 0; i < 30 && way > end; i++) {
                        double d = distance(right[0] * sx + up[0] * sy + eye[0] * way, right[1] * sx + up[1] * sy + eye[1] * way,
                                right[2] * sx + up[2] * sy + eye[2] * way);
                        if (d < near) {
                            near = d;
                            at = way;
                        }
                        if (d < .0008) {
                            break;
                        }
                        way -= d;
                    }
                    double cover = near < .0015 ? 1 : 1 - near * unit;
                    if (cover > 0) {
                        for (int k = 0; k < 3; k++) {
                            p[k] = right[k] * sx + up[k] * sy + eye[k] * at;
                        }
                        pixels[row * n + col] = (int) (255 * cover) << 24 | colour(p, m, jump, unit, style);
                    }
                }
            }
        });
        BufferedImage image = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, n, n, pixels, 0, n);
        return image;
    }

    /** @return how far a point is from the skin of the die: a small cube with a thick round skin */
    private static double distance(double x, double y, double z) {
        double a = Math.abs(x) - CORE;
        double b = Math.abs(y) - CORE;
        double c = Math.abs(z) - CORE;
        double inside = Math.min(Math.max(a, Math.max(b, c)), 0);
        a = Math.max(a, 0);
        b = Math.max(b, 0);
        c = Math.max(c, 0);
        return Math.sqrt(a * a + b * b + c * c) + inside - ROUND;
    }

    /** @return the screen colour of a point on the skin */
    private static int colour(double[] p, double[] m, double jump, double unit, Style style) {
        double a = Math.signum(p[0]) * Math.max(Math.abs(p[0]) - CORE, 0);
        double b = Math.signum(p[1]) * Math.max(Math.abs(p[1]) - CORE, 0);
        double c = Math.signum(p[2]) * Math.max(Math.abs(p[2]) - CORE, 0);
        double len = Math.max(1e-6, Math.sqrt(a * a + b * b + c * c));
        double[] skin = {a / len, b / len, c / len};
        double dot = dot(p, unit, skin);
        double[] n = world(m, unit(skin[0], skin[1], skin[2]));
        double[] place = world(m, p);
        // the lamp is close, so its light and its shine change along the die
        double[] lampSide = unit(LAMP_PLACE[0] - place[0], LAMP_PLACE[1] - place[1], LAMP_PLACE[2] - place[2]);
        double lamp = Math.max(0, (dot(n, lampSide) + .10) / 1.10);
        double small = Math.max(0, dot(n, SMALL_LAMP));
        double open = Math.min(1, .62 + .38 * n[2] + .25 * jump); // the table hides some light from the lower sides
        // half way between the lamp and the eye: a surface that looks there shines
        double shine = Math.max(0, dot(n, unit(lampSide[0] + EYE[0], lampSide[1] + EYE[1], lampSide[2] + EYE[2])));
        shine = Math.pow(shine, 260) * .50 + Math.pow(shine, 70) * .10;
        shine *= 1 - .6 * dot;
        double edge = Math.pow(1 - Math.max(0, dot(n, EYE)), 4) * .16;
        int rgb = 0;
        for (int k = 0; k < 3; k++) {
            double warm = k == 0 ? 1 : k == 1 ? .955 : .885;
            double base = style.body[k] + (style.dots[k] - style.body[k]) * dot;
            double light = base * warm * (.44 * open + .80 * lamp + .20 * small) + (shine + edge * open) * warm;
            rgb = rgb << 8 | SCREEN[(int) (4096 * Math.max(0, Math.min(1, light)))];
        }
        return rgb;
    }

    /**
     * @param skin the direction that the skin looks to; inside a dot it is changed, because dots are hollow
     * @return 1 inside a dot, 0 outside, and between them on its edge
     */
    private static double dot(double[] p, double unit, double[] skin) {
        double x = Math.abs(p[0]);
        double y = Math.abs(p[1]);
        double z = Math.abs(p[2]);
        int across = z >= x && z >= y || y >= x ? 0 : 1;
        int along = z >= x && z >= y ? 1 : 2;
        int value = along == 1 ? p[2] > 0 ? 1 : 6 : across == 0 ? p[1] < 0 ? 2 : 5 : p[0] > 0 ? 3 : 4;
        double u = p[across];
        double w = p[along];
        // the middle of the nearest dot of this side
        double du = Math.signum(u) * DOT_PLACE;
        double dw = Math.signum(w) * DOT_PLACE;
        if (value == 6 && Math.abs(w) < DOT_PLACE / 2) {
            dw = 0;
        }
        boolean onlyTwoCorners = value == 2 || value == 3;
        if (value == 1 || value % 2 == 1 && Math.hypot(u, w) < DOT * 1.5 || onlyTwoCorners && u * w < 0) {
            if (value == 2) {
                return 0;
            }
            du = 0;
            dw = 0;
        }
        double inside = Math.max(0, Math.min(1, (DOT - Math.hypot(u - du, w - dw)) * unit * .8 + .5));
        skin[across] -= (u - du) / DOT * .24 * inside;
        skin[along] -= (w - dw) / DOT * .24 * inside;
        return inside;
    }

    /** @return a direction or a place of the die, as it is on the table */
    private static double[] world(double[] m, double[] v) {
        return new double[] {m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
            m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
    }

    // ------------------------------------------------------------------ small mathematics

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] unit(double x, double y, double z) {
        double d = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / d, y / d, z / d};
    }

    /** @return the turn around an axis, as a table of 3 by 3 */
    static double[] turn(double[] axis, double angle) {
        double c = Math.cos(angle);
        double s = Math.sin(angle);
        double x = axis[0];
        double y = axis[1];
        double z = axis[2];
        double k = 1 - c;
        return new double[] {c + x * x * k, x * y * k - z * s, x * z * k + y * s, y * x * k + z * s, c + y * y * k,
            y * z * k - x * s, z * x * k - y * s, z * y * k + x * s, c + z * z * k};
    }

    static double[] times(double[] a, double[] b) {
        double[] out = new double[9];
        for (int i = 0; i < 9; i++) {
            for (int k = 0; k < 3; k++) {
                out[i] += a[i / 3 * 3 + k] * b[k * 3 + i % 3];
            }
        }
        return out;
    }
}
