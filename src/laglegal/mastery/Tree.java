package laglegal.mastery;

import java.util.Set;
import java.util.TreeSet;

/** 5x5 talent tree. Nodes are indexed row by row; the center is the free root. */
public final class Tree {
    public static final int SIZE = 5;
    public static final int ROOT = 12;
    public static final int NODES = SIZE * SIZE - 1;

    private Tree() {
    }

    public static boolean isCorner(int node) {
        return node == 0 || node == 4 || node == 20 || node == 24;
    }

    public static boolean isOwned(Set<Integer> owned, int node) {
        return node == ROOT || owned.contains(node);
    }

    /** A node opens only when an orthogonal neighbor is already owned. */
    public static boolean isAvailable(Set<Integer> owned, int node) {
        if (node < 0 || node >= SIZE * SIZE || isOwned(owned, node)) {
            return false;
        }
        int row = node / SIZE;
        int column = node % SIZE;
        return (row > 0 && isOwned(owned, node - SIZE))
                || (row < SIZE - 1 && isOwned(owned, node + SIZE))
                || (column > 0 && isOwned(owned, node - 1))
                || (column < SIZE - 1 && isOwned(owned, node + 1));
    }

    /** Like {@link #isAvailable(Set, int)}, while the tree still has points left. */
    public static boolean canLearn(Set<Integer> owned, int node, int limit) {
        return owned.size() < limit && isAvailable(owned, node);
    }

    /** Branch of a node: 0 top, 1 right, 2 bottom, 3 left, counted clockwise around the root. */
    public static int branch(int node) {
        int row = node / SIZE - 2;
        int column = node % SIZE - 2;
        if (row < 0 && column <= -row && column > row) {
            return 0;
        }
        if (column > 0 && row <= column && row > -column) {
            return 1;
        }
        if (row > 0 && column >= -row && column < row) {
            return 2;
        }
        return 3;
    }

    public static Set<Integer> decode(String text) {
        Set<Integer> owned = new TreeSet<>();
        if (text == null || text.isBlank()) {
            return owned;
        }
        for (String part : text.split(",")) {
            owned.add(Integer.parseInt(part.trim()));
        }
        return owned;
    }

    public static String encode(Set<Integer> owned) {
        StringBuilder text = new StringBuilder();
        for (int node : new TreeSet<>(owned)) {
            if (!text.isEmpty()) {
                text.append(',');
            }
            text.append(node);
        }
        return text.toString();
    }
}
