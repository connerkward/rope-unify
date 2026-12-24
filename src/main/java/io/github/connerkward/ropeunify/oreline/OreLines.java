package io.github.connerkward.ropeunify.oreline;

import io.github.connerkward.ropeunify.RopeUnifyConfig;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntBinaryOperator;

/**
 * An ore line for a mine that already stands (MM-173, Conner 2026-12-24: "an ore line to the mine towns or nearby with connected tunnels"): on another flank of the
 * same hill, its drift driven through to the mine. Called by reflection from Cliff Villages, so only Java's and the game's types go in.
 */
public final class OreLines {
    private OreLines() {}
    private static final int GRID = 8, TRY_SITES = 150, TRY_TUNNELS = 16, APART = 12, CUT = 5, FAR = 110;

    /**
     * @param state  the world's noise, for a quick first look
     * @param ground top solid block of a column
     * @param mouths cells in the mine's wall where a tunnel may start: x, first air y, z, and the way out of the mine (dx, dz)
     * @param taken  columns with something of the mine's own on the surface
     * @param solid  boxes a tunnel must not cut into: x0, y0, z0, x1, y1, z1
     * @param kept   still worked: nothing broken
     * @return the piece, or null where the hill has no room for one
     */
    public static StructurePiece fromMine(RandomState state, IntBinaryOperator ground, int sea, int chunkX, int chunkZ, int[][] mouths, BiPredicate<Integer, Integer> taken, int[][] solid, String wood, boolean kept, long seed) {
        if (!RopeUnifyConfig.ORE_LINES.get()) return null;
        Plan p = plan(new Ground(state.router(), -64), (x, z) -> ground.applyAsInt(x, z) + 1, sea, chunkX, chunkZ, mouths, taken, solid);
        return p == null ? null : new OreLinePiece(p.site, wood, seed, p.tunnel, kept);
    }

    /** what became of the last search, for the log of the land check */
    static volatile String story = "";

    /** @param tunnel cells from the mine's wall to the back of the drift: u, first air y, v in the site's frame */
    record Plan(Site site, List<int[]> tunnel) {}
    private record Rated(int ox, int oz, int turn, int len, double worth) {}

