package laglegal.mastery;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Set;
import java.util.Map;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import net.kyori.adventure.util.TriState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.Color;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Warden;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scoreboard.Objective;
import org.bukkit.util.Vector;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Boss arena. The portal warden in the lobby leads to the hall of the arena world; the warden there
 * opens fights in separate colosseums, solo or as a group. Each colosseum holds one fight.
 */
final class Bosses implements Listener {
    private static final String PORTAL_TAG = "ll.npc_portal";
    private static final String KEEPER_TAG = "ll.npc_bosses";
    private static final String BOSS_TAG = "ll.raidboss";
    private static final String MINION_TAG = "ll.raidminion";
    /** Distance between the centers of two colosseums. */
    private static final int SPACING = 500;
    /** Spacing of the colosseums that used to stand in the lobby world, needed to remove them. */
    private static final int OLD_SPACING = 200;
    private static final int LEASH = 20;
    private static final int FIRST_SLOT = 10;
    private static final int MAX_BOSSES = 7;
    private static final int MODE_SLOT = 4;
    private static final int FIRST_GROUP_SLOT = 27;
    private static final int GROUP_SLOTS = 9;
    private static final int EXIT_SLOT = 40;
    private static final int START_SLOT = 39;
    private static final int LEAVE_SLOT = 41;
    private static final int MAP_CENTER_SLOT = 22;
    /** Seconds a group room waits for its leader before being closed. */
    private static final int ROOM_TIMEOUT = 600;
    /** Seconds the winners stay on the island before going back to the hall. */
    private static final int LOOT_TIME = 10;

    private static final class Menu implements InventoryHolder {
        private final Inventory inventory = Bukkit.createInventory(this, 45, Component.text("Arena dos Bosses"));
        private final List<String> ids = new ArrayList<>();
        private final List<Fight> rooms = new ArrayList<>();
        private boolean group;
        /** Set on the second screen, where the map is chosen. */
        private String boss;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    /** WAITING: group room in the hall. COUNTDOWN: on the island. CLOSING: boss is dead. */
    private enum Stage { WAITING, COUNTDOWN, FIGHTING, CLOSING }

    /** One fight on one island. */
    private static final class Fight {
        private final int arena;
        private final boolean group;
        private final UUID leader;
        private final ConfigurationSection spec;
        private final Set<UUID> players = new HashSet<>();
        /** Fallen players watching as spectators until the fight ends. */
        private final Set<UUID> watchers = new HashSet<>();
        private Stage stage = Stage.WAITING;
        /** Seconds left in the current stage, except while fighting. */
        private int timer = ROOM_TIMEOUT;
        private int level;
        private Mob boss;
        private BossBar bar;
        private int phase = 1;
        private int casts;
        private boolean enraged;
        private final List<Entity> helpers = new ArrayList<>();
        /** Who the boss is after, and for how many more seconds. */
        private UUID focus;
        private int focusSeconds;
        private int sinceAbility;
        private int nextAbility;
        private int emptySeconds;

        private Fight(int arena, boolean group, UUID leader, ConfigurationSection spec) {
            this.arena = arena;
            this.group = group;
            this.leader = leader;
            this.spec = spec;
        }

