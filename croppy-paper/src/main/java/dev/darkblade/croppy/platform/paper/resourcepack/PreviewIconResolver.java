package dev.darkblade.croppy.platform.paper.resourcepack;

import dev.darkblade.croppy.api.identifier.Key;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves 16x16 pixel-art item/block icons for crafting and recipe preview compositing.
 *
 * <p>Resolution order:
 * <ol>
 *   <li>Known material tags (e.g. {@code #minecraft:planks} -> {@code minecraft:oak_planks}).</li>
 *   <li>Custom namespaced items from merged addon asset sources and the base resource pack
 *       (inspecting {@code textures/item/}, {@code textures/block/}, {@code textures/painting/},
 *       and item model JSON texture references).</li>
 *   <li>Vanilla {@code minecraft:*} materials from build-time packaged {@code vanilla_icons/} resources.</li>
 *   <li>Deterministic 16x16 fallback placeholder icon so preview generation never fails.</li>
 * </ol>
 */
public final class PreviewIconResolver {

    public static final int ICON_SIZE = 16;

    private static final String VANILLA_ICONS_ROOT = "vanilla_icons/";

    private static final Pattern MODEL_TEXTURE_PATTERN =
            Pattern.compile("\"(?:layer0|particle|0|front|all|texture)\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern ITEM_MODEL_REF_PATTERN =
            Pattern.compile("\"model\"\\s*:\\s*\"([a-z0-9_.-]+:[a-z0-9_./-]+)\"");

    private static final Map<String, String> TAG_REPRESENTATIVES = Map.ofEntries(
            Map.entry("minecraft:planks", "minecraft:oak_planks"),
            Map.entry("minecraft:logs", "minecraft:oak_log"),
            Map.entry("minecraft:logs_that_burn", "minecraft:oak_log"),
            Map.entry("minecraft:wooden_slabs", "minecraft:oak_slab"),
            Map.entry("minecraft:wooden_fences", "minecraft:oak_planks"),
            Map.entry("minecraft:wooden_buttons", "minecraft:oak_planks"),
            Map.entry("minecraft:wooden_doors", "minecraft:oak_door"),
            Map.entry("minecraft:wooden_trapdoors", "minecraft:oak_trapdoor"),
            Map.entry("minecraft:wooden_pressure_plates", "minecraft:oak_planks"),
            Map.entry("minecraft:stone_crafting_materials", "minecraft:cobblestone"),
            Map.entry("minecraft:stone_tool_materials", "minecraft:cobblestone"),
            Map.entry("minecraft:coals", "minecraft:coal"),
            Map.entry("minecraft:wool", "minecraft:white_wool"),
            Map.entry("minecraft:sand", "minecraft:sand"),
            Map.entry("minecraft:leaves", "minecraft:oak_leaves"),
            Map.entry("minecraft:flowers", "minecraft:poppy"),
            Map.entry("minecraft:small_flowers", "minecraft:poppy"),
            Map.entry("minecraft:fishes", "minecraft:cod"),
            Map.entry("minecraft:saplings", "minecraft:oak_sapling"),
            Map.entry("minecraft:terracotta", "minecraft:terracotta"),
            Map.entry("minecraft:candles", "minecraft:candle"),
            Map.entry("minecraft:buttons", "minecraft:stone")
    );

    private static final Map<String, String> VANILLA_TEXTURE_ALIASES = Map.ofEntries(
            Map.entry("quartz_block", "block/quartz_block_side"),
            Map.entry("smooth_stone", "block/smooth_stone"),
            Map.entry("furnace", "block/furnace_front"),
            Map.entry("blast_furnace", "block/blast_furnace_front"),
            Map.entry("smoker", "block/smoker_front"),
            Map.entry("crafting_table", "block/crafting_table_front"),
            Map.entry("barrel", "block/barrel_side"),
            Map.entry("hay_block", "block/hay_block_side"),
            Map.entry("bone_block", "block/bone_block_side"),
            Map.entry("oak_log", "block/oak_log"),
            Map.entry("spruce_log", "block/spruce_log"),
            Map.entry("birch_log", "block/birch_log"),
            Map.entry("jungle_log", "block/jungle_log"),
            Map.entry("acacia_log", "block/acacia_log"),
            Map.entry("dark_oak_log", "block/dark_oak_log"),
            Map.entry("grass_block", "block/grass_block_side"),
            Map.entry("glass_pane", "block/glass"),
            Map.entry("iron_bars", "block/iron_bars"),
            Map.entry("magma_block", "block/magma"),
            Map.entry("redstone", "item/redstone"),
            Map.entry("cauldron", "item/cauldron"),
            Map.entry("campfire", "item/campfire"),
            Map.entry("soul_campfire", "item/soul_campfire"),
            Map.entry("flower_pot", "item/flower_pot"),
            Map.entry("item_frame", "item/item_frame"),
            Map.entry("painting", "item/painting"),
            Map.entry("oak_slab", "block/oak_planks"),
            Map.entry("spruce_slab", "block/spruce_planks"),
            Map.entry("stone_slab", "block/stone"),
            Map.entry("cobblestone_slab", "block/cobblestone"),
            Map.entry("brick_slab", "block/bricks"),
            Map.entry("oak_stairs", "block/oak_planks"),
            Map.entry("stone_stairs", "block/stone"),
            Map.entry("oak_fence", "block/oak_planks"),
            Map.entry("chest", "block/oak_planks")
    );

    private static final String[] BLOCK_SUFFIX_FALLBACKS = {"_front", "_side", "_top", "_still", "_on"};

    private final Path basePackDir;
    private final List<Path> addonAssetSources;
    private final ClassLoader resourceClassLoader;
    private final Map<String, BufferedImage> cache = new ConcurrentHashMap<>();
    private final BufferedImage placeholderIcon = createPlaceholderIcon();

    public PreviewIconResolver(Path basePackDir, List<Path> addonAssetSources, ClassLoader resourceClassLoader) {
        this.basePackDir = basePackDir;
        this.addonAssetSources = (addonAssetSources == null) ? List.of() : List.copyOf(addonAssetSources);
        this.resourceClassLoader = Objects.requireNonNullElseGet(resourceClassLoader, PreviewIconResolver.class::getClassLoader);
    }

    /**
     * Resolves an item or tag identifier (e.g. {@code minecraft:iron_ingot}, {@code #minecraft:planks},
     * {@code croppy:stove}) into a normalized 16x16 ARGB {@link BufferedImage}.
     */
    public BufferedImage resolveIcon(String rawIdentifier) {
        if (rawIdentifier == null || rawIdentifier.isBlank()) {
            return placeholderIcon;
        }
        String normalized = rawIdentifier.trim().toLowerCase(Locale.ROOT);
        return cache.computeIfAbsent(normalized, this::loadIconOrFallback);
    }

    /**
     * Resolves an icon if available without falling back to the placeholder image.
     */
    public Optional<BufferedImage> findIcon(String rawIdentifier) {
        if (rawIdentifier == null || rawIdentifier.isBlank()) {
            return Optional.empty();
        }
        BufferedImage resolved = resolveIcon(rawIdentifier);
        return (resolved == placeholderIcon) ? Optional.empty() : Optional.of(resolved);
    }

    private BufferedImage loadIconOrFallback(String normalized) {
        String effective = normalized;
        if (effective.startsWith("#")) {
            String tagKey = effective.substring(1);
            if (!tagKey.contains(":")) {
                tagKey = "minecraft:" + tagKey;
            }
            effective = TAG_REPRESENTATIVES.getOrDefault(tagKey, tagKey);
        }

        String namespace;
        String value;
        int colonIdx = effective.indexOf(':');
        if (colonIdx >= 0) {
            namespace = effective.substring(0, colonIdx);
            value = effective.substring(colonIdx + 1);
        } else {
            namespace = "minecraft";
            value = effective;
        }

        if (value.isBlank()) {
            return placeholderIcon;
        }

        BufferedImage found = "minecraft".equals(namespace)
                ? loadVanillaIcon(value)
                : loadCustomIcon(namespace, value);

        return (found != null) ? normalizeTo16x16(found) : placeholderIcon;
    }

    private BufferedImage loadVanillaIcon(String value) {
        String alias = VANILLA_TEXTURE_ALIASES.get(value);
        if (alias != null) {
            BufferedImage img = readClasspathPng(VANILLA_ICONS_ROOT + alias + ".png");
            if (img != null) {
                return img;
            }
        }

        BufferedImage itemImg = readClasspathPng(VANILLA_ICONS_ROOT + "item/" + value + ".png");
        if (itemImg != null) {
            return itemImg;
        }

        BufferedImage blockImg = readClasspathPng(VANILLA_ICONS_ROOT + "block/" + value + ".png");
        if (blockImg != null) {
            return blockImg;
        }

        for (String suffix : BLOCK_SUFFIX_FALLBACKS) {
            BufferedImage suffixed = readClasspathPng(VANILLA_ICONS_ROOT + "block/" + value + suffix + ".png");
            if (suffixed != null) {
                return suffixed;
            }
        }
        return null;
    }

    private BufferedImage loadCustomIcon(String namespace, String value) {
        // 1. Dedicated 2D item sprite (fastest & sharpest for flat items)
        BufferedImage itemSprite = readPackPng("assets/" + namespace + "/textures/item/" + value + ".png");
        if (itemSprite != null) {
            return itemSprite;
        }

        // 2. Modern 1.21.4+ item definition / model JSON (renders 3D Blockbench models isometrically,
        //    or resolves 2D layer0 textures like croppy:inspector -> croppy:item/inspection_tool)
        BufferedImage fromModel = resolveFromModelJson(namespace, value);
        if (fromModel != null) {
            return fromModel;
        }

        // 3. Direct block/painting texture fallbacks
        String[] fallbackCandidates = {
                "assets/" + namespace + "/textures/block/" + value + ".png",
                "assets/" + namespace + "/textures/block/" + value + "_front.png",
                "assets/" + namespace + "/textures/block/" + value + "_side.png",
                "assets/" + namespace + "/textures/painting/" + value + ".png"
        };
        for (String rel : fallbackCandidates) {
            BufferedImage img = readPackPng(rel);
            if (img != null) {
                return img;
            }
        }
        return null;
    }

    private BufferedImage resolveFromModelJson(String namespace, String value) {
        // First check modern 1.21.4+ item definition assets/<ns>/items/<value>.json -> model path
        String itemDefJson = readPackText("assets/" + namespace + "/items/" + value + ".json");
        if (itemDefJson != null) {
            Matcher itemMatcher = ITEM_MODEL_REF_PATTERN.matcher(itemDefJson);
            while (itemMatcher.find()) {
                String modelRef = itemMatcher.group(1).trim();
                int idx = modelRef.indexOf(':');
                if (idx > 0) {
                    String modelNs = modelRef.substring(0, idx);
                    String modelPath = modelRef.substring(idx + 1);
                    BufferedImage fromTargetModel = resolveTextureFromModelPath(
                            "assets/" + modelNs + "/models/" + modelPath + ".json"
                    );
                    if (fromTargetModel != null) {
                        return fromTargetModel;
                    }
                    // Also check direct texture at the same relative path (e.g. item/inspection_tool)
                    BufferedImage directTex = readPackPng("assets/" + modelNs + "/textures/" + modelPath + ".png");
                    if (directTex != null) {
                        return directTex;
                    }
                }
            }
        }

        String[] modelPaths = {
                "assets/" + namespace + "/models/item/" + value + ".json",
                "assets/" + namespace + "/models/block/" + value + ".json"
        };
        for (String modelRel : modelPaths) {
            BufferedImage img = resolveTextureFromModelPath(modelRel);
            if (img != null) {
                return img;
            }
        }
        return null;
    }

    private BufferedImage resolveTextureFromModelPath(String modelRel) {
        String json = readPackText(modelRel);
        if (json == null) {
            return null;
        }

        // If this is a 3D Blockbench/Minecraft model with elements, render an isometric 3D icon
        // so UV atlas sheets (e.g. cooking_pot.png, skillet.png) never appear as scrambled flat squares.
        BufferedImage isometric = ModelIsometricRenderer.render(json, this::loadTextureReference);
        if (isometric != null) {
            return isometric;
        }

        Matcher matcher = MODEL_TEXTURE_PATTERN.matcher(json);
        while (matcher.find()) {
            String ref = matcher.group(1).trim();
            if (ref.isEmpty() || ref.startsWith("#")) {
                continue;
            }
            BufferedImage img = loadTextureReference(ref);
            if (img != null) {
                return img;
            }
        }
        return null;
    }

    private BufferedImage loadTextureReference(String ref) {
        if (ref == null || ref.isBlank()) {
            return null;
        }
        String texNs;
        String texPath;
        int idx = ref.indexOf(':');
        if (idx >= 0) {
            texNs = ref.substring(0, idx).trim();
            texPath = ref.substring(idx + 1).trim();
        } else {
            texNs = "minecraft";
            texPath = ref.trim();
        }
        if (texPath.endsWith(".png")) {
            texPath = texPath.substring(0, texPath.length() - 4);
        }
        return "minecraft".equals(texNs)
                ? readClasspathPng(VANILLA_ICONS_ROOT + texPath + ".png")
                : readPackPng("assets/" + texNs + "/textures/" + texPath + ".png");
    }

    private BufferedImage readPackPng(String relativePath) {
        // Check addon sources in reverse order (last overlay wins), then base pack
        for (int i = addonAssetSources.size() - 1; i >= 0; i--) {
            Path candidate = addonAssetSources.get(i).resolve(relativePath);
            BufferedImage img = readFilePng(candidate);
            if (img != null) {
                return img;
            }
        }
        if (basePackDir != null) {
            return readFilePng(basePackDir.resolve(relativePath));
        }
        return null;
    }

    private String readPackText(String relativePath) {
        for (int i = addonAssetSources.size() - 1; i >= 0; i--) {
            Path candidate = addonAssetSources.get(i).resolve(relativePath);
            if (Files.isRegularFile(candidate)) {
                try {
                    return Files.readString(candidate, StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                }
            }
        }
        if (basePackDir != null) {
            Path candidate = basePackDir.resolve(relativePath);
            if (Files.isRegularFile(candidate)) {
                try {
                    return Files.readString(candidate, StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                }
            }
        }
        return null;
    }

    private static BufferedImage readFilePng(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException ignored) {
            return null;
        }
    }

    private BufferedImage readClasspathPng(String resourcePath) {
        try (InputStream in = resourceClassLoader.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return null;
            }
            return ImageIO.read(in);
        } catch (IOException ignored) {
            return null;
        }
    }

    static BufferedImage normalizeTo16x16(BufferedImage source) {
        BufferedImage frame = source;
        // Crop animated vertical sprite strips (e.g. 16x32, 16x64) to their top square frame
        if (source.getHeight() > source.getWidth() && source.getHeight() % source.getWidth() == 0) {
            frame = source.getSubimage(0, 0, source.getWidth(), source.getWidth());
        }
        if (frame.getWidth() == ICON_SIZE && frame.getHeight() == ICON_SIZE
                && frame.getType() == BufferedImage.TYPE_INT_ARGB) {
            return frame;
        }
        BufferedImage scaled = new BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scaled.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(frame, 0, 0, ICON_SIZE, ICON_SIZE, null);
        } finally {
            g.dispose();
        }
        return scaled;
    }

    static BufferedImage createPlaceholderIcon() {
        BufferedImage img = new BufferedImage(ICON_SIZE, ICON_SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(new Color(0x6E, 0x6E, 0x6E, 0xFF));
            g.fillRect(2, 2, 12, 12);
            g.setColor(new Color(0x3A, 0x3A, 0x3A, 0xFF));
            g.drawRect(2, 2, 11, 11);
            // Tiny crisp "?" mark in pixel art
            g.setColor(new Color(0xF0, 0xE6, 0x8C, 0xFF));
            g.fillRect(6, 4, 4, 1);
            g.fillRect(5, 5, 1, 1);
            g.fillRect(10, 5, 1, 2);
            g.fillRect(8, 7, 2, 1);
            g.fillRect(7, 8, 1, 2);
            g.fillRect(7, 11, 1, 1);
        } finally {
            g.dispose();
        }
        return img;
    }

    /**
     * Convenience overload accepting a domain {@link Key}.
     */
    public BufferedImage resolveIcon(Key key) {
        return (key == null) ? placeholderIcon : resolveIcon(key.asString());
    }
}
