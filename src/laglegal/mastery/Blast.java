package laglegal.mastery;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Block talents. Pickaxe: chance to break the 3x3x3 around the mined block, or to get one more ore.
 * Axe: chance to fell the connected trunk. Hoe and shovel: chance to harvest or dig the 3x3 layer.
 * Broken blocks have their drops collected.
 * Blocks are broken as the player, so protections, Fortune and tool wear still apply.
 * There is no real explosion: nothing gets damaged.
 */
final class Blast implements Listener {
    private final MasteryPlugin plugin;
    /** Blocks whose drops go straight to the miner's inventory. */
    private final Set<Block> collecting = new HashSet<>();
    private boolean blasting;
    private static final int MAX_LOGS = 32;

    Blast(MasteryPlugin plugin) {
        this.plugin = plugin;
    }

    /** Vanilla spawn protection and the world border are not enforced by Player#breakBlock. */
    private boolean outOfReach(Player player, Block block) {
        if (!block.getWorld().getWorldBorder().isInside(block.getLocation())) {
            return true;
        }
        int radius = plugin.getServer().getSpawnRadius();
        if (radius <= 0 || player.isOp() || plugin.getServer().getOperators().isEmpty()
                || !block.getWorld().equals(plugin.getServer().getWorlds().get(0))) {
            return false;
        }
        Location spawn = block.getWorld().getSpawnLocation();
        return Math.max(Math.abs(block.getX() - spawn.getBlockX()), Math.abs(block.getZ() - spawn.getBlockZ())) <= radius;
    }

