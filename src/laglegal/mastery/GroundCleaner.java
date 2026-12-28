package laglegal.mastery;

import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Every hour removes the items lying on the ground. Kept: loot waiting for its owner, and whatever
 * lies where a player died in the last five minutes.
 */
final class GroundCleaner implements Listener {
    private static final int INTERVAL = 60 * 60;
    private static final int WARNING = 30;
    private static final long DEATH_GRACE_MILLIS = 5 * 60 * 1000L;
    private static final double DEATH_RADIUS = 10;

    private final Map<Location, Long> deaths = new HashMap<>();
    private int left = INTERVAL;

    GroundCleaner(MasteryPlugin plugin) {
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> tick(), 20, 20);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        deaths.put(event.getEntity().getLocation(), System.currentTimeMillis());
    }

    private void tick() {
        left--;
        if (left == WARNING) {
            tell("Itens no chão somem em " + WARNING + " s.");
        } else if (left <= 0) {
            left = INTERVAL;
            clean();
        }
    }

    private void clean() {
        long now = System.currentTimeMillis();
        deaths.values().removeIf(when -> now - when > DEATH_GRACE_MILLIS);
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Item item : world.getEntitiesByClass(Item.class)) {
                if (item.getOwner() == null && !item.isUnlimitedLifetime() && !nearDeath(item.getLocation())) {
                    item.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            tell("Chão limpo: " + removed + " itens removidos.");
        }
    }

    private boolean nearDeath(Location at) {
        return deaths.keySet().stream().anyMatch(death -> death.getWorld() == at.getWorld()
                && death.distanceSquared(at) <= DEATH_RADIUS * DEATH_RADIUS);
    }

    private static void tell(String text) {
        Bukkit.getOnlinePlayers().forEach(player -> {
            player.showTitle(Title.title(Component.empty(), Component.text(text, NamedTextColor.GOLD)));
            player.sendMessage(Component.text(text, NamedTextColor.GRAY));
        });
    }
}
