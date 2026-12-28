package laglegal.mastery;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.persistence.PersistentDataType;

/** Loot bundles (boss and fishing) vanish once emptied. The fisher's bait bag is not one of them. */
final class LootBags {
    static final String FISHING_NAME = "Bolsinha do Pescador";
    private static NamespacedKey key;

    private LootBags() {
    }

    static void start(MasteryPlugin plugin) {
        key = new NamespacedKey(plugin, "loot_bag");
        plugin.getServer().getScheduler().runTaskTimer(plugin,
                () -> Bukkit.getOnlinePlayers().forEach(player -> sweep(player)), 10, 10);
    }

    static void mark(BundleMeta meta) {
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
    }

    private static void sweep(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (spent(inventory.getItem(slot))) {
                inventory.setItem(slot, null);
            }
        }
        if (spent(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
        }
    }

    private static boolean spent(ItemStack item) {
        if (item == null || !(item.getItemMeta() instanceof BundleMeta meta) || meta.hasItems()) {
            return false;
        }
        // Pouches fished before the mark existed are recognised by their name.
        return meta.getPersistentDataContainer().has(key, PersistentDataType.BYTE)
                || Menu.text(FISHING_NAME, NamedTextColor.GOLD).equals(meta.displayName());
    }
}
