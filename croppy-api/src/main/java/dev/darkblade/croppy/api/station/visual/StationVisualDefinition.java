package dev.darkblade.croppy.api.station.visual;

import java.util.List;
import java.util.Optional;

/**
 * Immutable definition configuring the visual presentation layers for a crafting station.
 *
 * @param baseModel      optional base 3D model display layer
 * @param processDisplay optional in-process item display layer
 * @param textDisplay    optional status text hologram display layer
 * @param hideBaseBlock  whether to conceal the physical base block from client view via packet masking
 * @param interactionBox optional bounding box for virtual interaction entity
 * @param slotTransforms optional spatial transforms for independent per-slot item displays
 */
public record StationVisualDefinition(
        DisplayLayerConfig baseModel,
        DisplayLayerConfig processDisplay,
        TextDisplayTemplate textDisplay,
        boolean hideBaseBlock,
        StationInteractionBox interactionBox,
        List<DisplayTransform> slotTransforms
) {

    public StationVisualDefinition {
        slotTransforms = (slotTransforms == null) ? List.of() : List.copyOf(slotTransforms);
    }

    /**
     * Backward-compatible constructor defaulting {@code slotTransforms} to an empty list.
     */
    public StationVisualDefinition(
            DisplayLayerConfig baseModel,
            DisplayLayerConfig processDisplay,
            TextDisplayTemplate textDisplay,
            boolean hideBaseBlock,
            StationInteractionBox interactionBox
    ) {
        this(baseModel, processDisplay, textDisplay, hideBaseBlock, interactionBox, List.of());
    }

    /**
     * Backward-compatible constructor defaulting {@code hideBaseBlock} to {@code false},
     * {@code interactionBox} to {@code null}, and {@code slotTransforms} to an empty list.
     */
    public StationVisualDefinition(
            DisplayLayerConfig baseModel,
            DisplayLayerConfig processDisplay,
            TextDisplayTemplate textDisplay
    ) {
        this(baseModel, processDisplay, textDisplay, false, null, List.of());
    }

    public Optional<DisplayLayerConfig> getBaseModel() {
        return Optional.ofNullable(baseModel);
    }

    public Optional<DisplayLayerConfig> getProcessDisplay() {
        return Optional.ofNullable(processDisplay);
    }

    public Optional<TextDisplayTemplate> getTextDisplay() {
        return Optional.ofNullable(textDisplay);
    }

    public Optional<StationInteractionBox> getInteractionBox() {
        return Optional.ofNullable(interactionBox);
    }
}
