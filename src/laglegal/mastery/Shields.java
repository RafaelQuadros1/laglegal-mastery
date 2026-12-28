package laglegal.mastery;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** The shield tree's reflect: a blocked hit may send half of it back. */
final class Shields implements Listener {
    private final MasteryPlugin plugin;

    Shields(MasteryPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlock(EntityDamageByEntityEvent event) {
        // Fully blocked: nothing got through to the player.
        if (!(event.getEntity() instanceof Player player) || !player.isBlocking() || event.getFinalDamage() > 0) {
            return;
        }
        double chance = plugin.total(player.getActiveItem(), Stat.REFLECT);
        Object source = event.getDamager() instanceof Projectile projectile ? projectile.getShooter()
                : event.getDamager();
        // Mobs only, so the shield never turns into PvP damage.
        if (chance > 0 && source instanceof LivingEntity attacker && !(attacker instanceof Player)
                && ThreadLocalRandom.current().nextDouble() < chance) {
            double back = event.getDamage() / 2;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (attacker.isValid() && !attacker.isDead()) {
                    attacker.damage(back, player);
                    player.playSound(player.getLocation(), Sound.ENCHANT_THORNS_HIT, 1, 1);
                }
            });
        }
    }
}
