package laglegal.mastery;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * The chest screen. The player's item never leaves their inventory: the input slot only shows
 * a copy, so closing, disconnecting or crashing cannot lose or duplicate it.
 */
final class Menu implements InventoryHolder {
    static final int INPUT = 0;
    /** Two rows under the item; only the weapon master has it. */
    static final int SCRAP = 18;
    static final int LEVELS = 8;
    static final int PREVIOUS = 45;
    static final int NEXT = 53;

    private final MasteryPlugin plugin;
    private final Inventory inventory;
    private static final int FIRST_BAIT = 21;

    private final List<ToolType> pages;
    /** The fisher has a second page to choose the bait. */
    private boolean baitPage;
    private static final int FIRST_BUY = 30;
    private static final int REMOVE_BAIT = 38;
    private static final int BAG = 40;
    private static final int STOCK = 36;
    private ToolType page;
    /** Player inventory slot of the chosen item, or -1. */
    private int source = -1;
    /** Player inventory slot of the chosen scrap stack, or -1. It is charged from there. */
    private int scrapSource = -1;
    /** What the screen is showing, to refuse a purchase on an item that changed since. */
    private ItemStack shown;

    Menu(MasteryPlugin plugin, List<ToolType> pages) {
        this.plugin = plugin;
        this.pages = pages;
        this.page = pages.get(0);
        this.inventory = Bukkit.createInventory(this, 54, Component.text("Maestria"));
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    static int slotOf(int node) {
        return (node / Tree.SIZE + 1) * 9 + node % Tree.SIZE + 2;
    }

    static int nodeAt(int slot) {
        int row = slot / 9 - 1;
        int column = slot % 9 - 2;
        return row >= 0 && row < Tree.SIZE && column >= 0 && column < Tree.SIZE ? row * Tree.SIZE + column : -1;
    }

    /** Selects the item in a player slot; items without a tree are ignored. */
    void select(Player player, int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        if (usesScrap() && item != null && isScrap(item)) {
            scrapSource = slot;
            render(player);
            return;
        }
        ToolType type = item == null || item.getAmount() != 1 ? null : ToolType.of(item.getType());
        if (type == null || !pages.contains(type)) {
            return;
        }
        source = slot;
        page = type;
        render(player);
    }

    void click(Player player, int slot) {
        if (slot == STOCK && pages == ToolType.FISHER) {
            // Opening another inventory inside a click event is not safe.
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.stock().open(player));
            return;
        }
        if (slot == INPUT) {
            source = -1;
        } else if (slot == SCRAP && usesScrap()) {
            scrapSource = -1;
        } else if ((slot == PREVIOUS || slot == NEXT) && pages == ToolType.FISHER) {
            baitPage = !baitPage;
        } else if (baitPage) {
            clickBaitPage(player, slot);
        } else if (slot == PREVIOUS || slot == NEXT) {
            int count = pages.size();
            page = pages.get((pages.indexOf(page) + (slot == NEXT ? 1 : count - 1)) % count);
        } else if (nodeAt(slot) >= 0) {
            buy(player, nodeAt(slot));
        }
        render(player);
    }

    /** The chosen item, only while it is still there and belongs to the open page. */
    private ItemStack target(Player player) {
        if (source < 0) {
            return null;
        }
        ItemStack item = player.getInventory().getItem(source);
        return item != null && item.getAmount() == 1 && ToolType.of(item.getType()) == page ? item : null;
    }

    private void clickBaitPage(Player player, int slot) {
        int index = slot - FIRST_BAIT;
        Bait clicked = index >= 0 && index < Bait.values().length ? Bait.values()[index] : null;
        if (slot == BAG) {
            if (!plugin.bag().hasBag(player) && !plugin.bag().giveBag(player)) {
                player.sendMessage(Component.text("Inventário cheio.", NamedTextColor.RED));
            }
        } else if (slot >= FIRST_BUY && slot < FIRST_BUY + Bait.values().length) {
            buy(player, Bait.values()[slot - FIRST_BUY]);
        } else if (target(player) != null && (clicked != null || slot == REMOVE_BAIT)) {
            load(player, target(player), clicked);
        }
    }

    /** Loads up to 64 on the rod from the bag or inventory; null just empties it. */
    private void load(Player player, ItemStack rod, Bait bait) {
        Bait old = plugin.bait(rod);
        int count = plugin.baitCount(rod);
        // Keep the loaded bait when the player has none of the one clicked.
        if (bait != null && bait != old && plugin.bag().count(player, bait) == 0) {
            player.sendMessage(Component.text("Você não tem " + bait.label + ".", NamedTextColor.RED));
            return;
        }
        if (old != null && old != bait) {
            plugin.bag().give(player, old, count);
        }
        if (old != bait) {
            count = 0;
        }
        if (bait != null) {
            int wanted = MasteryPlugin.MAX_BAIT - count;
            count += plugin.bag().take(player, bait, wanted);
        }
        // Re-read the rod: giving and taking bait rewrites the inventory.
        ItemStack current = player.getInventory().getItem(source);
        plugin.setBait(current, bait, count);
        player.getInventory().setItem(source, current);
    }

