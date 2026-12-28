package laglegal.mastery;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Talent trees stored on the item, edited at the blacksmith NPC (tag ll.npc_smith). */
public final class MasteryPlugin extends JavaPlugin implements Listener {
    private static final String SMITH_TAG = "ll.npc_smith";
    private static final String MASTER_TAG = "ll.npc_weapons";
    private static final String FISHER_TAG = "ll.npc_fisher";
    private static final String ARCHER_TAG = "ll.npc_archer";
    private static final String FARMER_TAG = "ll.npc_farmer";
    private static final String ARMORER_TAG = "ll.npc_armorer";
    private static final String LORE_PREFIX = "Maestria ";

    private static final double ELITE_DROP_CHANCE = 0.12;

    private NamespacedKey talents;
    private NamespacedKey itemId;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        talents = new NamespacedKey(this, "talents");
        itemId = new NamespacedKey(this, "item_id");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Blast(this), this);
        getServer().getPluginManager().registerEvents(new Combat(this), this);
        getServer().getPluginManager().registerEvents(new Fishing(this), this);
        getServer().getPluginManager().registerEvents(new Crops(this), this);
        getServer().getPluginManager().registerEvents(new Shields(this), this);
        bosses = new Bosses(this);
        LootBags.start(this);
        abilities = new Abilities(this);
        getServer().getPluginManager().registerEvents(abilities, this);
        dummy = new Dummy(this);
        getServer().getPluginManager().registerEvents(dummy, this);
        getServer().getPluginManager().registerEvents(new Lobby(this), this);
        altar = new Altar(this);
        getServer().getPluginManager().registerEvents(altar, this);
        stock = new FisherStock(this);
        getServer().getPluginManager().registerEvents(stock, this);
        AutoFishing autoFishing = new AutoFishing(this);
        getServer().getPluginManager().registerEvents(autoFishing, this);
        getCommand("pescaauto").setExecutor(autoFishing);
        getCommand("kitmaestria").setExecutor(new Kit(this));
        Overworld overworld = new Overworld(this);
        getServer().getPluginManager().registerEvents(overworld, this);
        getCommand("overworld").setExecutor(overworld);
        elites = new Elites(this);
        getServer().getPluginManager().registerEvents(elites, this);
        vanillaBosses = new VanillaBosses(this);
        getServer().getPluginManager().registerEvents(vanillaBosses, this);
        getServer().getPluginManager().registerEvents(new GroundCleaner(this), this);
        leaderboards = List.of(Leaderboard.kills(this), Leaderboard.levels(this),
                Leaderboard.hours(this), Leaderboard.deaths(this));
        getServer().getPluginManager().registerEvents(bosses, this);
        bag = new FisherBag(this);
        getServer().getPluginManager().registerEvents(bag, this);
    }

    @Override
    public void onDisable() {
        if (elites != null) {
            elites.shutdown();
        }
        if (vanillaBosses != null) {
            vanillaBosses.shutdown();
        }
        if (bosses != null) {
            bosses.shutdown();
        }
        leaderboards.forEach(board -> board.clear());
        if (stock != null) {
            stock.closeScreens();
        }
        if (abilities != null) {
            abilities.clear();
        }
        if (dummy != null) {
            dummy.clear();
        }
        if (altar != null) {
            altar.clear();
        }
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                player.closeInventory();
            }
        }
    }

    int cost(int node) {
        return Math.max(0, getConfig().getInt(Tree.isCorner(node) ? "cost.corner" : "cost.node"));
    }

    /** Talents one item can learn in total. */
    /** Netherite scrap charged on top of XP, only by the weapon master. */
    int scrapCost(ToolType type, int node) {
        if (!ToolType.WEAPON_MASTER.contains(type)) {
            return 0;
        }
        return Math.max(0, getConfig().getInt(Tree.isCorner(node) ? "scrap.corner" : "scrap.node"));
    }

    double bonus(Bait bait) {
        return getConfig().getDouble("bait." + bait.name().toLowerCase(java.util.Locale.ROOT), bait.fallback);
    }

    static final int MAX_BAIT = 64;

    private FisherBag bag;
    private Elites elites;
    private FisherStock stock;
    private Bosses bosses;
    private VanillaBosses vanillaBosses;
    private Altar altar;
    private Dummy dummy;
    private Abilities abilities;
    private List<Leaderboard> leaderboards = List.of();

    /** Bait loaded on a rod, or null when there is none left. */
    Bait bait(ItemStack rod) {
        ItemMeta meta = rod == null ? null : rod.getItemMeta();
        if (meta == null || baitCount(rod) <= 0) {
            return null;
        }
        String name = meta.getPersistentDataContainer().get(key("bait"), PersistentDataType.STRING);
        for (Bait bait : Bait.values()) {
            if (bait.name().equals(name)) {
                return bait;
            }
        }
        return null;
    }

    int baitCount(ItemStack rod) {
        ItemMeta meta = rod == null ? null : rod.getItemMeta();
        return meta == null ? 0
                : meta.getPersistentDataContainer().getOrDefault(key("bait_count"), PersistentDataType.INTEGER, 0);
    }

    /** Stores the loaded bait on the rod and shows it in the lore; a count of zero empties it. */
    void setBait(ItemStack rod, Bait bait, int count) {
        ItemMeta meta = rod.getItemMeta();
        List<Component> lore = new ArrayList<>();
        if (meta.lore() != null) {
            for (Component line : meta.lore()) {
                if (!(line instanceof net.kyori.adventure.text.TextComponent text && text.content().startsWith("Isca: "))) {
                    lore.add(line);
                }
            }
        }
        if (bait == null || count <= 0) {
            meta.getPersistentDataContainer().remove(key("bait"));
            meta.getPersistentDataContainer().remove(key("bait_count"));
        } else {
            meta.getPersistentDataContainer().set(key("bait"), PersistentDataType.STRING, bait.name());
            meta.getPersistentDataContainer().set(key("bait_count"), PersistentDataType.INTEGER, count);
            lore.add(Menu.text("Isca: " + bait.label + " (" + count + "/" + MAX_BAIT + ")", NamedTextColor.AQUA));
        }
        meta.lore(lore);
        rod.setItemMeta(meta);
    }

    /** Paper marked as a ticket; it only comes out of fishing bundles. */
    ItemStack ticket() {
        ItemStack ticket = new ItemStack(Material.PAPER);
        ItemMeta meta = ticket.getItemMeta();
        meta.displayName(Menu.text("Ticket de Isca", NamedTextColor.AQUA));
        meta.lore(List.of(Menu.text("Troque por iscas no Pescador.", NamedTextColor.GRAY)));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(key("ticket"), PersistentDataType.BOOLEAN, true);
        ticket.setItemMeta(meta);
        return ticket;
    }

    boolean isTicket(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(key("ticket"));
    }

    int perTicket(Bait bait) {
        return Math.max(1, getConfig().getInt("bait_per_ticket." + bait.name().toLowerCase(java.util.Locale.ROOT),
                bait.perTicket));
    }

    /** The boss world is empty space; the islands are built by {@link Colosseum}. */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        return new ChunkGenerator() {
        };
    }

    FisherStock stock() {
        return stock;
    }

    FisherBag bag() {
        return bag;
    }

    /** Counts kept in player data by the previous version of the bag. */
    int storedBait(Player player, Bait bait) {
        return player.getPersistentDataContainer().getOrDefault(bagKey(bait), PersistentDataType.INTEGER, 0);
    }

    void clearStoredBait(Player player, Bait bait) {
        player.getPersistentDataContainer().remove(bagKey(bait));
    }

    private NamespacedKey bagKey(Bait bait) {
        return key("bag_" + bait.name().toLowerCase(java.util.Locale.ROOT));
    }

    private NamespacedKey key(String name) {
        return new NamespacedKey(this, name);
    }

    /** A broken rod returns its bait to the bag. */
    @EventHandler
    public void onRodBreak(PlayerItemBreakEvent event) {
        Bait bait = bait(event.getBrokenItem());
        if (bait != null) {
            bag.give(event.getPlayer(), bait, baitCount(event.getBrokenItem()));
        }
    }

    /** The anvil keeps only the first item's data, so the second rod's bait would vanish. */
    @EventHandler
    public void onAnvil(PrepareAnvilEvent event) {
        if (bait(event.getInventory().getItem(1)) != null) {
            event.setResult(null);
        }
    }

    @EventHandler
    public void onGrindstone(PrepareGrindstoneEvent event) {
        if (bait(event.getInventory().getItem(0)) != null || bait(event.getInventory().getItem(1)) != null) {
            event.setResult(null);
        }
    }

    int maxPoints() {
        return Math.max(0, Math.min(Tree.NODES, getConfig().getInt("max-points")));
    }

    int itemsPerDay() {
        return Math.max(0, getConfig().getInt("items-per-day"));
    }

    int itemsToday(Player player, ToolType type) {
        return DailyLimit.items(daily(player, type), today()).size();
    }

    boolean allowedToday(Player player, ToolType type, ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        String id = meta == null ? null : meta.getPersistentDataContainer().get(itemId, PersistentDataType.STRING);
        return itemsPerDay() == 0 || DailyLimit.allows(daily(player, type), today(), id, itemsPerDay());
    }

    /** Gives the item an identity and counts it in the player's total of the day. */
    void recordToday(Player player, ToolType type, ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        String id = meta.getPersistentDataContainer().get(itemId, PersistentDataType.STRING);
        if (id == null) {
            id = java.util.UUID.randomUUID().toString();
            meta.getPersistentDataContainer().set(itemId, PersistentDataType.STRING, id);
            item.setItemMeta(meta);
        }
        player.getPersistentDataContainer().set(dailyKey(type), PersistentDataType.STRING,
                DailyLimit.record(daily(player, type), today(), id));
    }

    private NamespacedKey dailyKey(ToolType type) {
        return new NamespacedKey(this, "daily_" + type.name().toLowerCase(java.util.Locale.ROOT));
    }

    private String daily(Player player, ToolType type) {
        return player.getPersistentDataContainer().get(dailyKey(type), PersistentDataType.STRING);
    }

    /** Server local date: the limit resets at midnight. */
    private static String today() {
        return java.time.LocalDate.now().toString();
    }

    double value(Stat stat, int node) {
        double value = getConfig().getDouble("bonus." + stat.name().toLowerCase(java.util.Locale.ROOT), stat.fallback);
        return Tree.isCorner(node) ? value * getConfig().getDouble("corner-multiplier", 3) : value;
    }

    Set<Integer> owned(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        return Tree.decode(meta == null ? null : meta.getPersistentDataContainer().get(talents, PersistentDataType.STRING));
    }

    private Map<Stat, Double> totals(ToolType type, Set<Integer> owned) {
        Map<Stat, Double> totals = new EnumMap<>(Stat.class);
        for (int node : owned) {
            Stat stat = type.stat(node);
            totals.merge(stat, value(stat, node), Double::sum);
        }
        return totals;
    }

    /** Rewrites the item data, attribute modifiers and lore from the owned talents. */
    void apply(ItemStack item, ToolType type, Set<Integer> owned) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(talents, PersistentDataType.STRING, Tree.encode(owned));

        // Setting any modifier replaces the item's defaults, so copy those first.
        Multimap<Attribute, AttributeModifier> modifiers = LinkedHashMultimap.create();
        Multimap<Attribute, AttributeModifier> current = meta.getAttributeModifiers();
        Multimap<Attribute, AttributeModifier> defaults = item.getType().getDefaultAttributeModifiers(type.slot());
        if (current == null) {
            modifiers.putAll(defaults);
        } else {
            modifiers.putAll(current);
            // A smithing upgrade carries the old material's values under the same keys: refresh them.
            defaults.forEach((attribute, modifier) -> {
                if (modifiers.entries().removeIf(entry -> entry.getValue().getKey().equals(modifier.getKey()))) {
                    modifiers.put(attribute, modifier);
                }
            });
        }
        modifiers.entries().removeIf(entry -> entry.getValue().getKey().getNamespace().equals(talents.getNamespace()));

        List<Component> lore = new ArrayList<>();
        if (meta.lore() != null) {
            for (Component line : meta.lore()) {
                if (!(line instanceof net.kyori.adventure.text.TextComponent text && text.content().startsWith(LORE_PREFIX))) {
                    lore.add(line);
                }
            }
        }
        lore.add(Menu.text(LORE_PREFIX + owned.size() + "/" + maxPoints(), NamedTextColor.GOLD));

        totals(type, owned).forEach((stat, total) -> {
            if (stat.attribute != null) {
                // Worn pieces need their own id each, or equal ids would not add up.
                String suffix = type.slot() == EquipmentSlot.HAND ? "" : "_" + type.name().toLowerCase(java.util.Locale.ROOT);
                NamespacedKey key = new NamespacedKey(this, stat.name().toLowerCase(java.util.Locale.ROOT) + suffix);
                modifiers.put(stat.attribute, new AttributeModifier(key, total,
                        stat.scaled ? AttributeModifier.Operation.ADD_SCALAR : AttributeModifier.Operation.ADD_NUMBER,
                        type.slotGroup()));
            }
            lore.add(Menu.text(LORE_PREFIX + stat.format(total), NamedTextColor.GRAY));
        });

        meta.setAttributeModifiers(modifiers);
        meta.lore(lore);
        item.setItemMeta(meta);
    }

    /** Talents are paid in vanilla levels, so all vanilla XP gain is multiplied. */
    @EventHandler
    public void onExperience(PlayerExpChangeEvent event) {
        if (event.getAmount() > 0) {
            double multiplier = Math.max(0, getConfig().getDouble("xp-multiplier"));
            event.setAmount((int) Math.round(event.getAmount() * multiplier));
        }
    }

    /**
     * One player's roll for one worn piece of an elite: null most of the time, otherwise a copy that is
     * enchanted and has a few talents learned.
     */
    ItemStack eliteGear(ItemStack worn, int level) {
        ToolType type = worn == null || worn.getType().isAir() ? null : ToolType.of(worn.getType());
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        if (type == null || random.nextDouble() >= ELITE_DROP_CHANCE) {
            return null;
        }
        Rarity rarity = Rarity.roll(level, random.nextInt(1000));
        ItemStack drop = worn.clone();
        drop.addUnsafeEnchantment(type.slot() == EquipmentSlot.HAND
                ? org.bukkit.enchantments.Enchantment.UNBREAKING
                : org.bukkit.enchantments.Enchantment.PROTECTION, rarity.enchant);
        Set<Integer> learned = new java.util.TreeSet<>();
        int points = Math.min(maxPoints(), rarity.talents + random.nextInt(2));
        while (learned.size() < points) {
            int node = random.nextInt(Tree.SIZE * Tree.SIZE);
            if (Tree.isAvailable(learned, node)) {
                learned.add(node);
            }
        }
        ItemMeta meta = drop.getItemMeta();
        meta.lore(List.of(Menu.text(rarity.label, rarity.color)));
        drop.setItemMeta(meta);
        apply(drop, type, learned);
        return drop;
    }

    /** The server difficulty level (1-50) kept by the laglegal-mobs datapack. */
    static int difficultyLevel(Player player) {
        org.bukkit.scoreboard.Objective objective =
                org.bukkit.Bukkit.getScoreboardManager().getMainScoreboard().getObjective("ll.lv50");
        return objective == null ? 1 : objective.getScore(player.getName()).getScore();
    }

    /** Elite loot rarity: the higher the killer's level, the better the odds (per thousand). */
    private enum Rarity {
        COMMON("Comum", NamedTextColor.WHITE, 1, 1),
        RARE("Raro", NamedTextColor.AQUA, 3, 2),
        EPIC("Épico", NamedTextColor.LIGHT_PURPLE, 5, 3),
        LEGENDARY("Lendário", NamedTextColor.GOLD, 7, 4);

        final String label;
        final NamedTextColor color;
        final int talents;
        final int enchant;

        Rarity(String label, NamedTextColor color, int talents, int enchant) {
            this.label = label;
            this.color = color;
            this.talents = talents;
            this.enchant = enchant;
        }

        /** Level 10: 1% / 6% / 20%. Level 50: 5% / 18% / 40% (legendary / epic / rare). */
        static Rarity roll(int level, int dice) {
            int legendary = level;
            int epic = legendary + 30 + level * 3;
            int rare = epic + 150 + level * 5;
            return dice < legendary ? LEGENDARY : dice < epic ? EPIC : dice < rare ? RARE : COMMON;
        }
    }

    private boolean hasTalents(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(talents, PersistentDataType.STRING);
    }

    /** Netherite upgrades keep the talents, recalculated for the new material. */
    @EventHandler
    public void onSmithing(PrepareSmithingEvent event) {
        ItemStack result = event.getResult();
        ToolType type = result == null ? null : ToolType.of(result.getType());
        if (type != null && hasTalents(result)) {
            apply(result, type, owned(result));
            event.setResult(result);
        }
    }

    /** Repairing in the crafting grid creates a new item, which would silently erase the talents. */
    @EventHandler
    public void onRepairCraft(PrepareItemCraftEvent event) {
        if (!event.isRepair()) {
            return;
        }
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (hasTalents(item) || bait(item) != null || isTicket(item) || bag.isBait(item) || bag.isBag(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    double total(ItemStack item, Stat stat) {
        ToolType type = item == null ? null : ToolType.of(item.getType());
        return type == null ? 0 : totals(type, owned(item)).getOrDefault(stat, 0.0);
    }

    /** Sneaking keeps the villager's trade screen. Runs even if region protection cancelled the click. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onNpcClick(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        Set<String> tags = event.getRightClicked().getScoreboardTags();
        // The weapon master has no trades, so sneaking does not matter there.
        List<ToolType> pages = tags.contains(MASTER_TAG) ? ToolType.WEAPON_MASTER
                : tags.contains(ARCHER_TAG) ? ToolType.ARCHER
                : tags.contains(ARMORER_TAG) ? ToolType.ARMORER
                : player.isSneaking() ? null
                : tags.contains(SMITH_TAG) ? ToolType.BLACKSMITH
                : tags.contains(FARMER_TAG) ? ToolType.FARMER
                : tags.contains(FISHER_TAG) ? ToolType.FISHER : null;
        if (pages == null) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        getServer().getScheduler().runTask(this, () -> {
            Menu menu = new Menu(this, pages);
            menu.render(player);
            player.openInventory(menu.getInventory());
            menu.select(player, player.getInventory().getHeldItemSlot());
        });
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        if (!event.isLeftClick() && !event.isRightClick()) {
            return;
        }
        int slot = event.getSlot();
        if (event.getClickedInventory() == menu.getInventory()) {
            menu.click(player, slot);
        } else if (event.getClickedInventory() == player.getInventory()) {
            menu.select(player, slot);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        double chance = total(event.getItem(), Stat.DURABILITY);
        if (chance > 0 && ThreadLocalRandom.current().nextDouble() < chance) {
            event.setCancelled(true);
        }
    }
}
