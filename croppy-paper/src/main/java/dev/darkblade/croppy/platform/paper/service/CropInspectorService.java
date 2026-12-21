package dev.darkblade.croppy.platform.paper.service;

import dev.darkblade.croppy.api.crop.CropInstance;
import dev.darkblade.croppy.api.fertilizer.Fertilizer;
import dev.darkblade.croppy.api.fertilizer.FertilizerRegistry;
import dev.darkblade.croppy.api.growth.CropEnvironment;
import dev.darkblade.croppy.api.growth.EnvironmentProvider;
import dev.darkblade.croppy.api.growth.UnwateredPolicy;
import dev.darkblade.croppy.api.growth.UnwateredPolicyType;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.species.CropRequirements;
import dev.darkblade.croppy.api.species.Species;
import dev.darkblade.croppy.api.species.SpeciesRegistry;
import dev.darkblade.croppy.api.species.StageDefinition;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.crop.CropManager;
import dev.darkblade.croppy.api.i18n.MessageKey;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Service generating Adventure MiniMessage status cards for crop inspection.
 */
public class CropInspectorService {

    private final CropManager cropManager;
    private final SpeciesRegistry speciesRegistry;
    private final EnvironmentProvider environmentProvider;
    private final FertilizerRegistry fertilizerRegistry;
    private final Server server;
    private final PaperMessageService messageService;
    private final MiniMessage miniMessage;

    public CropInspectorService(
            CropManager cropManager,
            SpeciesRegistry speciesRegistry,
            EnvironmentProvider environmentProvider,
            FertilizerRegistry fertilizerRegistry,
            Server server,
            PaperMessageService messageService
    ) {
        this.cropManager = Objects.requireNonNull(cropManager, "cropManager cannot be null");
        this.speciesRegistry = Objects.requireNonNull(speciesRegistry, "speciesRegistry cannot be null");
        this.environmentProvider = Objects.requireNonNull(environmentProvider, "environmentProvider cannot be null");
        this.fertilizerRegistry = fertilizerRegistry;
        this.server = server;
        this.messageService = messageService;
        this.miniMessage = MiniMessage.miniMessage();
    }

    public CropInspectorService(
            CropManager cropManager,
            SpeciesRegistry speciesRegistry,
            EnvironmentProvider environmentProvider,
            FertilizerRegistry fertilizerRegistry,
            Server server
    ) {
        this(cropManager, speciesRegistry, environmentProvider, fertilizerRegistry, server, null);
    }

    public CropInspectorService(
            CropManager cropManager,
            SpeciesRegistry speciesRegistry,
            EnvironmentProvider environmentProvider,
            FertilizerRegistry fertilizerRegistry
    ) {
        this(cropManager, speciesRegistry, environmentProvider, fertilizerRegistry, null, null);
    }

    public CropInspectorService(
            CropManager cropManager,
            SpeciesRegistry speciesRegistry,
            EnvironmentProvider environmentProvider
    ) {
        this(cropManager, speciesRegistry, environmentProvider, null, null, null);
    }

    /**
     * Inspects a crop at the specified world position and returns its formatted status card.
     *
     * @param position spatial block coordinates
     * @return formatted MiniMessage component, or empty if no crop exists at the position
     */
    public Optional<Component> inspect(BlockPosition position) {
        return inspect(position, null, false);
    }

    public Optional<Component> inspect(BlockPosition position, Audience audience) {
        return inspect(position, audience, false);
    }

