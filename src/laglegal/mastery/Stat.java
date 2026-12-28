package laglegal.mastery;

import org.bukkit.Material;
import org.bukkit.attribute.Attribute;

/** Bonus granted by a node. Stats without an attribute are applied by event listeners. */
enum Stat {
    DAMAGE("Dano", Material.BLAZE_POWDER, Attribute.ATTACK_DAMAGE, 0.3, false),
    ATTACK_SPEED("Velocidade de ataque", Material.FEATHER, Attribute.ATTACK_SPEED, 0.04, false),
    REACH("Alcance", Material.ENDER_PEARL, Attribute.ENTITY_INTERACTION_RANGE, 0.1, false),
    MINING("Eficiência de mineração", Material.REDSTONE, Attribute.MINING_EFFICIENCY, 1.0, false),
    SWEEP("Dano em área do golpe varrido", Material.IRON_SWORD, Attribute.SWEEPING_DAMAGE_RATIO, 0.06, true),
    DURABILITY("Chance de não gastar durabilidade", Material.IRON_INGOT, null, 0.04, true),
    LIFESTEAL("Roubo de vida", Material.RED_DYE, null, 0.01, true),
    FORTUNE("Chance de minério extra", Material.EMERALD, null, 0.04, true),
    BLAST("Chance de explosão com coleta", Material.TNT, null, 0.015, true),
    TIMBER("Chance de derrubar o tronco", Material.OAK_LOG, null, 0.05, true),
    EXECUTE("Dano em alvo abaixo de metade da vida", Material.BONE, null, 0.03, true),
    PROJECTILE("Dano de arremesso", Material.ARROW, null, 0.03, true),
    LIGHTNING("Chance de raio", Material.LIGHTNING_ROD, null, 0.02, true),
    CHARGE("Dano em investida (correndo ou montado)", Material.SADDLE, null, 0.04, true),
    SMASH("Dano em golpe de queda", Material.ANVIL, null, 0.04, true),
    SHOCKWAVE("Chance de onda de choque", Material.WIND_CHARGE, null, 0.03, true),
    BITE("Fisgada mais rápida", Material.CLOCK, null, 0.025, true),
    DOUBLE_CATCH("Chance de pesca dupla", Material.COD, null, 0.02, true),
    POUCH("Chance extra de bolsinha", Material.BUNDLE, null, 0.002, true),
    LONGSHOT("Dano a mais de 20 blocos", Material.SPYGLASS, null, 0.04, true),
    ARROW_SAVE("Chance de não gastar flecha", Material.FLETCHING_TABLE, null, 0.03, true),
    MULTISHOT("Chance de tiro triplo", Material.SPECTRAL_ARROW, null, 0.025, true),
    PIERCE("Chance de atravessar mais um alvo", Material.IRON_NUGGET, null, 0.04, true),
    HARVEST("Chance de colheita extra", Material.WHEAT, null, 0.05, true),
    REPLANT("Chance de replantar sozinho", Material.WHEAT_SEEDS, null, 0.1, true),
    REAP("Chance de colher em volta (3x3)", Material.HAY_BLOCK, null, 0.03, true),
    DIG_AREA("Chance de cavar 3x3 com coleta", Material.TNT, null, 0.015, true),
    FIND("Chance de achado ao cavar", Material.FLINT, null, 0.01, true),
    HEALTH("Vida máxima", Material.GOLDEN_APPLE, Attribute.MAX_HEALTH, 0.4, false),
    ARMOR("Armadura", Material.IRON_CHESTPLATE, Attribute.ARMOR, 0.3, false),
    TOUGHNESS("Resistência da armadura", Material.DIAMOND, Attribute.ARMOR_TOUGHNESS, 0.3, false),
    STEADY("Resistência a empurrão", Material.OBSIDIAN, Attribute.KNOCKBACK_RESISTANCE, 0.02, true),
    BREATHING("Fôlego debaixo d'água", Material.TURTLE_SCUTE, Attribute.OXYGEN_BONUS, 0.3, false),
    SPEED("Velocidade", Material.SUGAR, Attribute.MOVEMENT_SPEED, 0.012, true, true),
    SAFE_FALL("Blocos de queda sem dano", Material.FEATHER, Attribute.SAFE_FALL_DISTANCE, 0.4, false),
    JUMP("Força do pulo", Material.RABBIT_FOOT, Attribute.JUMP_STRENGTH, 0.015, true, true),
    REFLECT("Chance de devolver dano ao bloquear", Material.CACTUS, null, 0.05, true);

    final String label;
    final Material icon;
    final Attribute attribute;
    final double fallback;
    private final boolean percent;
    /** The attribute bonus is a share of the base value instead of a flat amount. */
    final boolean scaled;

    Stat(String label, Material icon, Attribute attribute, double fallback, boolean percent) {
        this(label, icon, attribute, fallback, percent, false);
    }

    Stat(String label, Material icon, Attribute attribute, double fallback, boolean percent, boolean scaled) {
        this.scaled = scaled;
        this.label = label;
        this.icon = icon;
        this.attribute = attribute;
        this.fallback = fallback;
        this.percent = percent;
    }

    String format(double value) {
        double shown = percent ? value * 100 : value;
        String number = shown == Math.rint(shown) ? String.valueOf((long) shown) : String.format("%.2f", shown);
        return "+" + number + (percent ? "% " : " ") + label;
    }
}
