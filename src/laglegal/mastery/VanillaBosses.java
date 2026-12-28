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
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.ElderGuardian;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LargeFireball;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Warden;
import org.bukkit.entity.Wither;
import org.bukkit.entity.WitherSkull;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * Turns the Wither, the Ender Dragon, the Warden and the Elder Guardian into fights with three phases,
 * warned special attacks and helpers. A fight starts when a player first hurts the boss.
 */
final class VanillaBosses implements Listener {
    static final String TAG = "ll.vboss";
    private static final String MINION_TAG = "ll.raidminion";
    private static final double RANGE = 64;
    /** Seconds without any player around before the fight is dropped. */
    private static final int ABANDON = 30;
    private static final int STORM_WARNING = 3;
    private static final int STORM_SECONDS = 20;
    private static final int STORM_EVERY = 75;

    private static final class Fight {
        private final LivingEntity boss;
        private final Set<Entity> helpers = new HashSet<>();
        private BossBar bar;
        private int level;
        private int phase = 1;
        private int sinceAttack;
        private int nextAttack;
        private int alone;
        /** Seconds the dragon's storm still lasts, and until the next one. */
        private int storm;
        private int nextStorm = 30;
        /** The Warden is under ground between two places. */
        private boolean burrowed;

        private Fight(LivingEntity boss) {
            this.boss = boss;
        }
    }

    private final MasteryPlugin plugin;
    private final Map<UUID, Fight> fights = new HashMap<>();
    /** Until when each called phantom is pulling away after a bite. */
    private final Map<UUID, Long> climbing = new HashMap<>();
    /** Where End crystals were destroyed, so the dragon can put them back. */
    private final List<Location> brokenCrystals = new ArrayList<>();