    public Optional<Component> inspect(BlockPosition position, Audience audience, boolean debug) {
        Optional<CropInstance> cropOpt = cropManager.getCropAt(position);
        if (cropOpt.isEmpty()) {
            return Optional.empty();
        }

        CropInstance crop = cropOpt.get();
        Optional<Species> speciesOpt = speciesRegistry.get(crop.getSpeciesKey());
        if (speciesOpt.isEmpty()) {
            if (messageService != null) {
                return Optional.of(messageService.render(audience, "inspector.missing-species", "species", crop.getSpeciesKey().asString()));
            }
            return Optional.of(miniMessage.deserialize(
                    "<red>Error: Crop exists but species '" + crop.getSpeciesKey().asString() + "' is not registered.</red>"
            ));
        }

        long currentDay = -1L;
        if (server != null) {
            World world = server.getWorld(crop.getPosition().worldName());
            if (world != null) {
                currentDay = world.getFullTime() / 24000L;
            }
        }

        CropEnvironment environment = environmentProvider.getEnvironment(crop.getPosition());
        return Optional.of(formatCropCard(crop, speciesOpt.get(), environment, currentDay, audience, debug));
    }

    public Component formatCropCard(CropInstance crop, Species species, CropEnvironment environment) {
        return formatCropCard(crop, species, environment, -1L, null, false);
    }

    public Component formatCropCard(CropInstance crop, Species species, CropEnvironment environment, long currentDay) {
        return formatCropCard(crop, species, environment, currentDay, null, false);
    }

    public Component formatCropCard(CropInstance crop, Species species, CropEnvironment environment, long currentDay, Audience audience) {
        return formatCropCard(crop, species, environment, currentDay, audience, false);
    }