    /** Spends one ticket; the baits go straight to the bag. */
    private void buy(Player player, Bait bait) {
        ItemStack[] storage = player.getInventory().getStorageContents();
        for (ItemStack stack : storage) {
            if (plugin.isTicket(stack)) {
                stack.setAmount(stack.getAmount() - 1);
                player.getInventory().setStorageContents(storage);
                plugin.bag().give(player, bait, plugin.perTicket(bait));
                return;
            }
        }
        player.sendMessage(Component.text("Você não tem Ticket de Isca. Ele vem nas bolsinhas.", NamedTextColor.RED));
    }

    private int tickets(Player player) {
        int tickets = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (plugin.isTicket(stack)) {
                tickets += stack.getAmount();
            }
        }
        return tickets;
    }

    private void renderBaits(Player player, ItemStack rod) {
        for (Bait bait : Bait.values()) {
            int old = plugin.storedBait(player, bait);
            if (old > 0) {
                plugin.clearStoredBait(player, bait);
                plugin.bag().give(player, bait, old);
            }
        }
        for (Bait bait : Bait.values()) {
            boolean loaded = rod != null && plugin.bait(rod) == bait;
            ItemStack shownBait = icon(bait.item, bait.label, bait.stat.format(plugin.bonus(bait)),
                    "Você tem " + plugin.bag().count(player, bait),
                    "Bolsinha: " + switch (bait) {
                        case BREAD -> "materiais comuns";
                        case SPIDER_EYE -> "drops de mobs";
                        case GOLDEN_CARROT -> "tesouros raros";
                    },
                    rod == null ? "Coloque a vara"
                            : loaded ? "Na vara: " + plugin.baitCount(rod) + "/64. Clique para completar"
                            : "Clique para colocar na vara");
            if (loaded) {
                ItemMeta meta = shownBait.getItemMeta();
                meta.setEnchantmentGlintOverride(true);
                shownBait.setItemMeta(meta);
            }
            inventory.setItem(FIRST_BAIT + bait.ordinal(), shownBait);
            inventory.setItem(FIRST_BUY + bait.ordinal(), icon(Material.PAPER,
                    "Comprar " + plugin.perTicket(bait) + "x " + bait.label,
                    "Custa 1 Ticket de Isca. Você tem " + tickets(player) + ".", "Vai para a Bolsa do Pescador."));
        }
        if (rod != null && plugin.bait(rod) != null) {
            inventory.setItem(REMOVE_BAIT, icon(Material.BARRIER, "Tirar a isca", "Vai para a Bolsa do Pescador."));
        }
        inventory.setItem(BAG, plugin.bag().hasBag(player)
                ? icon(Material.BUNDLE, "Bolsa do Pescador", "Está no seu inventário.")
                : icon(Material.BUNDLE, "Pegar a Bolsa do Pescador", "Guarda as suas iscas."));
    }

    private boolean usesScrap() {
        return pages == ToolType.WEAPON_MASTER;
    }

    /** Plain scrap only, so a renamed or custom item is never consumed. */
    private static boolean isScrap(ItemStack item) {
        return item.isSimilar(new ItemStack(Material.NETHERITE_SCRAP));
    }

    private ItemStack scrapStack(Player player) {
        if (scrapSource < 0) {
            return null;
        }
        ItemStack stack = player.getInventory().getItem(scrapSource);
        return stack != null && isScrap(stack) ? stack : null;
    }

    private void buy(Player player, int node) {
        ItemStack item = target(player);
        if (item == null || node == Tree.ROOT || !item.equals(shown)) {
            return;
        }
        Set<Integer> owned = plugin.owned(item);
        if (!Tree.canLearn(owned, node, plugin.maxPoints())) {
            return;
        }
        if (!plugin.allowedToday(player, page, item)) {
            player.sendMessage(Component.text("Limite de hoje atingido: " + plugin.itemsPerDay()
                    + " item(ns) de " + page.label + " por dia.", NamedTextColor.RED));
            return;
        }
        int cost = plugin.cost(node);
        if (player.getLevel() < cost) {
            player.sendMessage(Component.text("Faltam níveis de XP: o talento custa " + cost + ".", NamedTextColor.RED));
            return;
        }
        int scrap = plugin.scrapCost(page, node);
        ItemStack stack = scrapStack(player);
        if (scrap > 0 && (stack == null || stack.getAmount() < scrap)) {
            player.sendMessage(Component.text("Coloque pelo menos " + scrap + " netherite scrap no slot.", NamedTextColor.RED));
            return;
        }
        if (scrap > 0) {
            stack.setAmount(stack.getAmount() - scrap);
            player.getInventory().setItem(scrapSource, stack.getAmount() > 0 ? stack : null);
        }
        owned.add(node);
        plugin.recordToday(player, page, item);
        plugin.apply(item, page, owned);
        player.getInventory().setItem(source, item);
        player.giveExpLevels(-cost);
        player.playSound(player.getLocation(), "minecraft:block.anvil.use", 0.6f, 1.2f);
    }

    void render(Player player) {
        inventory.clear();
        ItemStack filler = icon(Material.LIGHT_GRAY_STAINED_GLASS_PANE, " ");
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, filler);
        }

        ItemStack item = target(player);
        shown = item == null ? null : item.clone();
        inventory.setItem(INPUT, item != null ? item.clone()
                : icon(Material.BLUE_STAINED_GLASS_PANE, "Coloque o item aqui",
                        "Clique numa ferramenta do seu inventário."));
        if (usesScrap()) {
            ItemStack stack = scrapStack(player);
            inventory.setItem(SCRAP, stack != null ? stack.clone()
                    : icon(Material.BLUE_STAINED_GLASS_PANE, "Coloque o netherite scrap aqui",
                            "Clique no scrap do seu inventário."));
        }
        inventory.setItem(LEVELS, icon(Material.EXPERIENCE_BOTTLE, "Seus níveis: " + player.getLevel()));
        inventory.setItem(PREVIOUS, icon(Material.ARROW, "Página anterior"));
        inventory.setItem(NEXT, icon(Material.ARROW, "Próxima página"));
        if (pages == ToolType.FISHER) {
            inventory.setItem(STOCK, icon(Material.CHEST, "Estoque do Pescador",
                    "O que a pesca não couber no inventário."));
        }

        if (baitPage) {
            renderBaits(player, item);
            return;
        }
        Set<Integer> owned = item == null ? Set.of() : plugin.owned(item);
        for (int node = 0; node < Tree.SIZE * Tree.SIZE; node++) {
            inventory.setItem(slotOf(node), nodeIcon(player, owned, node, item != null));
        }
    }

    private ItemStack nodeIcon(Player player, Set<Integer> owned, int node, boolean hasItem) {
        if (node == Tree.ROOT) {
            return icon(page.icon, page.label, "Página " + (pages.indexOf(page) + 1) + "/" + pages.size(),
                    "Pontos usados: " + owned.size() + "/" + plugin.maxPoints(),
                    plugin.itemsPerDay() == 0 ? "Sem limite diário"
                            : "Itens hoje: " + plugin.itemsToday(player, page) + "/" + plugin.itemsPerDay());
        }
        boolean corner = Tree.isCorner(node);
        Stat stat = page.stat(node);
        String bonus = stat.format(plugin.value(stat, node));
        if (owned.contains(node)) {
            return icon(corner ? Material.GOLD_BLOCK : Material.YELLOW_STAINED_GLASS_PANE, bonus, "Adquirido");
        }
        if (Tree.canLearn(owned, node, plugin.maxPoints())) {
            return icon(corner ? Material.GILDED_BLACKSTONE : Material.LIME_STAINED_GLASS_PANE, bonus,
                    price(node), hasItem ? "Clique para aprender" : "Coloque um item");
        }
        return icon(corner ? Material.CRYING_OBSIDIAN : Material.RED_STAINED_GLASS_PANE, bonus,
                price(node),
                owned.size() >= plugin.maxPoints() ? "Sem pontos nesta árvore" : "Bloqueado");
    }

    private String price(int node) {
        int scrap = plugin.scrapCost(page, node);
        return "Custo: " + plugin.cost(node) + " níveis" + (scrap > 0 ? " + " + scrap + " netherite scrap" : "");
    }

    private static ItemStack icon(Material material, String name, String... lines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(text(name, NamedTextColor.WHITE));
        List<Component> lore = new ArrayList<>();
        for (String line : lines) {
            lore.add(text(line, NamedTextColor.GRAY));
        }
        meta.lore(lore);
        stack.setItemMeta(meta);
        return stack;
    }

    static Component text(String value, NamedTextColor color) {
        return Component.text(value, color).decoration(TextDecoration.ITALIC, false);
    }
}