    static Plan plan(Heights quick, Heights g, int sea, int chunkX, int chunkZ, int[][] mouths, BiPredicate<Integer, Integer> taken, int[][] solid) {
        if (mouths.length == 0) return null;
        // pieces past 8 chunks from the start chunk are never placed
        int x0 = (chunkX - 8) * 16, x1 = (chunkX + 9) * 16 - 1, z0 = (chunkZ - 8) * 16, z1 = (chunkZ + 9) * 16 - 1;
        int n = (x1 + 1 - x0) / GRID + 1;
        int[][] coarse = new int[n][n];
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) coarse[i][k] = quick.at(x0 + i * GRID, z0 + k * GRID);
        Heights rough = (x, z) -> {
            int i = Math.clamp((x - x0) / GRID, 0, n - 2), k = Math.clamp((z - z0) / GRID, 0, n - 2);
            double fx = (x - x0 - i * GRID) / (double) GRID, fz = (z - z0 - k * GRID) / (double) GRID;
            return (int) Math.round((coarse[i][k] * (1 - fx) + coarse[i + 1][k] * fx) * (1 - fz) + (coarse[i][k + 1] * (1 - fx) + coarse[i + 1][k + 1] * fx) * fz);
        };
        List<Rated> rated = new ArrayList<>();
        for (int ox = x0 + 4; ox < x1; ox += 4) for (int oz = z0 + 4; oz < z1; oz += 4) {
            double near = far(ox, oz, mouths);
            if (near > FAR) continue;
            for (int turn = 0; turn < 4; turn++) {
                int[] deck = Site.at(ox, oz, turn, -5, 0), hill = Site.at(ox, oz, turn, -24, 0), back = Site.at(ox, oz, turn, -36, 0);
                if (!in(back, x0, z0, x1, z1, 8)) continue;
                int top = rough.at(deck[0], deck[1]);
                if (rough.at(hill[0], hill[1]) < top + 1 || rough.at(back[0], back[1]) < top) continue;
                for (int len = 60; len <= 168; len += 12) {
                    int[] foot = Site.at(ox, oz, turn, len + 10, 0);
                    if (!in(foot, x0, z0, x1, z1, 8)) break;
                    int drop = top - rough.at(foot[0], foot[1]);
                    if (drop >= 18 && Site.here(rough, ox, oz, turn, len, sea, CUT) != null) rated.add(new Rated(ox, oz, turn, len, worth(drop, len, far(back[0], back[1], mouths))));
                }
            }
        }
        rated.sort(Comparator.comparingDouble(Rated::worth).reversed());
        List<Site> sites = new ArrayList<>();
        Tunnel tunnel = new Tunnel(g, mouths, solid);
        int tried = 0, onTown = 0, noSite = 0, inMine = 0, noRock = 0;
        for (Rated r : rated) {
            if (blocked(r, taken)) { onTown++; continue; }
            if (++tried > TRY_SITES) break;
            Site s = Site.here(g, r.ox, r.oz, r.turn, r.len, sea, CUT);
            if (s == null) noSite++; else if (hits(drift(s), solid)) inMine++; else if (!tunnel.ends(end(s), into(s))) noRock++; else sites.add(s);
        }
        story = rated.size() + " rough places, " + onTown + " on the town, " + noSite + " of " + tried + " without a line, " + inMine + " in the mine, " + noRock + " with no hill behind, " + sites.size() + " sites, " + mouths.length + " mouths";
        sites.sort(Comparator.comparingDouble((Site s) -> { int[] b = s.at(-36, 0); return worth(s.top() - s.foot(), s.length(), far(b[0], b[1], mouths)) - 6 * s.masts().size(); }).reversed());
        for (Site s : apart(sites)) {
            List<int[]> way = tunnel.to(end(s), into(s), drift(s));
            if (way != null) {
                story += ", tunnel of " + way.size() + " after " + tunnel.looked + " looks";
                return new Plan(s, way.stream().map(c -> { int[] uv = s.back(c[0], c[2]); return new int[] {uv[0], c[1], uv[1]}; }).toList());
            }
        }
        story += ", no tunnel, " + tunnel.looked + " looks";
        return null;
    }

    /** The best sites that are not all the same spot moved by a few blocks. */
    private static List<Site> apart(List<Site> sites) {
        List<Site> out = new ArrayList<>();
        for (Site s : sites) {
            if (out.size() == TRY_TUNNELS) break;
            if (out.stream().noneMatch(o -> o.turn() == s.turn() && Math.abs(o.ox() - s.ox()) < APART && Math.abs(o.oz() - s.oz()) < APART)) out.add(s);
        }
        return out;
    }

    private static double worth(int drop, int len, double far) { return Math.min(drop, 60) + len * 0.1 - 0.4 * far; }
    private static double far(int x, int z, int[][] mouths) { double d = 1e9; for (int[] m : mouths) d = Math.min(d, Math.hypot(m[0] - x, m[2] - z)); return d; }
    private static boolean in(int[] p, int x0, int z0, int x1, int z1, int m) { return p[0] >= x0 + m && p[0] <= x1 - m && p[1] >= z0 + m && p[1] <= z1 - m; }

    private static boolean blocked(Rated r, BiPredicate<Integer, Integer> taken) {
        for (int u = -13; u <= r.len + Site.REACH_ON + 2; u++) for (int v = -8; v <= 8; v++) { int[] p = Site.at(r.ox, r.oz, r.turn, u, v); if (taken.test(p[0], p[1])) return true; }
        return false;
    }

    /** where a tunnel comes in at the back of the working, and which way it is going then */
    private static int[] end(Site s) { int[] e = s.at(-30, 0); return new int[] {e[0], s.top(), e[1]}; }
    private static int[] into(Site s) { int[] e = s.at(-30, 0), b = s.at(-31, 0); return new int[] {e[0] - b[0], e[1] - b[1]}; }

    /** the line's own drift and working as a box */
    private static int[] drift(Site s) {
        int[] a = s.at(-30, -5), b = s.at(-10, 5);
        return new int[] {Math.min(a[0], b[0]), s.top() - 2, Math.min(a[1], b[1]), Math.max(a[0], b[0]), s.top() + 5, Math.max(a[1], b[1])};
    }
    static boolean hits(int[] a, int[][] boxes) { for (int[] b : boxes) if (a[0] <= b[3] && a[3] >= b[0] && a[1] <= b[4] && a[4] >= b[1] && a[2] <= b[5] && a[5] >= b[2]) return true; return false; }
}
