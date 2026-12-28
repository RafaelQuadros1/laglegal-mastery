package laglegal.mastery;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

/**
 * /pescaauto: reels and recasts for the player. It uses the rod the way a click does, so
 * enchantments, baits, mastery and durability behave as in normal fishing. Moving away from where
 * it was turned on turns it off.
 */
final class AutoFishing implements Listener, CommandExecutor {
    private static final int REEL_DELAY = 5;
    private static final int CAST_DELAY = 20;
    private static final double MAX_DRIFT = 0.5;

    private final MasteryPlugin plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();

    /** One per activation, compared by identity so tasks from an earlier activation do nothing. */
    private static final class Session {
        private final Location anchor;

        private Session(Location anchor) {
            this.anchor = anchor;
        }
    }

    AutoFishing(MasteryPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (sessions.remove(player.getUniqueId()) != null) {
            say(player, "Pesca automática desligada.", NamedTextColor.GRAY);
        } else if (rodHand(player) == null) {
            say(player, "Segure uma vara de pesca.", NamedTextColor.RED);
        } else {
            sessions.put(player.getUniqueId(), new Session(player.getLocation()));
            say(player, "Pesca automática ligada. Fique olhando para a água; /pescaauto desliga.",
                    NamedTextColor.GREEN);
            if (player.getFishHook() == null) {
                use(player);
            }
        }
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBite(PlayerFishEvent event) {
        Player player = event.getPlayer();
        if (event.getState() != PlayerFishEvent.State.BITE) {
            return;
        }
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        FishHook hook = event.getHook();
        later(REEL_DELAY, () -> {
            // The player may have reeled in or turned it off in the meantime.
            if (!active(player, session) || !hook.isValid() || !use(player)) {
                return;
            }
            later(CAST_DELAY, () -> {
                if (active(player, session) && player.getFishHook() == null) {
                    use(player);
                }
            });
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        stopIfMoved(event.getPlayer(), event.getTo());
    }

    // Teleports have their own handler list, so onMove does not receive them.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        stopIfMoved(event.getPlayer(), event.getTo());
    }

    private void stopIfMoved(Player player, Location to) {
        Session session = sessions.get(player.getUniqueId());
        // distanceSquared throws across worlds, so compare the worlds first.
        if (session == null || session.anchor.getWorld().equals(to.getWorld())
                && session.anchor.distanceSquared(to) <= MAX_DRIFT * MAX_DRIFT) {
            return;
        }
        sessions.remove(player.getUniqueId());
        say(player, "Pesca automática desligada: você se mexeu.", NamedTextColor.GRAY);
    }

    private boolean active(Player player, Session session) {
        if (!player.isOnline() || player.isDead()) {
            return false;
        }
        // Passengers fire no move event, so the position is checked again before using the rod.
        stopIfMoved(player, player.getLocation());
        return sessions.get(player.getUniqueId()) == session;
    }

    /** Casts or reels in. Turns itself off without a rod, before it breaks or with no room left. */
    private boolean use(Player player) {
        EquipmentSlot hand = rodHand(player);
        ItemStack rod = hand == null ? null : player.getInventory().getItem(hand);
        if (rod == null || worn(rod)) {
            sessions.remove(player.getUniqueId());
            say(player, rod == null ? "Pesca automática desligada: sem vara na mão."
                    : "Pesca automática desligada: a vara vai quebrar.", NamedTextColor.RED);
            return false;
        }
        // With inventory and stock full the next catch would be left on the ground.
        if (player.getInventory().firstEmpty() == -1 && !plugin.stock().hasFreeSlot(player)) {
            sessions.remove(player.getUniqueId());
            say(player, "Pesca automática desligada: inventário e estoque cheios.", NamedTextColor.RED);
            return false;
        }
        ServerPlayer handle = ((CraftPlayer) player).getHandle();
        InteractionHand used = hand == EquipmentSlot.HAND ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        handle.gameMode.useItem(handle, handle.level(), handle.getItemInHand(used), used);
        player.swingHand(hand);
        return true;
    }

    private static boolean worn(ItemStack rod) {
        return rod.getItemMeta() instanceof Damageable damage && !rod.getItemMeta().isUnbreakable()
                && Material.FISHING_ROD.getMaxDurability() - damage.getDamage() <= 5;
    }

    private static EquipmentSlot rodHand(Player player) {
        if (player.getInventory().getItemInMainHand().getType() == Material.FISHING_ROD) {
            return EquipmentSlot.HAND;
        }
        return player.getInventory().getItemInOffHand().getType() == Material.FISHING_ROD
                ? EquipmentSlot.OFF_HAND : null;
    }

    private void later(int ticks, Runnable task) {
        plugin.getServer().getScheduler().runTaskLater(plugin, task, ticks);
    }

    private static void say(Player player, String text, NamedTextColor color) {
        player.sendMessage(Component.text(text, color));
    }
}