    VanillaBosses(MasteryPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> update(), 20, 20);
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> dive(), 20, 4);
    }

    private static boolean isBoss(Entity entity) {
        boolean kind = entity instanceof Wither || entity instanceof EnderDragon || entity instanceof Warden
                || entity instanceof ElderGuardian;
        // The portal warden and the arena bosses have their own rules.
        return kind && entity.getScoreboardTags().stream()
                .noneMatch(tag -> tag.startsWith("ll.npc_") || tag.equals("ll.raidboss") || tag.equals(MINION_TAG));
    }

    private static List<Player> fighters(Entity around, double range) {
        return around.getWorld().getPlayers().stream()
                .filter(player -> !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL
                        || player.getGameMode() == GameMode.ADVENTURE))
                .filter(player -> player.getLocation().distanceSquared(around.getLocation()) <= range * range)
                .toList();
    }

    private static double range(LivingEntity boss) {
        return boss instanceof EnderDragon ? 200 : RANGE;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            damager = shooter;
        }
        if (event.getEntity() instanceof EnderCrystal crystal) {
            // The dragon's own fire does not break its crystals.
            if (damager instanceof EnderDragon) {
                event.setCancelled(true);
                return;
            }
            brokenCrystals.add(crystal.getLocation());
            return;
        }
        // The dragon is hit through its parts.
        Entity victim = event.getEntity() instanceof org.bukkit.entity.ComplexEntityPart part
                ? part.getParent() : event.getEntity();
        if (damager instanceof Player && victim instanceof LivingEntity boss && isBoss(boss)) {
            engage(boss);
        }
        Fight fight = fights.get(damager.getUniqueId());
        // The Elder Guardian already hits harder through the datapack.
        if (fight != null && event.getEntity() instanceof Player && !(fight.boss instanceof ElderGuardian)) {
            event.setDamage(event.getDamage() * (1 + 0.01 * fight.level));
        }
    }

    private void engage(LivingEntity boss) {
        if (fights.containsKey(boss.getUniqueId()) || boss.isDead()) {
            return;
        }
        List<Player> players = fighters(boss, range(boss));
        if (players.isEmpty()) {
            return;
        }
        Fight fight = new Fight(boss);
        fight.level = players.stream().mapToInt(MasteryPlugin::difficultyLevel).max().orElse(1);
        boss.addScoreboardTag(TAG);
        if (boss instanceof Warden warden) {
            // Left over if the server stopped in the middle of a teleport.
            warden.setAI(true);
            warden.setInvulnerable(false);
        }
        strengthen(boss, fight.level, players.size());
        if (boss instanceof Warden || boss instanceof ElderGuardian) {
            fight.bar = Bukkit.createBossBar(name(boss), BarColor.PURPLE, BarStyle.SEGMENTED_6);
        }
        fights.put(boss.getUniqueId(), fight);
    }

    /** Once per boss: the modifier stays saved with it. */
    private void strengthen(LivingEntity boss, int level, int players) {
        AttributeInstance health = boss.getAttribute(Attribute.MAX_HEALTH);
        NamespacedKey key = new NamespacedKey(plugin, "vboss_health");
        if (health == null || health.getModifiers().stream().anyMatch(mod -> mod.getKey().equals(key))) {
            return;
        }
        // The Elder Guardian already grows with the level through the datapack.
        double extra = (boss instanceof ElderGuardian ? 0 : 0.02 * level) + 0.5 * (players - 1);
        double share = boss.getHealth() / health.getValue();
        health.addModifier(new AttributeModifier(key, extra, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        boss.setHealth(health.getValue() * share);
    }

    private static String name(LivingEntity boss) {
        return switch (boss) {
            case Wither wither -> "Wither";
            case EnderDragon dragon -> "Ender Dragon";
            case Warden warden -> "Warden";
            default -> "Elder Guardian";
        };
    }

    private void update() {
        for (Fight fight : List.copyOf(fights.values())) {
            update(fight);
        }
    }

    private void update(Fight fight) {
        LivingEntity boss = fight.boss;
        if (!boss.isValid() || boss.isDead()) {
            drop(fight);
            return;
        }
        List<Player> players = fighters(boss, range(boss));
        fight.alone = players.isEmpty() ? fight.alone + 1 : 0;
        if (fight.alone > ABANDON) {
            drop(fight);
            return;
        }
        double share = boss.getHealth() / boss.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (fight.bar != null) {
            fight.bar.setProgress(Math.max(0, Math.min(1, share)));
            fight.bar.removeAll();
            players.forEach(fight.bar::addPlayer);
        }
        if (players.isEmpty() || fight.burrowed) {
            return;
        }
        if ((fight.phase == 1 && share < 0.66) || (fight.phase == 2 && share < 0.33)) {
            nextPhase(fight, players);
        }
        if (boss instanceof EnderDragon dragon) {
            if (fight.storm > 0) {
                // The storm is the whole show while it lasts.
                fight.storm--;
                return;
            }
            if (--fight.nextStorm <= 0) {
                storm(fight, dragon);
                return;
            }
        }
        fight.sinceAttack++;
        int every = fight.phase == 1 ? 9 : fight.phase == 2 ? 8 : 6;
        if (fight.sinceAttack == every - 2) {
            boss.getWorld().playSound(boss.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 3, 1.6f);
            players.forEach(player -> player.sendActionBar(
                    Component.text(name(boss) + " prepara um ataque!", NamedTextColor.GOLD)));
        } else if (fight.sinceAttack >= every) {
            fight.sinceAttack = 0;
            // One attack more in each phase; the dragon opens with two.
            int attacks = boss instanceof EnderDragon ? fight.phase + 1 : fight.phase;
            attack(fight, players, fight.nextAttack++ % attacks);
        }
    }

    private void nextPhase(Fight fight, List<Player> players) {
        fight.phase++;
        fight.sinceAttack = 0;
        LivingEntity boss = fight.boss;
        boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 3, 1.2f);
        boss.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, boss.getLocation(), 200, 2, 2, 2, 0.2);
        players.forEach(player -> player.showTitle(Title.title(
                Component.text("Fase " + fight.phase, NamedTextColor.RED),
                Component.text(name(boss), NamedTextColor.GRAY))));
        if (boss instanceof EnderDragon) {
            restoreCrystals(boss.getWorld());
            fight.nextStorm = 0;
        }
    }

    private void attack(Fight fight, List<Player> players, int which) {
        Player target = players.get(ThreadLocalRandom.current().nextInt(players.size()));
        double damage = 8 * (1 + 0.01 * fight.level);
        switch (fight.boss) {
            case Wither wither -> {
                switch (which) {
                    case 0 -> charge(wither, target, damage);
                    case 1 -> skullRain(wither, players);
                    default -> helpers(fight, EntityType.WITHER_SKELETON, target.getLocation(), 2 + players.size());
                }
            }
            case EnderDragon dragon -> {
                switch (which) {
                    case 0 -> meteors(dragon, players, damage);
                    case 1 -> helpers(fight, EntityType.PHANTOM, target.getLocation().add(0, 12, 0), 2 + players.size());
                    case 2 -> pull(dragon, players);
                    default -> helpers(fight, EntityType.ENDERMAN, target.getLocation(), 2 + players.size());
                }
            }
            case Warden warden -> {
                switch (which) {
                    case 0 -> players.stream()
                            .filter(player -> player.getLocation().distanceSquared(warden.getLocation()) <= 24 * 24)
                            .forEach(player -> player.addPotionEffect(
                                    new PotionEffect(PotionEffectType.DARKNESS, 140, 0)));
                    case 1 -> Elites.blast(plugin, warden, 9, 14);
                    default -> burrow(fight, warden, target);
                }
            }
            case ElderGuardian elder -> {
                switch (which) {
                    case 0 -> beam(elder, target, damage);
                    case 1 -> players.stream().filter(Player::isInWater).forEach(player -> {
                        player.setVelocity(new Vector(0, -1.4, 0));
                        player.getWorld().spawnParticle(Particle.BUBBLE_COLUMN_UP, player.getLocation(), 80, 1, 1, 1);
                    });
                    default -> helpers(fight, EntityType.GUARDIAN, elder.getLocation(), 1 + players.size());
                }
            }
            default -> {
            }
        }
    }

    private void charge(Wither wither, Player target, double damage) {
        Vector aim = target.getLocation().toVector().subtract(wither.getLocation().toVector()).normalize();
        wither.setVelocity(aim.multiply(2.2));
        wither.getWorld().playSound(wither.getLocation(), Sound.ENTITY_WITHER_SHOOT, 3, 0.5f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (wither.isValid()) {
                fighters(wither, 4).forEach(player -> {
                    player.damage(damage);
                    player.setVelocity(aim.clone().multiply(0.6).setY(0.6));
                });
            }
        }, 10);
    }

    /** Skulls fall on everyone; they hurt but break no blocks. */
    private void skullRain(Wither wither, List<Player> players) {
        for (Player player : players) {
            for (int i = 0; i < 4; i++) {
                Location from = player.getLocation().add(ThreadLocalRandom.current().nextDouble(-3, 3), 12,
                        ThreadLocalRandom.current().nextDouble(-3, 3));
                WitherSkull skull = wither.getWorld().spawn(from, WitherSkull.class);
                skull.setShooter(wither);
                skull.setDirection(new Vector(0, -1, 0));
                skull.setYield(0);
            }
        }
    }

    private void meteors(EnderDragon dragon, List<Player> players, double damage) {
        World world = dragon.getWorld();
        for (Player player : players) {
            Location mark = player.getLocation();
            world.spawnParticle(Particle.FLAME, mark, 80, 1.5, 0.1, 1.5, 0);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                world.spawnParticle(Particle.EXPLOSION, mark, 8, 1, 0.5, 1);
                world.playSound(mark, Sound.ENTITY_GENERIC_EXPLODE, 2, 0.8f);
                fighters(dragon, 200).stream()
                        .filter(hit -> hit.getLocation().distanceSquared(mark) <= 9)
                        .forEach(hit -> hit.damage(damage));
            }, 30);
        }
    }

    /**
     * The dragon's special: fire falls from the sky over the whole island for twenty seconds. Fireballs hurt on
     * a direct hit and break or burn no blocks.
     */
    private void storm(Fight fight, EnderDragon dragon) {
        fight.storm = STORM_WARNING + STORM_SECONDS;
        fight.nextStorm = STORM_EVERY;
        World world = dragon.getWorld();
        world.playSound(dragon.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 10, 0.5f);
        world.playSound(dragon.getLocation(), Sound.ENTITY_WITHER_SPAWN, 10, 0.6f);
        fighters(dragon, range(dragon)).forEach(player -> player.showTitle(Title.title(
                Component.text("TEMPESTADE DO FIM", NamedTextColor.DARK_PURPLE),
                Component.text("Fogo do céu: não pare de correr!", NamedTextColor.GOLD))));
        BossBar bar = Bukkit.createBossBar("Tempestade do Fim", BarColor.PINK, BarStyle.SOLID);
        int ticks = STORM_SECONDS * 20;
        new BukkitRunnable() {
            private int tick;

            @Override
            public void run() {
                if (tick >= ticks || !dragon.isValid() || dragon.isDead() || fights.get(dragon.getUniqueId()) != fight) {
                    bar.removeAll();
                    cancel();
                    return;
                }
                List<Player> players = fighters(dragon, range(dragon));
                bar.setProgress(1 - tick / (double) ticks);
                bar.removeAll();
                players.forEach(bar::addPlayer);
                Location center = world.getEnvironment() == World.Environment.THE_END
                        ? new Location(world, 0, 64, 0) : dragon.getLocation();
                for (int i = 0; i < 3; i++) {
                    drop(dragon, around(center, 60));
                }
                // And one close to each player, so standing still is never safe.
                if (tick % 20 == 0) {
                    players.forEach(player -> drop(dragon, around(player.getLocation(), 4)));
                    world.strikeLightningEffect(ground(around(center, 45)));
                }
                world.spawnParticle(Particle.PORTAL, dragon.getLocation(), 120, 4, 3, 4, 1);
                players.forEach(player -> player.spawnParticle(Particle.REVERSE_PORTAL,
                        player.getLocation().add(0, 3, 0), 30, 8, 3, 8, 0.02));
                tick += 4;
            }
        }.runTaskTimer(plugin, STORM_WARNING * 20, 4);
    }

    private static Location around(Location center, double radius) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = random.nextDouble(Math.PI * 2);
        double distance = radius * Math.sqrt(random.nextDouble());
        return center.clone().add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance);
    }

    /** The surface under a spot, or the spot itself over the void. */
    private static Location ground(Location spot) {
        int y = spot.getWorld().getHighestBlockYAt(spot.getBlockX(), spot.getBlockZ());
        Location ground = spot.clone();
        if (y > spot.getWorld().getMinHeight()) {
            ground.setY(y + 1);
        }
        return ground;
    }

    /** One fireball over the spot, with a mark where it will land. */
    private void drop(EnderDragon dragon, Location spot) {
        if (!spot.getWorld().isChunkLoaded(spot.getBlockX() >> 4, spot.getBlockZ() >> 4)) {
            return;
        }
        Location ground = ground(spot);
        ground.getWorld().spawnParticle(Particle.FLAME, ground, 12, 0.8, 0.1, 0.8, 0);
        LargeFireball ball = ground.getWorld().spawn(ground.clone().add(0, 30, 0), LargeFireball.class);
        ball.setShooter(dragon);
        ball.setDirection(new Vector(0, -1, 0));
        ball.setYield(0);
        ball.setIsIncendiary(false);
    }

    private void pull(EnderDragon dragon, List<Player> players) {
        for (Player player : players) {
            Vector toward = dragon.getLocation().toVector().subtract(player.getLocation().toVector());
            if (toward.lengthSquared() > 1) {
                player.setVelocity(toward.normalize().multiply(1.3).setY(0.6));
                player.getWorld().spawnParticle(Particle.REVERSE_PORTAL, player.getLocation(), 60, 0.5, 1, 0.5, 0.05);
            }
        }
    }

    private void restoreCrystals(World world) {
        int restored = 0;
        for (var iterator = brokenCrystals.iterator(); iterator.hasNext() && restored < 2;) {
            Location spot = iterator.next();
            if (spot.getWorld() == world) {
                world.spawn(spot, EnderCrystal.class, crystal -> crystal.setShowingBottom(false));
                world.playSound(spot, Sound.BLOCK_END_PORTAL_SPAWN, 2, 1.5f);
                iterator.remove();
                restored++;
            }
        }
    }

    /** Digs down where it is and comes up next to the target. */
    private void burrow(Fight fight, Warden warden, Player target) {
        fight.burrowed = true;
        warden.setAI(false);
        warden.setInvulnerable(true);
        warden.setPose(Pose.DIGGING, true);
        warden.getWorld().playSound(warden.getLocation(), Sound.ENTITY_WARDEN_DIG, 3, 1);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!warden.isValid()) {
                return;
            }
            // A client never stops the digging animation, which would keep the model under ground:
            // the Warden is hidden and shown again, so every client draws a fresh one.
            Bukkit.getOnlinePlayers().forEach(player -> player.hideEntity(plugin, warden));
            if (target.isOnline() && !target.isDead() && target.getWorld() == warden.getWorld()) {
                warden.teleport(target.getLocation());
            }
            warden.setPose(Pose.EMERGING, true);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> emerge(fight), 5);
        }, 90);
    }

    private void emerge(Fight fight) {
        if (!fight.burrowed || !(fight.boss instanceof Warden warden) || !warden.isValid()) {
            return;
        }
        Bukkit.getOnlinePlayers().forEach(player -> player.showEntity(plugin, warden));
        warden.getWorld().playSound(warden.getLocation(), Sound.ENTITY_WARDEN_EMERGE, 3, 1);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> surface(fight), 135);
    }

    private void surface(Fight fight) {
        fight.burrowed = false;
        if (fight.boss instanceof Warden warden && warden.isValid()) {
            // No effect unless the fight is dropped while it is still hidden.
            if (plugin.isEnabled()) {
                Bukkit.getOnlinePlayers().forEach(player -> player.showEntity(plugin, warden));
            }
            warden.setPose(Pose.STANDING, false);
            warden.setInvulnerable(false);
            warden.setAI(true);
        }
    }

    private void beam(ElderGuardian elder, Player target, double damage) {
        World world = elder.getWorld();
        Location from = elder.getEyeLocation();
        Vector path = target.getEyeLocation().toVector().subtract(from.toVector());
        for (double step = 0; step < 1; step += 0.04) {
            world.spawnParticle(Particle.END_ROD, from.clone().add(path.clone().multiply(step)), 1, 0, 0, 0, 0);
        }
        world.playSound(from, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 2, 1.4f);
        Location mark = target.getLocation();
        // A second to swim away before it lands.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            world.spawnParticle(Particle.FLASH, mark, 1, 0, 0, 0, 0, org.bukkit.Color.AQUA);
            fighters(elder, RANGE).stream()
                    .filter(player -> player.getLocation().distanceSquared(mark) <= 6)
                    .forEach(player -> player.damage(damage));
        }, 20);
    }

    /** Helpers carry the arena's minion tag: no drops, no datapack scaling, no infighting. */
    private void helpers(Fight fight, EntityType type, Location around, int count) {
        fight.helpers.removeIf(helper -> !helper.isValid());
        int room = 8 - fight.helpers.size();
        for (int i = 0; i < Math.min(count, room); i++) {
            Location spot = around.clone().add(ThreadLocalRandom.current().nextDouble(-4, 4), 0,
                    ThreadLocalRandom.current().nextDouble(-4, 4));
            Entity spawned = around.getWorld().spawnEntity(spot, type);
            spawned.addScoreboardTag(MINION_TAG);
            spawned.setPersistent(false);
            if (spawned instanceof Mob mob) {
                List<Player> near = fighters(mob, RANGE);
                if (!near.isEmpty()) {
                    mob.setTarget(near.get(ThreadLocalRandom.current().nextInt(near.size())));
                }
            }
            around.getWorld().spawnParticle(Particle.LARGE_SMOKE, spot, 30, 0.5, 1, 0.5, 0.02);
            fight.helpers.add(spawned);
        }
    }

    /**
     * Left alone a phantom circles for long between attacks: the called ones are flown straight at a player,
     * bite on contact, climb away and come back.
     */
    private void dive() {
        long now = System.currentTimeMillis();
        for (Fight fight : fights.values()) {
            for (Entity helper : fight.helpers) {
                if (!(helper instanceof Phantom phantom) || !phantom.isValid()
                        || now < climbing.getOrDefault(phantom.getUniqueId(), 0L)) {
                    continue;
                }
                Player target = null;
                for (Player player : fighters(phantom, RANGE)) {
                    if (target == null || player.getLocation().distanceSquared(phantom.getLocation())
                            < target.getLocation().distanceSquared(phantom.getLocation())) {
                        target = player;
                    }
                }
                if (target == null) {
                    continue;
                }
                phantom.setTarget(target);
                Vector toward = target.getLocation().add(0, 1, 0).toVector()
                        .subtract(phantom.getLocation().toVector());
                if (toward.lengthSquared() <= 4) {
                    target.damage(6 * (1 + 0.01 * fight.level), phantom);
                    climbing.put(phantom.getUniqueId(), now + 1500);
                    phantom.setVelocity(new Vector(ThreadLocalRandom.current().nextDouble(-0.6, 0.6), 0.8,
                            ThreadLocalRandom.current().nextDouble(-0.6, 0.6)));
                } else {
                    phantom.setVelocity(toward.normalize().multiply(0.85));
                }
            }
        }
    }

    private void drop(Fight fight) {
        fight.helpers.forEach(helper -> climbing.remove(helper.getUniqueId()));
        fights.remove(fight.boss.getUniqueId());
        if (fight.burrowed) {
            surface(fight);
        }
        if (fight.bar != null) {
            fight.bar.removeAll();
        }
        fight.helpers.forEach(Entity::remove);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        Fight fight = fights.get(event.getEntity().getUniqueId());
        if (fight != null) {
            drop(fight);
        }
        if (event.getEntity() instanceof EnderDragon) {
            brokenCrystals.clear();
        }
    }

    void shutdown() {
        List.copyOf(fights.values()).forEach(this::drop);
    }
}
