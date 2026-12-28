import java.util.HashSet;
import java.util.Set;
import laglegal.mastery.ArenaRules;
import laglegal.mastery.DailyLimit;
import laglegal.mastery.Tree;

/** Plain checks for the tree rules; run with java -ea. */
public class TreeTest {
    public static void main(String[] args) {
        Set<Integer> owned = new HashSet<>();
        for (int node = 0; node < 25; node++) {
            boolean next = node == 7 || node == 11 || node == 13 || node == 17;
            check(Tree.isAvailable(owned, node) == next, "start " + node);
        }
        owned.add(13);
        check(Tree.isAvailable(owned, 14), "right of an owned node");
        check(Tree.isAvailable(owned, 8), "above an owned node");
        check(!Tree.isAvailable(owned, 9), "diagonal");
        check(!Tree.isAvailable(owned, 13), "already owned");
        owned.clear();
        owned.add(9);
        check(!Tree.isAvailable(owned, 10), "no wrap between rows");

        Set<Integer> all = new HashSet<>();
        boolean grew = true;
        while (grew) {
            grew = false;
            for (int node = 0; node < 25; node++) {
                if (Tree.isAvailable(all, node)) {
                    all.add(node);
                    grew = true;
                }
            }
        }
        check(all.size() == Tree.NODES, "every node is reachable");

        int[] branches = new int[4];
        for (int node = 0; node < 25; node++) {
            if (node != Tree.ROOT) {
                branches[Tree.branch(node)]++;
            }
        }
        for (int count : branches) {
            check(count == 6, "branches are even");
        }
        check(Tree.decode(Tree.encode(Set.of(13, 7, 24))).equals(Set.of(7, 13, 24)), "encode round trip");
        check(Tree.decode(null).isEmpty(), "no data");
        check(Tree.canLearn(Set.of(7), 2, 2), "point left");
        check(!Tree.canLearn(Set.of(7), 2, 1), "no points left");
        check(DailyLimit.allows(null, "d1", null, 1), "first item of the day");
        String day = DailyLimit.record(null, "d1", "a");
        check(DailyLimit.allows(day, "d1", "a", 1), "same item again");
        check(!DailyLimit.allows(day, "d1", "b", 1), "second item");
        check(!DailyLimit.allows(day, "d1", null, 1), "new item without id");
        check(DailyLimit.allows(day, "d2", "b", 1), "next day");
        check(DailyLimit.items(DailyLimit.record(day, "d1", "b"), "d1").size() == 2, "two items");
        check(ArenaRules.pickIsland(Set.of(), Set.of(), 0, 4) == 1, "first island of a theme");
        check(ArenaRules.pickIsland(Set.of(1, 5), Set.of(1), 0, 4) == 5, "free built island");
        check(ArenaRules.pickIsland(Set.of(1, 5), Set.of(), 0, 4) == 1, "island reused");
        check(ArenaRules.pickIsland(Set.of(1, 5), Set.of(1, 5), 0, 4) == 9, "new island when all busy");
        check(ArenaRules.pickIsland(Set.of(1), Set.of(1), 2, 4) == 3, "theme kept");
        check(ArenaRules.wave(1, 4, 1, 0) == 2, "first wave");
        check(ArenaRules.wave(2, 4, 1, 0) == 3, "second wave");
        check(ArenaRules.wave(3, 4, 1, 0) == 4, "third wave");
        check(ArenaRules.wave(1, 4, 4, 0) == 5, "group wave");
        check(ArenaRules.wave(3, 4, 1, 3) == 1, "cap");
        check(ArenaRules.wave(2, 4, 1, 6) == 0, "over the cap");
        System.out.println("TreeTest OK");
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError(name);
        }
    }
}
