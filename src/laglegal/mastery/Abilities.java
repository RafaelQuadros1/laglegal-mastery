package laglegal.mastery;

import java.util.ArrayList;
import org.bukkit.util.Vector;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Ageable;
import org.bukkit.GameMode;
import java.util.function.Consumer;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;

/**
 * Special abilities, sold by an NPC to players of the highest server level. Each kind of weapon or
 * tool has its own three, and an item holds one; choosing another replaces it and is paid again.
 */
final class Abilities implements Listener {
    private static final String TAG = "ll.npc_abilities";
    private static final String LORE = "Habilidade: ";

    private enum Ability {
        INFERNO("Chama Infernal", Material.BLAZE_POWDER, "{chance} ao acertar: incendeia e queima quem está em volta"),
        ICE("Prisão de Gelo", Material.BLUE_ICE, "{chance} ao acertar: congela o alvo por 3 segundos"),
        BLOOD("Sede de Sangue", Material.REDSTONE, "Ao matar: cura 2 corações e dá Força por 5 segundos"),
        SUNDER("Quebra-Armadura", Material.ANVIL, "{chance} ao acertar: +4 de dano e enfraquece o alvo"),
        FURY("Fúria", Material.BLAZE_ROD, "Ao matar: Força e Velocidade por 5 segundos"),
        BLAST("Impacto Explosivo", Material.TNT, "{chance} ao acertar: explosão que fere quem está em volta"),
        HUNTER("Marca do Caçador", Material.SPECTRAL_ARROW, "{chance} ao acertar: +4 de dano e o alvo brilha"),
        POISON("Veneno", Material.SPIDER_EYE, "{chance} ao acertar: envenena por 4 segundos"),
        STUN("Atordoamento", Material.INK_SAC, "{chance} ao acertar: cega e prende o alvo"),
        THUNDER("Trovão", Material.LIGHTNING_ROD, "{chance} ao acertar: um raio causa +6 de dano"),
        TIDE("Maré", Material.HEART_OF_THE_SEA, "{chance} ao acertar: puxa o alvo e cura 1 coração"),
        BLEED("Sangramento", Material.WITHER_ROSE, "{chance} ao acertar: o alvo sangra por 3 segundos"),
        LAUNCH("Arremesso", Material.FEATHER, "{chance} ao acertar: joga o alvo para o alto"),
        QUAKE("Terremoto", Material.DEEPSLATE, "{chance} ao acertar: joga para o alto quem está em volta"),
        HASTE("Ritmo Frenético", Material.SUGAR, "Ao quebrar blocos: Pressa por 5 segundos"),
        SMELT("Toque de Forja", Material.FURNACE, "Ferro, ouro e cobre já saem fundidos"),
        RICHES("Veia Rica", Material.RAW_GOLD, "15% de dobrar o drop de um minério"),
        TREASURE("Garimpo", Material.GOLD_NUGGET, "3% ao cavar: acha pepita, sílex ou esmeralda"),
        MAGNET("Ímã", Material.IRON_NUGGET, "O que você quebra vai direto para o inventário"),
        BOUNTY("Colheita Farta", Material.WHEAT, "25% de dobrar a colheita madura"),
        NOURISH("Alma da Terra", Material.BREAD, "Colher plantação madura mata um pouco a fome"),
        REPEL("Repulsão", Material.PISTON, "{chance} ao bloquear: arremessa quem está em volta"),
        BULWARK("Baluarte", Material.GOLDEN_APPLE, "{chance} ao bloquear: ganha corações extras por 8 segundos"),
        FROSTGUARD("Guarda Gélida", Material.PACKED_ICE, "{chance} ao bloquear: congela o atacante");

        private final String label;
        private final Material icon;
        private final String description;

        Ability(String label, Material icon, String description) {
            this.label = label;
            this.icon = icon;
            this.description = description;
        }

        /** The three of each kind of equipment; armor and rods have none. */
        private static List<Ability> of(ToolType type) {
            return switch (type) {
                case SWORD -> List.of(INFERNO, ICE, BLOOD);
                case AXE -> List.of(SUNDER, FURY, HASTE);
                case PICKAXE -> List.of(SMELT, RICHES, HASTE);
                case SHOVEL -> List.of(TREASURE, MAGNET, HASTE);
                case HOE -> List.of(BOUNTY, NOURISH, MAGNET);
                case BOW -> List.of(BLAST, HUNTER, ICE);
                case CROSSBOW -> List.of(BLAST, POISON, STUN);
                case TRIDENT -> List.of(THUNDER, TIDE, ICE);
                case SPEAR -> List.of(BLEED, LAUNCH, BLOOD);
                case MACE -> List.of(QUAKE, THUNDER, FURY);
                case SHIELD -> List.of(REPEL, BULWARK, FROSTGUARD);
                default -> List.of();
            };
        }
    }

