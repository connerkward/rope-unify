package io.github.connerkward.ropeunify.oreline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Finds the shortest gallery from any of a mine's mouths to the back of an ore line's working (A*, from the working,
 * where there is least room, towards whichever mouth is nearest). It goes straight or turns square, climbs or
 * falls one block a cell on the straight, stays {@link #ROCK} under the ground and keeps out of everything else. A way is its cells {x, first air y, z}, mouth first.
 */
final class Tunnel {
    /** ground over the first air cell; cells straight on after a turn; level cells at either end */
    static final int ROCK = 6, LEG = 6, ENDS = 4;
    /** states looked at for one site, and for all of them */
    private static final int MOST = 60_000, IN_ALL = 300_000;
    private static final int TURN = 3;
    private static final int[][] DIR = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private record At(int x, int y, int z, int dir) {}
    private record Node(At at, Node from, int cost, int guess) {}

    private final Heights ground;
    private final int[][] mouths, solid;
    private final Map<Long, Integer> roof = new HashMap<>();
    private final Map<Long, Boolean> free = new HashMap<>();
    int looked;

    Tunnel(Heights ground, int[][] mouths, int[][] solid) { this.ground = ground; this.mouths = mouths; this.solid = solid; }

    /**
     * @param end last cell of the way {x, y, z}
     * @param dir {dx, dz} the way arrives in
     * @param own the line's own working, to be entered only at its end
     */
    List<int[]> to(int[] end, int[] dir, int[] own) {
        int d = way(-dir[0], -dir[1]);
        Map<At, int[]> goals = new HashMap<>();
        for (int[] m : mouths) {
            boolean ok = true;
            for (int i = 1; i <= ENDS && ok; i++) ok = i < 3 ? roof(m[0] + i * m[3], m[2] + i * m[4]) >= m[1] + ROCK : sound(m[0] + i * m[3], m[1], m[2] + i * m[4], own);
            if (ok) goals.put(new At(m[0] + ENDS * m[3], m[1], m[2] + ENDS * m[4], way(-m[3], -m[4])), m);
        }
        if (goals.isEmpty()) return null;
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt((Node n) -> n.guess).thenComparingInt(n -> -n.cost));
        Map<At, Integer> best = new HashMap<>();
        push(open, best, new At(end[0] - (ENDS + 1) * dir[0], end[1], end[2] - (ENDS + 1) * dir[1], d), null, 0, goals.keySet(), end[1]);
        for (int n = 0; !open.isEmpty() && n < MOST && looked < IN_ALL; n++, looked++) {
            Node now = open.poll();
            At a = now.at;
            if (best.get(a) < now.cost) continue;
            int[] m = goals.get(a);
            if (m != null) {
                int whole = now.cost + deep(a, end[1]) * 3 / 2;
                if (now.guess < whole) open.add(new Node(a, now.from, now.cost, whole));   // a better mouth may still be reached: come back to this one
                else { List<int[]> way = cells(now, end, dir, m); if (!crossed(way)) return way; continue; }
            }
            int came = now.from == null ? 0 : a.y - now.from.at.y;
            for (int turn = -1; turn <= 1; turn++) {
                int k = a.dir + turn & 3, dx = DIR[k][0], dz = DIR[k][1];
                if (turn == 0) {
                    for (int up = -1; up <= 1; up++) if (up * came >= 0 && sound(a.x + dx, a.y + up, a.z + dz, own)) push(open, best, new At(a.x + dx, a.y + up, a.z + dz, k), now, now.cost + 1, goals.keySet(), end[1]);
                } else if (came == 0) {   // no step in a corner
                    boolean ok = true;
                    for (int i = 1; i <= LEG && ok; i++) ok = sound(a.x + i * dx, a.y, a.z + i * dz, own);
                    if (ok) push(open, best, new At(a.x + LEG * dx, a.y, a.z + LEG * dz, k), now, now.cost + LEG + TURN, goals.keySet(), end[1]);
                }
            }
        }
        return null;
    }

    /** a mouth far down the stair costs the climb back up, so a short tunnel from the bottom of the mine does not win over a longer one near the top */
    private static int deep(At mouth, int top) { return Math.max(0, top - mouth.y); }

    private static int way(int dx, int dz) { int k = 0; while (DIR[k][0] != dx || DIR[k][1] != dz) k++; return k; }

    /** whether the last cells of a way could be dug there at all */
    boolean ends(int[] end, int[] dir) {
        for (int i = 0; i <= ENDS + 1; i++) if (!sound(end[0] - i * dir[0], end[1], end[2] - i * dir[1], null)) return false;
        return true;
    }

    private static void push(PriorityQueue<Node> open, Map<At, Integer> best, At at, Node from, int cost, Iterable<At> goals, int top) {
        if (best.getOrDefault(at, Integer.MAX_VALUE) <= cost) return;
        best.put(at, cost);
        int left = Integer.MAX_VALUE;
        for (At g : goals) left = Math.min(left, Math.max(Math.abs(at.x - g.x) + Math.abs(at.z - g.z), Math.abs(at.y - g.y)) + deep(g, top));
        open.add(new Node(at, from, cost, cost + left * 3 / 2));   // leaning to the goal: a little longer at worst, and a hundredth of the looking
    }

    private static List<int[]> cells(Node last, int[] end, int[] dir, int[] mouth) {
        List<int[]> way = new ArrayList<>();
        for (int i = 0; i < ENDS; i++) way.add(new int[] {mouth[0] + i * mouth[3], mouth[1], mouth[2] + i * mouth[4]});
        for (Node n = last; n != null; n = n.from) {
            int back = n.from == null || n.from.at.dir == n.at.dir ? 0 : LEG - 1;
            for (int i = 0; i <= back; i++) way.add(new int[] {n.at.x - i * DIR[n.at.dir][0], n.at.y, n.at.z - i * DIR[n.at.dir][1]});
        }
        for (int i = ENDS; i >= 0; i--) way.add(new int[] {end[0] - i * dir[0], end[1], end[2] - i * dir[1]});
        return way;
    }

    private int roof(int x, int z) {
        return roof.computeIfAbsent((long) x << 32 | z & 0xffffffffL, k -> {
            int low = Integer.MAX_VALUE;
            for (int[] d : new int[][] {{0, 0}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) low = Math.min(low, ground.at(x + d[0], z + d[1]));
            return low;
        });
    }

    private boolean sound(int x, int y, int z, int[] own) {
        if (roof(x, z) < y + ROCK) return false;
        int[] box = {x - 2, y - 2, z - 2, x + 2, y + 4, z + 2};
        if (own != null && OreLines.hits(box, new int[][] {own})) return false;
        return free.computeIfAbsent(net.minecraft.core.BlockPos.asLong(x, y, z), k -> !OreLines.hits(box, solid));
    }

    /** whether it runs into itself; the cells just before and after a corner are near each other anyway */
    private static boolean crossed(List<int[]> way) {
        for (int i = 0; i < way.size(); i++) for (int k = i + 10; k < way.size(); k++) {
            int[] a = way.get(i), b = way.get(k);
            if (Math.max(Math.abs(a[0] - b[0]), Math.abs(a[2] - b[2])) < 5 && Math.abs(a[1] - b[1]) < 7) return true;
        }
        return false;
    }
}
