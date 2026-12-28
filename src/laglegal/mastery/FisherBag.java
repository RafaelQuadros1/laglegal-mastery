package laglegal.mastery;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** The fisher's bag is a real bundle holding the bait items bought from the fisher. */
final class FisherBag implements Listener {
    private static final int CAPACITY = 64;

    private final NamespacedKey bagKey;
    private final NamespacedKey baitKey;

    FisherBag(MasteryPlugin plugin) {
        this.bagKey = new NamespacedKey(plugin, "fisher_bag");
        this.baitKey = new NamespacedKey(plugin, "bait_item");
    }

    ItemStack bait(Bait bait, int amount) {
        ItemStack item = new ItemStack(bait.item, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Menu.text("Isca: " + bait.label, NamedTextColor.AQUA));
        meta.getPersistentDataContainer().set(baitKey, PersistentDataType.STRING, bait.name());
        item.setItemMeta(meta);
        return item;
    }

    boolean isBait(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(baitKey);
    }

    boolean isBag(ItemStack item) {
        ItemMeta meta = item == null || item.getType() != Material.BUNDLE ? null : item.getItemMeta();
        return meta != null && meta.getPersistentDataContainer().has(bagKey);
    }

    boolean hasBag(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isBag(item)) {
                return true;
            }
        }
        return false;
    }

    /** Puts an empty bag in the inventory; false when there is no free slot. */
    boolean giveBag(Player player) {
        ItemStack bag = new ItemStack(Material.BUNDLE);
        ItemMeta meta = bag.getItemMeta();
        meta.displayName(Menu.text("Bolsa do Pescador", NamedTextColor.GOLD));
        meta.getPersistentDataContainer().set(bagKey, PersistentDataType.BOOLEAN, true);
        bag.setItemMeta(meta);
        return player.getInventory().addItem(bag).isEmpty();
    }

    /** Baits in the bags and loose in the inventory. */
    int count(Player player, Bait bait) {
        ItemStack wanted = bait(bait, 1);
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) {
                continue;
            }
            if (item.isSimilar(wanted)) {
                count += item.getAmount();
            } else if (isBag(item)) {
                for (ItemStack inside : ((BundleMeta) item.getItemMeta()).getItems()) {
                    if (inside.isSimilar(wanted)) {
                        count += inside.getAmount();
                    }
                }
            }
        }
        return count;
    }

    /** Removes up to the amount, emptying the bags first; returns how many were taken. */
    int take(Player player, Bait bait, int amount) {
        ItemStack wanted = bait(bait, 1);
        ItemStack[] contents = player.getInventory().getContents();
        int left = amount;
        for (ItemStack item : contents) {
            if (isBag(item)) {
                BundleMeta meta = (BundleMeta) item.getItemMeta();
                List<ItemStack> kept = new ArrayList<>();
                for (ItemStack inside : meta.getItems()) {
                    if (inside.isSimilar(wanted)) {
                        int taken = Math.min(left, inside.getAmount());
                        left -= taken;
                        if (taken == inside.getAmount()) {
                            continue;
                        }
                        inside.setAmount(inside.getAmount() - taken);
                    }
                    kept.add(inside);
                }
                meta.setItems(kept);
                item.setItemMeta(meta);
            }
        }
        for (ItemStack item : contents) {
            if (left > 0 && item != null && item.isSimilar(wanted)) {
                int taken = Math.min(left, item.getAmount());
                left -= taken;
                item.setAmount(item.getAmount() - taken);
            }
        }
        player.getInventory().setContents(contents);
        return amount - left;
    }

    /** Stores baits in the bag; what does not fit goes to the inventory or drops at the player's feet. */
    void give(Player player, Bait bait, int amount) {
        if (amount <= 0) {
            return;
        }
        if (!hasBag(player)) {
            giveBag(player);
        }
        ItemStack[] contents = player.getInventory().getContents();
        int left = amount;
        for (ItemStack item : contents) {
            if (left > 0 && isBag(item)) {
                left -= fill(item, bait, left);
            }
        }
        player.getInventory().setContents(contents);
        while (left > 0) {
            int size = Math.min(left, bait.item.getMaxStackSize());
            for (ItemStack rest : player.getInventory().addItem(bait(bait, size)).values()) {
                player.getWorld().dropItem(player.getLocation(), rest);
            }
            left -= size;
        }
    }

    private int fill(ItemStack bag, Bait bait, int amount) {
        BundleMeta meta = (BundleMeta) bag.getItemMeta();
        List<ItemStack> items = new ArrayList<>(meta.getItems());
        int used = items.stream().mapToInt(item -> item.getAmount() * CAPACITY / item.getMaxStackSize()).sum();
        int fits = Math.min(amount, (CAPACITY - used) * bait.item.getMaxStackSize() / CAPACITY);
        if (fits <= 0) {
            return 0;
        }
        ItemStack added = bait(bait, fits);
        for (ItemStack item : items) {
            if (item.isSimilar(added)) {
                added.setAmount(fits + item.getAmount());
                items.remove(item);
                break;
            }
        }
        items.add(0, added);
        meta.setItems(items);
        bag.setItemMeta(meta);
        return fits;
    }

    /** Bait is not food. */
    @EventHandler(ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        if (isBait(event.getItem())) {
            event.setCancelled(true);
        }
    }
}
