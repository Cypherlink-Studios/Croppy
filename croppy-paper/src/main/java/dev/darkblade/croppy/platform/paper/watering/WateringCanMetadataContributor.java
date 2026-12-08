package dev.darkblade.croppy.platform.paper.watering;

import dev.darkblade.croppy.api.i18n.LocaleRef;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.EditableItemField;
import dev.darkblade.croppy.api.item.ItemMetadataContributor;
import dev.darkblade.croppy.api.item.PdcTagType;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.platform.paper.i18n.PaperMessageService;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Built-in {@link ItemMetadataContributor} bridging {@link WateringCanService} runtime state
 * ({@code croppy:watering_can_tier}, {@code croppy:water_uses}, {@code croppy:water_level})
 * to Croppy's item update and GUI editor pipeline.
 */
public final class WateringCanMetadataContributor implements ItemMetadataContributor {

    public static final Key KEY = Key.of("croppy", "watering_can_metadata");
    public static final String PDC_TIER = "croppy:watering_can_tier";
    public static final String PDC_WATER_USES = "croppy:water_uses";
    public static final String PDC_WATER_LEVEL = "croppy:water_level";

    public static final String PROP_TIER = "croppy:watering_can_tier";
    public static final String PROP_WATER_USES = "croppy:water_uses";

    public static final String FIELD_WATER_USES = "water_uses";
    public static final String FIELD_TIER = "tier";

    private final PaperMessageService messageService;

    public WateringCanMetadataContributor(PaperMessageService messageService) {
        this.messageService = messageService;
    }

    @Override
    public Key getKey() {
        return KEY;
    }

    @Override
    public boolean supports(StoredItem item) {
        if (item == null) {
            return false;
        }
        return item.properties().containsKey(PROP_TIER) || item.properties().containsKey(PROP_WATER_USES);
    }

    @Override
    public Map<String, PdcTagValue> serializeTypedMetadata(StoredItem item) {
        if (!supports(item)) {
            return Map.of();
        }
        WateringCanTier tier = resolveTier(item);
        int maxCap = tier != null ? tier.capacity() : Integer.MAX_VALUE;
        int uses = Math.clamp(parseInt(item.properties().get(PROP_WATER_USES), tier != null ? tier.capacity() : 0), 0, maxCap);

        Map<String, PdcTagValue> tags = new LinkedHashMap<>();
        if (tier != null) {
            tags.put(PDC_TIER, PdcTagValue.ofString(tier.id()));
        } else if (item.properties().get(PROP_TIER) != null) {
            tags.put(PDC_TIER, PdcTagValue.ofString(String.valueOf(item.properties().get(PROP_TIER))));
        }
        tags.put(PDC_WATER_USES, PdcTagValue.ofInt(uses));
        tags.put(PDC_WATER_LEVEL, PdcTagValue.ofInt(uses));
        return tags;
    }

    @Override
    public Map<String, Object> deserializeTypedMetadata(Key itemKey, Map<String, PdcTagValue> pdcTags) {
        if (pdcTags == null || pdcTags.isEmpty()) {
            return Map.of();
        }
        PdcTagValue tierTag = pdcTags.get(PDC_TIER);
        PdcTagValue usesTag = pdcTags.get(PDC_WATER_USES);
        PdcTagValue levelTag = pdcTags.get(PDC_WATER_LEVEL);

        if (tierTag == null && usesTag == null && levelTag == null) {
            return Map.of();
        }

        Map<String, Object> props = new LinkedHashMap<>();
        String tierId = tierTag != null ? tierTag.asString() : inferTierFromKey(itemKey);
        if (tierId != null && !tierId.isBlank()) {
            props.put(PROP_TIER, tierId);
        }
        PdcTagValue activeUses = usesTag != null ? usesTag : levelTag;
        if (activeUses != null) {
            int uses = extractInt(activeUses, 0);
            props.put(PROP_WATER_USES, Math.max(0, uses));
        }
        return props;
    }

    @Override
    public List<String> formatLore(StoredItem item) {
        return formatLore(item, null);
    }

    @Override
    public List<String> formatLore(StoredItem item, LocaleRef locale) {
        if (!supports(item)) {
            return List.of();
        }
        WateringCanTier tier = resolveTier(item);
        if (tier == null) {
            return List.of();
        }
        int max = tier.capacity();
        int current = Math.clamp(parseInt(item.properties().get(PROP_WATER_USES), max), 0, max);
        int filledBars = max > 0 ? (int) Math.round(((double) current / max) * 10) : 0;
        String bar = "█".repeat(Math.clamp(filledBars, 0, 10)) + "░".repeat(Math.clamp(10 - filledBars, 0, 10));

        List<String> lines = new ArrayList<>(4);
        LocaleRef targetLocale = locale != null
                ? locale
                : (messageService != null ? messageService.getCatalog().getDefaultLocale() : LocaleRef.EN_US);

        lines.add(formatTemplate(targetLocale, "watering.lore.area",
                "<gray>Area: <white>" + tier.aoeWidth() + "x" + tier.aoeLength() + "</white></gray>",
                Map.of("width", String.valueOf(tier.aoeWidth()), "length", String.valueOf(tier.aoeLength()))));
        lines.add(formatTemplate(targetLocale, "watering.lore.water-bar",
                "<gray>Water: <aqua>[" + bar + "] " + current + "/" + max + "</aqua></gray>",
                Map.of("bar", bar, "current", String.valueOf(current), "max", String.valueOf(max))));
        lines.add("");
        lines.add(formatTemplate(targetLocale, "watering.lore.refill-hint",
                "<dark_gray>Right-click water source to refill</dark_gray>",
                Map.of()));
        return lines;
    }

