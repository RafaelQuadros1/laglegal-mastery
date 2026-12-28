package laglegal.mastery;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Weapon talents applied when damage happens. */
final class Combat implements Listener {
    private static final double LIGHTNING_DAMAGE = 5;
    private static final double LONG_RANGE = 20;
    private static final double MULTISHOT_ANGLE = Math.toRadians(10);
    private static final double SHOCKWAVE_RADIUS = 3;
    private static final double SHOCKWAVE_RATIO = 0.4;

    private final MasteryPlugin plugin;
    /** Thrown weapons carry their bonuses, so switching items mid flight changes nothing. */
    private final NamespacedKey projectileBonus;
    private final NamespacedKey projectileLightning;
    private final NamespacedKey projectileLongshot;
    /** Set while dealing talent damage, so it cannot trigger talents again. */
    private boolean dealing;

    Combat(MasteryPlugin plugin) {
        this.plugin = plugin;
        this.projectileBonus = new NamespacedKey(plugin, "projectile_bonus");
        this.projectileLightning = new NamespacedKey(plugin, "projectile_lightning");
        this.projectileLongshot = new NamespacedKey(plugin, "projectile_longshot");
    }

    private static boolean roll(double chance) {
        return chance > 0 && ThreadLocalRandom.current().nextDouble() < chance;
    }

    private static boolean isMelee(EntityDamageByEntityEvent event) {
        DamageCause cause = event.getCause();
        return cause == DamageCause.ENTITY_ATTACK;
    }

    /** A spear can stab from the off hand; its own talents apply then. */
    private static ItemStack weaponOf(Player player) {
        if (player.hasActiveItem() && player.getActiveItemHand() == EquipmentSlot.OFF_HAND
                && Tag.ITEMS_SPEARS.isTagged(player.getActiveItem().getType())) {
            return player.getActiveItem();
        }
        return player.getInventory().getItemInMainHand();
    }

