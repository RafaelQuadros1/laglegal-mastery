package laglegal.mastery;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;

/** Hoe talents on harvest and replant, and the shovel's finds. */
final class Crops implements Listener {
    /** Crop block to the item that plants it. */
    static final Map<Material, Material> SEEDS = Map.of(
            Material.WHEAT, Material.WHEAT_SEEDS,
            Material.CARROTS, Material.CARROT,
            Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT_SEEDS,
            Material.NETHER_WART, Material.NETHER_WART);
    private static final List<Material> FINDS = List.of(
            Material.FLINT, Material.CLAY_BALL, Material.BONE, Material.IRON_NUGGET, Material.GOLD_NUGGET);

    private final MasteryPlugin plugin;

    Crops(MasteryPlugin plugin) {
        this.plugin = plugin;
    }

    static boolean isMature(BlockData data) {
        return SEEDS.containsKey(data.getMaterial()) && data instanceof Ageable crop && crop.getAge() == crop.getMaximumAge();
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (event.getPlayer().getGameMode() != GameMode.SURVIVAL || event.getItems().isEmpty()) {
            return;
        }
        ItemStack tool = event.getPlayer().getInventory().getItemInMainHand();
        BlockData data = event.getBlockState().getBlockData();
        if (isMature(data)) {
            if (roll(plugin.total(tool, Stat.HARVEST))) {
                extra(event, data.getMaterial());
            }
            if (roll(plugin.total(tool, Stat.REPLANT))) {
                replant(event, data);
            }
        } else if (org.bukkit.Tag.MINEABLE_SHOVEL.isTagged(data.getMaterial())
                && roll(plugin.total(tool, Stat.FIND))) {
            Block block = event.getBlock();
            Material found = FINDS.get(ThreadLocalRandom.current().nextInt(FINDS.size()));
            block.getWorld().dropItemNaturally(block.getLocation(), new ItemStack(found));
        }
    }

    /** One more of the crop itself: wheat or beetroot rather than their seeds. */
    private static void extra(BlockDropItemEvent event, Material crop) {
        Material produce = switch (crop) {
            case WHEAT -> Material.WHEAT;
            case BEETROOTS -> Material.BEETROOT;
            default -> SEEDS.get(crop);
        };
        for (Item drop : event.getItems()) {
            ItemStack stack = drop.getItemStack();
            if (stack.getType() == produce) {
                stack.setAmount(stack.getAmount() + 1);
                drop.setItemStack(stack);
                return;
            }
        }
    }

    /** Pays one seed from the drops, then plants it again on the next tick. */
    private void replant(BlockDropItemEvent event, BlockData grown) {
        Material seed = SEEDS.get(grown.getMaterial());
        for (Item drop : event.getItems()) {
            ItemStack stack = drop.getItemStack();
            if (stack.getType() != seed) {
                continue;
            }
            if (stack.getAmount() == 1) {
                event.getItems().remove(drop);
            } else {
                stack.setAmount(stack.getAmount() - 1);
                drop.setItemStack(stack);
            }
            Block block = event.getBlock();
            Ageable young = (Ageable) grown.clone();
            young.setAge(0);
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (block.getType().isAir() && block.canPlace(young)) {
                    block.setBlockData(young);
                } else {
                    block.getWorld().dropItemNaturally(block.getLocation(), new ItemStack(seed));
                }
            });
            return;
        }
    }

    private static boolean roll(double chance) {
        return chance > 0 && ThreadLocalRandom.current().nextDouble() < chance;
    }
}