    /**
     * Formats a complete crop status card into a rich Kyori Adventure Component.
     */
    public Component formatCropCard(CropInstance crop, Species species, CropEnvironment environment, long currentDay, Audience audience, boolean debug) {
        int totalStages = Math.max(1, species.getTotalStages());
        int currentStageIdx = Math.min(crop.getStageIndex(), totalStages - 1);
        StageDefinition stage = species.getStage(currentStageIdx);
        CropRequirements req = species.getRequirements();

        int reqLight = req != null ? req.minLight() : 0;
        int reqWater = req != null ? req.waterFluidLevel() : 0;

        int currentLight = environment.lightLevel();
        int currentWater = environment.waterFluidLevel();

        boolean lightOk = currentLight >= reqLight;
        boolean waterOk = currentWater >= reqWater;
        boolean isDryToday = currentDay >= 0 && !crop.isWateredOn(currentDay);

        UnwateredPolicy policy = species.getUnwateredPolicy();
        UnwateredPolicyType policyType = policy != null ? policy.type() : UnwateredPolicyType.PAUSE;

        double progressRatio;
        if (crop.isMature(species)) {
            progressRatio = 1.0;
        } else if (stage.progressRequired() > 0) {
            progressRatio = Math.min(1.0, Math.max(0.0, crop.getProgress() / stage.progressRequired()));
        } else {
            progressRatio = 1.0;
        }

        String progressBar = renderProgressBar(progressRatio, 10);
        String pctStr = String.format(Locale.ROOT, "%.1f%%", progressRatio * 100.0);

        NamedTextColor lightColor = lightOk ? NamedTextColor.GREEN : NamedTextColor.RED;
        NamedTextColor waterColor = waterOk ? NamedTextColor.AQUA : NamedTextColor.RED;

        String stateKey;
        String fallbackStatus;
        if (crop.isMature(species)) {
            stateKey = "inspector.states.mature";
            fallbackStatus = "<aqua><bold>Mature</bold></aqua>";
        } else if (!environment.isLoaded()) {
            stateKey = "inspector.states.unloaded";
            fallbackStatus = "<red>Unloaded Chunk</red>";
        } else if (!lightOk && !waterOk) {
            stateKey = "inspector.states.stalled-both";
            fallbackStatus = "<red>Stalled (Light & Water)</red>";
        } else if (!lightOk) {
            stateKey = "inspector.states.stalled-light";
            fallbackStatus = "<red>Stalled (Insufficient Light)</red>";
        } else if (!waterOk) {
            stateKey = "inspector.states.stalled-water";
            fallbackStatus = "<red>Stalled (Insufficient Water)</red>";
        } else if (isDryToday) {
            switch (policyType) {
                case SLOW -> {
                    stateKey = "inspector.states.slowed-unwatered";
                    fallbackStatus = "<yellow>Growing Slowly (Unwatered)</yellow>";
                }
                case DECAY_PROGRESS, WITHER -> {
                    stateKey = "inspector.states.withering-unwatered";
                    fallbackStatus = "<red>At Risk (Unwatered)</red>";
                }
                default -> {
                    stateKey = "inspector.states.stalled-unwatered";
                    fallbackStatus = "<gold>Paused (Needs Watering)</gold>";
                }
            }
        } else {
            stateKey = "inspector.states.growing";
            fallbackStatus = "<green><bold>Growing</bold></green>";
        }

        String policyKey = "inspector.policies." + policyType.name().toLowerCase(Locale.ROOT);
        String fallbackPolicy = switch (policyType) {
            case SLOW -> "Growth slowed";
            case DECAY_PROGRESS -> "Progress decays";
            case WITHER -> "May wither";
            case PAUSE -> "Growth paused";
        };

        if (messageService != null) {
            Component title = messageService.render(audience, MessageKey.of("inspector.title"));
            Component speciesName = messageService.resolveSpeciesDisplayName(audience, species);
            Component speciesIcon = resolveInlineIcon(audience, species.getDisplay() != null ? species.getDisplay().seedItemId() : null);

            Component speciesLine = messageService.render(
                    audience,
                    MessageKey.of("inspector.species"),
                    PaperMessageService.args(
                            "species_icon", speciesIcon,
                            "name", speciesName,
                            "key", species.getKey().asString()
                    )
            );
            Component stageLine = messageService.render(
                    audience,
                    MessageKey.of("inspector.stage"),
                    PaperMessageService.args(
                            "current", currentStageIdx + 1,
                            "total", totalStages,
                            "id", stage.id(),
                            "bar", miniMessage.deserialize(progressBar),
                            "percent", pctStr
                    )
            );

            Component hydrationStatusComp = resolveHydrationComponent(crop, currentDay, audience);
            Component policyComp = messageService.render(audience, MessageKey.of(policyKey));
            Component hydrationLine = messageService.render(
                    audience,
                    MessageKey.of("inspector.hydration"),
                    PaperMessageService.args("status", hydrationStatusComp, "policy", policyComp)
            );

            Key fertKey = crop.getFertilizerKey();
            Component fertIcon = fertKey != null ? resolveInlineIcon(audience, fertKey.asString()) : Component.empty();
            Component fertStatusComp = resolveFertilizerComponent(fertKey, audience);
            Component fertilizerLine = messageService.render(
                    audience,
                    MessageKey.of("inspector.fertilizer"),
                    PaperMessageService.args("fert_icon", fertIcon, "status", fertStatusComp)
            );

            Component envLine = messageService.render(
                    audience,
                    MessageKey.of("inspector.environment"),
                    PaperMessageService.args(
                            "light_color", lightColor,
                            "light", currentLight,
                            "min_light", reqLight,
                            "water_color", waterColor,
                            "water", currentWater,
                            "min_water", reqWater
                    )
            );

            Component statusComp = messageService.render(audience, MessageKey.of(stateKey));
            Component statusLine = messageService.render(
                    audience,
                    MessageKey.of(debug ? "inspector.status-branch" : "inspector.status"),
                    PaperMessageService.arg("status", statusComp)
            );

            Component card = Component.empty()
                    .append(title).append(Component.newline())
                    .append(speciesLine).append(Component.newline())
                    .append(stageLine).append(Component.newline())
                    .append(hydrationLine).append(Component.newline())
                    .append(fertilizerLine).append(Component.newline())
                    .append(envLine).append(Component.newline())
                    .append(statusLine);

            if (debug) {
                BlockPosition pos = crop.getPosition();
                String progressStr = String.format(Locale.ROOT, "%.2f/%.2f", crop.getProgress(), stage.progressRequired());
                Component debugHeader = messageService.render(
                        audience,
                        MessageKey.of("inspector.debug.header"),
                        PaperMessageService.args(
                                "key", species.getKey().asString(),
                                "id", stage.id(),
                                "progress", progressStr
                        )
                );
                Component debugDetails = messageService.render(
                        audience,
                        MessageKey.of("inspector.debug.details"),
                        PaperMessageService.args(
                                "world", pos.worldName(),
                                "x", pos.x(),
                                "y", pos.y(),
                                "z", pos.z(),
                                "watered_day", crop.getLastWateredDay(),
                                "raw_policy", policyType.name()
                        )
                );
                card = card
                        .append(Component.newline()).append(debugHeader)
                        .append(Component.newline()).append(debugDetails);
            }

            return card;
        }

        // Fallback rendering when PaperMessageService is not injected (unit tests)
        String hydrationStr;
        if (currentDay >= 0) {
            if (crop.isWateredOn(currentDay)) {
                hydrationStr = "<aqua>Watered today</aqua>";
            } else if (crop.getLastWateredDay() >= 0) {
                long dryDays = currentDay - crop.getLastWateredDay();
                hydrationStr = "<red>Dry (" + dryDays + " day(s) ago)</red>";
            } else {
                hydrationStr = "<gold>Unwatered</gold>";
            }
        } else {
            hydrationStr = crop.getLastWateredDay() >= 0
                    ? "<aqua>Watered (Day " + crop.getLastWateredDay() + ")</aqua>"
                    : "<gold>Unwatered</gold>";
        }

        String fertilizerStr;
        Key fertKey = crop.getFertilizerKey();
        if (fertKey != null) {
            if (fertilizerRegistry != null && fertilizerRegistry.get(fertKey).isPresent()) {
                Fertilizer fert = fertilizerRegistry.get(fertKey).get();
                fertilizerStr = "<green>" + fert.name() + " (" + fert.type().name() + ")</green>";
            } else {
                fertilizerStr = "<green>" + fertKey.asString() + "</green>";
            }
        } else {
            fertilizerStr = "<gray>None</gray>";
        }

        String lightColorTag = "<" + lightColor.toString() + ">";
        String waterColorTag = "<" + waterColor.toString() + ">";
        String statusPrefix = debug ? "├─" : "└─";

        StringBuilder cardBuilder = new StringBuilder("""
                <gradient:#70e000:#38b000><bold>Croppy</bold></gradient> <dark_gray>» <gray>Crop Inspection
                <dark_gray>├─ <gold>Species: <hover:show_text:'<gray>Key: <yellow>%s</yellow>'><yellow>%s</yellow></hover>
                <dark_gray>├─ <gold>Stage: <hover:show_text:'<gray>Stage ID: <yellow>%s</yellow>'><yellow>%d/%d</yellow></hover> %s <gray>(%s)
                <dark_gray>├─ <gold>Watering: <hover:show_text:'<gray>If unwatered: <yellow>%s</yellow>'>%s</hover>
                <dark_gray>├─ <gold>Fertilizer: %s
                <dark_gray>├─ <gold>Environment: %s%d <gray>(Min %d) <dark_gray>· %s%d/8 <gray>(Min %d)
                <dark_gray>%s <gold>Status: %s"""
                .formatted(
                        species.getKey().asString(),
                        species.getName(),
                        stage.id(),
                        currentStageIdx + 1,
                        totalStages,
                        progressBar,
                        pctStr,
                        fallbackPolicy,
                        hydrationStr,
                        fertilizerStr,
                        lightColorTag,
                        currentLight,
                        reqLight,
                        waterColorTag,
                        currentWater,
                        reqWater,
                        statusPrefix,
                        fallbackStatus
                ));

        if (debug) {
            BlockPosition pos = crop.getPosition();
            String progressStr = String.format(Locale.ROOT, "%.2f/%.2f", crop.getProgress(), stage.progressRequired());
            cardBuilder.append("\n")
                    .append("<dark_gray>├─ <dark_aqua>Debug: <gray>")
                    .append(species.getKey().asString())
                    .append(" <dark_gray>| <gray>stage=").append(stage.id())
                    .append(" (").append(progressStr).append(")\n")
                    .append("<dark_gray>└─ <gray>pos=").append(pos.worldName())
                    .append("@").append(pos.x()).append(",").append(pos.y()).append(",").append(pos.z())
                    .append(" <dark_gray>| <gray>wateredDay=").append(crop.getLastWateredDay())
                    .append(" <dark_gray>| <gray>policy=").append(policyType.name());
        }

        return miniMessage.deserialize(cardBuilder.toString());
    }