        private List<Player> online() {
            List<Player> online = new ArrayList<>();
            for (UUID id : players) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    online.add(player);
                }
            }
            return online;
        }
    }

    private final MasteryPlugin plugin;
    private final Map<Integer, Fight> fights = new HashMap<>();
    private final Set<UUID> died = new HashSet<>();
    private final Map<UUID, Fight> fallen = new HashMap<>();
    private Entity portal;
    private final Set<Integer> islands = new HashSet<>();
    private boolean built;

    Bosses(MasteryPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> tick(), 20, 20);
    }

    private String lobbyName() {
        return plugin.getConfig().getString("arena.world", "bosses");
    }

    private String fightName() {
        return plugin.getConfig().getString("arena.fight-world", "bosses_arenas");
    }

    private boolean inLobby(World world) {
        return world.getName().equals(lobbyName());
    }

    private boolean inFight(World world) {
        return world.getName().equals(fightName());
    }

    /** Lobby or colosseums: both are protected. */
    private boolean inArena(World world) {
        return inLobby(world) || inFight(world);
    }

    private int arenas() {
        return Math.max(1, Math.min(24, plugin.getConfig().getInt("arena.count", 12)));
    }

    private int perArena() {
        return Math.max(1, plugin.getConfig().getInt("arena.players-per-arena", 4));
    }

    /** Height of the island floors. */
    private int floorY() {
        return plugin.getConfig().getInt("arena.floor-y", 100);
    }

    /** A point on an island of the colosseum world. */
    private Location spot(int arena, double offsetZ) {
        World world = Bukkit.getWorld(fightName());
        return world == null ? null
                : new Location(world, arena * SPACING + 0.5, floorY() + 1, offsetZ + 0.5);
    }

    private Location hall() {
        World world = Bukkit.getWorld(lobbyName());
        // The lobby lies to the north of the arrival point.
        return world == null ? null : new Location(world, 0.5, floorY() + 1, 0.5, 180, 0);
    }

    private NamespacedKey islandsKey() {
        return new NamespacedKey(plugin, "islands");
    }

    private NamespacedKey builtKey() {
        return new NamespacedKey(plugin, "built_islands");
    }

    /** Puts up the hall and the first islands; what exists is kept in the world data. */
    private void build() {
        World lobby = Bukkit.getWorld(lobbyName());
        World fight = Bukkit.getWorld(fightName());
        if (lobby == null || fight == null) {
            return;
        }
        built = true;
        if (!lobby.getPersistentDataContainer().has(islandsKey(), PersistentDataType.INTEGER)) {
            Colosseum.buildHall(lobby, floorY());
            lobby.setSpawnLocation(hall());
            lobby.getPersistentDataContainer().set(islandsKey(), PersistentDataType.INTEGER, 0);
        }
        for (int island : fight.getPersistentDataContainer()
                .getOrDefault(builtKey(), PersistentDataType.INTEGER_ARRAY, new int[0])) {
            islands.add(island);
        }
        for (int arena = 1; arena <= arenas(); arena++) {
            ensureIsland(arena);
        }
    }

    private void ensureIsland(int arena) {
        World world = Bukkit.getWorld(fightName());
        if (islands.contains(arena)) {
            return;
        }
        Colosseum.build(world, arena * SPACING, floorY(), 0, Colosseum.Theme.of(arena));
        islands.add(arena);
        world.getPersistentDataContainer().set(builtKey(), PersistentDataType.INTEGER_ARRAY,
                islands.stream().mapToInt(Integer::intValue).toArray());
        plugin.getLogger().info("Island " + arena + " built");
    }

    /** Removes the colosseums left in the lobby world, one a second; the count left is kept in the world. */
    private void clearOldIsland() {
        World lobby = Bukkit.getWorld(lobbyName());
        if (lobby == null || lobbyName().equals(fightName())) {
            return;
        }
        int left = lobby.getPersistentDataContainer().getOrDefault(islandsKey(), PersistentDataType.INTEGER, 0);
        if (left > 0) {
            Colosseum.clear(lobby, left * OLD_SPACING, floorY(), 0);
            lobby.getPersistentDataContainer().set(islandsKey(), PersistentDataType.INTEGER, left - 1);
            plugin.getLogger().info("Old island " + left + " removed from the lobby world");
        }
    }

    /**
     * The lobby is peaceful, which drops a saved warden on every load, so the portal warden is never
     * saved and is put back whenever its chunk is loaded.
     */
    private void keepPortal() {
        ConfigurationSection at = plugin.getConfig().getConfigurationSection("arena.portal");
        World world = at == null ? null : Bukkit.getWorld(at.getString("world", "hub"));
        if (world == null || (portal != null && portal.isValid())) {
            return;
        }
        Location location = new Location(world, at.getDouble("x"), at.getDouble("y"), at.getDouble("z"),
                (float) at.getDouble("yaw"), 0);
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return;
        }
        portal = world.spawn(location, Warden.class, warden -> {
            warden.setDespawnInPeacefulOverride(TriState.FALSE);
            warden.setAI(false);
            warden.setInvulnerable(true);
            warden.setSilent(true);
            warden.setPersistent(false);
            warden.addScoreboardTag(PORTAL_TAG);
            warden.customName(Component.text("Porta do Arrependimento", NamedTextColor.DARK_AQUA));
            warden.setCustomNameVisible(true);
        });
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        boolean portal = event.getRightClicked().getScoreboardTags().contains(PORTAL_TAG);
        if (!portal && !event.getRightClicked().getScoreboardTags().contains(KEEPER_TAG)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!portal) {
            open(player, false);
            return;
        }
        Location arrival = hall();
        if (arrival == null) {
            player.sendMessage(Component.text("A arena está fechada.", NamedTextColor.RED));
            return;
        }
        player.teleport(arrival);
    }

    private void open(Player player, boolean group) {
        Menu menu = new Menu();
        menu.group = group;
        draw(menu, player);
        player.openInventory(menu.inventory);
    }

    private void draw(Menu menu, Player player) {
        menu.inventory.clear();
        menu.ids.clear();
        menu.rooms.clear();
        if (menu.boss != null) {
            drawMaps(menu);
            return;
        }
        Fight own = fightOf(player);
        if (own != null && own.stage == Stage.WAITING) {
            drawRoom(menu, player, own);
        } else {
            drawList(menu, player);
        }
        menu.inventory.setItem(EXIT_SLOT, icon(Material.ENDER_PEARL, "Voltar ao hub"));
    }

    /** Redraws every open menu, one tick later so the change that caused it is complete. */
    private void refresh() {
        if (!plugin.isEnabled()) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            for (Player viewer : Bukkit.getOnlinePlayers()) {
                if (viewer.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu) {
                    draw(menu, viewer);
                }
            }
        });
    }

    private void drawRoom(Menu menu, Player player, Fight room) {
        menu.inventory.setItem(13, icon(Material.PLAYER_HEAD, "Sala: " + room.spec.getString("name"),
                "Mapa: " + Colosseum.Theme.of(room.arena).label,
                "Jogadores: " + room.players.size() + "/" + perArena()));
        int slot = 19;
        for (Player member : room.online()) {
            menu.inventory.setItem(slot++, icon(Material.PLAYER_HEAD, member.getName(),
                    member.getUniqueId().equals(room.leader) ? "Líder" : "Pronto"));
            if (slot > 25) {
                break;
            }
        }
        if (player.getUniqueId().equals(room.leader)) {
            menu.inventory.setItem(START_SLOT, icon(Material.LIME_DYE, "INICIAR a batalha",
                    "Leva o grupo para a ilha."));
        }
        menu.inventory.setItem(LEAVE_SLOT, icon(Material.BARRIER,
                player.getUniqueId().equals(room.leader) ? "Desfazer a sala" : "Sair da sala"));
    }

    private void drawList(Menu menu, Player player) {
        ConfigurationSection all = plugin.getConfig().getConfigurationSection("arena.bosses");
        if (all != null) {
            for (String id : all.getKeys(false)) {
                ConfigurationSection section = all.getConfigurationSection(id);
                menu.inventory.setItem(FIRST_SLOT + menu.ids.size(), icon(
                        Material.matchMaterial(section.getString("icon", "bone")), section.getString("name", id),
                        section.getInt("health") + " de vida",
                        "Nível mínimo: " + minLevel() + " (o seu: " + level(player) + ")",
                        perDay() > 0 ? "Invocações hoje: " + usedToday(player) + "/" + perDay()
                                : "Sem limite de invocações",
                        "Clique para escolher o mapa"));
                menu.ids.add(id);
                if (menu.ids.size() == MAX_BOSSES) {
                    break;
                }
            }
        }
        menu.inventory.setItem(MODE_SLOT, menu.group
                ? icon(Material.CAKE, "Modo: GRUPO", "Cria uma sala; você inicia.", "Clique para lutar solo.")
                : icon(Material.IRON_SWORD, "Modo: SOLO", "15s de preparação.", "Clique para o modo grupo."));
        for (Fight fight : fights.values()) {
            if (fight.stage == Stage.WAITING && menu.rooms.size() < GROUP_SLOTS) {
                menu.inventory.setItem(FIRST_GROUP_SLOT + menu.rooms.size(), icon(Material.PLAYER_HEAD,
                        "Entrar no grupo de " + leaderName(fight), fight.spec.getString("name"),
                        "Mapa: " + Colosseum.Theme.of(fight.arena).label,
                        "Jogadores: " + fight.players.size() + "/" + perArena()));
                menu.rooms.add(fight);
            }
        }
    }

    private void openMaps(Player player, String id, boolean group) {
        Menu menu = new Menu();
        menu.group = group;
        menu.boss = id;
        draw(menu, player);
        player.openInventory(menu.inventory);
    }

    /** Themes on offer; further islands repeat them. */
    private int maps() {
        return Colosseum.Theme.values().length;
    }

    /** Centers the maps on the middle row, one empty slot between them. */
    private int mapSlot(int index) {
        return MAP_CENTER_SLOT - (maps() - 1) + index * 2;
    }

    /** A free island with this theme; one is added when all the built ones are busy. */
    private int freeArena(int theme) {
        return ArenaRules.pickIsland(islands, fights.keySet(), theme, maps());
    }

    private void drawMaps(Menu menu) {
        for (int index = 0; index < maps(); index++) {
            Colosseum.Theme theme = Colosseum.Theme.of(index + 1);
            menu.inventory.setItem(mapSlot(index), icon(theme.icon, theme.label,
                    "Clique para " + (menu.group ? "criar a sala" : "lutar")));
        }
        menu.inventory.setItem(EXIT_SLOT, icon(Material.ARROW, "Voltar"));
    }

    private static String leaderName(Fight fight) {
        Player leader = Bukkit.getPlayer(fight.leader);
        return leader == null ? "?" : leader.getName();
    }

    private static ItemStack icon(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material == null ? Material.BONE : material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(laglegal.mastery.Menu.text(name, NamedTextColor.GOLD));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(laglegal.mastery.Menu.text(line, NamedTextColor.GRAY));
        }
        meta.lore(lines);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Menu menu)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != menu.inventory) {
            return;
        }
        int slot = event.getSlot();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType().isAir()) {
            return;
        }
        // Opening inventories and teleporting are not allowed inside the click itself.
        plugin.getServer().getScheduler().runTask(plugin, () -> handle(player, menu, slot));
    }

    private void handle(Player player, Menu menu, int slot) {
        if (menu.boss != null) {
            if (slot == EXIT_SLOT) {
                open(player, menu.group);
            } else {
                for (int index = 0; index < maps(); index++) {
                    if (slot == mapSlot(index)) {
                        player.closeInventory();
                        create(player, menu.boss, freeArena(index), menu.group);
                        break;
                    }
                }
            }
            return;
        }
        Fight own = fightOf(player);
        boolean waiting = own != null && own.stage == Stage.WAITING;
        if (slot == EXIT_SLOT) {
            player.closeInventory();
            World hub = Bukkit.getWorld("hub");
            if (hub != null) {
                leave(player);
                player.teleport(hub.getSpawnLocation());
            }
        } else if (waiting && slot == START_SLOT && player.getUniqueId().equals(own.leader)) {
            player.closeInventory();
            start(own);
        } else if (waiting && slot == LEAVE_SLOT) {
            player.closeInventory();
            leave(player);
        } else if (!waiting && slot == MODE_SLOT) {
            open(player, !menu.group);
        } else if (!waiting && slot >= FIRST_GROUP_SLOT && slot < FIRST_GROUP_SLOT + menu.rooms.size()) {
            join(player, menu.rooms.get(slot - FIRST_GROUP_SLOT));
            open(player, true);
        } else if (!waiting && slot >= FIRST_SLOT && slot < FIRST_SLOT + menu.ids.size()) {
            openMaps(player, menu.ids.get(slot - FIRST_SLOT), menu.group);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Menu) {
            event.setCancelled(true);
        }
    }

    private static void fail(Player player, String message) {
        player.sendMessage(Component.text(message, NamedTextColor.RED));
    }

    private Fight fightOf(Player player) {
        return fights.values().stream().filter(fight -> fight.players.contains(player.getUniqueId()))
                .findFirst().orElse(null);
    }

    /** Takes the player out; a room without its leader is closed. */
    private void leave(Player player) {
        Fight fight = fightOf(player);
        if (fight == null) {
            return;
        }
        fight.players.remove(player.getUniqueId());
        if (fight.bar != null) {
            fight.bar.removePlayer(player);
        }
        if (fight.stage == Stage.WAITING && player.getUniqueId().equals(fight.leader)) {
            fight.online().forEach(member -> fail(member, "O líder desfez a sala."));
            fights.remove(fight.arena);
        }
        refresh();
    }

    private boolean allowed(Player player) {
        int level = level(player);
        int used = usedToday(player);
        if (level < minLevel()) {
            fail(player, "Só a partir do nível " + minLevel() + ". O seu é " + level + ".");
        } else if (perDay() > 0 && used >= perDay()) {
            fail(player, "Você já invocou " + used + " bosses hoje.");
        } else {
            return true;
        }
        return false;
    }

    /** Solo goes to the island at once; a group first gathers in a room in the hall. */
    private void create(Player player, String id, int arena, boolean group) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("arena.bosses." + id);
        if (section == null || !inLobby(player.getWorld()) || Bukkit.getWorld(fightName()) == null
                || fightOf(player) != null) {
            fail(player, "Esse boss não pode ser invocado agora.");
            return;
        }
        if (fights.containsKey(arena)) {
            fail(player, "Essa ilha está ocupada.");
            return;
        }
        if (level(player) < minLevel() || (perDay() > 0 && usedToday(player) >= perDay())) {
            allowed(player);
            return;
        }
        Fight fight = new Fight(arena, group, player.getUniqueId(), section);
        fight.players.add(player.getUniqueId());
        fights.put(arena, fight);
        refresh();
        if (group) {
            Bukkit.getWorld(lobbyName()).getPlayers().forEach(other -> other.sendMessage(Component.text(
                    player.getName() + " abriu um grupo contra " + section.getString("name")
                            + ". Fale com o Juiz da Treta para entrar.", NamedTextColor.GOLD)));
            open(player, true);
        } else {
            start(fight);
        }
    }

    private void join(Player player, Fight room) {
        if (fights.get(room.arena) != room || room.stage != Stage.WAITING || fightOf(player) != null) {
            fail(player, "Essa sala não está mais disponível.");
        } else if (level(player) < minLevel()) {
            fail(player, "Só a partir do nível " + minLevel() + ". O seu é " + level(player) + ".");
        } else if (room.players.size() >= perArena()) {
            fail(player, "Sala cheia.");
        } else {
            room.players.add(player.getUniqueId());
            refresh();
            room.online().forEach(member -> member.sendMessage(Component.text(player.getName()
                    + " entrou na sala (" + room.players.size() + "/" + perArena() + ").", NamedTextColor.GREEN)));
        }
    }

    /** Takes the group to the island and starts the preparation countdown. */
    private void start(Fight fight) {
        Player leader = Bukkit.getPlayer(fight.leader);
        if (leader == null || !allowed(leader)) {
            fights.remove(fight.arena);
            return;
        }
        fight.level = level(leader);
        fight.stage = Stage.COUNTDOWN;
        refresh();
        fight.timer = Math.max(1, plugin.getConfig().getInt(
                fight.group ? "arena.group-countdown" : "arena.solo-countdown", fight.group ? 5 : 15));
        ensureIsland(fight.arena);
        // Anything left over from an earlier fight goes before the players arrive.
        sweep(fight.arena);
        for (Player player : fight.online()) {
            player.closeInventory();
            player.teleport(spot(fight.arena, -16));
        }
    }

    /** End of the countdown: the boss arrives. */
    private void summon(Fight fight) {
        ConfigurationSection section = fight.spec;
        Location location = spot(fight.arena, 0);
        Entity spawned = location.getWorld().spawnEntity(location,
                EntityType.valueOf(section.getString("type", "zombie").toUpperCase(Locale.ROOT)));
        if (!(spawned instanceof Mob mob)) {
            spawned.remove();
            end(fight);
            return;
        }
        Player leader = Bukkit.getPlayer(fight.leader);
        if (leader != null) {
            // Counted when the boss arrives, so dying and trying again still costs a try.
            leader.getPersistentDataContainer().set(dayKey(), PersistentDataType.STRING,
                    LocalDate.now() + "|" + (usedToday(leader) + 1));
        }
        prepare(mob, BOSS_TAG);
        double above = Math.max(0, fight.level - minLevel());
        double health = section.getDouble("health", 300)
                * (1 + above * plugin.getConfig().getDouble("arena.health-per-level", 0.02))
                * (1 + (fight.players.size() - 1)
                        * plugin.getConfig().getDouble("arena.health-per-extra-player", 0.5));
        // The attribute is capped by the server at 1024.
        set(mob, Attribute.MAX_HEALTH, Math.min(1024, health));
        mob.setHealth(mob.getAttribute(Attribute.MAX_HEALTH).getValue());
        set(mob, Attribute.ATTACK_DAMAGE, section.getDouble("damage", 10)
                * (1 + above * plugin.getConfig().getDouble("arena.damage-per-level", 0.01)));
        set(mob, Attribute.SCALE, section.getDouble("scale", 2));
        set(mob, Attribute.KNOCKBACK_RESISTANCE, 0.8);
        set(mob, Attribute.FOLLOW_RANGE, 64);
        mob.customName(Component.text(section.getString("name"), NamedTextColor.DARK_RED));
        mob.setCustomNameVisible(true);
        fight.boss = mob;
        fight.stage = Stage.FIGHTING;
        fight.bar = Bukkit.createBossBar(section.getString("name"), BarColor.RED, BarStyle.SEGMENTED_10);
        // Entrance.
        location.getWorld().strikeLightningEffect(location);
        location.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, location, 200, 2, 2, 2, 0.1);
        location.getWorld().playSound(location, Sound.ENTITY_ENDER_DRAGON_GROWL, 2, 0.8f);
        helpers(fight);
    }

    private int minLevel() {
        return plugin.getConfig().getInt("arena.min-level", 20);
    }

    private int perDay() {
        return plugin.getConfig().getInt("arena.summons-per-day", 2);
    }

    /** The server's own 1-50 level, kept by the mob datapack. */
    private static int level(Player player) {
        Objective objective = Bukkit.getScoreboardManager().getMainScoreboard().getObjective("ll.lv50");
        return objective == null ? 0 : objective.getScoreFor(player).getScore();
    }

    private NamespacedKey dayKey() {
        return new NamespacedKey(plugin, "boss_day");
    }

    private int usedToday(Player player) {
        String stored = player.getPersistentDataContainer().get(dayKey(), PersistentDataType.STRING);
        String prefix = LocalDate.now() + "|";
        return stored != null && stored.startsWith(prefix) ? Integer.parseInt(stored.substring(prefix.length())) : 0;
    }

    private static void prepare(Mob mob, String tag) {
        mob.addScoreboardTag(tag);
        mob.setPersistent(false);
        mob.setRemoveWhenFarAway(false);
        mob.setCanPickupItems(false);
    }

    private static void set(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private void tick() {
        if (!built) {
            build();
        } else {
            clearOldIsland();
        }
        keepPortal();
        for (Fight fight : List.copyOf(fights.values())) {
            tick(fight);
        }
    }

    private void tick(Fight fight) {
        List<Player> players = fight.online().stream()
                .filter(player -> fight.stage == Stage.WAITING ? inLobby(player.getWorld()) : inFight(player.getWorld()))
                .toList();
        if (fight.stage == Stage.WAITING) {
            if (fight.timer-- <= 0 || players.isEmpty()) {
                end(fight);
            }
            return;
        }
        if (fight.stage == Stage.CLOSING) {
            if (fight.timer-- <= 0 || players.isEmpty()) {
                end(fight);
                return;
            }
            showLootTimer(fight, players);
            return;
        }
        if (fight.stage == Stage.COUNTDOWN) {
            if (players.isEmpty()) {
                end(fight);
                return;
            }
            players.forEach(player -> {
                player.showTitle(Title.title(Component.text(String.valueOf(fight.timer), NamedTextColor.GOLD),
                        Component.text("Prepare-se: " + fight.spec.getString("name"), NamedTextColor.GRAY)));
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1, 1);
            });
            if (fight.timer-- <= 0) {
                summon(fight);
            }
            return;
        }
        fight.emptySeconds = players.isEmpty() ? fight.emptySeconds + 1 : 0;
        if (!fight.boss.isValid() || fight.emptySeconds > 10) {
            end(fight);
            return;
        }
        Mob boss = fight.boss;
        fight.bar.removeAll();
        players.forEach(fight.bar::addPlayer);
        watchersOf(fight).forEach(fight.bar::addPlayer);
        double max = boss.getAttribute(Attribute.MAX_HEALTH).getValue();
        double share = boss.getHealth() / max;
        fight.bar.setProgress(Math.max(0, Math.min(1, share)));
        Location center = spot(fight.arena, 0);
        if (boss.getLocation().distanceSquared(center) > LEASH * LEASH) {
            boss.teleport(center);
        }
        Player target = focus(fight, players);
        if (fight.enraged) {
            boss.getWorld().spawnParticle(Particle.FLAME, boss.getLocation().add(0, 1.5, 0), 25, 1, 1, 1, 0.02);
        }
        if (target != null) {
            boss.setTarget(target);
            // A warden follows its anger instead of the target, and digs itself away without any.
            if (boss instanceof Warden warden) {
                players.stream().filter(other -> !other.equals(target)).forEach(other -> warden.clearAnger(other));
                warden.setAnger(target, 150);
            }
            int every = fight.phase == 1 ? 8 : fight.phase == 2 ? 7 : 5;
            fight.sinceAbility++;
            if (fight.sinceAbility == every - 2) {
                warn(fight);
            } else if (fight.sinceAbility >= every) {
                fight.sinceAbility = 0;
                // The other abilities and the area blast unlock from the second phase.
                List<String> abilities = fight.spec.getStringList("abilities");
                if (fight.phase > 1 && ++fight.casts % (fight.phase == 2 ? 3 : 2) == 0) {
                    Elites.blast(plugin, boss, 8, fight.spec.getDouble("damage", 10));
                } else if (!abilities.isEmpty()) {
                    int usable = fight.phase > 1 ? abilities.size() : 1;
                    ability(fight, target, abilities.get(fight.nextAbility++ % usable));
                }
            }
        }
        if (fight.phase == 1 && share < 0.66) {
            nextPhase(fight);
            helpers(fight);
        } else if (fight.phase == 2 && share < 0.33) {
            nextPhase(fight);
            enrage(fight);
            helpers(fight);
        }
    }

    /** A random living fighter, changed every few seconds so the boss does not stick to whoever hit first. */
    private static Player focus(Fight fight, List<Player> players) {
        List<Player> alive = new ArrayList<>(players.stream()
                .filter(player -> !player.isDead() && (player.getGameMode() == GameMode.SURVIVAL
                        || player.getGameMode() == GameMode.ADVENTURE))
                .toList());
        Player current = alive.stream().filter(player -> player.getUniqueId().equals(fight.focus))
                .findFirst().orElse(null);
        if (current != null && --fight.focusSeconds > 0) {
            return current;
        }
        if (alive.size() > 1) {
            alive.remove(current);
        }
        if (alive.isEmpty()) {
            fight.focus = null;
            return null;
        }
        Player next = alive.get(ThreadLocalRandom.current().nextInt(alive.size()));
        fight.focus = next.getUniqueId();
        fight.focusSeconds = ThreadLocalRandom.current().nextInt(4, 9);
        return next;
    }

    /** The mob's own retaliation is redirected to the chosen player. */
    @EventHandler(ignoreCancelled = true)
    public void onBossTarget(EntityTargetLivingEntityEvent event) {
        if (!(event.getTarget() instanceof Player) || !event.getEntity().getScoreboardTags().contains(BOSS_TAG)) {
            return;
        }
        fights.values().stream()
                .filter(fight -> fight.boss != null && fight.boss.equals(event.getEntity()) && fight.focus != null)
                .findFirst()
                .map(fight -> Bukkit.getPlayer(fight.focus))
                .filter(focus -> focus.getWorld().equals(event.getEntity().getWorld()))
                .ifPresent(focus -> event.setTarget(focus));
    }

    private void warn(Fight fight) {
        Location at = fight.boss.getLocation();
        at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 0.2, 0), 120, 5, 0.1, 5,
                new Particle.DustOptions(Color.RED, 2));
        at.getWorld().playSound(at, Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.6f);
        fight.online().forEach(player -> player.sendActionBar(Component.text(
                fight.spec.getString("name") + " prepara um ataque!", NamedTextColor.GOLD)));
    }

    /** Announces the phase, throws back whoever is close and shields the boss for two seconds. */
    private void nextPhase(Fight fight) {
        fight.phase++;
        Mob boss = fight.boss;
        Location at = boss.getLocation();
        boss.setInvulnerable(true);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> boss.setInvulnerable(false), 40);
        boss.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, at, 150, 2, 1, 2, 0.2);
        boss.getWorld().playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 2, 1.2f);
        fight.online().forEach(player -> {
            player.showTitle(Title.title(Component.text("Fase " + fight.phase, NamedTextColor.RED),
                    Component.text(fight.spec.getString("name"), NamedTextColor.GRAY)));
            Vector away = player.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (away.lengthSquared() > 0.01 && away.lengthSquared() < 64) {
                player.setVelocity(away.normalize().multiply(1.4).setY(0.5));
            }
        });
    }

    private void enrage(Fight fight) {
        fight.enraged = true;
        fight.boss.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 1));
        fight.boss.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, 0));
        fight.boss.setGlowing(true);
        fight.bar.setColor(BarColor.PURPLE);
        fight.boss.getWorld().playSound(fight.boss.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.5f, 1.2f);
        fight.online().forEach(player -> player.showTitle(Title.title(Component.empty(),
                Component.text(fight.spec.getString("name") + " está enfurecido!", NamedTextColor.RED))));
    }

    private void ability(Fight fight, Player target, String name) {
        Mob boss = fight.boss;
        Location at = boss.getLocation();
        World world = boss.getWorld();
        double damage = fight.spec.getDouble("damage", 10) / 2;
        List<Player> near = fight.online().stream()
                .filter(player -> player.getLocation().distanceSquared(at) <= 12 * 12)
                .toList();
        switch (name) {
            case "slam" -> {
                world.spawnParticle(Particle.EXPLOSION, at, 8, 4, 0.5, 4);
                world.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1, 0.8f);
                for (Player player : near) {
                    player.damage(damage, boss);
                    player.setVelocity(player.getLocation().toVector().subtract(at.toVector())
                            .setY(0).normalize().multiply(1.2).setY(0.7));
                }
            }
            case "volley" -> {
                for (int i = -2; i <= 2; i++) {
                    Vector aim = target.getEyeLocation().toVector().subtract(boss.getEyeLocation().toVector())
                            .normalize().rotateAroundY(i * 0.15).multiply(1.8);
                    Arrow arrow = boss.launchProjectile(Arrow.class, aim);
                    arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                }
            }
            case "web" -> {
                for (Player player : near) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 2));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 80, 0));
                }
            }
            case "fire" -> {
                world.spawnParticle(Particle.FLAME, at, 60, 4, 1, 4, 0.05);
                near.forEach(player -> {
                    player.setFireTicks(80);
                    player.damage(damage, boss);
                });
            }
            case "lightning" -> {
                Location strike = target.getLocation();
                world.spawnParticle(Particle.ELECTRIC_SPARK, strike, 40, 0.5, 1, 0.5);
                // A second to step aside before it lands.
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    world.strikeLightningEffect(strike);
                    fight.online().stream()
                            .filter(player -> player.getLocation().distanceSquared(strike) <= 4)
                            .forEach(player -> player.damage(damage * 1.5));
                }, 20);
            }
            case "leap" -> boss.setVelocity(target.getLocation().toVector().subtract(at.toVector())
                    .multiply(0.15).setY(0.6));
            case "darkness" -> near.forEach(player -> {
                player.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0));
                player.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0));
            });
            case "meteor" -> {
                for (Player player : fight.online()) {
                    Location mark = player.getLocation();
                    world.spawnParticle(Particle.FLAME, mark, 60, 1.5, 0.1, 1.5, 0);
                    plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                        world.spawnParticle(Particle.EXPLOSION, mark, 6, 1, 0.5, 1);
                        world.playSound(mark, Sound.ENTITY_GENERIC_EXPLODE, 1, 1);
                        fight.online().stream()
                                .filter(hit -> hit.getLocation().distanceSquared(mark) <= 9)
                                .forEach(hit -> hit.damage(damage * 1.5));
                    }, 30);
                }
            }
            case "pull" -> near.forEach(player -> {
                world.spawnParticle(Particle.REVERSE_PORTAL, player.getLocation(), 40, 0.5, 1, 0.5, 0.05);
                player.setVelocity(at.toVector().subtract(player.getLocation().toVector())
                        .multiply(0.18).setY(0.4));
            });
            case "levitate" -> near.forEach(player ->
                    player.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 40, 1)));
            default -> {
            }
        }
    }

    /** The wave of the current phase, placed around the boss. */
    private void helpers(Fight fight) {
        String type = fight.spec.getString("minions.type");
        if (type == null) {
            return;
        }
        Mob boss = fight.boss;
        fight.helpers.removeIf(helper -> !helper.isValid());
        int size = ArenaRules.wave(fight.phase, fight.spec.getInt("minions.count", 4), fight.players.size(),
                fight.helpers.size());
        for (int i = 0; i < size; i++) {
            Location near = boss.getLocation().add(ThreadLocalRandom.current().nextDouble(-4, 4), 0,
                    ThreadLocalRandom.current().nextDouble(-4, 4));
            boss.getWorld().spawnParticle(Particle.LARGE_SMOKE, near, 30, 0.5, 1, 0.5, 0.02);
            Entity spawned = boss.getWorld().spawnEntity(near, EntityType.valueOf(type.toUpperCase(Locale.ROOT)));
            if (spawned instanceof Mob mob) {
                prepare(mob, MINION_TAG);
                fight.helpers.add(mob);
            }
        }
    }

    private void showLootTimer(Fight fight, List<Player> players) {
        fight.bar.setTitle("Vitória! Voltando em " + fight.timer + "s");
        fight.bar.setColor(BarColor.GREEN);
        fight.bar.setProgress(Math.max(0, Math.min(1, fight.timer / (double) LOOT_TIME)));
        fight.bar.removeAll();
        watchersOf(fight).forEach(fight.bar::addPlayer);
        players.forEach(player -> {
            fight.bar.addPlayer(player);
            if (fight.timer <= 5) {
                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1, 1.5f);
            }
        });
    }

    /** Removes the boss, its bar and minions, and sends whoever is on the island back to the hall. */
    private void end(Fight fight) {
        fights.remove(fight.arena);
        refresh();
        if (fight.bar != null) {
            fight.bar.removeAll();
        }
        if (fight.boss != null && fight.boss.isValid()) {
            fight.boss.remove();
        }
        watchersOf(fight).forEach(watcher -> {
            watcher.teleport(hall());
            revive(watcher);
        });
        fight.watchers.clear();
        if (fight.stage != Stage.WAITING) {
            sweep(fight.arena);
            fight.online().stream()
                    .filter(player -> inFight(player.getWorld()))
                    .forEach(player -> player.teleport(hall()));
        }
    }

    private void sweep(int arena) {
        Location center = spot(arena, 0);
        if (center == null) {
            return;
        }
        center.getWorld().getNearbyEntities(center, 40, 40, 40).stream()
                .filter(entity -> entity instanceof Mob
                        && entity.getScoreboardTags().stream().noneMatch(tag -> tag.startsWith("ll.npc_")))
                .forEach(entity -> entity.remove());
    }

    void shutdown() {
        if (portal != null) {
            portal.remove();
        }
        for (Fight fight : List.copyOf(fights.values())) {
            // No teleports while the server is stopping.
            if (plugin.getServer().isStopping()) {
                if (fight.boss != null) {
                    fight.boss.remove();
                }
                if (fight.bar != null) {
                    fight.bar.removeAll();
                }
            } else {
                end(fight);
            }
        }
        fights.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        boolean isBoss = dead.getScoreboardTags().contains(BOSS_TAG);
        if (!isBoss && !dead.getScoreboardTags().contains(MINION_TAG)) {
            return;
        }
        // Only the configured loot: no vanilla drops to farm.
        event.getDrops().clear();
        event.setDroppedExp(0);
        Fight fight = fights.values().stream()
                .filter(candidate -> candidate.boss != null && candidate.boss.getUniqueId().equals(dead.getUniqueId()))
                .findFirst().orElse(null);
        if (!isBoss || fight == null) {
            return;
        }
        Player killer = dead.getKiller();
        if (killer != null) {
            event.setDroppedExp(fight.spec.getInt("xp", 200));
            Bukkit.broadcast(Component.text(killer.getName() + " derrotou " + fight.spec.getString("name") + "!",
                    NamedTextColor.GOLD));
        }
        sweep(fight.arena);
        // Each participant, fallen ones included, gets their own roll.
        fight.online().forEach(player -> reward(player, fight.spec));
        watchersOf(fight).forEach(player -> reward(player, fight.spec));
        fight.stage = Stage.CLOSING;
        fight.timer = LOOT_TIME;
        showLootTimer(fight, fight.online());
        dead.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, dead.getLocation(), 200, 2, 2, 2, 0.4);
        fight.online().forEach(player -> {
            player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
            player.sendMessage(Component.text("Vitória! Sua bolsinha está no inventário. Você volta em " + LOOT_TIME + "s.",
                    NamedTextColor.GOLD));
        });
    }

    @EventHandler
    public void onChangeWorld(PlayerChangedWorldEvent event) {
        // Going from the lobby to an island is part of the fight; anything else leaves it.
        if (inFight(event.getFrom())) {
            leave(event.getPlayer());
            stopWatching(event.getPlayer());
        } else if (inLobby(event.getFrom()) && !inArena(event.getPlayer().getWorld())) {
            leave(event.getPlayer());
        }
    }

    private NamespacedKey spectatorKey() {
        return new NamespacedKey(plugin, "arena_spectator");
    }

    private Fight watched(Player player) {
        return fights.values().stream().filter(fight -> fight.watchers.contains(player.getUniqueId()))
                .findFirst().orElse(null);
    }

    private List<Player> watchersOf(Fight fight) {
        List<Player> online = new ArrayList<>();
        for (UUID id : fight.watchers) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                online.add(player);
            }
        }
        return online;
    }

    private Location lookout(Fight fight) {
        return spot(fight.arena, 0).add(0, 8, 0);
    }

    /** The former game mode is kept on the player, so a quit or a restart does not leave a spectator behind. */
    private void watch(Player player, Fight fight) {
        player.getPersistentDataContainer().set(spectatorKey(), PersistentDataType.STRING,
                player.getGameMode().name());
        fight.watchers.add(player.getUniqueId());
        player.setGameMode(GameMode.SPECTATOR);
        player.showTitle(Title.title(Component.text("Você caiu", NamedTextColor.RED),
                Component.text("Assistindo até a luta acabar", NamedTextColor.GRAY)));
    }

    private void revive(Player player) {
        String mode = player.getPersistentDataContainer().get(spectatorKey(), PersistentDataType.STRING);
        if (mode != null) {
            player.getPersistentDataContainer().remove(spectatorKey());
            player.setSpectatorTarget(null);
            player.setGameMode(GameMode.valueOf(mode));
        }
    }

    private void stopWatching(Player player) {
        fights.values().forEach(fight -> {
            if (fight.watchers.remove(player.getUniqueId()) && fight.bar != null) {
                fight.bar.removePlayer(player);
            }
        });
        if (player.getPersistentDataContainer().has(spectatorKey(), PersistentDataType.STRING)) {
            if (player.getGameMode() == GameMode.SPECTATOR) {
                player.setSpectatorTarget(null);
            }
            revive(player);
        }
    }

    private boolean outside(Fight fight, Location to) {
        Location center = spot(fight.arena, 0);
        if (to.getWorld() != center.getWorld()) {
            return true;
        }
        double dx = to.getX() - center.getX();
        double dz = to.getZ() - center.getZ();
        return dx * dx + dz * dz > 30 * 30 || to.getY() < floorY() - 2 || to.getY() > floorY() + 30;
    }

    /** The spectator menu cannot be used to leave the island. */
    @EventHandler(ignoreCancelled = true)
    public void onSpectate(PlayerTeleportEvent event) {
        Fight fight = watched(event.getPlayer());
        if (fight != null && event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE
                && outside(fight, event.getTo())) {
            event.setCancelled(true);
        }
    }

    /** The player behind a hit: direct, or through an arrow, trident, potion or cloud. */
    private static Player attacker(Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) {
            return player;
        }
        if (damager instanceof AreaEffectCloud cloud && cloud.getSource() instanceof Player player) {
            return player;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onPlayerHit(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && inArena(victim.getWorld())) {
            Player by = attacker(event.getDamager());
            if (by != null && !by.equals(victim)) {
                event.setCancelled(true);
            }
        }
    }

    /** Harmful splash potions only reach whoever threw them. */
    @EventHandler
    public void onSplash(PotionSplashEvent event) {
        if (!inArena(event.getEntity().getWorld())
                || !(event.getEntity().getShooter() instanceof Player thrower)
                || event.getPotion().getEffects().stream()
                        .noneMatch(effect -> effect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL)) {
            return;
        }
        event.getAffectedEntities().stream()
                .filter(entity -> entity instanceof Player && !entity.equals(thrower))
                .forEach(entity -> event.setIntensity(entity, 0));
    }

    @EventHandler
    public void onCloud(AreaEffectCloudApplyEvent event) {
        AreaEffectCloud cloud = event.getEntity();
        if (inArena(cloud.getWorld()) && cloud.getSource() instanceof Player thrower) {
            event.getAffectedEntities().removeIf(entity -> entity instanceof Player && !entity.equals(thrower)
                    && harmful(cloud));
        }
    }

    private static boolean harmful(AreaEffectCloud cloud) {
        List<PotionEffect> effects = new ArrayList<>(cloud.getCustomEffects());
        if (cloud.getBasePotionType() != null) {
            effects.addAll(cloud.getBasePotionType().getPotionEffects());
        }
        return effects.stream()
                .anyMatch(effect -> effect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL);
    }

    /** A fishing rod does not drag another player around. */
    @EventHandler
    public void onHook(PlayerFishEvent event) {
        if (event.getCaught() instanceof Player && inArena(event.getPlayer().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Fight fight = fightOf(event.getPlayer());
        if (fight == null) {
            return;
        }
        leave(event.getPlayer());
        // Nobody left on the island: it is freed at once.
        if (fight.stage != Stage.WAITING && fight.stage != Stage.CLOSING && fight.players.isEmpty()) {
            end(fight);
        }
    }

    /** Keeps spectators on their island and puts whoever falls off back on it. */
    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!inArena(player.getWorld())) {
            return;
        }
        if (player.getGameMode() == GameMode.SPECTATOR) {
            Fight watched = watched(player);
            if (watched != null && outside(watched, event.getTo())) {
                event.setTo(lookout(watched));
            }
            return;
        }
        if (event.getTo().getY() > floorY() - 30) {
            return;
        }
        Fight fight = fightOf(player);
        player.setFallDistance(0);
        player.teleport(fight == null || fight.stage == Stage.WAITING ? hall() : spot(fight.arena, -16));
    }

    /** A fallen player is out of the fight: watches while others fight, else returns to the hall. */
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!inArena(player.getWorld())) {
            return;
        }
        Fight fight = fightOf(player);
        leave(player);
        died.add(player.getUniqueId());
        if (fight == null || fight.stage == Stage.WAITING) {
            return;
        }
        if (!fight.players.isEmpty()) {
            fallen.put(player.getUniqueId(), fight);
        } else if (fight.stage != Stage.CLOSING) {
            // Nobody left fighting: the boss goes at once, so the next group finds a clean island.
            end(fight);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Fight fight = fallen.remove(player.getUniqueId());
        if (!died.remove(player.getUniqueId()) || hall() == null) {
            return;
        }
        if (fight == null || fights.get(fight.arena) != fight) {
            event.setRespawnLocation(hall());
            return;
        }
        event.setRespawnLocation(lookout(fight));
        // The game mode can only change once the player is alive again.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (fights.get(fight.arena) == fight) {
                watch(player, fight);
            } else {
                player.teleport(hall());
            }
        });
    }

    /** The lobby is safe: nothing but /kill hurts a player there. */
    @EventHandler(ignoreCancelled = true)
    public void onLobbyDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.KILL && event.getEntity() instanceof Player player
                && inLobby(player.getWorld())) {
            event.setCancelled(true);
        }
    }

    /** Whoever logs back in as an arena spectator, or on an island without a fight, goes to the hall. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        boolean spectator = player.getPersistentDataContainer().has(spectatorKey(), PersistentDataType.STRING);
        if (spectator || inFight(player.getWorld()) && fightOf(player) == null) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                stopWatching(player);
                if (inArena(player.getWorld())) {
                    player.teleport(hall());
                }
            });
        }
    }

    /** Puts the player's own loot, in a bundle, straight into the inventory. */
    private void reward(Player player, ConfigurationSection section) {
        List<ItemStack> items = loot(section);
        if (items.isEmpty()) {
            return;
        }
        ItemStack bundle = new ItemStack(Material.BUNDLE);
        BundleMeta meta = (BundleMeta) bundle.getItemMeta();
        meta.displayName(laglegal.mastery.Menu.text("Espólio: " + section.getString("name"), NamedTextColor.GOLD));
        LootBags.mark(meta);
        for (ItemStack item : items) {
            // A stack never holds more than the item allows.
            for (int left = item.getAmount(); left > 0; left -= item.getMaxStackSize()) {
                ItemStack part = item.clone();
                part.setAmount(Math.min(left, item.getMaxStackSize()));
                meta.addItem(part);
            }
        }
        bundle.setItemMeta(meta);
        // A full inventory: the bundle waits in the hall, reserved for its owner.
        player.getInventory().addItem(bundle).values().forEach(rest -> {
            Item dropped = hall().getWorld().dropItem(hall(), rest);
            dropped.setOwner(player.getUniqueId());
            dropped.setUnlimitedLifetime(true);
            fail(player, "Inventário cheio: sua bolsinha está no lobby das ilhas.");
        });
    }

    /** "material min max weight" lines; "ticket" is the fisher's bait ticket. */
    private List<ItemStack> loot(ConfigurationSection section) {
        List<String[]> table = new ArrayList<>();
        int total = 0;
        for (String line : section.getStringList("loot")) {
            String[] part = line.trim().split("\\s+");
            if (part.length == 4) {
                table.add(part);
                total += Integer.parseInt(part[3]);
            }
        }
        List<ItemStack> drops = new ArrayList<>();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int roll = 0; total > 0 && roll < section.getInt("rolls", 3); roll++) {
            int pick = random.nextInt(total);
            for (String[] part : table) {
                pick -= Integer.parseInt(part[3]);
                if (pick >= 0) {
                    continue;
                }
                Material material = Material.matchMaterial(part[0]);
                ItemStack item = part[0].equals("ticket") ? plugin.ticket()
                        : material == null ? null : new ItemStack(material);
                if (item != null) {
                    item.setAmount(random.nextInt(Integer.parseInt(part[1]), Integer.parseInt(part[2]) + 1));
                    drops.add(item);
                }
                break;
            }
        }
        return drops;
    }

    /** Lobby and arena characters cannot be hurt, not even from creative mode. */
    @EventHandler(ignoreCancelled = true)
    public void onNpcDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.KILL
                && event.getEntity().getScoreboardTags().stream().anyMatch(tag -> tag.startsWith("ll.npc_"))) {
            event.setCancelled(true);
        }
    }

    /** Undead bosses do not burn in the arena's permanent noon. */
    @EventHandler(ignoreCancelled = true)
    public void onSunburn(EntityCombustEvent event) {
        if (!(event instanceof EntityCombustByBlockEvent) && !(event instanceof EntityCombustByEntityEvent)
                && inArena(event.getEntity().getWorld())) {
            event.setCancelled(true);
        }
    }

    /** The islands are protected from everyone, creative operators included; admins have WorldEdit. */
    /** Operators in creative mode may still build here. */
    private boolean protect(Player player) {
        return inArena(player.getWorld()) && !(player.isOp() && player.getGameMode() == GameMode.CREATIVE);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        event.setCancelled(protect(event.getPlayer()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        event.setCancelled(protect(event.getPlayer()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent event) {
        event.setCancelled(protect(event.getPlayer()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        event.setCancelled(protect(event.getPlayer()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (inArena(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (inArena(event.getBlock().getWorld())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        if (inArena(event.getEntity().getWorld())) {
            event.blockList().clear();
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGrief(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof Player) && inArena(event.getBlock().getWorld())) {
            event.setCancelled(true);
        }
    }
}
