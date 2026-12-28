package laglegal.mastery;

import org.bukkit.Material;
import org.bukkit.World;

/** Builds the floating islands: the hall and one themed colosseum per arena. */
final class Colosseum {
    static final int FLOOR_RADIUS = 22;
    private static final int OUTER_RADIUS = 31;
    private static final int HALL_RADIUS = 14;

    /** Look of one arena. */
    enum Theme {
        DESERT("Deserto", Material.SAND, Material.SMOOTH_SANDSTONE, Material.CUT_SANDSTONE, Material.RED_SANDSTONE,
                Material.CHISELED_SANDSTONE, Material.SANDSTONE, Material.SMOOTH_SANDSTONE, Material.QUARTZ_PILLAR,
                Material.OCHRE_FROGLIGHT, Material.LANTERN, Material.SANDSTONE),
        NETHER("Fornalha", Material.MAGMA_BLOCK, Material.POLISHED_BLACKSTONE, Material.BLACKSTONE,
                Material.RED_NETHER_BRICKS, Material.CHISELED_POLISHED_BLACKSTONE, Material.NETHER_BRICKS,
                Material.POLISHED_BLACKSTONE_BRICKS, Material.POLISHED_BASALT, Material.SHROOMLIGHT,
                Material.SOUL_LANTERN, Material.NETHERRACK),
        ICE("Geleira", Material.BLUE_ICE, Material.SMOOTH_QUARTZ, Material.CALCITE, Material.LIGHT_BLUE_TERRACOTTA,
                Material.CHISELED_QUARTZ_BLOCK, Material.SNOW_BLOCK, Material.QUARTZ_BRICKS, Material.PACKED_ICE,
                Material.PEARLESCENT_FROGLIGHT, Material.SOUL_LANTERN, Material.PACKED_ICE),
        ABYSS("Abismo", Material.CRYING_OBSIDIAN, Material.DEEPSLATE_TILES, Material.POLISHED_DEEPSLATE,
                Material.PURPUR_BLOCK, Material.CHISELED_DEEPSLATE, Material.DEEPSLATE_BRICKS,
                Material.COBBLED_DEEPSLATE, Material.PURPUR_PILLAR, Material.VERDANT_FROGLIGHT,
                Material.SOUL_LANTERN, Material.DEEPSLATE);

        final String label;
        final Material icon;
        private final Material floor;
        private final Material accent;
        private final Material ring;
        private final Material wall;
        private final Material stands;
        private final Material outer;
        private final Material pillar;
        private final Material light;
        private final Material lantern;
        private final Material rock;

        Theme(String label, Material icon, Material floor, Material accent, Material ring, Material wall,
                Material stands, Material outer, Material pillar, Material light, Material lantern, Material rock) {
            this.label = label;
            this.icon = icon;
            this.floor = floor;
            this.accent = accent;
            this.ring = ring;
            this.wall = wall;
            this.stands = stands;
            this.outer = outer;
            this.pillar = pillar;
            this.light = light;
            this.lantern = lantern;
            this.rock = rock;
        }

        static Theme of(int arena) {
            return values()[(arena - 1) % values().length];
        }
    }

    private Colosseum() {
    }

    /** floorY is the level of the floor blocks. */
    static void build(World world, int centerX, int floorY, int centerZ, Theme theme) {
        for (int dx = -OUTER_RADIUS; dx <= OUTER_RADIUS; dx++) {
            for (int dz = -OUTER_RADIUS; dz <= OUTER_RADIUS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > OUTER_RADIUS) {
                    continue;
                }
                int x = centerX + dx;
                int z = centerZ + dz;
                rock(world, x, floorY, z, dx, dz, distance, OUTER_RADIUS, theme.rock);
                // Degrees around the arena, used to space pillars, lamps and arches.
                int angle = (int) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(dz, dx))), 360L);
                if (distance <= FLOOR_RADIUS) {
                    set(world, x, floorY, z, floor(theme, distance, dx, dz));
                } else if (distance <= FLOOR_RADIUS + 1.5) {
                    for (int up = 0; up <= 5; up++) {
                        set(world, x, floorY + up, z, up == 5 ? theme.accent : theme.wall);
                    }
                    if (angle % 30 < 3) {
                        set(world, x, floorY + 6, z, theme.lantern);
                    }
                } else if (distance <= OUTER_RADIUS - 1.5) {
                    int height = 5 + (int) (distance - FLOOR_RADIUS - 1);
                    for (int up = 0; up <= height; up++) {
                        set(world, x, floorY + up, z, up == height ? theme.accent : theme.stands);
                    }
                } else {
                    boolean pillar = angle % 15 < 5;
                    for (int up = 0; up <= 15; up++) {
                        boolean arch = !pillar && up >= 8 && up <= 12;
                        set(world, x, floorY + up, z, arch ? Material.AIR : pillar ? theme.pillar : theme.outer);
                    }
                    if (pillar && angle % 45 < 5) {
                        set(world, x, floorY + 16, z, theme.lantern);
                    }
                }
            }
        }
    }

    /** Empties the space an island built by {@link #build} takes, hanging rock included. */
    static void clear(World world, int centerX, int floorY, int centerZ) {
        for (int dx = -OUTER_RADIUS; dx <= OUTER_RADIUS; dx++) {
            for (int dz = -OUTER_RADIUS; dz <= OUTER_RADIUS; dz++) {
                if (Math.sqrt(dx * dx + dz * dz) > OUTER_RADIUS) {
                    continue;
                }
                for (int y = floorY - OUTER_RADIUS; y <= floorY + 16; y++) {
                    set(world, centerX + dx, y, centerZ + dz, Material.AIR);
                }
            }
        }
    }

    /** The island where players choose boss and map: a low fenced platform. */
    static void buildHall(World world, int floorY) {
        for (int dx = -HALL_RADIUS; dx <= HALL_RADIUS; dx++) {
            for (int dz = -HALL_RADIUS; dz <= HALL_RADIUS; dz++) {
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance > HALL_RADIUS) {
                    continue;
                }
                rock(world, dx, floorY, dz, dx, dz, distance, HALL_RADIUS, Material.STONE);
                set(world, dx, floorY, dz, distance <= 3 ? Material.CHISELED_STONE_BRICKS
                        : distance > HALL_RADIUS - 1.5 ? Material.STONE_BRICKS
                        : dx % 5 == 0 && dz % 5 == 0 ? Material.SEA_LANTERN : Material.SMOOTH_STONE);
                if (distance > HALL_RADIUS - 1.5) {
                    set(world, dx, floorY + 1, dz, Material.STONE_BRICK_WALL);
                }
            }
        }
    }

    /** The hanging rock under an island: deeper toward the middle, with a little roughness. */
    private static void rock(World world, int x, int floorY, int z, int dx, int dz, double distance, int radius,
            Material material) {
        int depth = 2 + (int) ((radius - distance) * 0.55) + Math.floorMod(dx * 31 + dz * 17, 3);
        for (int down = 1; down <= depth; down++) {
            set(world, x, floorY - down, z, material);
        }
    }

    private static Material floor(Theme theme, double distance, int dx, int dz) {
        if (dx % 7 == 0 && dz % 7 == 0) {
            return theme.light;
        }
        if (distance <= 3) {
            return theme.accent;
        }
        if ((distance > 11 && distance <= 12) || distance > FLOOR_RADIUS - 1) {
            return theme.ring;
        }
        return (dx + dz) % 5 == 0 ? theme.accent : theme.floor;
    }

    private static void set(World world, int x, int y, int z, Material material) {
        world.getBlockAt(x, y, z).setType(material, false);
    }
}
