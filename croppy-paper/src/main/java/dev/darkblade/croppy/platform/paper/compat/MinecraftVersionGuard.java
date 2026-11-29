package dev.darkblade.croppy.platform.paper.compat;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.manager.server.ServerManager;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import dev.darkblade.croppy.api.logging.CroppyLogger;
import dev.darkblade.croppy.api.logging.LogChannel;
import org.bukkit.Server;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evaluates server Minecraft version and PacketEvents runtime compatibility
 * against Croppy's supported 1.21.4 through 1.21.11 platform baseline.
 */
public final class MinecraftVersionGuard {

    public static final MinecraftVersion MIN_SUPPORTED = new MinecraftVersion(1, 21, 4);
    public static final MinecraftVersion MAX_TESTED = new MinecraftVersion(1, 21, 11);

    private static final Pattern VERSION_PATTERN = Pattern.compile("^\\s*(\\d+)\\.(\\d+)(?:\\.(\\d+))?");

    private MinecraftVersionGuard() {
    }

    /**
     * Parsed Minecraft semantic version tuple.
     */
    public record MinecraftVersion(int major, int minor, int patch) implements Comparable<MinecraftVersion> {

        public MinecraftVersion {
            if (major < 0 || minor < 0 || patch < 0) {
                throw new IllegalArgumentException("Version components must be non-negative");
            }
        }

        @Override
        public int compareTo(MinecraftVersion other) {
            Objects.requireNonNull(other, "other cannot be null");
            int cmp = Integer.compare(this.major, other.major);
            if (cmp != 0) {
                return cmp;
            }
            cmp = Integer.compare(this.minor, other.minor);
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(this.patch, other.patch);
        }

        public String asString() {
            return major + "." + minor + "." + patch;
        }
    }

    /**
     * Compatibility classification for the active server runtime.
     */
    public enum EvaluationStatus {
        SUPPORTED,
        UNSUPPORTED_TOO_OLD,
        UNTESTED_NEWER,
        UNKNOWN
    }

    /**
     * Outcome of evaluating the running server and protocol provider.
     */
    public record EvaluationResult(
            EvaluationStatus status,
            MinecraftVersion parsedVersion,
            String rawVersion,
            boolean packetEventsAvailable,
            String packetEventsVersion,
            String diagnosticMessage
    ) {
        public boolean shouldDisablePlugin() {
            return status == EvaluationStatus.UNSUPPORTED_TOO_OLD || !packetEventsAvailable;
        }

        public boolean hasWarning() {
            return status == EvaluationStatus.UNTESTED_NEWER || status == EvaluationStatus.UNKNOWN;
        }
    }

    /**
     * Parses a raw Minecraft version string such as {@code "1.21.8"} or {@code "1.21.4-R0.1-SNAPSHOT"}.
     */
    public static Optional<MinecraftVersion> parse(String rawVersion) {
        if (rawVersion == null || rawVersion.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = VERSION_PATTERN.matcher(rawVersion.trim());
        if (!matcher.find()) {
            return Optional.empty();
        }
        try {
            int major = Integer.parseInt(matcher.group(1));
            int minor = Integer.parseInt(matcher.group(2));
            int patch = matcher.group(3) != null ? Integer.parseInt(matcher.group(3)) : 0;
            return Optional.of(new MinecraftVersion(major, minor, patch));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /**
     * Evaluates the live Bukkit {@link Server} and global {@link PacketEvents} API state.
     */
    public static EvaluationResult evaluateRuntime(Server server) {
        String rawMcVersion = (server != null) ? server.getMinecraftVersion() : null;
        boolean peAvailable = false;
        String peVersion = null;
        try {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api != null && (api.isLoaded() || api.isInitialized())) {
                ServerManager serverManager = api.getServerManager();
                ServerVersion sv = (serverManager != null) ? serverManager.getVersion() : null;
                peAvailable = (sv == null || sv != ServerVersion.ERROR);
                peVersion = (sv != null) ? sv.getReleaseName() : null;
            }
        } catch (Throwable ignored) {
            peAvailable = false;
        }
        return evaluate(rawMcVersion, peAvailable, peVersion);
    }

    /**
     * Evaluates compatibility from explicit version inputs for deterministic unit testing.
     */
    public static EvaluationResult evaluate(String rawVersion, boolean packetEventsAvailable, String packetEventsVersion) {
        Optional<MinecraftVersion> parsedOpt = parse(rawVersion);
        if (parsedOpt.isEmpty()) {
            String msg = !packetEventsAvailable
                    ? "PacketEvents is not loaded or initialized, and server Minecraft version '"
                    + rawVersion + "' could not be parsed. Croppy requires Paper " + MIN_SUPPORTED.asString()
                    + "–" + MAX_TESTED.asString() + " and PacketEvents."
                    : "Unable to parse server Minecraft version '" + rawVersion
                    + "'. Croppy targets Paper " + MIN_SUPPORTED.asString() + "–" + MAX_TESTED.asString()
                    + "; proceeding with best-effort compatibility.";
            return new EvaluationResult(EvaluationStatus.UNKNOWN, null, rawVersion,
                    packetEventsAvailable, packetEventsVersion, msg);
        }

        MinecraftVersion parsed = parsedOpt.get();
        if (parsed.compareTo(MIN_SUPPORTED) < 0) {
            String msg = "Unsupported Minecraft version " + parsed.asString()
                    + ". Croppy requires Paper " + MIN_SUPPORTED.asString() + " or newer (tested "
                    + MIN_SUPPORTED.asString() + "–" + MAX_TESTED.asString() + ") for native item_model and Data Component APIs.";
            return new EvaluationResult(EvaluationStatus.UNSUPPORTED_TOO_OLD, parsed, rawVersion,
                    packetEventsAvailable, packetEventsVersion, msg);
        }

        if (!packetEventsAvailable) {
            String msg = "PacketEvents is not loaded or failed protocol initialization on Minecraft "
                    + parsed.asString() + ". Croppy requires PacketEvents for virtual 3D displays and station hitboxes.";
            return new EvaluationResult(
                    parsed.compareTo(MAX_TESTED) > 0 ? EvaluationStatus.UNTESTED_NEWER : EvaluationStatus.SUPPORTED,
                    parsed, rawVersion, false, packetEventsVersion, msg);
        }

        if (parsed.compareTo(MAX_TESTED) > 0) {
            String msg = "Running on Minecraft " + parsed.asString() + ", which is newer than Croppy's tested range ("
                    + MIN_SUPPORTED.asString() + "–" + MAX_TESTED.asString()
                    + "). Proceeding with best-effort compatibility.";
            return new EvaluationResult(EvaluationStatus.UNTESTED_NEWER, parsed, rawVersion,
                    true, packetEventsVersion, msg);
        }

        return new EvaluationResult(EvaluationStatus.SUPPORTED, parsed, rawVersion,
                true, packetEventsVersion, null);
    }

    /**
     * Logs compatibility errors/warnings and returns {@code true} if startup may continue.
     */
    public static boolean logAndCheckProceed(EvaluationResult result, CroppyLogger logger) {
        Objects.requireNonNull(result, "result cannot be null");
        if (result.shouldDisablePlugin()) {
            if (logger != null) {
                logger.error(LogChannel.CORE, result.diagnosticMessage());
            }
            return false;
        }
        if (result.hasWarning() && result.diagnosticMessage() != null && logger != null) {
            logger.warn(LogChannel.CORE, result.diagnosticMessage());
        }
        return true;
    }
}
