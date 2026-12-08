package dev.darkblade.croppy.platform.paper.command.selector;

import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/**
 * Resolves standard Minecraft player target selectors ({@code @a}, {@code @p}, {@code @s}, {@code @r}),
 * Croppy's {@code @all} alias, and online player names.
 */
public final class PlayerSelectorResolver {

    public record Resolution(List<Player> players, String errorMessage) {
        public boolean isSuccess() {
            return errorMessage == null && !players.isEmpty();
        }
    }

    private static final Random RANDOM = new Random();

    private PlayerSelectorResolver() {
    }

    public static Resolution resolve(
            CommandSender sender,
            String rawToken,
            Collection<? extends Player> onlinePlayers,
            boolean allowMultiple
    ) {
        if (rawToken == null || rawToken.isBlank()) {
            return new Resolution(List.of(), "Player target cannot be empty.");
        }
        String token = rawToken.trim();
        List<Player> online = onlinePlayers != null ? new ArrayList<>(onlinePlayers) : List.of();

        if (token.startsWith("@")) {
            String lower = token.toLowerCase(Locale.ROOT);
            return switch (lower) {
                case "@a", "@all" -> {
                    if (!allowMultiple) {
                        yield new Resolution(List.of(), "Selector '" + token + "' targets multiple players, but a single player is required.");
                    }
                    if (online.isEmpty()) {
                        yield new Resolution(List.of(), "No online players found.");
                    }
                    yield new Resolution(List.copyOf(online), null);
                }
                case "@s" -> {
                    if (sender instanceof Player p) {
                        yield new Resolution(List.of(p), null);
                    }
                    yield new Resolution(List.of(), "Selector '@s' can only be used by an in-game player.");
                }
                case "@p" -> {
                    if (sender instanceof Player p) {
                        yield new Resolution(List.of(p), null);
                    }
                    if (online.isEmpty()) {
                        yield new Resolution(List.of(), "No online players found.");
                    }
                    yield new Resolution(List.of(online.get(0)), null);
                }
                case "@r" -> {
                    if (online.isEmpty()) {
                        yield new Resolution(List.of(), "No online players found.");
                    }
                    Player picked = online.get(RANDOM.nextInt(online.size()));
                    yield new Resolution(List.of(picked), null);
                }
                default -> new Resolution(List.of(), "Unknown player selector: '" + token + "'");
            };
        }

        // Exact case-insensitive online player lookup
        Optional<Player> match = online.stream()
                .filter(p -> p.getName() != null && p.getName().equalsIgnoreCase(token))
                .findFirst();
        if (match.isEmpty()) {
            return new Resolution(List.of(), "Player '" + token + "' is not online.");
        }
        return new Resolution(List.of(match.get()), null);
    }

    /**
     * Resolves nearest player to {@code origin} when available (helper for {@code @p} from located senders).
     */
    public static Optional<Player> nearestTo(Location origin, Collection<? extends Player> onlinePlayers) {
        if (origin == null || origin.getWorld() == null || onlinePlayers == null || onlinePlayers.isEmpty()) {
            return Optional.empty();
        }
        return onlinePlayers.stream()
                .filter(p -> p.getWorld() != null && p.getWorld().equals(origin.getWorld()))
                .min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(origin)))
                .map(p -> (Player) p);
    }

    public static List<String> suggestions(Collection<? extends Player> onlinePlayers, boolean allowMultiple) {
        List<String> out = new ArrayList<>();
        if (allowMultiple) {
            out.add("@a");
            out.add("@all");
        }
        out.add("@s");
        out.add("@p");
        out.add("@r");
        if (onlinePlayers != null) {
            for (Player p : onlinePlayers) {
                if (p.getName() != null) {
                    out.add(p.getName());
                }
            }
        }
        return out;
    }
}
