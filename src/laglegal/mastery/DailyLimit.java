package laglegal.mastery;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Items of one tree a player upgraded on a day, stored as "date|id,id". */
public final class DailyLimit {
    private DailyLimit() {
    }

    public static Set<String> items(String stored, String today) {
        String prefix = today + "|";
        if (stored == null || !stored.startsWith(prefix)) {
            return new LinkedHashSet<>();
        }
        return new LinkedHashSet<>(List.of(stored.substring(prefix.length()).split(",")));
    }

    /** An item already upgraded today stays allowed; a null id is an item never upgraded. */
    public static boolean allows(String stored, String today, String id, int limit) {
        Set<String> items = items(stored, today);
        return (id != null && items.contains(id)) || items.size() < limit;
    }

    public static String record(String stored, String today, String id) {
        Set<String> items = items(stored, today);
        items.add(id);
        return today + "|" + String.join(",", items);
    }
}
