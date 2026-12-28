package laglegal.mastery;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Whoever enters the lobby, by joining or coming from another world, is put in adventure mode.
 * Multiverse only does it on world changes. A mode set while already there is left alone.
 *
 * <p>An operator in creative keeps it in every world, over both this and Multiverse's per-world mode.
 *
 * <p>The lobby is on easy, so that Bedrock clients show the portal warden; the protection that
 * peaceful gave is done here: nobody gets hungry, and only other players can hurt.
 */
final class Lobby implements Listener {
    private static final String WORLD = "hub";
    /** Runs after the join teleport and other plugins have settled. */
    private static final int DELAY = 20;

    private final MasteryPlugin plugin;
    /** Operators who arrived in creative and have not had it restored yet. */
    private final Set<UUID> keepCreative = new HashSet<>();

    Lobby(MasteryPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        enter(event.getPlayer());
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        enter(event.getPlayer());
    }

    private void enter(Player player) {
        // Read now: Multiverse changes the mode one tick after the world change.
        if (player.isOp() && player.getGameMode() == GameMode.CREATIVE) {
            keepCreative.add(player.getUniqueId());
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            boolean keep = keepCreative.remove(player.getUniqueId());
            if (!player.isOnline()) {
                return;
            }
            if (keep) {
                player.setGameMode(GameMode.CREATIVE);
            }
            if (player.getWorld().getName().equals(WORLD)) {
                if (!keep) {
                    player.setGameMode(GameMode.ADVENTURE);
                }
                feed(player);
            }
        }, DELAY);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.getWorld().getName().equals(WORLD)) {
            return;
        }
        // Falling out of the world and /kill still work, or a player could be stuck forever.
        EntityDamageEvent.DamageCause cause = event.getCause();
        if (cause != EntityDamageEvent.DamageCause.VOID && cause != EntityDamageEvent.DamageCause.KILL
                && !(event.getDamageSource().getCausingEntity() instanceof Player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent event) {
        if (event.getEntity().getWorld().getName().equals(WORLD)
                && event.getFoodLevel() < event.getEntity().getFoodLevel()) {
            event.setCancelled(true);
        }
    }

    private static void feed(Player player) {
        player.setFoodLevel(20);
        player.setSaturation(5);
    }
}
