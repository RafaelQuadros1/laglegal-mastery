package laglegal.mastery;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

/**
 * Enchantments past the vanilla maximum, up to the caps in altar.caps. The keeper NPC records which
 * enchantment the player wants; at the altar, clicking with the item pays the offerings dropped on
 * it and raises that enchantment by one level.
 */
final class Altar implements Listener {
    private static final String TAG = "ll.npc_altar";
    private static final String KEEPER_TAG = "ll.npc_enchanter";

    private static final class Screen implements InventoryHolder {
        private final Inventory inventory = Bukkit.createInventory(this, 27, Component.text("Qual encantamento subir?"));
        private final Map<Integer, Enchantment> choices = new LinkedHashMap<>();
        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final MasteryPlugin plugin;
    private final NamespacedKey preset;
    private ArmorStand label;
    /** The copy of the item being enchanted, while it floats over the altar. */
    private Item showing;

    Altar(MasteryPlugin plugin) {
        this.plugin = plugin;
        this.preset = new NamespacedKey(plugin, "altar_preset");
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> keepLabel(), 100, 100);
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> gather(), 20, 5);
    }

    private Location location() {
        ConfigurationSection at = plugin.getConfig().getConfigurationSection("altar");
        World world = at == null ? null : Bukkit.getWorld(at.getString("world", "hub"));
        return world == null ? null : new Location(world, at.getInt("x"), at.getInt("y"), at.getInt("z"));
    }

    private boolean isAltar(Block block) {
        Location at = location();
        return at != null && block.getLocation().equals(at);
    }

    private void keepLabel() {
        Location at = location();
        if (at == null || (label != null && label.isValid())
                || !at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        label = at.getWorld().spawn(at.clone().add(0.5, 1.5, 0.5), ArmorStand.class, stand -> {
            stand.setPersistent(false);
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setGravity(false);
            stand.customName(Component.text("Altar dos Encantamentos", NamedTextColor.LIGHT_PURPLE));
            stand.setCustomNameVisible(true);
            stand.addScoreboardTag(TAG);
        });
    }

    /** Offerings thrown anywhere near the altar are pulled over it, so they do not roll off. */
    private void gather() {
        Location at = location();
        if (at == null || !at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) {
            return;
        }
        Set<Material> offerings = materials();
        Location spot = at.clone().add(0.5, 1.1, 0.5);
        for (Item item : at.clone().add(0.5, 0.5, 0.5).getNearbyEntitiesByType(Item.class, 2.5)) {
            if (item != showing && offerings.contains(item.getItemStack().getType())
                    && item.getLocation().distanceSquared(spot) > 0.04) {
                item.setGravity(false);
                item.setVelocity(new Vector());
                item.teleport(spot);
            }
        }
    }

    /** Every material the altar can ask for. */
    private Set<Material> materials() {
        Set<Material> materials = EnumSet.of(Material.LAPIS_LAZULI, Material.DIAMOND, Material.NETHERITE_SCRAP,
                Material.NETHER_STAR);
        ConfigurationSection costs = plugin.getConfig().getConfigurationSection("altar.costs");
        if (costs != null) {
            for (String path : costs.getKeys(true)) {
                Material material = Material.matchMaterial(path.substring(path.lastIndexOf('.') + 1));
                if (material != null && path.contains(".")) {
                    materials.add(material);
                }
            }
        }
        return materials;
    }

    /** A copy of the item leaves the hand, floats up over the altar and fireworks go off. */
    private void celebrate(Player player, ItemStack item) {
        Location top = location().clone().add(0.5, 1.6, 0.5);
        Location hand = player.getEyeLocation().subtract(0, 0.5, 0)
                .add(player.getLocation().getDirection().multiply(0.6));
        Item copy = top.getWorld().dropItem(hand, item.clone(), drop -> {
            drop.setPersistent(false);
            drop.setGravity(false);
            drop.setCanPlayerPickup(false);
            drop.setCanMobPickup(false);
            // The value that also keeps it from merging with other items.
            drop.setPickupDelay(Short.MAX_VALUE);
            drop.setVelocity(new Vector());
        });
        showing = copy;
        int[] tick = {0};
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            int now = tick[0] += 2;
            if (!copy.isValid() || now > 60) {
                copy.remove();
                task.cancel();
                return;
            }
            // One second to reach the altar, then it rises slowly.
            double progress = Math.min(1, now / 20.0);
            Location target = top.clone().add(0, Math.max(0, now - 20) / 40.0, 0);
            copy.teleport(hand.clone().add(target.toVector().subtract(hand.toVector()).multiply(progress)));
            copy.setVelocity(new Vector());
            top.getWorld().spawnParticle(Particle.ENCHANT, copy.getLocation().add(0, 0.3, 0), 15, 0.3, 0.3, 0.3, 0.5);
            if (now == 40 || now == 60) {
                firework(copy.getLocation().add(0, 0.8, 0));
            }
        }, 2, 2);
    }

    private static void firework(Location at) {
        Firework firework = at.getWorld().spawn(at, Firework.class, rocket -> {
            FireworkMeta meta = rocket.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BURST)
                    .withColor(Color.PURPLE, Color.AQUA).withFade(Color.WHITE).trail(true).build());
            rocket.setFireworkMeta(meta);
            rocket.setPersistent(false);
        });
        firework.detonate();
    }

    void clear() {
        if (showing != null) {
            showing.remove();
        }
        if (label != null) {
            label.remove();
        }
    }

    /** Not ignoring cancelled events: the lobby region denies interactions. */
    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || !isAltar(event.getClickedBlock())) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        perform(event.getPlayer());
    }

    @EventHandler
    public void onKeeper(PlayerInteractEntityEvent event) {
        if (!event.getRightClicked().getScoreboardTags().contains(KEEPER_TAG)) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            Player player = event.getPlayer();
            plugin.getServer().getScheduler().runTask(plugin, () -> open(player));
        }
    }

    private void open(Player player) {
        ItemStack item = player.getInventory().getItemInMainHand();
        Screen screen = new Screen();
        int slot = 9;
        for (Map.Entry<Enchantment, Integer> entry : item.getEnchantments().entrySet()) {
            Enchantment enchantment = entry.getKey();
            int next = entry.getValue() + 1;
            if (slot >= 27 || next > cap(enchantment)) {
                continue;
            }
            screen.choices.put(slot, enchantment);
            screen.inventory.setItem(slot++, choice(enchantment, next));
        }
        if (screen.choices.isEmpty()) {
            say(player, "Segure um item com um encantamento que ainda possa subir.", NamedTextColor.RED);
            return;
        }
        player.openInventory(screen.inventory);
    }

    private ItemStack choice(Enchantment enchantment, int next) {
        ItemStack icon = new ItemStack(Material.ENCHANTED_BOOK);
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(enchantment.displayName(next).decoration(
                net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Menu.text("Jogue no altar:", NamedTextColor.GRAY));
        offerings(enchantment, next).forEach((material, amount) -> lore.add(Component.text(amount + "x ")
                .append(Component.translatable(material.translationKey()))
                .color(NamedTextColor.AQUA)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)));
        lore.add(Menu.text("E " + experience(enchantment, next) + " níveis de XP", NamedTextColor.GREEN));
        lore.add(Menu.text("Máximo: " + cap(enchantment), NamedTextColor.DARK_GRAY));
        meta.lore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    /** The highest level the altar gives; enchantments not listed stay vanilla. */
    private int cap(Enchantment enchantment) {
        return plugin.getConfig().getInt("altar.caps." + enchantment.getKey().getKey(), 0);
    }

    /**
     * Lapis and the enchantment's own items (altar.costs), both multiplied by the number of levels
     * above the vanilla maximum; high levels also ask for netherite scrap and a nether star.
     */
    private Map<Material, Integer> offerings(Enchantment enchantment, int next) {
        int tier = tier(enchantment, next);
        Map<Material, Integer> price = new LinkedHashMap<>();
        price.put(Material.LAPIS_LAZULI, 16 * tier);
        ConfigurationSection cost = plugin.getConfig()
                .getConfigurationSection("altar.costs." + enchantment.getKey().getKey());
        if (cost != null) {
            for (String name : cost.getKeys(false)) {
                Material material = Material.matchMaterial(name);
                if (material == null || cost.getInt(name) < 1) {
                    plugin.getLogger().warning("Ignoring invalid altar cost: " + name);
                    continue;
                }
                price.merge(material, cost.getInt(name) * tier, Integer::sum);
            }
        }
        // An enchantment without its own cost is never cheap.
        if (price.size() == 1) {
            price.put(Material.DIAMOND, 4 * tier);
        }
        if (tier > 2) {
            price.put(Material.NETHERITE_SCRAP, tier - 2);
        }
        if (tier > 4) {
            price.put(Material.NETHER_STAR, 1);
        }
        return price;
    }

    /** How many levels above the vanilla maximum this is; the price grows with it. */
    private static int tier(Enchantment enchantment, int next) {
        return Math.max(1, next - enchantment.getMaxLevel());
    }

    /** Vanilla XP levels the player pays, besides the offerings. */
    private int experience(Enchantment enchantment, int next) {
        return Math.max(0, plugin.getConfig().getInt("altar.xp-levels", 15)) * tier(enchantment, next);
    }

    private List<Item> dropped() {
        return new ArrayList<>(location().clone().add(0.5, 1, 0.5)
                .getNearbyEntitiesByType(Item.class, 1.5));
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Screen screen)
                || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);
        Enchantment enchantment = screen.choices.get(event.getRawSlot());
        if (enchantment == null) {
            return;
        }
        player.getPersistentDataContainer().set(preset, PersistentDataType.STRING, enchantment.getKey().toString());
        plugin.getServer().getScheduler().runTask(plugin, () -> player.closeInventory());
        player.sendMessage(Component.text("Escolhido: ", NamedTextColor.LIGHT_PURPLE)
                .append(enchantment.description())
                .append(Component.text(". Jogue as oferendas no altar e clique nele com o item.",
                        NamedTextColor.LIGHT_PURPLE)));
    }

    /** One level of the preset enchantment on the held item, paid with what lies on the altar. */
    private void perform(Player player) {
        String chosen = player.getPersistentDataContainer().get(preset, PersistentDataType.STRING);
        NamespacedKey key = chosen == null ? null : NamespacedKey.fromString(chosen);
        Enchantment enchantment = key == null ? null
                : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
        if (enchantment == null) {
            say(player, "Escolha primeiro o encantamento com a Dona Gambiarra.", NamedTextColor.RED);
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        int level = item.getEnchantmentLevel(enchantment);
        int next = level + 1;
        if (level == 0 || next > cap(enchantment)) {
            say(player, "Esse item não pode subir o encantamento escolhido.", NamedTextColor.RED);
            return;
        }
        Map<Material, Integer> price = offerings(enchantment, next);
        List<Item> dropped = dropped();
        List<Component> missing = new ArrayList<>();
        price.forEach((material, amount) -> {
            int found = dropped.stream().map(Item::getItemStack)
                    .filter(stack -> plain(stack, material))
                    .mapToInt(ItemStack::getAmount).sum();
            if (found < amount) {
                missing.add(Component.text((amount - found) + "x ")
                        .append(Component.translatable(material.translationKey())));
            }
        });
        if (!missing.isEmpty()) {
            Component list = Component.join(JoinConfiguration.commas(true), missing);
            player.sendMessage(Component.text("Faltam no altar: ").append(list).color(NamedTextColor.RED));
            return;
        }
        int levels = experience(enchantment, next);
        if (player.getLevel() < levels) {
            say(player, "Você precisa de " + levels + " níveis de XP.", NamedTextColor.RED);
            return;
        }
        player.giveExpLevels(-levels);
        price.forEach((material, amount) -> take(dropped, material, amount));
        item.addUnsafeEnchantment(enchantment, next);
        celebrate(player, item);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1, 1);
        player.sendMessage(Component.text("O altar aceitou a oferenda: ", NamedTextColor.LIGHT_PURPLE)
                .append(enchantment.displayName(next)));
    }

    /** Named or otherwise special items (bait tickets, for one) are never taken as offerings. */
    private static boolean plain(ItemStack stack, Material material) {
        return stack.isSimilar(new ItemStack(material));
    }

    private static void take(List<Item> dropped, Material material, int amount) {
        for (Item entity : dropped) {
            ItemStack stack = entity.getItemStack();
            if (amount <= 0 || !entity.isValid() || !plain(stack, material)) {
                continue;
            }
            int used = Math.min(amount, stack.getAmount());
            amount -= used;
            if (used == stack.getAmount()) {
                entity.remove();
            } else {
                stack.setAmount(stack.getAmount() - used);
                entity.setItemStack(stack);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Screen) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (isAltar(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> isAltar(block));
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> isAltar(block));
    }

    private static void say(Player player, String text, NamedTextColor color) {
        player.sendMessage(Component.text(text, color));
    }
}
