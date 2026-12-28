package laglegal.mastery;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Keeps the catches that do not fit in the inventory. The player can only take items out. It lives
 * in the player's data, so it is saved together with the inventory and a crash cannot keep one side
 * of a transfer only.
 */
final class FisherStock implements Listener {
    private static final int PAGE = 27;
    private static final int PREVIOUS = 45;
    private static final int UPGRADE = 49;
    private static final int NEXT = 53;

    private static final class Screen implements InventoryHolder {
        private final Inventory inventory =
                Bukkit.createInventory(this, 54, Component.text("Estoque do Pescador"));
        private int page;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MasteryPlugin plugin;
    private final NamespacedKey itemsKey;
    private final NamespacedKey levelKey;

    FisherStock(MasteryPlugin plugin) {
        this.plugin = plugin;
        this.itemsKey = new NamespacedKey(plugin, "stock_items");
        this.levelKey = new NamespacedKey(plugin, "stock_level");
    }

    /** Tickets for level 2, 3 and so on; the list also sets the maximum level. */
    private List<Integer> prices() {
        return plugin.getConfig().getIntegerList("stock.prices");
    }

    private int level(Player player) {
        return Math.max(1, player.getPersistentDataContainer().getOrDefault(levelKey, PersistentDataType.INTEGER, 1));
    }

    private int capacity(Player player) {
        return PAGE * level(player);
    }

    private List<ItemStack> items(Player player) {
        byte[] bytes = player.getPersistentDataContainer().get(itemsKey, PersistentDataType.BYTE_ARRAY);
        return bytes == null ? new ArrayList<>()
                : new ArrayList<>(Arrays.asList(ItemStack.deserializeItemsFromBytes(bytes)));
    }

    private void save(Player player, List<ItemStack> items) {
        if (items.isEmpty()) {
            player.getPersistentDataContainer().remove(itemsKey);
        } else {
            player.getPersistentDataContainer().set(itemsKey, PersistentDataType.BYTE_ARRAY,
                    ItemStack.serializeItemsAsBytes(items));
        }
    }

    boolean hasFreeSlot(Player player) {
        return items(player).size() < capacity(player);
    }

    /** Stores what fits and returns the rest, or null when everything was stored. */
    private ItemStack store(Player player, ItemStack stack) {
        List<ItemStack> items = items(player);
        int left = stack.getAmount();
        for (ItemStack stored : items) {
            if (left > 0 && stored.isSimilar(stack)) {
                int added = Math.max(0, Math.min(left, stored.getMaxStackSize() - stored.getAmount()));
                stored.setAmount(stored.getAmount() + added);
                left -= added;
            }
        }
        while (left > 0 && items.size() < capacity(player)) {
            int size = Math.min(left, stack.getMaxStackSize());
            items.add(stack.asQuantity(size));
            left -= size;
        }
        if (left < stack.getAmount()) {
            save(player, items);
            player.sendActionBar(Component.text("Inventário cheio: guardado no Estoque do Pescador.",
                    NamedTextColor.GOLD));
        }
        return left > 0 ? stack.asQuantity(left) : null;
    }

    /** Inventory first, then the stock; returns what fits in neither, or null. */
    ItemStack give(Player player, ItemStack stack) {
        ItemStack rest = player.getInventory().addItem(stack.clone()).values().stream().findFirst().orElse(null);
        return rest == null ? null : store(player, rest);
    }

