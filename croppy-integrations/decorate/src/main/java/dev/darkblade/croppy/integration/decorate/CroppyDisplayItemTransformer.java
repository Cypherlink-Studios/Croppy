package dev.darkblade.croppy.integration.decorate;

import dev.decorate.api.model.PlacedItem;
import dev.decorate.api.spi.DisplayItemTransformer;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.inventory.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Maps Croppy 2D inventory models ({@code croppy:<id>}) to dedicated 3D Blockbench
 * display models ({@code croppy:display/<id>}) when rendering virtual DecorAte displays.
 */
public final class CroppyDisplayItemTransformer implements DisplayItemTransformer {

    private static final String CROPPY_PREFIX = "croppy:";
    private static final String CROPPY_DISPLAY_PREFIX = "croppy:display/";
    private static final Set<String> BUILTIN_DISPLAY_IDS = Set.of("plate_clean", "plate_dirty");

    private final Predicate<String> displayAssetExists;

    public CroppyDisplayItemTransformer() {
        this(BUILTIN_DISPLAY_IDS::contains);
    }

    public CroppyDisplayItemTransformer(Path resourcePackDirectory) {
        this(assetId -> BUILTIN_DISPLAY_IDS.contains(assetId)
                || (resourcePackDirectory != null
                && Files.exists(resourcePackDirectory.resolve("assets/croppy/items/display/" + assetId + ".json"))));
    }

    public CroppyDisplayItemTransformer(Predicate<String> displayAssetExists) {
        this.displayAssetExists = Objects.requireNonNull(displayAssetExists, "displayAssetExists cannot be null");
    }

    @Override
    public ItemStack transform(PlacedItem placedItem, ItemStack displayCopy) {
        if (displayCopy == null) {
            return null;
        }
        try {
            if (!displayCopy.hasData(DataComponentTypes.ITEM_MODEL)) {
                return displayCopy;
            }
            Key current = displayCopy.getData(DataComponentTypes.ITEM_MODEL);
            if (current == null) {
                return displayCopy;
            }
            resolveDisplayModelKey(current.asString()).ifPresent(targetKey ->
                    displayCopy.setData(DataComponentTypes.ITEM_MODEL, Key.key(targetKey)));
        } catch (Throwable ignored) {
            // Preserve displayCopy unmodified in headless or registry-less test environments.
        }
        return displayCopy;
    }

    /**
     * Resolves a corresponding {@code croppy:display/<id>} key when a display asset exists.
     */
    public Optional<String> resolveDisplayModelKey(String itemModelKey) {
        if (itemModelKey == null || !itemModelKey.startsWith(CROPPY_PREFIX)) {
            return Optional.empty();
        }
        if (itemModelKey.startsWith(CROPPY_DISPLAY_PREFIX)) {
            return Optional.empty();
        }
        String assetId = itemModelKey.substring(CROPPY_PREFIX.length());
        if (assetId.isBlank() || !displayAssetExists.test(assetId)) {
            return Optional.empty();
        }
        return Optional.of(CROPPY_DISPLAY_PREFIX + assetId);
    }
}
