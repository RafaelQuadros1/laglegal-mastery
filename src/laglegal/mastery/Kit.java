package laglegal.mastery;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Admin command: puts the best gear on a player. Items already carried are upgraded in place, the
 * missing ones are given, each with the altar's highest enchantments and three corner talents.
 */
final class Kit implements CommandExecutor {
    /** Three corners in the ten points: top, right and bottom branches. */
    private static final Set<Integer> TALENTS = Set.of(13, 14, 9, 4, 19, 24, 23, 22, 21, 20);
    /** The sword's right branch is the sweep, so its left one (attack speed) is taken instead. */
    private static final Set<Integer> SWORD_TALENTS = Set.of(7, 2, 3, 4, 1, 0, 5, 10, 15, 20);
    /** Vanilla enchantments the altar does not raise. */
    private static final List<String> EXTRAS = List.of("mending", "flame", "aqua_affinity", "depth_strider",
            "channeling");

    private final MasteryPlugin plugin;

    Kit(MasteryPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Player player = args.length == 1 ? Bukkit.getPlayerExact(args[0]) : null;
        if (player == null) {
            sender.sendMessage("Uso: /kitmaestria <jogador online>");
            return true;
        }
        PlayerInventory inventory = player.getInventory();
        List<ItemStack> leftovers = new ArrayList<>();
        for (ToolType type : ToolType.values()) {
            Material material = material(type);
            int slot = inventory.first(material);
            ItemStack worn = switch (type) {
                case HELMET -> inventory.getHelmet();
                case CHESTPLATE -> inventory.getChestplate();
                case LEGGINGS -> inventory.getLeggings();
                case BOOTS -> inventory.getBoots();
                case SHIELD -> inventory.getItemInOffHand();
                default -> null;
            };
            boolean wearable = ToolType.ARMORER.contains(type);
            boolean wearing = worn != null && worn.getType() == material;
            ItemStack item = wearing ? worn : slot >= 0 ? inventory.getItem(slot) : new ItemStack(material);
            improve(item, type);
            if (wearable) {
                if (!wearing) {
                    if (slot >= 0) {
                        inventory.setItem(slot, null);
                    }
                    if (worn != null && !worn.getType().isAir()) {
                        leftovers.add(worn);
                    }
                }
                switch (type) {
                    case HELMET -> inventory.setHelmet(item);
                    case CHESTPLATE -> inventory.setChestplate(item);
                    case LEGGINGS -> inventory.setLeggings(item);
                    case BOOTS -> inventory.setBoots(item);
                    default -> inventory.setItemInOffHand(item);
                }
            } else if (slot >= 0) {
                inventory.setItem(slot, item);
            } else {
                leftovers.add(item);
            }
        }
        leftovers.forEach(item -> inventory.addItem(item).values()
                .forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest)));
        sender.sendMessage("Kit de maestria entregue a " + player.getName() + ".");
        return true;
    }

    private static Material material(ToolType type) {
        return switch (type) {
            case SWORD, PICKAXE, AXE, SPEAR, HOE, SHOVEL, HELMET, CHESTPLATE, LEGGINGS, BOOTS ->
                    Material.valueOf("NETHERITE_" + type.name());
            case ROD -> Material.FISHING_ROD;
            default -> Material.valueOf(type.name());
        };
    }

    private void improve(ItemStack item, ToolType type) {
        ItemMeta meta = item.getItemMeta();
        ConfigurationSection caps = plugin.getConfig().getConfigurationSection("altar.caps");
        if (caps != null) {
            // Config order decides between enchantments that exclude each other.
            for (String name : caps.getKeys(false)) {
                if (!name.equals("frost_walker")) {
                    enchant(item, meta, name, caps.getInt(name));
                }
            }
        }
        EXTRAS.forEach(name -> enchant(item, meta, name, 0));
        item.setItemMeta(meta);
        plugin.apply(item, type, type == ToolType.SWORD ? SWORD_TALENTS : TALENTS);
    }

    /** Level 0 means the vanilla maximum. */
    private static void enchant(ItemStack item, ItemMeta meta, String name, int level) {
        Enchantment enchantment = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(name));
        if (enchantment == null || !enchantment.canEnchantItem(item) || meta.getEnchants().keySet().stream()
                .anyMatch(other -> !other.equals(enchantment) && other.conflictsWith(enchantment))) {
            return;
        }
        int wanted = level > 0 ? level : enchantment.getMaxLevel();
        meta.addEnchant(enchantment, Math.max(wanted, meta.getEnchantLevel(enchantment)), true);
    }
}
