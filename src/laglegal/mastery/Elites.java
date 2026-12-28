package laglegal.mastery;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Turns the datapack elites into small raids: a health bar, three phases, telegraphed special attacks
 * and a wave of helpers. Loot is only paid once the elite and every helper are dead, in one bundle per
 * player who fought. Also holds the area blast shared with the arena bosses.
 */
final class Elites implements Listener {
    private static final String TAG = "ll.elite";
    private static final double RANGE = 24;
    private static final double START = 16;
    /** Seconds with nobody around before an unfinished raid is given up. */
    private static final int ABANDON = 60;

    /** State of one elite's raid. It is not saved: after a restart a living elite starts over. */
    private static final class Raid {
        private final Set<UUID> minions = new HashSet<>();
        private final Set<UUID> fighters = new HashSet<>();
        private final List<ItemStack> worn = new ArrayList<>();
        private final List<ItemStack> loot = new ArrayList<>();
        private Location center;
        private String name = "Elite";
        private boolean started;
        /** Highest difficulty level around, which sets how strong the helpers are. */
        private int level = 1;
        private boolean eliteDead;
        private int alone;
    }

    private final Map<UUID, Raid> raids = new HashMap<>();

    private final MasteryPlugin plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Integer> timers = new HashMap<>();

    Elites(MasteryPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20, 20);
    }

    void shutdown() {
        bars.values().forEach(BossBar::removeAll);
        bars.clear();
        raids.values().forEach(Elites::dismiss);
        raids.clear();
    }

    private void tick() {
        Set<UUID> seen = new HashSet<>();
        for (World world : Bukkit.getWorlds()) {
            for (Mob elite : world.getEntitiesByClass(Mob.class)) {
                if (!elite.isDead() && elite.getScoreboardTags().contains(TAG)) {
                    seen.add(elite.getUniqueId());
                    update(elite);
                }
            }
        }
        bars.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().removeAll();
            timers.remove(entry.getKey());
            return true;
        });
        raids.entrySet().removeIf(entry -> {
            Raid raid = entry.getValue();
            return raid.eliteDead ? finish(raid) : false;
        });
    }

    private void update(Mob elite) {
        List<Player> near = fighters(elite, RANGE);
        double share = elite.getHealth() / elite.getAttribute(Attribute.MAX_HEALTH).getValue();
        BossBar bar = bars.computeIfAbsent(elite.getUniqueId(), id -> Bukkit.createBossBar(
                elite.customName() == null ? "Elite"
                        : PlainTextComponentSerializer.plainText().serialize(elite.customName()),
                BarColor.RED, BarStyle.SEGMENTED_6));
        bar.removeAll();
        near.forEach(bar::addPlayer);
        bar.setProgress(Math.max(0, Math.min(1, share)));
        if (near.isEmpty()) {
            return;
        }
        Raid raid = raids.computeIfAbsent(elite.getUniqueId(), id -> new Raid());
        raid.center = elite.getLocation();
        raid.name = bar.getTitle();
        raid.level = near.stream().mapToInt(MasteryPlugin::difficultyLevel).max().orElse(1);
        if (!raid.started && !fighters(elite, START).isEmpty()) {
            raid.started = true;
            announce(elite, near, "Uma raid começou");
            summon(raid, elite.getLocation(), 3 + near.size() + raid.level / 10);
        }
        replace(raid, near);
        int phase = elite.getScoreboardTags().contains("ll.phase3") ? 3
                : elite.getScoreboardTags().contains("ll.phase2") ? 2 : 1;
        if (phase < 2 && share < 0.66) {
            elite.addScoreboardTag("ll.phase2");
            announce(elite, near, "Fase 2");
            elite.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0));
            summon(raid, elite.getLocation(), 2);
        } else if (phase == 2 && share < 0.33) {
            elite.addScoreboardTag("ll.phase3");
            announce(elite, near, "Fase 3");
            bar.setColor(BarColor.PURPLE);
            elite.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1));
            elite.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0));
        }
        int waited = timers.merge(elite.getUniqueId(), 1, Integer::sum);
        if (waited >= 11 - phase * 2) {
            timers.put(elite.getUniqueId(), 0);
            special(elite, near.get(ThreadLocalRandom.current().nextInt(near.size())), phase);
        }
    }

    /** Skeletons shoot a fan of arrows; the rest leap; from phase 2 any of them may blast the area. */
    private void special(Mob elite, Player target, int phase) {
        if (phase > 1 && ThreadLocalRandom.current().nextBoolean()) {
            blast(plugin, elite, 6, 6 + phase * 2);
            return;
        }
        elite.getWorld().playSound(elite.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.8f);
        elite.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, elite.getEyeLocation(), 8, 0.4, 0.3, 0.4);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!elite.isValid() || !target.isOnline() || !target.getWorld().equals(elite.getWorld())) {
                return;
            }
            Vector aim = target.getLocation().toVector().subtract(elite.getLocation().toVector());
            if (aim.lengthSquared() < 0.01) {
                return;
            }
            if (elite instanceof AbstractSkeleton) {
                for (int i = -phase; i <= phase; i++) {
                    Arrow arrow = elite.launchProjectile(Arrow.class,
                            aim.clone().normalize().rotateAroundY(i * 0.15).multiply(1.8));
                    arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                }
            } else {
                elite.setVelocity(aim.multiply(0.14).setY(0.5));
            }
        }, 20);
    }

    /** A red ring marks the area; whoever is still inside two seconds later is hit and thrown. */
    static void blast(MasteryPlugin plugin, LivingEntity source, double radius, double damage) {
        Location center = source.getLocation();
        World world = center.getWorld();
        for (int angle = 0; angle < 360; angle += 8) {
            Location edge = center.clone().add(Math.cos(Math.toRadians(angle)) * radius, 0.2,
                    Math.sin(Math.toRadians(angle)) * radius);
            world.spawnParticle(Particle.DUST, edge, 6, 0.1, 0.1, 0.1, new Particle.DustOptions(Color.RED, 2));
        }
        world.playSound(center, Sound.ENTITY_WARDEN_SONIC_CHARGE, 1.5f, 1);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!source.isValid()) {
                return;
            }
            world.spawnParticle(Particle.EXPLOSION, center, 12, radius / 2, 0.5, radius / 2);
            world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.7f);
            for (Player player : fighters(source, radius * 2)) {
                if (player.getLocation().distanceSquared(center) <= radius * radius) {
                    player.damage(damage, source);
                    player.setVelocity(new Vector(0, 0.9, 0));
                }
            }
        }, 40);
    }

    private static List<Player> fighters(Entity around, double range) {
        return around.getWorld().getPlayers().stream()
                .filter(player -> !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL
                        || player.getGameMode() == GameMode.ADVENTURE))
                .filter(player -> player.getLocation().distanceSquared(around.getLocation()) <= range * range)
                .toList();
    }

    private static void announce(Mob elite, List<Player> near, String text) {
        elite.getWorld().playSound(elite.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.8f, 1.5f);
        near.forEach(player -> player.sendActionBar(Component.text(text + "!", NamedTextColor.RED)));
    }

    private void summon(Raid raid, Location around, int count) {
        for (int i = 0; i < count; i++) {
            raid.minions.add(minion(around, raid.level).getUniqueId());
        }
    }

    /** A helper that vanished without being killed (unloaded, despawned) comes back. */
    private void replace(Raid raid, List<Player> near) {
        for (UUID id : List.copyOf(raid.minions)) {
            Entity helper = Bukkit.getEntity(id);
            if (helper == null || !helper.isValid()) {
                raid.minions.remove(id);
                Location at = near.get(0).getLocation();
                raid.minions.add(minion(at.getWorld().equals(raid.center.getWorld()) ? raid.center : at,
                        raid.level).getUniqueId());
            } else if (helper instanceof Mob mob && mob.getTarget() == null) {
                mob.setTarget(near.get(ThreadLocalRandom.current().nextInt(near.size())));
            }
        }
    }

    /** Helpers carry the arena's minion tag, which already removes their drops and datapack scaling. */
    private Mob minion(Location around, int level) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        EntityType[] types = switch (around.getWorld().getEnvironment()) {
            case NETHER -> new EntityType[] {EntityType.WITHER_SKELETON, EntityType.MAGMA_CUBE, EntityType.BLAZE};
            case THE_END -> new EntityType[] {EntityType.ENDERMITE, EntityType.SKELETON};
            default -> new EntityType[] {EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER};
        };
        Location spot = around.clone().add(random.nextDouble(-4, 4), 0, random.nextDouble(-4, 4));
        if (!spot.getBlock().isPassable() || !spot.clone().add(0, 1, 0).getBlock().isPassable()) {
            spot = around.clone();
        }
        Mob mob = (Mob) spot.getWorld().spawnEntity(spot, types[random.nextInt(types.length)]);
        mob.addScoreboardTag("ll.raidminion");
        mob.setPersistent(false);
        mob.setRemoveWhenFarAway(false);
        mob.setCanPickupItems(false);
        mob.setGlowing(true);
        // At level 50: 7x the health, 4x the damage and 15 extra armor.
        multiply(mob, Attribute.MAX_HEALTH, 1 + level * 0.12);
        mob.setHealth(mob.getAttribute(Attribute.MAX_HEALTH).getValue());
        multiply(mob, Attribute.ATTACK_DAMAGE, 1 + level * 0.06);
        multiply(mob, Attribute.MOVEMENT_SPEED, 1.15);
        AttributeInstance armor = mob.getAttribute(Attribute.ARMOR);
        if (armor != null) {
            armor.setBaseValue(armor.getBaseValue() + level * 0.3);
        }
        if (mob.getType() == EntityType.SKELETON) {
            // The helmet keeps it from burning in daylight; arrows ignore the damage attribute.
            mob.getEquipment().setHelmet(new ItemStack(Material.IRON_HELMET));
            ItemStack bow = new ItemStack(Material.BOW);
            bow.addUnsafeEnchantment(Enchantment.POWER, 1 + level / 10);
            mob.getEquipment().setItemInMainHand(bow);
        }
        spot.getWorld().spawnParticle(Particle.LARGE_SMOKE, spot, 30, 0.4, 0.8, 0.4, 0.02);
        return mob;
    }

    private static void multiply(Mob mob, Attribute attribute, double factor) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(instance.getBaseValue() * factor);
        }
    }

    /** Elites, bosses and their helpers never hurt each other, stray arrows included. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onInfight(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (raider(damager) && raider(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() != null && raider(event.getEntity()) && raider(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    private static boolean raider(Entity entity) {
        Set<String> tags = entity.getScoreboardTags();
        return tags.contains(TAG) || tags.contains("ll.raidminion") || tags.contains("ll.raidboss")
                || tags.contains(VanillaBosses.TAG);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            damager = shooter;
        }
        if (!(damager instanceof Player player)) {
            return;
        }
        UUID hit = event.getEntity().getUniqueId();
        if (event.getEntity().getScoreboardTags().contains(TAG)) {
            raids.computeIfAbsent(hit, id -> new Raid()).fighters.add(player.getUniqueId());
        } else {
            raids.values().stream().filter(raid -> raid.minions.contains(hit))
                    .forEach(raid -> raid.fighters.add(player.getUniqueId()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!dead.getScoreboardTags().contains(TAG)) {
            raids.values().forEach(raid -> raid.minions.remove(dead.getUniqueId()));
            return;
        }
        Raid raid = raids.computeIfAbsent(dead.getUniqueId(), id -> new Raid());
        raid.eliteDead = true;
        raid.center = dead.getLocation();
        if (dead.customName() != null) {
            raid.name = PlainTextComponentSerializer.plainText().serialize(dead.customName());
        }
        EntityEquipment equipment = dead.getEquipment();
        if (equipment != null) {
            for (EquipmentSlot slot : List.of(EquipmentSlot.HAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                raid.worn.add(equipment.getItem(slot).clone());
            }
        }
        event.getDrops().forEach(item -> raid.loot.add(item.clone()));
        event.getDrops().clear();
        if (!raid.minions.isEmpty()) {
            tell(raid, "Elite derrotado! Mate os " + raid.minions.size() + " ajudantes para receber o espólio.");
        }
    }

    /** True once the raid is over, paid or given up. */
    private boolean finish(Raid raid) {
        // Nobody fought it, as when it is removed by command: nothing to pay.
        if (raid.fighters.isEmpty()) {
            dismiss(raid);
            return true;
        }
        if (!raid.minions.isEmpty()) {
            List<Player> near = raid.center.getWorld().getPlayers().stream()
                    .filter(player -> !player.isDead() && player.getLocation().distanceSquared(raid.center) <= 48 * 48)
                    .toList();
            if (near.isEmpty()) {
                if (++raid.alone < ABANDON) {
                    return false;
                }
                tell(raid, "A raid foi abandonada: sem espólio.");
                dismiss(raid);
                return true;
            }
            raid.alone = 0;
            replace(raid, near);
            return false;
        }
        for (UUID id : raid.fighters) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                pay(player, raid);
            }
        }
        return true;
    }

    private void pay(Player player, Raid raid) {
        List<ItemStack> items = new ArrayList<>();
        raid.loot.forEach(item -> items.add(item.clone()));
        int level = MasteryPlugin.difficultyLevel(player);
        for (ItemStack worn : raid.worn) {
            ItemStack gear = plugin.eliteGear(worn, level);
            if (gear != null) {
                items.add(gear);
            }
        }
        if (items.isEmpty()) {
            return;
        }
        ItemStack bundle = new ItemStack(Material.BUNDLE);
        BundleMeta meta = (BundleMeta) bundle.getItemMeta();
        meta.displayName(Menu.text("Espólio: " + raid.name, NamedTextColor.GOLD));
        LootBags.mark(meta);
        items.forEach(meta::addItem);
        bundle.setItemMeta(meta);
        // A dead player's inventory is wiped on respawn: the bundle waits where the raid ended.
        if (player.isDead()) {
            Item waiting = raid.center.getWorld().dropItem(raid.center, bundle);
            waiting.setOwner(player.getUniqueId());
            waiting.setUnlimitedLifetime(true);
            player.sendMessage(Component.text("Sua bolsinha ficou onde o elite morreu.", NamedTextColor.GOLD));
            return;
        }
        player.getInventory().addItem(bundle).values().forEach(rest -> {
            Item dropped = player.getWorld().dropItem(player.getLocation(), rest);
            dropped.setOwner(player.getUniqueId());
            dropped.setUnlimitedLifetime(true);
        });
        player.sendMessage(Component.text("Raid vencida! Sua bolsinha chegou.", NamedTextColor.GOLD));
        player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
    }

    private static void tell(Raid raid, String text) {
        raid.fighters.stream().map(Bukkit::getPlayer).filter(player -> player != null)
                .forEach(player -> player.sendMessage(Component.text(text, NamedTextColor.GOLD)));
    }

    private static void dismiss(Raid raid) {
        raid.minions.stream().map(Bukkit::getEntity).filter(helper -> helper != null).forEach(Entity::remove);
        raid.minions.clear();
    }
}
