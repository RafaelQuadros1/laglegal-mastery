package laglegal.mastery;

import java.util.Set;

/** Island choice and helper wave sizes of the arena; free of Bukkit state so it can be tested. */
public final class ArenaRules {
    private ArenaRules() {
    }

    /**
     * Islands are numbered from 1 and repeat the themes in order. Returns the lowest free built island of
     * the theme, or else the lowest free one still to be built.
     */
    public static int pickIsland(Set<Integer> built, Set<Integer> busy, int theme, int themes) {
        int built0 = built.stream()
                .filter(island -> (island - 1) % themes == theme && !busy.contains(island))
                .mapToInt(Integer::intValue).min().orElse(0);
        if (built0 > 0) {
            return built0;
        }
        int island = theme + 1;
        while (busy.contains(island) || built.contains(island)) {
            island += themes;
        }
        return island;
    }

    /** Most helpers alive at once. */
    public static int helperCap(int count, int players) {
        return count + Math.max(0, players - 1);
    }

    /** Helpers to add at the start of a phase (1 to 3), given how many are still alive. */
    public static int wave(int phase, int count, int players, int alive) {
        int share = phase == 1 ? (count + 1) / 2 : phase == 2 ? (3 * count + 3) / 4 : count;
        return Math.max(0, Math.min(share + Math.max(0, players - 1), helperCap(count, players) - alive));
    }
}