    private Component resolveHydrationComponent(CropInstance crop, long currentDay, Audience audience) {
        if (currentDay >= 0) {
            if (crop.isWateredOn(currentDay)) {
                return messageService.render(audience, MessageKey.of("inspector.hydration-states.watered-today"));
            }
            if (crop.getLastWateredDay() >= 0) {
                long dryDays = currentDay - crop.getLastWateredDay();
                return messageService.render(
                        audience,
                        MessageKey.of("inspector.hydration-states.dry-days"),
                        PaperMessageService.arg("days", dryDays)
                );
            }
            return messageService.render(audience, MessageKey.of("inspector.hydration-states.unwatered"));
        }
        if (crop.getLastWateredDay() >= 0) {
            return messageService.render(
                    audience,
                    MessageKey.of("inspector.hydration-states.watered-day"),
                    PaperMessageService.arg("day", crop.getLastWateredDay())
            );
        }
        return messageService.render(audience, MessageKey.of("inspector.hydration-states.unwatered"));
    }

    private Component resolveFertilizerComponent(Key fertKey, Audience audience) {
        if (fertKey == null) {
            return messageService.render(audience, MessageKey.of("inspector.none"));
        }
        if (fertilizerRegistry != null && fertilizerRegistry.get(fertKey).isPresent()) {
            Fertilizer fert = fertilizerRegistry.get(fertKey).get();
            return miniMessage.deserialize("<green>" + fert.name() + " (" + fert.type().name() + ")</green>");
        }
        return miniMessage.deserialize("<green>" + fertKey.asString() + "</green>");
    }