    private static final class Screen implements InventoryHolder {
        private final Inventory inventory = Bukkit.createInventory(this, 27, Component.text("Escolha uma habilidade"));
        private final Map<Integer, Ability> choices = new HashMap<>();
        /** Where the chosen item sits in the player's inventory, and how it looked when chosen. */
        private int source = -1;
        private ItemStack item;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MasteryPlugin plugin;
    private final NamespacedKey key;
    private Villager keeper;
    /** Set while the fire splash deals its damage, which must not trigger abilities again. */
    private boolean splashing;

    Abilities(MasteryPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "ability");
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> keep(), 100, 100);
    }

    /** Not saved: the NPC is put back whenever its chunk is loaded. */
    private void keep() {
        ConfigurationSection at = plugin.getConfig().getConfigurationSection("abilities.npc");
        World world = at == null ? null : Bukkit.getWorld(at.getString("world", "hub"));
        if (world == null || (keeper != null && keeper.isValid())) {
            return;
        }
        Location location = new Location(world, at.getDouble("x"), at.getDouble("y"), at.getDouble("z"),
                (float) at.getDouble("yaw"), 0);
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return;
        }
        keeper = world.spawn(location, Villager.class, villager -> {
            villager.setAI(false);
            villager.setSilent(true);
            villager.setInvulnerable(true);
            villager.setPersistent(false);
            villager.setVillagerType(Villager.Type.SWAMP);
            villager.setProfession(Villager.Profession.WEAPONSMITH);
            villager.addScoreboardTag(TAG);
            villager.customName(Component.text("Padrinho Sinistro", NamedTextColor.GOLD));
            villager.setCustomNameVisible(true);
        });
    }

    void clear() {
        if (keeper != null) {
            keeper.remove();
        }
    }

    private int minLevel() {
        return plugin.getConfig().getInt("abilities.min-level", 50);
    }

    /** How often the abilities that depend on luck go off. */
    private double chance() {
        return plugin.getConfig().getDouble("abilities.chance", 0.35);
    }

    private int experience() {
        return Math.max(0, plugin.getConfig().getInt("abilities.xp-levels", 30));
    }

    private int stars() {
        return Math.max(0, plugin.getConfig().getInt("abilities.nether-stars", 1));
    }

    /** The server level (1-50) kept by the mobs datapack. */
    private static int level(Player player) {
        Objective objective = Bukkit.getScoreboardManager().getMainScoreboard().getObjective("ll.lv50");
        Score score = objective == null ? null : objective.getScore(player.getName());
        return score != null && score.isScoreSet() ? score.getScore() : 0;
    }

    private static List<Ability> offered(ItemStack item) {
        ToolType type = item == null ? null : ToolType.of(item.getType());
        return type == null ? List.of() : Ability.of(type);
    }

    @EventHandler
    public void onTalk(PlayerInteractEntityEvent event) {
        if (!event.getRightClicked().getScoreboardTags().contains(TAG)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (level(player) < minLevel()) {
            say(player, "Volte no nível " + minLevel() + ". Você está no " + level(player) + ".", NamedTextColor.RED);
        } else {
            plugin.getServer().getScheduler().runTask(plugin, () -> open(player));
        }
    }

    /** The item is picked inside the screen, so nothing needs to be in hand to talk to the NPC. */
    private void open(Player player) {
        Screen screen = new Screen();
        select(screen, player, player.getInventory().getHeldItemSlot());
        player.openInventory(screen.inventory);
    }

    /** Shows the item and its three abilities. The item itself never leaves the player's inventory. */
    private void select(Screen screen, Player player, int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        List<Ability> abilities = offered(item);
        screen.inventory.clear();
        screen.choices.clear();
        screen.source = abilities.isEmpty() ? -1 : slot;
        screen.item = abilities.isEmpty() ? null : item.clone();
        if (abilities.isEmpty()) {
            ItemStack hint = new ItemStack(Material.ITEM_FRAME);
            ItemMeta meta = hint.getItemMeta();
            meta.displayName(Menu.text("Coloque aqui o item", NamedTextColor.GOLD));
            meta.lore(List.of(Menu.text("Clique numa arma, ferramenta ou escudo do seu inventário",
                    NamedTextColor.GRAY)));
            hint.setItemMeta(meta);
            screen.inventory.setItem(4, hint);
            return;
        }
        screen.inventory.setItem(4, item.clone());
        int position = 11;
        for (Ability ability : abilities) {
            ItemStack icon = new ItemStack(ability.icon);
            ItemMeta meta = icon.getItemMeta();
            meta.displayName(Menu.text(ability.label, NamedTextColor.GOLD));
            meta.lore(List.of(Menu.text(ability.description.replace("{chance}", Math.round(chance() * 100) + "%"),
                    NamedTextColor.GRAY),
                    Menu.text("Custo: " + stars() + " nether star e " + experience() + " níveis de XP",
                            NamedTextColor.GREEN)));
            icon.setItemMeta(meta);
            screen.inventory.setItem(position, icon);
            screen.choices.put(position, ability);
            position += 2;
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Screen screen)
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == player.getInventory()) {
            if (!offered(event.getCurrentItem()).isEmpty()) {
                select(screen, player, event.getSlot());
            }
            return;
        }
        Ability ability = screen.choices.get(event.getRawSlot());
        if (ability == null) {
            return;
        }
        ItemStack item = player.getInventory().getItem(screen.source);
        plugin.getServer().getScheduler().runTask(plugin, () -> player.closeInventory());
        // The inventory may have changed since the item was picked.
        if (item != null && item.equals(screen.item)) {
            learn(player, item, ability);
        }
    }

    private void learn(Player player, ItemStack item, Ability ability) {
        if (level(player) < minLevel()) {
            return;
        }
        if (of(item) == ability) {
            say(player, "Esse item já tem essa habilidade.", NamedTextColor.RED);
            return;
        }
        ItemStack price = new ItemStack(Material.NETHER_STAR);
        if (player.getLevel() < experience()
                || (stars() > 0 && !player.getInventory().containsAtLeast(price, stars()))) {
            say(player, "Faltam " + stars() + " nether star ou " + experience() + " níveis de XP.",
                    NamedTextColor.RED);
            return;
        }
        player.giveExpLevels(-experience());
        if (stars() > 0) {
            price.setAmount(stars());
            player.getInventory().removeItem(price);
        }
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, ability.name());
        List<Component> lore = new ArrayList<>();
        if (meta.lore() != null) {
            meta.lore().stream()
                    .filter(line -> !(line instanceof TextComponent text && text.content().startsWith(LORE)))
                    .forEach(line -> lore.add(line));
        }
        lore.add(Menu.text(LORE + ability.label, NamedTextColor.LIGHT_PURPLE));
        meta.lore(lore);
        item.setItemMeta(meta);
        player.playSound(player.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 1, 1);
        say(player, "Habilidade aprendida: " + ability.label, NamedTextColor.LIGHT_PURPLE);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Screen) {
            event.setCancelled(true);
        }
    }

    private Ability of(ItemStack item) {
        String name = item == null || !item.hasItemMeta() ? null
                : item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        for (Ability ability : Ability.values()) {
            if (ability.name().equals(name)) {
                return ability;
            }
        }
        return null;
    }

    /** Before the training dummy cancels the hit, so the abilities can be tried on it. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        // Never on the lobby NPCs.
        if (splashing || !(event.getEntity() instanceof LivingEntity target)
                || target.getScoreboardTags().stream().anyMatch(tag -> tag.startsWith("ll.npc_"))) {
            return;
        }
        Player player;
        ItemStack weapon;
        if (event.getDamager() instanceof Player melee) {
            // Spam clicks and sweep hits do not count.
            if (event.getCause() != EntityDamageByEntityEvent.DamageCause.ENTITY_ATTACK
                    || melee.getAttackCooldown() < 0.6) {
                return;
            }
            player = melee;
            weapon = melee.getInventory().getItemInMainHand();
        } else if (event.getDamager() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player shooter) {
            player = shooter;
            weapon = arrow.getWeapon();
        } else {
            return;
        }
        Ability ability = of(weapon);
        // An arrow can hit its own shooter.
        if (ability == null || target.equals(player) || ThreadLocalRandom.current().nextDouble() >= chance()) {
            return;
        }
        Location body = target.getLocation().add(0, 1, 0);
        World world = body.getWorld();
        switch (ability) {
            case INFERNO -> {
                target.setFireTicks(80);
                world.spawnParticle(Particle.FLAME, body, 60, 1.2, 0.6, 1.2, 0.05);
                world.playSound(body, Sound.ITEM_FIRECHARGE_USE, 1, 0.8f);
                around(player, target, body, other -> {
                    other.damage(4, player);
                    other.setFireTicks(80);
                });
            }
            case ICE -> {
                effect(target, PotionEffectType.SLOWNESS, 60, 4);
                effect(target, PotionEffectType.WEAKNESS, 60, 0);
                target.setFreezeTicks(target.getMaxFreezeTicks() + 60);
                world.spawnParticle(Particle.SNOWFLAKE, body, 40, 0.4, 0.6, 0.4, 0.02);
                world.playSound(body, Sound.BLOCK_GLASS_BREAK, 1, 1.5f);
            }
            case SUNDER -> {
                event.setDamage(event.getDamage() + 4);
                effect(target, PotionEffectType.WEAKNESS, 80, 0);
                world.playSound(body, Sound.BLOCK_ANVIL_LAND, 0.6f, 1.4f);
            }
            case BLAST -> {
                world.spawnParticle(Particle.EXPLOSION, body, 3, 0.8, 0.4, 0.8, 0);
                world.playSound(body, Sound.ENTITY_GENERIC_EXPLODE, 0.8f, 1.2f);
                around(player, target, body, other -> other.damage(5, player));
            }
            case HUNTER -> {
                event.setDamage(event.getDamage() + 4);
                effect(target, PotionEffectType.GLOWING, 160, 0);
                world.spawnParticle(Particle.CRIT, body, 25, 0.4, 0.6, 0.4, 0.2);
            }
            case POISON -> effect(target, PotionEffectType.POISON, 80, 1);
            case STUN -> {
                effect(target, PotionEffectType.BLINDNESS, 60, 0);
                effect(target, PotionEffectType.SLOWNESS, 60, 3);
                world.spawnParticle(Particle.SQUID_INK, body, 20, 0.3, 0.5, 0.3, 0.02);
            }
            case THUNDER -> {
                event.setDamage(event.getDamage() + 6);
                world.strikeLightningEffect(target.getLocation());
            }
            case TIDE -> {
                player.heal(2);
                push(target, player.getLocation().toVector().subtract(target.getLocation().toVector())
                        .normalize().multiply(0.8).setY(0.3));
                world.spawnParticle(Particle.SPLASH, body, 60, 0.6, 0.6, 0.6, 0.1);
            }
            case BLEED -> {
                effect(target, PotionEffectType.WITHER, 60, 1);
                world.spawnParticle(Particle.DAMAGE_INDICATOR, body, 12, 0.3, 0.5, 0.3, 0.05);
            }
            case LAUNCH -> push(target, new Vector(0, 0.9, 0));
            case QUAKE -> {
                world.spawnParticle(Particle.EXPLOSION, target.getLocation(), 2, 1, 0.1, 1, 0);
                around(player, target, body, other -> push(other, new Vector(0, 0.8, 0)));
            }
            default -> {
            }
        }
    }

    /** Shield abilities, when the raised shield stops a creature's attack or projectile. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlock(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.isBlocking()) {
            return;
        }
        Object source = event.getDamager() instanceof Projectile projectile
                ? projectile.getShooter() : event.getDamager();
        if (!(source instanceof LivingEntity attacker) || attacker.equals(player)) {
            return;
        }
        ItemStack shield = player.getInventory().getItemInOffHand();
        if (shield.getType() != Material.SHIELD) {
            shield = player.getInventory().getItemInMainHand();
        }
        Ability ability = of(shield);
        if (ability == null || ThreadLocalRandom.current().nextDouble() >= chance()) {
            return;
        }
        Location body = player.getLocation().add(0, 1, 0);
        World world = body.getWorld();
        switch (ability) {
            case REPEL -> {
                body.getNearbyEntitiesByType(Monster.class, 4).forEach(other -> push(other,
                        other.getLocation().toVector().subtract(player.getLocation().toVector())
                                .setY(0).normalize().multiply(1.1).setY(0.4)));
                world.spawnParticle(Particle.EXPLOSION, body, 1);
                world.playSound(body, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1, 0.8f);
            }
            case BULWARK -> {
                effect(player, PotionEffectType.ABSORPTION, 160, 1);
                world.playSound(body, Sound.ITEM_TOTEM_USE, 0.4f, 1.4f);
            }
            case FROSTGUARD -> {
                effect(attacker, PotionEffectType.SLOWNESS, 60, 4);
                attacker.setFreezeTicks(attacker.getMaxFreezeTicks() + 60);
                world.spawnParticle(Particle.SNOWFLAKE, attacker.getLocation().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.02);
                world.playSound(body, Sound.BLOCK_GLASS_BREAK, 1, 1.5f);
            }
            default -> {
            }
        }
    }

    /** The other monsters nearby, one tick later: hurting them inside a damage event is not safe. */
    private void around(Player player, LivingEntity target, Location center, Consumer<Monster> action) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            splashing = true;
            try {
                center.getNearbyEntitiesByType(Monster.class, 3).stream()
                        .filter(other -> !other.equals(target) && other.isValid())
                        .forEach(action);
            } finally {
                splashing = false;
            }
        });
    }

    /** One tick later, or the knockback of the hit would overwrite it. */
    private void push(LivingEntity entity, Vector velocity) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (entity.isValid()) {
                entity.setVelocity(velocity);
            }
        });
    }

    private static void effect(LivingEntity entity, PotionEffectType type, int ticks, int amplifier) {
        entity.addPotionEffect(new PotionEffect(type, ticks, amplifier));
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        Player player = event.getEntity().getKiller();
        Ability ability = player == null ? null : of(player.getInventory().getItemInMainHand());
        if (ability == Ability.BLOOD) {
            player.heal(4);
            effect(player, PotionEffectType.STRENGTH, 100, 0);
        } else if (ability == Ability.FURY) {
            effect(player, PotionEffectType.STRENGTH, 100, 0);
            effect(player, PotionEffectType.SPEED, 100, 1);
        }
    }

    /** What the tool abilities do with a broken block. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        Ability ability = of(player.getInventory().getItemInMainHand());
        if (ability == null || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        ThreadLocalRandom random = ThreadLocalRandom.current();
        BlockData broken = event.getBlockState().getBlockData();
        boolean ripe = broken instanceof Ageable crop && crop.getAge() == crop.getMaximumAge();
        switch (ability) {
            case HASTE -> effect(player, PotionEffectType.HASTE, 100, 1);
            case SMELT -> event.getItems().forEach(item -> {
                ItemStack stack = item.getItemStack();
                Material ingot = switch (stack.getType()) {
                    case RAW_IRON -> Material.IRON_INGOT;
                    case RAW_GOLD -> Material.GOLD_INGOT;
                    case RAW_COPPER -> Material.COPPER_INGOT;
                    default -> null;
                };
                if (ingot != null) {
                    item.setItemStack(new ItemStack(ingot, stack.getAmount()));
                }
            });
            // A block that drops itself could be placed and broken again for ever.
            case RICHES -> {
                if (event.getBlockState().getType().name().endsWith("_ORE") && random.nextDouble() < 0.15) {
                    twice(event, event.getBlockState().getType());
                }
            }
            case BOUNTY -> {
                if (ripe && random.nextDouble() < 0.25) {
                    twice(event, null);
                }
            }
            case NOURISH -> {
                if (ripe) {
                    player.setFoodLevel(Math.min(20, player.getFoodLevel() + 1));
                }
            }
            case TREASURE -> {
                if (random.nextDouble() < 0.03) {
                    Material[] finds = {Material.GOLD_NUGGET, Material.FLINT, Material.EMERALD};
                    player.getWorld().dropItemNaturally(event.getBlock().getLocation(),
                            new ItemStack(finds[random.nextInt(finds.length)]));
                }
            }
            case MAGNET -> event.getItems().removeIf(item -> {
                Map<Integer, ItemStack> left = player.getInventory().addItem(item.getItemStack());
                left.values().forEach(rest -> item.setItemStack(rest));
                return left.isEmpty();
            });
            default -> {
            }
        }
    }

    private static void twice(BlockDropItemEvent event, Material except) {
        event.getItems().forEach(item -> {
            ItemStack stack = item.getItemStack();
            if (stack.getType() != except) {
                stack.setAmount(Math.min(stack.getMaxStackSize(), stack.getAmount() * 2));
                item.setItemStack(stack);
            }
        });
    }

    private static void say(Player player, String text, NamedTextColor color) {
        player.sendMessage(Component.text(text, color));
    }
}
