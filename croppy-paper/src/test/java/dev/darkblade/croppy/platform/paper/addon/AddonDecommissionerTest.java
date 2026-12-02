package dev.darkblade.croppy.platform.paper.addon;

import dev.darkblade.croppy.api.addon.AddonDescription;
import dev.darkblade.croppy.api.addon.CroppyAddon;
import dev.darkblade.croppy.api.growth.GrowthModifier;
import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.ItemDefinition;
import dev.darkblade.croppy.api.logging.NoOpCroppyLogger;
import dev.darkblade.croppy.api.menu.MenuDefinition;
import dev.darkblade.croppy.api.species.CropRequirements;
import dev.darkblade.croppy.api.species.RotationMode;
import dev.darkblade.croppy.api.species.SpatialFootprint;
import dev.darkblade.croppy.api.species.Species;
import dev.darkblade.croppy.core.CroppyCore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class AddonDecommissionerTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Decommission executes 5-phase cleanup and purges domain registries")
    void testDecommissionPhases() throws Exception {
        AddonDescription desc = new AddonDescription(
                "test-addon", "Test Addon", "1.0", "test_addon", Optional.of("dummy.Main"), List.of(), "", List.of(), List.of()
        );

        CroppyCore core = new CroppyCore();
        core.initialize();

        PaperAddonContext context = new PaperAddonContext(desc, tempDir, NoOpCroppyLogger.INSTANCE, null, core);

        // Register domain items and species under addon
        Key itemKey = Key.of("test_addon", "wand");
        ItemDefinition item = new ItemDefinition(itemKey, "tools", "minecraft:stick", 0, null, "Wand", List.of(), Map.of());
        core.getItemRegistry().register(item);
        context.trackItem(itemKey);

        Key speciesKey = Key.of("test_addon", "moon_crop");
        Species species = new Species() {
            @Override public Key getKey() { return speciesKey; }
            @Override public String getName() { return "Moon Crop"; }
            @Override public dev.darkblade.croppy.api.species.CropDisplay getDisplay() {
                return new dev.darkblade.croppy.api.species.CropDisplay("vanilla", "minecraft:wheat", "minecraft:wheat_seeds");
            }
            @Override public List<dev.darkblade.croppy.api.species.StageDefinition> getStages() { return List.of(); }
            @Override public dev.darkblade.croppy.api.species.CropRequirements getRequirements() { return new dev.darkblade.croppy.api.species.CropRequirements(0, 0); }
            @Override public dev.darkblade.croppy.api.species.HarvestDefinition getHarvest() { return null; }
        };
        core.getSpeciesRegistry().register(species);
        context.trackSpecies(speciesKey);

        Key menuKey = Key.of("test_addon", "custom_menu");
        MenuDefinition menu = new MenuDefinition(
                menuKey,
                "Custom Menu",
                1,
                List.of("123456789"),
                Map.of(),
                Map.of()
        );
        core.getMenuRegistry().register(menu);
        context.trackMenu(menuKey);

        Key interactionKey = Key.of("test_addon", "click_station");
        dev.darkblade.croppy.api.interaction.InteractionDefinition interaction = new dev.darkblade.croppy.api.interaction.InteractionDefinition(
                interactionKey,
                Optional.empty(),
                Optional.empty(),
                dev.darkblade.croppy.api.interaction.InteractionTrigger.RIGHT_CLICK,
                Optional.empty(),
                Optional.empty(),
                false,
                List.of(),
                List.of(),
                10
        );
        core.getInteractionRegistry().register(interaction);
        context.trackInteraction(interactionKey);

        GrowthModifier modifier = ctx -> 1.5;
        core.getGrowthEngine().addModifier(modifier);
        context.trackGrowthModifier(modifier);

        Key consumeKey = Key.of("test_addon", "sparkle");
        context.getConsumeEffectRegistry().register(new dev.darkblade.croppy.api.consumable.ConsumeEffectHandler() {
            @Override public Key getKey() { return consumeKey; }
            @Override public void apply(dev.darkblade.croppy.api.consumable.ConsumeExecutionContext ctx, Map<String, Object> params) {}
        });

        Key statusKey = Key.of("test_addon", "caffeinated");
        context.getStatusEffectRegistry().register(new dev.darkblade.croppy.api.effect.CustomStatusEffect() {
            @Override public Key getKey() { return statusKey; }
        });
        java.util.UUID playerUuid = java.util.UUID.randomUUID();
        context.getPlayerEffectService().apply(playerUuid, statusKey, 200L, 0);
        assertTrue(core.getPlayerEffectService().hasEffect(playerUuid, statusKey));

        AtomicBoolean onDisableCalled = new AtomicBoolean(false);
        CroppyAddon addon = new CroppyAddon() {
            @Override
            public void onEnable(dev.darkblade.croppy.api.addon.AddonContext ctx) {}

            @Override
            public void onDisable(dev.darkblade.croppy.api.addon.AddonContext ctx) {
                onDisableCalled.set(true);
            }
        };

        AddonClassLoader classLoader = new AddonClassLoader(new URL[0], ClassLoader.getPlatformClassLoader(), desc);

        // Execute decommission with isUnload = true
        AddonDecommissioner.decommission(addon, context, classLoader, core, NoOpCroppyLogger.INSTANCE, true);

        // Phase 1 verification
        assertTrue(onDisableCalled.get());

        // Phase 3 verification
        assertTrue(context.getManagedExecutor().isShutdown());

        // Phase 4 verification
        assertFalse(core.getItemRegistry().contains(itemKey));
        assertFalse(core.getSpeciesRegistry().contains(speciesKey));
        assertFalse(core.getMenuRegistry().contains(menuKey));
        assertFalse(core.getInteractionRegistry().contains(interactionKey));
        assertFalse(core.getConsumeEffectRegistry().contains(consumeKey));
        assertFalse(core.getStatusEffectRegistry().contains(statusKey));
        assertFalse(core.getPlayerEffectService().hasEffect(playerUuid, statusKey));

        // Phase 5 verification: classloader closed
        assertTrue(classLoader.getDependencyLoaders().isEmpty());
        assertThrows(ClassNotFoundException.class, () -> classLoader.findClassLocally("com.example.Test"));
    }

    @Test
    @DisplayName("Decommissioning continues gracefully if onDisable throws exception")
    void testFaultTolerantDecommission() {
        AddonDescription desc = new AddonDescription(
                "faulty-addon", "Faulty Addon", "1.0", "faulty", Optional.of("dummy.Main"), List.of(), "", List.of(), List.of()
        );

        CroppyCore core = new CroppyCore();
        core.initialize();

        PaperAddonContext context = new PaperAddonContext(desc, tempDir, NoOpCroppyLogger.INSTANCE, null, core);
        Key itemKey = Key.of("faulty", "bad_item");
        ItemDefinition item = new ItemDefinition(itemKey, "misc", "minecraft:dirt", 0, null, "Bad", List.of(), Map.of());
        core.getItemRegistry().register(item);
        context.trackItem(itemKey);

        CroppyAddon faultyAddon = new CroppyAddon() {
            @Override
            public void onEnable(dev.darkblade.croppy.api.addon.AddonContext ctx) {}

            @Override
            public void onDisable(dev.darkblade.croppy.api.addon.AddonContext ctx) {
                throw new RuntimeException("Simulated onDisable failure");
            }
        };

        // Should not rethrow exception, but proceed to subsequent phases
        assertDoesNotThrow(() ->
                AddonDecommissioner.decommission(faultyAddon, context, null, core, NoOpCroppyLogger.INSTANCE, false));

        // Registry should still be purged
        assertFalse(core.getItemRegistry().contains(itemKey));
    }

    @Test
    @DisplayName("Decommission purges addon localization namespace without affecting core or other addons")
    void testDecommissionPurgesLocalizationNamespace() {
        AddonDescription desc = new AddonDescription(
                "i18n-addon", "I18n Addon", "1.0", "i18n_addon", Optional.empty(), List.of(), "", List.of(), List.of()
        );

        CroppyCore core = new CroppyCore();
        core.initialize();

        var catalog = new dev.darkblade.croppy.core.i18n.DefaultMessageCatalog();
        catalog.setCatalogs(Map.of(dev.darkblade.croppy.api.i18n.LocaleRef.EN_US, Map.of("core.key", "Core")));
        catalog.setNamespaceCatalogs("i18n_addon", Map.of(dev.darkblade.croppy.api.i18n.LocaleRef.EN_US, Map.of("addon.key", "Addon")));

        PaperAddonContext context = new PaperAddonContext(desc, tempDir, NoOpCroppyLogger.INSTANCE, null, core);
        context.setLocalization(catalog, dev.darkblade.croppy.api.i18n.AddonTranslations.empty("i18n_addon"),
                dev.darkblade.croppy.api.i18n.AddonMessenger.noOp());

        AddonDecommissioner.decommission(null, context, null, core, NoOpCroppyLogger.INSTANCE, false);

        assertTrue(catalog.getTemplate(dev.darkblade.croppy.api.i18n.LocaleRef.EN_US, dev.darkblade.croppy.api.i18n.MessageKey.of("core.key")).isPresent());
        assertTrue(catalog.getTemplate(dev.darkblade.croppy.api.i18n.LocaleRef.EN_US, dev.darkblade.croppy.api.i18n.MessageKey.of("i18n_addon", "addon.key")).isEmpty());
    }
}
