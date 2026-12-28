package laglegal.mastery;

import org.bukkit.Material;

/** Bait bought with fishing tickets; the rod spends one for each catch. */
enum Bait {
    BREAD("Pão", Material.BREAD, Stat.BITE, 0.15, 16),
    SPIDER_EYE("Olho de aranha", Material.SPIDER_EYE, Stat.DOUBLE_CATCH, 0.10, 16),
    GOLDEN_CARROT("Cenoura dourada", Material.GOLDEN_CARROT, Stat.POUCH, 0.02, 8);

    final String label;
    final Material item;
    final Stat stat;
    final double fallback;
    /** Baits bought with one ticket. */
    final int perTicket;

    Bait(String label, Material item, Stat stat, double fallback, int perTicket) {
        this.label = label;
        this.item = item;
        this.stat = stat;
        this.fallback = fallback;
        this.perTicket = perTicket;
    }
}
