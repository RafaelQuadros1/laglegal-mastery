package laglegal.mastery;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;

/** One page of the menu per tool. The four stats map to the tree branches. */
enum ToolType {
    SWORD("Espada", Material.IRON_SWORD, Stat.DAMAGE, Stat.SWEEP, Stat.LIFESTEAL, Stat.ATTACK_SPEED),
    PICKAXE("Picareta", Material.IRON_PICKAXE, Stat.MINING, Stat.FORTUNE, Stat.BLAST, Stat.DURABILITY),
    AXE("Machado", Material.IRON_AXE, Stat.DAMAGE, Stat.TIMBER, Stat.EXECUTE, Stat.ATTACK_SPEED),
    TRIDENT("Tridente", Material.TRIDENT, Stat.PROJECTILE, Stat.LIGHTNING, Stat.DAMAGE, Stat.DURABILITY),
    SPEAR("Lança", Material.IRON_SPEAR, Stat.DAMAGE, Stat.CHARGE, Stat.REACH, Stat.ATTACK_SPEED),
    MACE("Maça", Material.MACE, Stat.SMASH, Stat.SHOCKWAVE, Stat.DAMAGE, Stat.DURABILITY),
    ROD("Vara de pesca", Material.FISHING_ROD, Stat.BITE, Stat.DOUBLE_CATCH, Stat.POUCH, Stat.DURABILITY),
    BOW("Arco", Material.BOW, Stat.PROJECTILE, Stat.LONGSHOT, Stat.ARROW_SAVE, Stat.DURABILITY),
    CROSSBOW("Besta", Material.CROSSBOW, Stat.PROJECTILE, Stat.MULTISHOT, Stat.PIERCE, Stat.DURABILITY),
    HOE("Enxada", Material.IRON_HOE, Stat.HARVEST, Stat.REPLANT, Stat.REAP, Stat.DURABILITY),
    SHOVEL("Pá", Material.IRON_SHOVEL, Stat.MINING, Stat.DIG_AREA, Stat.FIND, Stat.DURABILITY),
    HELMET("Capacete", Material.IRON_HELMET, Stat.HEALTH, Stat.TOUGHNESS, Stat.BREATHING, Stat.DURABILITY),
    CHESTPLATE("Peitoral", Material.IRON_CHESTPLATE, Stat.HEALTH, Stat.ARMOR, Stat.STEADY, Stat.DURABILITY),
    LEGGINGS("Calças", Material.IRON_LEGGINGS, Stat.SPEED, Stat.ARMOR, Stat.HEALTH, Stat.DURABILITY),
    BOOTS("Botas", Material.IRON_BOOTS, Stat.SPEED, Stat.SAFE_FALL, Stat.JUMP, Stat.DURABILITY),
    SHIELD("Escudo", Material.SHIELD, Stat.HEALTH, Stat.STEADY, Stat.REFLECT, Stat.DURABILITY);

    /** Each NPC offers its own pages. */
    static final List<ToolType> BLACKSMITH = List.of(SWORD, PICKAXE, AXE);
    static final List<ToolType> WEAPON_MASTER = List.of(TRIDENT, SPEAR, MACE);

    static final List<ToolType> FISHER = List.of(ROD);

    static final List<ToolType> ARCHER = List.of(BOW, CROSSBOW);

    static final List<ToolType> FARMER = List.of(HOE, SHOVEL);

    static final List<ToolType> ARMORER = List.of(HELMET, CHESTPLATE, LEGGINGS, BOOTS, SHIELD);

    final String label;
    final Material icon;
    private final Stat[] branches;

    ToolType(String label, Material icon, Stat... branches) {
        this.label = label;
        this.icon = icon;
        this.branches = branches;
    }

    Stat stat(int node) {
        return branches[Tree.branch(node)];
    }

    /** Where the piece has to be for its attributes to count. */
    EquipmentSlot slot() {
        return switch (this) {
            case HELMET -> EquipmentSlot.HEAD;
            case CHESTPLATE -> EquipmentSlot.CHEST;
            case LEGGINGS -> EquipmentSlot.LEGS;
            case BOOTS -> EquipmentSlot.FEET;
            case SHIELD -> EquipmentSlot.OFF_HAND;
            default -> EquipmentSlot.HAND;
        };
    }

    EquipmentSlotGroup slotGroup() {
        return switch (this) {
            case HELMET -> EquipmentSlotGroup.HEAD;
            case CHESTPLATE -> EquipmentSlotGroup.CHEST;
            case LEGGINGS -> EquipmentSlotGroup.LEGS;
            case BOOTS -> EquipmentSlotGroup.FEET;
            case SHIELD -> EquipmentSlotGroup.HAND;
            default -> EquipmentSlotGroup.MAINHAND;
        };
    }

    static ToolType of(Material material) {
        if (Tag.ITEMS_HEAD_ARMOR.isTagged(material)) return HELMET;
        if (Tag.ITEMS_CHEST_ARMOR.isTagged(material)) return CHESTPLATE;
        if (Tag.ITEMS_LEG_ARMOR.isTagged(material)) return LEGGINGS;
        if (Tag.ITEMS_FOOT_ARMOR.isTagged(material)) return BOOTS;
        if (material == Material.SHIELD) return SHIELD;
        if (Tag.ITEMS_SWORDS.isTagged(material)) return SWORD;
        if (Tag.ITEMS_AXES.isTagged(material)) return AXE;
        if (Tag.ITEMS_PICKAXES.isTagged(material)) return PICKAXE;
        if (Tag.ITEMS_SPEARS.isTagged(material)) return SPEAR;
        if (material == Material.TRIDENT) return TRIDENT;
        if (material == Material.MACE) return MACE;
        if (material == Material.FISHING_ROD) return ROD;
        if (material == Material.BOW) return BOW;
        if (material == Material.CROSSBOW) return CROSSBOW;
        if (Tag.ITEMS_HOES.isTagged(material)) return HOE;
        if (Tag.ITEMS_SHOVELS.isTagged(material)) return SHOVEL;
        return null;
    }
}
