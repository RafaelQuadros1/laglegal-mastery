package laglegal.mastery;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;

/**
 * Floating tops (player kills, server level, time played, deaths). Armor stands, so
 * Bedrock players see it too; not persistent, so they are rebuilt whenever the chunk loads.
 */
final class Leaderboard {
    private static final String TAG = "ll.npc_top";
    private static final int PLACES = 10;
    private static final double LINE_HEIGHT = 0.28;

    private record Place(String name, int value) {
    }

    private final MasteryPlugin plugin;
    /** Config section with the location; the title, what is counted and what an empty top says. */
    private final String section;
    private final String title;
    private final ToIntFunction<OfflinePlayer> score;
    private final IntFunction<String> format;
    private final String empty;
    private final List<ArmorStand> lines = new ArrayList<>();

    static Leaderboard kills(MasteryPlugin plugin) {
        return new Leaderboard(plugin, "leaderboard", "TOP KILLS DE PLAYERS",
                player -> player.getStatistic(Statistic.PLAYER_KILLS), value -> String.valueOf(value),
                "Ninguém matou ninguém ainda");
    }

    /** The server level (1-50) kept by the mobs datapack, not the vanilla XP bar. */
    static Leaderboard levels(MasteryPlugin plugin) {
        return new Leaderboard(plugin, "leaderboard-level", "TOP NÍVEL", player -> {
            Objective objective = Bukkit.getScoreboardManager().getMainScoreboard().getObjective("ll.lv50");
            Score entry = objective == null ? null : objective.getScore(player.getName());
            return entry != null && entry.isScoreSet() ? entry.getScore() : 0;
        }, value -> String.valueOf(value), "Ninguém tem nível ainda");
    }

    static Leaderboard deaths(MasteryPlugin plugin) {
        return new Leaderboard(plugin, "leaderboard-deaths", "TOP MORTES",
                player -> player.getStatistic(Statistic.DEATHS), value -> String.valueOf(value),
                "Ninguém morreu ainda");
    }

    static Leaderboard hours(MasteryPlugin plugin) {
        // Counted in minutes. Despite its name, the statistic is in ticks: 1200 a minute.
        return new Leaderboard(plugin, "leaderboard-hours", "TOP HORAS JOGADAS",
                player -> player.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200,
                minutes -> (minutes / 60) + "h " + (minutes % 60) + "min", "Ninguém jogou ainda");
    }

    private Leaderboard(MasteryPlugin plugin, String section, String title, ToIntFunction<OfflinePlayer> score,
            IntFunction<String> format, String empty) {
        this.plugin = plugin;
        this.section = section;
        this.title = title;
        this.score = score;
        this.format = format;
        this.empty = empty;
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> refresh(), 100, 100);
    }

    private void refresh() {
        ConfigurationSection at = plugin.getConfig().getConfigurationSection(section);
        World world = at == null ? null : Bukkit.getWorld(at.getString("world", "hub"));
        if (world == null) {
            return;
        }
        Location base = new Location(world, at.getDouble("x"), at.getDouble("y"), at.getDouble("z"));
        if (!world.isChunkLoaded(base.getBlockX() >> 4, base.getBlockZ() >> 4)) {
            return;
        }
        List<Component> text = text();
        if (lines.size() != text.size() || lines.stream().anyMatch(line -> !line.isValid())) {
            clear();
            // The first line is the highest one.
            for (int i = 0; i < text.size(); i++) {
                lines.add(spawn(base.clone().add(0, (text.size() - i) * LINE_HEIGHT, 0)));
            }
        }
        for (int i = 0; i < text.size(); i++) {
            lines.get(i).customName(text.get(i));
        }
    }

    private List<Component> text() {
        List<Place> places = new ArrayList<>();
        for (OfflinePlayer player : Bukkit.getOfflinePlayers()) {
            if (player.getName() != null) {
                int value = score.applyAsInt(player);
                if (value > 0) {
                    places.add(new Place(player.getName(), value));
                }
            }
        }
        places.sort(Comparator.comparingInt((Place place) -> place.value()).reversed());
        List<Component> text = new ArrayList<>();
        text.add(Component.text(title, NamedTextColor.GOLD));
        for (int i = 0; i < Math.min(PLACES, places.size()); i++) {
            Place place = places.get(i);
            text.add(Component.text((i + 1) + ". " + place.name() + " - " + format.apply(place.value()),
                    i == 0 ? NamedTextColor.YELLOW : NamedTextColor.WHITE));
        }
        if (places.isEmpty()) {
            text.add(Component.text(empty, NamedTextColor.GRAY));
        }
        return text;
    }

    private ArmorStand spawn(Location location) {
        return location.getWorld().spawn(location, ArmorStand.class, stand -> {
            stand.setPersistent(false);
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setCustomNameVisible(true);
            stand.addScoreboardTag(TAG);
        });
    }

    void clear() {
        lines.forEach(line -> line.remove());
        lines.clear();
    }
}
