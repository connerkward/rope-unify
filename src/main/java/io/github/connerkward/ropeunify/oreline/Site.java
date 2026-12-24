package io.github.connerkward.ropeunify.oreline;

import java.util.ArrayList;
import java.util.List;

/**
 * Where an old ore line stands: from a mine in a hillside down to a loading tower, dead straight. Along the line u counts from the upper anchor (0) to the lower
 * (length); v is to the right of it. {@code turn}: how often a quarter turn takes +x to the way down.
 *
 * @param top   floor of the upper station (first air)
 * @param foot  ground at the loading tower (first air)
 * @param masts u and anchor height of each mast between, going down
 */
record Site(int ox, int oz, int turn, int length, int top, int foot, List<int[]> masts) {
    /** Anchors hang this far above a station's floor; the lower floor stands this far above its ground. */
    static final int HANG = 5, TOWER = 9;
    static final int MAX_SPAN = 88, REACH_BACK = 30, REACH_ON = 10;
    /** How far under the straight line a cable of this length hangs at most (Ropeway's steel cable, slack 0.006). */
    static double sag(double span) { return 0.048 * span; }

    int[] at(int u, int v) { return at(ox, oz, turn, u, v); }
    static int[] at(int ox, int oz, int turn, int u, int v) {
        return switch (turn & 3) { case 0 -> new int[] {ox + u, oz + v}; case 1 -> new int[] {ox - v, oz + u}; case 2 -> new int[] {ox - u, oz - v}; default -> new int[] {ox + v, oz - u}; };
    }
    /** World column as {u, v}. */
    int[] back(int x, int z) {
        int dx = x - ox, dz = z - oz;
        return switch (turn & 3) { case 0 -> new int[] {dx, dz}; case 1 -> new int[] {dz, -dx}; case 2 -> new int[] {-dx, -dz}; default -> new int[] {-dz, dx}; };
    }
    int upperAnchor() { return top + HANG; }
    int lowerAnchor() { return foot + TOWER + HANG; }

    /** Every anchor, going down: {u, y}. */
    List<int[]> anchors() {
        List<int[]> a = new ArrayList<>();
        a.add(new int[] {0, upperAnchor()});
        a.addAll(masts);
        a.add(new int[] {length, lowerAnchor()});
        return a;
    }

    /** Cheap: is there a slope through here that a line could run down? */
    static boolean promising(Heights rough, int x, int z, int sea) {
        for (int turn = 0; turn < 4; turn++) if (rough.at(at(x, z, turn, -60, 0)[0], at(x, z, turn, -60, 0)[1]) - rough.at(at(x, z, turn, 60, 0)[0], at(x, z, turn, 60, 0)[1]) >= 18) return true;
        return false;
    }

    /** The best line whose middle is here, or null. */
    static Site find(Heights g, int x, int z, int sea) {
        Site best = null;
        double score = 0;
        for (int turn = 0; turn < 4; turn++) for (int aside : new int[] {0, -12, 12}) for (int len = 84; len <= 168; len += 12) {
            int[] o = at(x, z, turn, -len / 2, aside);
            Site s = here(g, o[0], o[1], turn, len, sea);
            if (s == null) continue;
            double worth = s.top - s.foot + len * 0.1 - s.masts.size() * 6;
            if (best == null || worth > score) { best = s; score = worth; }
        }
        return best;
    }

    static Site here(Heights g, int ox, int oz, int turn, int len, int sea) { return here(g, ox, oz, turn, len, sea, 0); }

    /** @param cut how deep the upper station may be cut into the slope, where the hill does not rise steeply enough behind it (the ore line of a mine that is there anyway) */
    static Site here(Heights g, int ox, int oz, int turn, int len, int sea, int cut) {
        java.util.function.IntBinaryOperator h = (u, v) -> { int[] p = at(ox, oz, turn, u, v); return g.at(p[0], p[1]); };
        int top = h.applyAsInt(-5, 0), foot = h.applyAsInt(len + 4, 0);
        if (cut > 0) {
            int in = Math.max(0, Math.max(top + 5 - h.applyAsInt(-15, 0), top + 6 - h.applyAsInt(-24, 0)));
            if (in > cut) return null;
            top -= in;
            if (in > 0 && h.applyAsInt(5, 0) > top) return null;   // a pit, not a cutting
        }
        if (foot <= sea) return null;
        if (top - foot < (cut > 0 ? 20 : 24) || top - foot > 110) return null;
        // a hillside behind the upper station for the mine to go into, and a shelf that is no cliff to the sides
        if (h.applyAsInt(-15, 0) < top + 5) return null;
        if (h.applyAsInt(-24, 0) < top + 6) return null;
        if (h.applyAsInt(-11, 0) > top + 14) return null;
        for (int v : new int[] {-4, 4}) { if (Math.abs(h.applyAsInt(-5, v) - top) > 5 + cut) return null; if (Math.abs(h.applyAsInt(len + 4, v) - foot) > 3) return null; }
        for (int u : new int[] {len - 5, len, len + 8}) if (Math.abs(h.applyAsInt(u, 0) - foot) > 4) return null;
        int n = len / 4;
        int[] ground = new int[n + 1];
        for (int i = 0; i <= n; i++) ground[i] = h.applyAsInt(i * 4, 0);
        List<int[]> masts = masts(ground, len, top + HANG, foot + TOWER + HANG);
        if (masts == null) return null;
        return new Site(ox, oz, turn, len, top, foot, masts);
    }

    /** As few masts as will do, and those as low as will do; null when two are not enough. */
    static List<int[]> masts(int[] ground, int len, int y0, int y1) {
        if (hangs(ground, 0, y0, len, y1)) return List.of();
        int[] tall = {10, 13, 16, 19};
        List<int[]> all = new ArrayList<>();
        for (int u = 24; u <= len - 24; u += 4) for (int t : tall) all.add(new int[] {u, ground[u / 4] + t, t});
        int[] one = null;
        for (int[] m : all) if ((one == null || m[2] < one[2]) && hangs(ground, 0, y0, m[0], m[1]) && hangs(ground, m[0], m[1], len, y1)) one = m;
        if (one != null) return List.of(new int[] {one[0], one[1]});
        int[][] two = null;
        for (int[] a : all) {
            if (two != null && a[2] >= two[0][2] + two[1][2] || !hangs(ground, 0, y0, a[0], a[1])) continue;
            for (int[] b : all) if (b[0] >= a[0] + 24 && (two == null || a[2] + b[2] < two[0][2] + two[1][2]) && hangs(ground, b[0], b[1], len, y1) && hangs(ground, a[0], a[1], b[0], b[1])) two = new int[][] {a, b};
        }
        return two == null ? null : List.of(new int[] {two[0][0], two[0][1]}, new int[] {two[1][0], two[1][1]});
    }

    /** Short enough, runs down all the way, and a rider's feet clear the ground. */
    static boolean hangs(int[] ground, int u0, int y0, int u1, int y1) {
        double span = Math.hypot(u1 - u0, y1 - y0), sag = sag(span);
        if (span > MAX_SPAN || y0 - y1 < 4 * sag) return false;   // less than that, and it would rise again before the lower end
        for (int u = u0 + 8; u < u1 - 2; u += 4) {
            double t = (u - u0) / (double) (u1 - u0);
            int g = Math.max(ground[u / 4], ground[Math.min(ground.length - 1, u / 4 + 1)]);
            if (y0 + (y1 - y0) * t - 4 * sag * t * (1 - t) < g + 5) return false;
        }
        return true;
    }
}
