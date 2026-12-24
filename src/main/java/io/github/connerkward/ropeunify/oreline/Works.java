package io.github.connerkward.ropeunify.oreline;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * The blocks of an old ore line by (u, y, v), as text, with +u written as east and +v as south. {@code @planks} is this place's wood. A leading {@code ?} only fills a
 * hole (a cave beside the drift); {@code #} after a barrel names its loot table. Below a footing the block goes on down to the ground.
 *
 * <p>Read from afar by two outlines (MM-D811): a gabled frame over a mine mouth in the hillside, and a tall ore bin on legs at the foot, with masts between.
 */
final class Works {
    static final String AIR = "minecraft:air", LOOT = "tradewind_ropeway_carts:chests/ore_line";
    record P(int u, int y, int v) {}

    final Map<P, String> cells = new LinkedHashMap<>(), footings = new LinkedHashMap<>();
    private final Site s;
    private final Random r;
    /** still worked: nothing broken, webbed or fallen in */
    private final boolean kept, linked;

    Works(Site s, long seed) { this(s, seed, java.util.List.of(), false); }
    Works(Site s, long seed, java.util.List<int[]> tunnel, boolean kept) { this.s = s; this.kept = kept; linked = !tunnel.isEmpty(); r = new Random(seed); upper(); if (!tunnel.isEmpty()) tunnel(tunnel); for (int[] m : s.masts()) mast(m[0], m[1]); lower(); }

    private void put(int u, int y, int v, String b) { cells.put(new P(u, y, v), b); }
    private void foot(int u, int y, int v, String b) { put(u, y, v, b); footings.put(new P(u, y, v), b); }
    private boolean mix(double chance) { return r.nextDouble() < chance; }
    private boolean lost(double chance) { return mix(chance) && !kept; }
    private static String log(String axis) { return "@log[axis=" + axis + "]"; }
    private String stone() { return lost(0.35) ? "minecraft:mossy_cobblestone" : mix(0.2) ? "minecraft:andesite" : "minecraft:cobblestone"; }
    private void anchor(int u, int y) { put(u, y, 0, "ropeway:anchor[face=ceiling,facing=east]"); }

    /** Posts at v 3 either side with a beam over them, and the gable's eaves. */
    private void frame(int u, int floor) {
        for (int v : new int[] {-3, 3}) for (int y = floor; y <= floor + 5; y++) put(u, y, v, log("y"));
        for (int v = -4; v <= 4; v++) put(u, floor + 6, v, "@stripped[axis=z]");
        put(u, floor + 5, -2, "@stairs[facing=north,half=top]"); put(u, floor + 5, 2, "@stairs[facing=south,half=top]");
        for (int y = 7; y <= 10; y++) put(u, floor + y, 0, log("y"));
        put(u, floor + 7, -2, "@fence"); put(u, floor + 7, 2, "@fence");
    }

    /** A gable roof with its ridge along the line; holes where the years have been at it. */
    private void roof(int u0, int u1, int floor) {
        for (int u = u0; u <= u1; u++) for (int v = 1; v <= 5; v++) {
            int y = floor + 11 - v;
            double gone = u == u0 || u == u1 ? 0.12 : 0.16;
            if (!lost(gone)) put(u, y, -v, "@stairs[facing=south]");
            if (!lost(gone)) put(u, y, v, "@stairs[facing=north]");
        }
        for (int u = u0; u <= u1; u++) if (!lost(0.08)) put(u, floor + 11, 0, "@slab[type=bottom]");
    }

    private void deck(int u0, int u1, int v, int y) {
        for (int u = u0; u <= u1; u++) for (int w = -v; w <= v; w++) put(u, y, w, lost(0.05) ? AIR : lost(0.12) ? "@slab[type=top]" : "@planks");
    }

    // ---- the mine and its station ----

    private void upper() {
        int f = s.top();
        for (int u = -10; u <= 3; u++) for (int v = -5; v <= 5; v++) for (int y = f; y <= f + 11; y++) put(u, y, v, AIR);
        deck(-10, 1, 4, f - 1);
        for (int u : new int[] {-9, -4, 1}) for (int v : new int[] {-4, 0, 4}) foot(u, f - 2, v, log("y"));
        for (int v = -4; v <= 4; v++) put(1, f - 1, v, "@stripped[axis=z]");
        for (int u : new int[] {-8, -4, 0}) frame(u, f);
        roof(-9, 1, f);
        anchor(0, s.upperAnchor());
        // the wheel the cable ran round, flat under the beam
        put(-4, f + 5, 0, "minecraft:polished_blackstone");
        for (int[] c : new int[][] {{-2, -1}, {-2, 0}, {-2, 1}, {2, -1}, {2, 0}, {2, 1}, {-1, -2}, {0, -2}, {1, -2}, {-1, 2}, {0, 2}, {1, 2}}) put(-4 + c[0], f + 5, c[1], "minecraft:polished_blackstone_slab[type=top]");
        for (int c : new int[] {-1, 1}) { put(-4 + c, f + 5, 0, "minecraft:dark_oak_slab[type=top]"); put(-4, f + 5, c, "minecraft:dark_oak_slab[type=top]"); }
        // what was left on the deck
        put(-6, f, -3, "minecraft:barrel[facing=up]#" + LOOT); put(-7, f, -3, "minecraft:barrel[facing=south]"); put(-7, f + 1, -3, "minecraft:barrel[facing=up]");
        put(-2, f, 3, "minecraft:raw_iron_block"); put(-3, f, 3, "minecraft:cobblestone"); put(-2, f, 2, "minecraft:cobblestone_slab[type=bottom]"); put(-3, f + 1, 3, "minecraft:cobblestone_slab[type=bottom]");
        for (int u = -3; u <= 0; u++) { if (!lost(0.3)) put(u, f, -4, "@fence"); if (!lost(0.3)) put(u, f, 4, "@fence"); }
        put(-8, f + 5, 0, "minecraft:chain[axis=y]"); put(-8, f + 4, 0, "minecraft:lantern[hanging=true]");
        mine(f);
    }

    private void mine(int f) {
        // the face: rough stone round a timbered mouth
        for (int v = -5; v <= 5; v++) for (int y = f - 1; y <= f + 6 - Math.abs(v) / 2; y++) if (Math.abs(v) > 1 || y > f + 2 || y < f) put(-11, y, v, stone());
        for (int v : new int[] {-5, -2, 2, 5}) footings.put(new P(-11, f - 1, v), "minecraft:cobblestone");
        for (int v : new int[] {-2, 2}) for (int y = f; y <= f + 3; y++) put(-10, y, v, log("y"));
        for (int v = -3; v <= 3; v++) put(-10, f + 4, v, "@stripped[axis=z]");
        // the drift
        for (int u = -23; u <= -11; u++) {
            for (int v = -2; v <= 2; v++) for (int y = f - 1; y <= f + 3; y++) {
                boolean shell = Math.abs(v) == 2 || y == f - 1 || y == f + 3;
                put(u, y, v, !shell ? AIR : u == -11 && y >= f ? cells.getOrDefault(new P(u, y, v), stone()) : y == f - 1 && Math.abs(v) < 2 ? mix(0.4) ? "minecraft:gravel" : "?minecraft:cobblestone" : "?minecraft:cobblestone");
            }
            if (u % 3 == 0) {
                for (int v : new int[] {-1, 1}) for (int y = f; y <= f + 1; y++) put(u, y, v, "@fence");
                for (int v = -1; v <= 1; v++) put(u, f + 2, v, "@planks");
            }
        }
        // the working: a low room with what is left of the vein, half fallen in
        String[] vein = {"minecraft:iron_ore", "minecraft:iron_ore", "minecraft:coal_ore", "minecraft:copper_ore"};
        for (int u = -30; u <= -24; u++) for (int v = -4; v <= 4; v++) for (int y = f - 1; y <= f + 4; y++) {
            boolean shell = u == -30 || Math.abs(v) == 4 || y == f - 1 || y == f + 4 || u == -24 && Math.abs(v) > 1;
            if (!shell) put(u, y, v, AIR);
            else if (mix(0.14)) put(u, y, v, vein[r.nextInt(vein.length)]);
            else put(u, y, v, "?minecraft:cobblestone");
        }
        for (int y = f - 1; y <= f + 2; y++) for (int v = -1; v <= 1; v++) if (y >= f) put(-24, y, v, AIR);
        if (!kept) for (int u = -29; u <= -27; u++) for (int v = -3; v <= 3; v++) { if (linked && Math.abs(v) < 2) continue; int up = 3 - (u + 29) - r.nextInt(2); for (int y = 0; y < up; y++) put(u, f + y, v, lost(0.5) ? "minecraft:gravel" : lost(0.5) ? "minecraft:cobblestone" : "minecraft:stone"); }
        for (int y = f; y <= f + 3; y++) for (int v : new int[] {-3, 3}) put(-25, y, v, log("y"));
        for (int v = -3; v <= 3; v++) put(-25, f + 3, v, log("z"));
        put(-26, f, 3, "minecraft:barrel[facing=up]#" + LOOT);
        if (!kept) put(-26, f + 3, -3, "minecraft:cobweb"); if (!kept) put(-19, f + 2, 1, "minecraft:cobweb");
        for (int u = linked ? -29 : -26; u <= -2; u++) if (!lost(0.15)) put(u, f, 0, "minecraft:rail[shape=east_west]");
    }

    // ---- the way through the hill ----

    /** A gallery three wide with a track down its middle and steps beside it, from a cell in the other mine's wall to the back of the working. */
    private void tunnel(java.util.List<int[]> way) {
        int n = way.size();
        Map<P, String> rock = new LinkedHashMap<>(), open = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            int[] c = way.get(i), a = way.get(Math.max(0, i - 1)), b = way.get(Math.min(n - 1, i + 1));
            int du = Integer.signum(b[0] - a[0]), dv = Integer.signum(b[2] - a[2]), y = c[1];
            boolean turn = du != 0 && dv != 0, up = b[1] > y, down = a[1] > y, stair = up || down;
            for (int p = -1; p <= 1; p++) for (int q = -1; q <= 1; q++) {
                // straight on: a slice across; in a turn: the whole square; in the wall of the other mine: one cell
                if (i == 0 ? p != 0 || q != 0 : !turn && (du != 0 ? p != 0 : q != 0)) continue;
                int u = c[0] + p, v = c[2] + q;
                for (int h = 0; h < (stair ? 4 : 3); h++) open.putIfAbsent(new P(u, y + h, v), AIR);
                rock.put(new P(u, y - 1, v), mix(0.35) ? "minecraft:gravel" : "?minecraft:cobblestone");
                rock.put(new P(u, y - 2, v), "?minecraft:cobblestone");
                boolean side = p != 0 || q != 0;
                if (stair && side) open.put(new P(u, y, v), "minecraft:cobblestone_stairs[facing=" + way(up ? du : -du, up ? dv : -dv) + "]");
            }
            if (i > 0 && !lost(0.15)) {
                String shape = stair ? "ascending_" + way(up ? du : -du, up ? dv : -dv) : turn ? corner(c, a, b) : du != 0 ? "east_west" : "north_south";
                open.put(new P(c[0], y, c[2]), "minecraft:rail[shape=" + shape + "]");
            }
            boolean level = i > 2 && i < n - 3 && !turn && way.get(i - 1)[1] == y && way.get(i + 1)[1] == y;
            if (level && i % 5 == 0) for (int w = -1; w <= 1; w++) {
                int u = c[0] + (du != 0 ? 0 : w), v = c[2] + (du != 0 ? w : 0);
                if (w != 0) for (int h = 0; h < 2; h++) open.put(new P(u, y + h, v), "@fence");
                open.put(new P(u, y + 2, v), "@planks");
            }
            if (kept && level && i % 10 == 2) open.put(new P(c[0] + (dv != 0 ? 1 : 0), y + 2, c[2] + (du != 0 ? 1 : 0)), "minecraft:lantern[hanging=true]");
        }
        int[] first = way.get(0), next = way.get(1);
        for (P p : java.util.List.copyOf(open.keySet())) for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {0, 0, -1}}) {
            P q = new P(p.u + d[0], p.y + d[1], p.v + d[2]);
            boolean inside = p.u == first[0] && p.v == first[2] && d[0] == first[0] - next[0] && d[2] == first[2] - next[2];   // the other mine's own air
            if (!inside) rock.putIfAbsent(q, "?minecraft:cobblestone");
        }
        rock.forEach((p, b) -> { if (!open.containsKey(p) && !cells.containsKey(p)) put(p.u, p.y, p.v, b); });
        cells.putAll(open);
    }

    private static String way(int du, int dv) { return du > 0 ? "east" : du < 0 ? "west" : dv > 0 ? "south" : "north"; }
    private static String corner(int[] c, int[] a, int[] b) {
        String one = way(a[0] - c[0], a[2] - c[2]), two = way(b[0] - c[0], b[2] - c[2]);
        return one.equals("north") || one.equals("south") ? one + "_" + two : two + "_" + one;
    }

    // ---- between ----

    /** A trestle of four legs that spread towards the ground; the line hangs in the gate at its head, so nothing stands in a rider's way. */
    private void mast(int u, int y) {
        for (int v = -4; v <= 4; v++) put(u, y + 1, v, "@stripped[axis=z]");
        for (int v = -4; v <= 4; v++) if (!lost(0.15)) put(u, y + 2, v, "@slab[type=bottom]");
        for (int d : new int[] {-1, 1}) {
            for (int v : new int[] {-3, 3}) put(u + d, y + 1, v, log("x"));
            for (int v : new int[] {-1, 1}) {
                for (int k = 0; k <= 7; k++) put(u + d, y - k, v * 3, log("y"));
                for (int k = 8; k <= 13; k++) put(u + d, y - k, v * 4, log("y"));
                foot(u + d, y - 14, v * 5, log("y"));
                put(u + d, y - 7, v * 4, log("y")); put(u + d, y - 13, v * 5, log("y"));
            }
        }
        for (int v = -2; v <= 2; v++) put(u, y - 6, v, "@stripped[axis=z]");
        for (int v : new int[] {-3, 3}) { put(u, y - 6, v, "@stripped[axis=z]"); put(u, y - 3, v, log("x")); }
        anchor(u, y);
        put(u, y, 4, "minecraft:chain[axis=y]"); if (!lost(0.4)) put(u, y - 1, 4, "minecraft:chain[axis=y]");
    }

    // ---- the ore bin ----

    private void lower() {
        int l = s.length(), g = s.foot(), f = g + Site.TOWER;
        for (int u = l - 5; u <= l + 9; u++) for (int v = -5; v <= 5; v++) for (int y = g; y <= f + 11; y++) put(u, y, v, AIR);
        for (int u : new int[] {l - 5, l, l + 4, l + 8}) for (int v : new int[] {-3, 3}) { for (int y = g; y <= f - 2; y++) put(u, y, v, log("y")); foot(u, g - 1, v, "minecraft:cobblestone"); }
        deck(l - 5, l + 8, 3, f - 1);
        // braces under the open end
        for (int v : new int[] {-3, 3}) for (int u = l - 4; u < l; u++) put(u, f - 3, v, "@fence");
        for (int v = -2; v <= 2; v++) put(l - 5, f - 3, v, "@fence");
        // the bin, with a hatch in the floor over it and a chute under it
        for (int u = l + 1; u <= l + 7; u++) for (int v = -3; v <= 3; v++) for (int y = f - 6; y <= f - 2; y++) {
            int in = Math.min(Math.min(u - l - 1, l + 7 - u), 3 - Math.abs(v)), low = y - (f - 6);
            boolean wall = in == 0 && low >= 2, slope = low < 2 && in == low;
            if (wall && (Math.abs(v) == 3 && (u == l + 4))) put(u, y, v, log("y"));
            else if (wall) put(u, y, v, lost(0.06) ? "@slab[type=top]" : "@planks");
            else if (slope) put(u, y, v, "@planks");
            else if (in > low || low >= 2 && in > 0) put(u, y, v, low <= 2 ? mix(0.25) ? "minecraft:raw_iron_block" : mix(0.5) ? "minecraft:cobblestone" : "minecraft:andesite" : low == 3 && mix(0.5) ? "minecraft:cobblestone_slab[type=bottom]" : AIR);
        }
        // under it: a siding across the line
        for (int v = -7; v <= 7; v++) if (Math.abs(v) <= 2 || !lost(0.25)) { put(l + 4, g, v, "minecraft:rail[shape=north_south]"); put(l + 4, g - 1, v, "minecraft:gravel"); footings.put(new P(l + 4, g - 1, v), "minecraft:cobblestone"); }   // loose gravel would drop the rails
        for (int u = l + 3; u <= l + 5; u++) for (int v = -1; v <= 1; v++) put(u, f - 1, v, "@trapdoor[facing=" + (u < l + 4 ? "west" : "east") + ",half=top,open=" + (v == 0) + "]");
        put(l + 4, f - 1, 0, AIR); put(l + 4, f - 1, 1, AIR); put(l + 4, f - 1, -1, AIR);
        for (int u : new int[] {l, l + 4, l + 8}) frame(u, f);
        roof(l - 1, l + 9, f);
        for (int v = -2; v <= 2; v++) for (int y = f; y <= f + 5; y++) if (!(Math.abs(v) <= 1 && y >= f + 2 && y <= f + 3)) put(l + 8, y, v, lost(0.1) ? AIR : "@planks");
        for (int u = l + 1; u <= l + 7; u++) for (int v : new int[] {-3, 3}) if (u != l + 4) for (int y = f; y <= f + 5; y++) if (y < f + 2 || y > f + 3) put(u, y, v, lost(0.12) ? AIR : "@planks");
        anchor(l, s.lowerAnchor());
        put(l + 7, f, -2, "minecraft:barrel[facing=up]#" + LOOT); if (!kept) put(l + 7, f, 2, "minecraft:cobweb"); put(l + 6, f, -2, "minecraft:barrel[facing=west]");
        for (int y = g; y <= f - 1; y++) put(l - 5, y, 4, "minecraft:ladder[facing=south]");
        footings.put(new P(l - 5, g, 4), "minecraft:ladder[facing=south]");
        for (int u = l - 4; u < l; u++) for (int v : new int[] {-3, 3}) if (!lost(0.3)) put(u, f, v, "@fence");
    }

    /** The first wood is the place's; {@code @log[axis=y]} and so on. */
    static String resolve(String b, String wood) {
        if (!b.startsWith("@")) return b;
        int end = 1;
        while (end < b.length() && Character.isLetter(b.charAt(end))) end++;
        String role = b.substring(1, end), rest = b.substring(end);
        return "minecraft:" + (role.equals("stripped") ? "stripped_" + wood + "_log" : wood + "_" + role) + rest;
    }

    Map<String, Integer> count() { Map<String, Integer> m = new HashMap<>(); cells.values().forEach(b -> m.merge(b, 1, Integer::sum)); return m; }
}
