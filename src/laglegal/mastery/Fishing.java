package laglegal.mastery;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;

/** Sometimes the catch is a bundle holding loot that normal fishing never gives. */
final class Fishing implements Listener {
    /** "material min max weight", read from fishing.loot. */
    private record Loot(Material material, int min, int max, int weight) {
    }

    private static final int ROLLS = 3;

    private final MasteryPlugin plugin;
    private final List<Loot> plain;
    /** Contents of bundles caught with each bait. */
    private final Map<Bait, List<Loot>> baited = new EnumMap<>(Bait.class);

    Fishing(MasteryPlugin plugin) {
        this.plugin = plugin;
        this.plain = read("fishing.loot");
        for (Bait bait : Bait.values()) {
            baited.put(bait, read("fishing.loot_" + bait.name().toLowerCase(Locale.ROOT)));
        }
    }

    private List<Loot> read(String path) {
        List<Loot> table = new ArrayList<>();
        for (String line : plugin.getConfig().getStringList(path)) {
            try {
                String[] part = line.trim().split("\\s+");
                Loot loot = new Loot(Material.matchMaterial(part[0]), Integer.parseInt(part[1]),
                        Integer.parseInt(part[2]), Integer.parseInt(part[3]));
                if (loot.material() == null || loot.min() < 1 || loot.max() < loot.min() || loot.weight() < 1) {
                    throw new IllegalArgumentException();
                }
                table.add(loot);
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Ignoring invalid fishing loot: " + line);
            }
        }
        return table;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        ItemStack rod = rod(player, event.getHand());
        Bait bait = plugin.bait(rod);
        if (event.getState() == PlayerFishEvent.State.FISHING) {
            hurry(event.getHook(), plugin.total(rod, Stat.BITE) + extra(bait, Stat.BITE));
            return;
        }
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !(event.getCaught() instanceof Item caught)) {
            return;
        }
        if (bait != null) {
            // The rod in hand is a live view of the inventory item.
            plugin.setBait(rod, bait, plugin.baitCount(rod) - 1);
        }
        // Doubles the real catch, before it can turn into a bundle: bundles are never doubled.
        if (roll(plugin.total(rod, Stat.DOUBLE_CATCH) + extra(bait, Stat.DOUBLE_CATCH))) {
            ItemStack rest = plugin.stock().give(player, caught.getItemStack());
            if (rest != null) {
                player.getWorld().dropItem(player.getLocation(), rest);
            }
        }
        // Luck of the Sea raises the trident chance; Lure already helps by giving more catches.
        int luck = rod == null ? 0 : rod.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA);
        if (roll(plugin.getConfig().getDouble("fishing.trident-chance")
                * (1 + luck * plugin.getConfig().getDouble("fishing.trident-luck-bonus", 0.25)))) {
            caught.setItemStack(trident());
            player.sendMessage(Component.text("Você fisgou um tridente com maestria!", NamedTextColor.AQUA));
            return;
        }
        List<Loot> table = bait == null || baited.get(bait).isEmpty() ? plain : baited.get(bait);
        if (!table.isEmpty()
                && roll(plugin.getConfig().getDouble("fishing.bundle-chance") + plugin.total(rod, Stat.POUCH) + extra(bait, Stat.POUCH))) {
            caught.setItemStack(bundle(table));
            player.sendMessage(Component.text("Você fisgou uma bolsinha!", NamedTextColor.GOLD));
        }
    }

    private double extra(Bait bait, Stat stat) {
        return bait != null && bait.stat == stat ? plugin.bonus(bait) : 0;
    }

    /** A trident with a few random talents already learned, grown from the root. */
    private ItemStack trident() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int min = Math.max(0, plugin.getConfig().getInt("fishing.trident-talents-min", 2));
        int max = Math.max(min, plugin.getConfig().getInt("fishing.trident-talents-max", 4));
        int talents = Math.min(random.nextInt(min, max + 1), plugin.maxPoints());
        Set<Integer> owned = new TreeSet<>();
        while (owned.size() < talents) {
            List<Integer> open = IntStream.range(0, Tree.SIZE * Tree.SIZE)
                    .filter(node -> Tree.isAvailable(owned, node))
                    .boxed()
                    .toList();
            if (open.isEmpty()) {
                break;
            }
            owned.add(open.get(random.nextInt(open.size())));
        }
        ItemStack trident = new ItemStack(Material.TRIDENT);
        plugin.apply(trident, ToolType.TRIDENT, owned);
        return trident;
    }

    private static boolean roll(double chance) {
        return chance > 0 && ThreadLocalRandom.current().nextDouble() < chance;
    }

    private static ItemStack rod(Player player, EquipmentSlot hand) {
        if (hand != null) {
            return player.getInventory().getItem(hand);
        }
        ItemStack main = player.getInventory().getItemInMainHand();
        return main.getType() == Material.FISHING_ROD ? main : player.getInventory().getItemInOffHand();
    }

    /** Shortens the wait for a bite; the minimum is lowered first so it never passes the maximum. */
    private static void hurry(FishHook hook, double reduction) {
        if (reduction <= 0) {
            return;
        }
        double factor = Math.max(0.2, 1 - reduction);
        int min = (int) Math.round(hook.getMinWaitTime() * factor);
        int max = Math.max(min, (int) Math.round(hook.getMaxWaitTime() * factor));
        hook.setMinWaitTime(min);
        hook.setMaxWaitTime(max);
    }

    private ItemStack bundle(List<Loot> table) {
        ItemStack bundle = new ItemStack(Material.BUNDLE);
        BundleMeta meta = (BundleMeta) bundle.getItemMeta();
        meta.displayName(Menu.text(LootBags.FISHING_NAME, NamedTextColor.GOLD));
        LootBags.mark(meta);
        int total = table.stream().mapToInt(Loot::weight).sum();
        List<Loot> picked = new ArrayList<>();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int roll = 0; roll < ROLLS; roll++) {
            int ticket = random.nextInt(total);
            for (Loot loot : table) {
                ticket -= loot.weight();
                if (ticket < 0) {
                    // Each entry appears once, so the contents stay within a bundle's capacity.
                    if (!picked.contains(loot)) {
                        picked.add(loot);
                        meta.addItem(new ItemStack(loot.material(), random.nextInt(loot.min(), loot.max() + 1)));
                    }
                    break;
                }
            }
        }
        ItemStack ticket = plugin.ticket();
        ticket.setAmount(Math.max(0, Math.min(16, plugin.getConfig().getInt("fishing.tickets-per-bundle", 1))));
        if (!ticket.isEmpty()) {
            meta.addItem(ticket);
        }
        bundle.setItemMeta(meta);
        return bundle;
    }
}