    private boolean breakable(Block block, ItemStack tool) {
        return Tag.MINEABLE_PICKAXE.isTagged(block.getType())
                && block.getType().getHardness() >= 0
                && block.isPreferredTool(tool)
                && !(block.getState() instanceof TileState);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block origin = event.getBlock();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (blasting || player.getGameMode() != GameMode.SURVIVAL
                || plugin.getConfig().getStringList("blast.disabled-worlds").contains(origin.getWorld().getName())) {
            return;
        }
        Stat area = Crops.isMature(origin.getBlockData()) && roll(plugin.total(tool, Stat.REAP)) ? Stat.REAP
                : Tag.MINEABLE_SHOVEL.isTagged(origin.getType()) && roll(plugin.total(tool, Stat.DIG_AREA))
                        ? Stat.DIG_AREA : null;
        if (area != null) {
            collecting.add(origin);
            int held = player.getInventory().getHeldItemSlot();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                collecting.remove(origin);
                flat(player, origin, held, area);
            });
            return;
        }
        boolean timber = Tag.LOGS.isTagged(origin.getType()) && roll(plugin.total(tool, Stat.TIMBER));
        if (!timber && !(breakable(origin, tool) && roll(plugin.total(tool, Stat.BLAST)))) {
            return;
        }
        collecting.add(origin);
        int slot = player.getInventory().getHeldItemSlot();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            collecting.remove(origin);
            if (timber) {
                fell(player, origin, slot);
            } else {
                explode(player, origin, slot);
            }
        });
    }

    private void explode(Player player, Block origin, int slot) {
        if (!player.isOnline()) {
            return;
        }
        origin.getWorld().spawnParticle(Particle.EXPLOSION, origin.getLocation().add(0.5, 0.5, 0.5), 3, 0.6, 0.6, 0.6);
        origin.getWorld().playSound(origin.getLocation(), "minecraft:entity.generic.explode", 0.7f, 1.2f);
        blasting = true;
        try {
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    for (int z = -1; z <= 1; z++) {
                        ItemStack tool = player.getInventory().getItemInMainHand();
                        // Stop if the pickaxe broke or the player switched items.
                        if (player.getInventory().getHeldItemSlot() != slot || plugin.total(tool, Stat.BLAST) <= 0) {
                            return;
                        }
                        Block block = origin.getRelative(x, y, z);
                        if (breakable(block, tool) && !outOfReach(player, block)) {
                            collecting.add(block);
                            player.breakBlock(block);
                            collecting.remove(block);
                        }
                    }
                }
            }
        } finally {
            blasting = false;
        }
    }

    /** Breaks the 3x3 layer around the block: mature crops for REAP, shovel blocks for DIG_AREA. */
    private void flat(Player player, Block origin, int slot, Stat stat) {
        if (!player.isOnline()) {
            return;
        }
        blasting = true;
        try {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    ItemStack tool = player.getInventory().getItemInMainHand();
                    if (player.getInventory().getHeldItemSlot() != slot || plugin.total(tool, stat) <= 0) {
                        return;
                    }
                    Block block = origin.getRelative(x, 0, z);
                    boolean wanted = stat == Stat.REAP ? Crops.isMature(block.getBlockData())
                            : Tag.MINEABLE_SHOVEL.isTagged(block.getType()) && block.getType().getHardness() >= 0
                                    && !(block.getState() instanceof TileState);
                    if (wanted && !outOfReach(player, block)) {
                        collecting.add(block);
                        player.breakBlock(block);
                        collecting.remove(block);
                    }
                }
            }
        } finally {
            blasting = false;
        }
    }

    private static boolean roll(double chance) {
        return chance > 0 && ThreadLocalRandom.current().nextDouble() < chance;
    }

    /** Breaks the logs connected above and beside the first one, up to a limit. */
    private void fell(Player player, Block origin, int slot) {
        if (!player.isOnline()) {
            return;
        }
        Deque<Block> queue = new ArrayDeque<>(List.of(origin));
        Set<Block> seen = new HashSet<>(List.of(origin));
        int broken = 0;
        blasting = true;
        try {
            while (!queue.isEmpty() && broken < MAX_LOGS) {
                Block current = queue.poll();
                for (int x = -1; x <= 1; x++) {
                    for (int y = 0; y <= 1; y++) {
                        for (int z = -1; z <= 1; z++) {
                            Block block = current.getRelative(x, y, z);
                            if (broken >= MAX_LOGS || !seen.add(block) || !Tag.LOGS.isTagged(block.getType())
                                    || outOfReach(player, block)) {
                                continue;
                            }
                            ItemStack tool = player.getInventory().getItemInMainHand();
                            if (player.getInventory().getHeldItemSlot() != slot || plugin.total(tool, Stat.TIMBER) <= 0) {
                                return;
                            }
                            collecting.add(block);
                            player.breakBlock(block);
                            collecting.remove(block);
                            queue.add(block);
                            broken++;
                        }
                    }
                }
            }
        } finally {
            blasting = false;
        }
    }

    /**
     * One more item from an ore. Never when the drop is the block itself (Silk Touch, ancient
     * debris), which could be placed and mined again forever.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onOre(BlockDropItemEvent event) {
        Material ore = event.getBlockState().getType();
        ItemStack tool = event.getPlayer().getInventory().getItemInMainHand();
        if (!ore.name().endsWith("_ORE") || event.getItems().isEmpty()
                || event.getItems().stream().anyMatch(drop -> drop.getItemStack().getType() == ore)
                || !roll(plugin.total(tool, Stat.FORTUNE))) {
            return;
        }
        Item first = event.getItems().get(0);
        ItemStack stack = first.getItemStack();
        stack.setAmount(stack.getAmount() + 1);
        first.setItemStack(stack);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent event) {
        if (!collecting.contains(event.getBlock())) {
            return;
        }
        Player player = event.getPlayer();
        event.getItems().removeIf(drop -> {
            ItemStack rest = player.getInventory().addItem(drop.getItemStack()).values().stream().findFirst().orElse(null);
            if (rest == null) {
                return true;
            }
            // Inventory full: what did not fit drops as usual.
            drop.setItemStack(rest);
            return false;
        });
    }
}