    @Override
    public List<EditableItemField> getEditableFields(StoredItem item) {
        if (!supports(item)) {
            return List.of();
        }
        WateringCanTier tier = resolveTier(item);
        int maxCap = tier != null ? tier.capacity() : 999;
        int currentUses = Math.clamp(parseInt(item.properties().get(PROP_WATER_USES), maxCap), 0, maxCap);
        List<String> tierOptions = Arrays.stream(WateringCanTier.values()).map(WateringCanTier::id).toList();

        List<EditableItemField> fields = new ArrayList<>(2);
        fields.add(EditableItemField.ofInt(
                FIELD_WATER_USES,
                "Water Uses",
                currentUses,
                0,
                maxCap,
                "Remaining water charges (0-" + maxCap + ")"
        ));
        fields.add(EditableItemField.ofEnum(
                FIELD_TIER,
                "Watering Can Tier",
                tier != null ? tier.id() : WateringCanTier.values()[0].id(),
                tierOptions,
                "Watering can tier (controls capacity & AoE)"
        ));
        return fields;
    }

    @Override
    public Optional<StoredItem> applyFieldEdit(StoredItem item, String fieldKey, Object newValue) {
        if (item == null || fieldKey == null || newValue == null) {
            return Optional.empty();
        }
        Map<String, Object> updated = new LinkedHashMap<>(item.properties());
        if (FIELD_WATER_USES.equals(fieldKey)) {
            WateringCanTier tier = resolveTier(item);
            int maxCap = tier != null ? tier.capacity() : Integer.MAX_VALUE;
            int val = parseInt(newValue, -1);
            if (val < 0) {
                return Optional.empty();
            }
            updated.put(PROP_WATER_USES, Math.clamp(val, 0, maxCap));
            return Optional.of(new StoredItem(item.itemKey(), item.amount(), item.quality(), updated));
        }
        if (FIELD_TIER.equals(fieldKey)) {
            WateringCanTier parsedTier = WateringCanTier.parse(String.valueOf(newValue));
            if (parsedTier == null) {
                return Optional.empty();
            }
            updated.put(PROP_TIER, parsedTier.id());
            int curUses = parseInt(updated.get(PROP_WATER_USES), parsedTier.capacity());
            updated.put(PROP_WATER_USES, Math.clamp(curUses, 0, parsedTier.capacity()));
            return Optional.of(new StoredItem(item.itemKey(), item.amount(), item.quality(), updated));
        }
        return Optional.empty();
    }

    private WateringCanTier resolveTier(StoredItem item) {
        Object rawTier = item.properties().get(PROP_TIER);
        if (rawTier != null) {
            WateringCanTier parsed = WateringCanTier.parse(String.valueOf(rawTier));
            if (parsed != null) {
                return parsed;
            }
        }
        String inferred = inferTierFromKey(item.itemKey());
        return inferred != null ? WateringCanTier.parse(inferred) : null;
    }

    private static String inferTierFromKey(Key itemKey) {
        if (itemKey == null) {
            return null;
        }
        String val = itemKey.value();
        if (val.endsWith("_can")) {
            return val.substring(0, val.length() - "_can".length());
        }
        if (val.endsWith("_watering_can")) {
            return val.substring(0, val.length() - "_watering_can".length());
        }
        return null;
    }

    private String formatTemplate(LocaleRef locale, String key, String fallback, Map<String, String> placeholders) {
        if (messageService == null) {
            return fallback;
        }
        String template = messageService.getCatalog()
                .getTemplate(locale, dev.darkblade.croppy.api.i18n.MessageKey.of(key))
                .orElse(fallback);
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            template = template.replace("<" + entry.getKey() + ">", entry.getValue());
        }
        return template;
    }

    private static int extractInt(PdcTagValue tag, int fallback) {
        if (tag.type() == PdcTagType.INTEGER || tag.type() == PdcTagType.LONG) {
            return tag.asInt();
        }
        return parseInt(tag.value(), fallback);
    }

    private static int parseInt(Object raw, int fallback) {
        if (raw instanceof Number n) {
            return n.intValue();
        }
        if (raw != null) {
            try {
                return Integer.parseInt(String.valueOf(raw).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return fallback;
    }
}