    /** One tick later: the caught item is not in the world yet, and nobody has picked it up. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCatch(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && event.getCaught() instanceof Item caught) {
            Player player = event.getPlayer();
            plugin.getServer().getScheduler().runTask(plugin, () -> overflow(player, caught));
        }
    }

    private void overflow(Player player, Item caught) {
        if (!player.isOnline() || !caught.isValid()) {
            return;
        }
        ItemStack stack = caught.getItemStack();
        int room = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.isEmpty()) {
                room += stack.getMaxStackSize();
            } else if (slot.isSimilar(stack)) {
                room += Math.max(0, slot.getMaxStackSize() - slot.getAmount());
            }
        }
        if (room >= stack.getAmount()) {
            return;
        }
        ItemStack rest = store(player, stack.asQuantity(stack.getAmount() - room));
        int keep = room + (rest == null ? 0 : rest.getAmount());
        if (keep == 0) {
            caught.remove();
        } else {
            caught.setItemStack(stack.asQuantity(keep));
        }
    }

    void open(Player player) {
        Screen screen = new Screen();
        render(screen, player);
        player.openInventory(screen.inventory);
    }

    private void render(Screen screen, Player player) {
        screen.inventory.clear();
        List<ItemStack> items = items(player);
        int level = level(player);
        // A lowered maximum or a full last page must never hide stored items.
        int pages = Math.max(level, (items.size() + PAGE - 1) / PAGE);
        screen.page = Math.min(screen.page, pages - 1);
        for (int slot = 0; slot < PAGE; slot++) {
            int index = screen.page * PAGE + slot;
            if (index < items.size()) {
                screen.inventory.setItem(slot, items.get(index));
            }
        }
        screen.inventory.setItem(PREVIOUS, icon(Material.ARROW, "Baú anterior"));
        screen.inventory.setItem(NEXT, icon(Material.ARROW, "Próximo baú"));
        List<Integer> prices = prices();
        screen.inventory.setItem(UPGRADE, icon(Material.CHEST, "Nível " + level + " (baú " + (screen.page + 1)
                        + "/" + pages + ")",
                level > prices.size() ? "Nível máximo"
                        : "Clique: +1 baú por " + prices.get(level - 1) + " Ticket(s) de Isca"));
    }

    private void upgrade(Player player) {
        List<Integer> prices = prices();
        int level = level(player);
        if (level > prices.size()) {
            say(player, "O estoque já está no nível máximo.");
            return;
        }
        int price = Math.max(0, prices.get(level - 1));
        ItemStack[] storage = player.getInventory().getStorageContents();
        int tickets = 0;
        for (ItemStack stack : storage) {
            if (plugin.isTicket(stack)) {
                tickets += stack.getAmount();
            }
        }
        if (tickets < price) {
            say(player, "Faltam Tickets de Isca: você tem " + tickets + " de " + price + ".");
            return;
        }
        int left = price;
        for (ItemStack stack : storage) {
            if (left > 0 && plugin.isTicket(stack)) {
                int taken = Math.min(left, stack.getAmount());
                stack.setAmount(stack.getAmount() - taken);
                left -= taken;
            }
        }
        player.getInventory().setStorageContents(storage);
        player.getPersistentDataContainer().set(levelKey, PersistentDataType.INTEGER, level + 1);
        player.sendMessage(Component.text("Estoque do Pescador no nível " + (level + 1) + ".", NamedTextColor.GREEN));
    }

    private void take(Player player, int index) {
        List<ItemStack> items = items(player);
        if (index >= items.size()) {
            return;
        }
        ItemStack stored = items.get(index);
        ItemStack rest = player.getInventory().addItem(stored.clone()).values().stream().findFirst().orElse(null);
        if (rest == null) {
            items.remove(index);
        } else if (rest.getAmount() == stored.getAmount()) {
            say(player, "Inventário cheio.");
            return;
        } else {
            items.set(index, rest);
        }
        save(player, items);
    }

    /** Every click is cancelled and items are moved by code, so nothing can be put in. */
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Screen screen)
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        ClickType click = event.getClick();
        // A double click also arrives as a single one; acting on both would buy two levels.
        if (click == ClickType.DOUBLE_CLICK || !click.isLeftClick() && !click.isRightClick()
                || event.getClickedInventory() != screen.inventory) {
            return;
        }
        int slot = event.getSlot();
        if (slot < PAGE) {
            take(player, screen.page * PAGE + slot);
        } else if (slot == UPGRADE) {
            upgrade(player);
        } else if (slot == PREVIOUS) {
            screen.page = Math.max(0, screen.page - 1);
        } else if (slot == NEXT) {
            screen.page++;
        }
        render(screen, player);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Screen) {
            event.setCancelled(true);
        }
    }

    /** Without the listeners an open screen would hand out copies. */
    void closeScreens() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Screen) {
                player.closeInventory();
            }
        }
    }

    private static ItemStack icon(Material material, String name, String... lines) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Menu.text(name, NamedTextColor.WHITE));
        meta.lore(Arrays.stream(lines).map(line -> Menu.text(line, NamedTextColor.GRAY)).toList());
        stack.setItemMeta(meta);
        return stack;
    }

    private static void say(Player player, String text) {
        player.sendMessage(Component.text(text, NamedTextColor.RED));
    }
}
