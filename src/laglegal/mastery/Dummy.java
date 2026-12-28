package laglegal.mastery;

import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;

/** A training dummy: hits never hurt it, and whoever hits sees how much damage they would deal. */
final class Dummy implements Listener {
    private static final String TAG = "ll.dummy";

    private final MasteryPlugin plugin;
    private Villager dummy;

    Dummy(MasteryPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> keep(), 100, 100);
    }

    /** Not saved: it is put back whenever its chunk is loaded. */
    private void keep() {
        ConfigurationSection at = plugin.getConfig().getConfigurationSection("dummy");
        World world = at == null ? null : Bukkit.getWorld(at.getString("world", "hub"));
        if (world == null || (dummy != null && dummy.isValid())) {
            return;
        }
        Location location = new Location(world, at.getDouble("x"), at.getDouble("y"), at.getDouble("z"),
                (float) at.getDouble("yaw"), 0);
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return;
        }
        dummy = world.spawn(location, Villager.class, villager -> {
            villager.setAI(false);
            villager.setSilent(true);
            villager.setPersistent(false);
            villager.addScoreboardTag(TAG);
            villager.customName(Component.text("Saco de Pancada", NamedTextColor.GOLD));
            villager.setCustomNameVisible(true);
        });
    }

    void clear() {
        if (dummy != null) {
            dummy.remove();
        }
    }

    /** Runs last, after every damage bonus, and even if the lobby region already cancelled the hit. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent event) {
        if (!event.getEntity().getScoreboardTags().contains(TAG)
                || event.getCause() == EntityDamageEvent.DamageCause.KILL) {
            return;
        }
        double damage = event.getFinalDamage();
        event.setCancelled(true);
        if (!(event.getDamageSource().getCausingEntity() instanceof Player player)) {
            return;
        }
        String shown = String.format(Locale.ROOT, "%.1f", damage);
        player.sendActionBar(Component.text("Dano: " + shown, NamedTextColor.RED));
        event.getEntity().customName(Component.text("Saco de Pancada: " + shown, NamedTextColor.GOLD));
        Location body = event.getEntity().getLocation().add(0, 1, 0);
        body.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, body, 8, 0.2, 0.3, 0.2, 0.1);
        player.playSound(body, Sound.ENTITY_PLAYER_ATTACK_STRONG, 1, 1);
    }

    /** A villager would otherwise open its trade screen. */
    @EventHandler
    public void onUse(PlayerInteractEntityEvent event) {
        if (event.getRightClicked().getScoreboardTags().contains(TAG)) {
            event.setCancelled(true);
        }
    }
}
