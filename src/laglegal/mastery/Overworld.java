package laglegal.mastery;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Remembers where each player left the overworld. /overworld and the hub portal (which aims at the
 * world spawn) take them back there.
 */
final class Overworld implements Listener, CommandExecutor {
    private static final String WORLD = "world";
    private static final String HUB = "hub";

    private final NamespacedKey key;

    Overworld(MasteryPlugin plugin) {
        key = new NamespacedKey(plugin, "overworld_position");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        // Only from the lobby: anywhere else it would be a free escape.
        if (!player.getWorld().getName().equals(HUB)) {
            player.sendMessage(Component.text("Use /hub primeiro.", NamedTextColor.RED));
            return true;
        }
        World world = player.getServer().getWorld(WORLD);
        if (world != null) {
            Location last = load(player, world);
            player.teleport(last == null ? world.getSpawnLocation() : last);
        }
        return true;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeave(PlayerTeleportEvent event) {
        if (event.getFrom().getWorld().getName().equals(WORLD)
                && !event.getTo().getWorld().getName().equals(WORLD)) {
            save(event.getPlayer(), event.getFrom());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (player.getWorld().getName().equals(WORLD) && !player.isDead()) {
            save(player, player.getLocation());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortal(PlayerTeleportEvent event) {
        World world = event.getTo().getWorld();
        if (!event.getFrom().getWorld().getName().equals(HUB) || !world.getName().equals(WORLD)) {
            return;
        }
        Location spawn = world.getSpawnLocation();
        Location to = event.getTo();
        // Teleports aimed elsewhere, such as to another player, are left alone.
        if (Math.abs(to.getX() - spawn.getX()) > 3 || Math.abs(to.getZ() - spawn.getZ()) > 3) {
            return;
        }
        Location last = load(event.getPlayer(), world);
        if (last != null) {
            event.setTo(last);
        }
    }

    private void save(Player player, Location at) {
        player.getPersistentDataContainer().set(key, PersistentDataType.STRING,
                at.getX() + "," + at.getY() + "," + at.getZ() + "," + at.getYaw() + "," + at.getPitch());
    }

    private Location load(Player player, World world) {
        String text = player.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (text == null) {
            return null;
        }
        String[] part = text.split(",");
        return new Location(world, Double.parseDouble(part[0]), Double.parseDouble(part[1]),
                Double.parseDouble(part[2]), Float.parseFloat(part[3]), Float.parseFloat(part[4]));
    }
}