    private Component resolveInlineIcon(Audience audience, String itemKey) {
        if (messageService == null || itemKey == null || itemKey.isBlank() || !itemKey.contains(":")) {
            return Component.empty();
        }
        Component icon = messageService.deserialize(audience, MessageKey.DEFAULT_NAMESPACE, "<icon:" + itemKey + ">");
        if (Component.empty().equals(icon)) {
            return Component.empty();
        }
        // Wrap in an unstyled parent so Component.space() does not inherit font(croppy:glyphs)
        return Component.empty().append(icon).append(Component.space());
    }

    /**
     * Renders a 10-bar visual progress indicator.
     */
    public static String renderProgressBar(double ratio, int totalBars) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        int filled = (int) Math.round(clamped * totalBars);
        int empty = totalBars - filled;

        return "<dark_gray>[<green>" + "▪".repeat(filled) + "<dark_gray>" + "▫".repeat(empty) + "]</dark_gray>";
    }

    /**
     * Checks if the given ItemStack is the Crop Inspection Tool.
     */
    public static boolean isInspectionTool(ItemStack item, Plugin plugin) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }

        // 1. Check standardized croppy:item_id
        String itemId = meta.getPersistentDataContainer().get(
                new NamespacedKey("croppy", "item_id"),
                PersistentDataType.STRING
        );
        if ("croppy:inspection_tool".equalsIgnoreCase(itemId)) {
            return true;
        }

        // 2. Check legacy tool key
        String marker = meta.getPersistentDataContainer().get(
                new NamespacedKey("croppy", "tool"),
                PersistentDataType.STRING
        );
        return "crop_inspector".equals(marker);
    }
}