    /** Bow and crossbow talents that act when the shot leaves the weapon. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(event.getProjectile() instanceof AbstractArrow arrow)) {
            return;
        }
        ItemStack weapon = event.getBow();
        // Bows only: a crossbow takes its arrow when loading, so keeping it here would duplicate it.
        boolean mainShot = arrow.getPickupStatus() == AbstractArrow.PickupStatus.ALLOWED;
        ItemStack consumed = event.getConsumable();
        if (weapon != null && weapon.getType() == Material.BOW && consumed != null && event.shouldConsumeItem()
                && arrow.getPickupStatus() == AbstractArrow.PickupStatus.ALLOWED
                && roll(plugin.total(weapon, Stat.ARROW_SAVE))) {
            // One arrow is given back and the fired one cannot be picked up, so the total never grows.
            ItemStack refund = consumed.asOne();
            arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                for (ItemStack rest : player.getInventory().addItem(refund).values()) {
                    player.getWorld().dropItem(player.getLocation(), rest);
                }
            });
        }
        if (roll(plugin.total(weapon, Stat.PIERCE))) {
            arrow.setPierceLevel(Math.min(127, arrow.getPierceLevel() + 1));
        }
        // The side arrows of the Multishot enchantment are not ALLOWED, so this rolls once per shot.
        if (mainShot && roll(plugin.total(weapon, Stat.MULTISHOT))) {
            double bonus = plugin.total(weapon, Stat.PROJECTILE);
            for (double angle : new double[] {-MULTISHOT_ANGLE, MULTISHOT_ANGLE}) {
                Arrow extra = player.launchProjectile(Arrow.class, arrow.getVelocity().rotateAroundY(angle));
                extra.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                if (bonus > 0) {
                    extra.getPersistentDataContainer().set(projectileBonus, PersistentDataType.DOUBLE, bonus);
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof AbstractArrow arrow) || !(arrow.getShooter() instanceof Player)) {
            return;
        }
        ItemStack weapon = arrow.getWeapon();
        double bonus = plugin.total(weapon, Stat.PROJECTILE);
        double lightning = plugin.total(weapon, Stat.LIGHTNING);
        if (bonus > 0) {
            arrow.getPersistentDataContainer().set(projectileBonus, PersistentDataType.DOUBLE, bonus);
        }
        double longshot = plugin.total(weapon, Stat.LONGSHOT);
        if (longshot > 0) {
            arrow.getPersistentDataContainer().set(projectileLongshot, PersistentDataType.DOUBLE, longshot);
        }
        if (lightning > 0) {
            arrow.getPersistentDataContainer().set(projectileLightning, PersistentDataType.DOUBLE, lightning);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (dealing || !(event.getEntity() instanceof LivingEntity target)) {
            return;
        }
        Entity damager = event.getDamager();
        if (damager instanceof AbstractArrow arrow) {
            double bonus = arrow.getPersistentDataContainer()
                    .getOrDefault(projectileBonus, PersistentDataType.DOUBLE, 0.0);
            Location origin = arrow.getOrigin();
            if (origin != null && origin.getWorld() == target.getWorld()
                    && origin.distanceSquared(target.getLocation()) > LONG_RANGE * LONG_RANGE) {
                bonus += arrow.getPersistentDataContainer()
                        .getOrDefault(projectileLongshot, PersistentDataType.DOUBLE, 0.0);
            }
            event.setDamage(event.getDamage() * (1 + bonus));
            if (roll(arrow.getPersistentDataContainer()
                    .getOrDefault(projectileLightning, PersistentDataType.DOUBLE, 0.0))) {
                lightning(event, target);
            }
            return;
        }
        if (!(damager instanceof Player player) || !isMelee(event)) {
            return;
        }
        ItemStack weapon = weaponOf(player);
        double extra = 0;
        var maxHealth = target.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null && target.getHealth() < maxHealth.getValue() / 2) {
            extra += plugin.total(weapon, Stat.EXECUTE);
        }
        if (player.isSprinting() || player.isInsideVehicle()) {
            extra += plugin.total(weapon, Stat.CHARGE);
        }
        if (player.getFallDistance() > 1.5f) {
            extra += plugin.total(weapon, Stat.SMASH);
        }
        event.setDamage(event.getDamage() * (1 + extra));
        if (roll(plugin.total(weapon, Stat.LIGHTNING))) {
            lightning(event, target);
        }
        if (roll(plugin.total(weapon, Stat.SHOCKWAVE))) {
            shockwave(player, target, event.getDamage() * SHOCKWAVE_RATIO);
        }
    }

    /** Visual bolt plus flat damage: a real bolt would start fires and hurt bystanders. */
    private void lightning(EntityDamageByEntityEvent event, LivingEntity target) {
        target.getWorld().strikeLightningEffect(target.getLocation());
        event.setDamage(event.getDamage() + LIGHTNING_DAMAGE);
    }

    /** Hostile mobs only, so it never hits players, villagers or animals. */
    private void shockwave(Player player, LivingEntity center, double damage) {
        dealing = true;
        try {
            for (Entity near : center.getNearbyEntities(SHOCKWAVE_RADIUS, SHOCKWAVE_RADIUS, SHOCKWAVE_RADIUS)) {
                if (near instanceof Monster monster) {
                    monster.damage(damage, player);
                }
            }
            center.getWorld().playSound(center.getLocation(), "minecraft:item.mace.smash_ground", 0.7f, 1.0f);
        } finally {
            dealing = false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLifesteal(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player) || !isMelee(event)) {
            return;
        }
        // No healing from dummies, and overkill damage does not count.
        if (!(event.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand) {
            return;
        }
        double ratio = plugin.total(weaponOf(player), Stat.LIFESTEAL);
        var maxHealth = player.getAttribute(Attribute.MAX_HEALTH);
        if (ratio > 0 && maxHealth != null && !player.isDead()) {
            player.setHealth(Math.min(maxHealth.getValue(), player.getHealth() + Math.min(event.getFinalDamage(), target.getHealth()) * ratio));
        }
    }
}
