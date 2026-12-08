package dev.darkblade.croppy.platform.paper.item;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.item.EditableItemField;
import dev.darkblade.croppy.api.item.PdcTagType;
import dev.darkblade.croppy.api.item.PdcTagValue;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.core.item.DefaultItemMetadataRegistry;
import dev.darkblade.croppy.core.item.DefaultItemRegistry;
import dev.darkblade.croppy.core.item.DurabilityMetadataContributor;
import dev.darkblade.croppy.platform.paper.watering.WateringCanMetadataContributor;
import dev.darkblade.croppy.platform.paper.watering.WateringCanTier;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class WateringCanAndTypedPdcTest {

    @Test
    void wateringCanContributorRoundTripsWaterUsesTierAndLore() {
        WateringCanMetadataContributor contributor = new WateringCanMetadataContributor(null);
        Key key = Key.of("croppy", "copper_can");

        Map<String, PdcTagValue> pdcTags = Map.of(
                WateringCanMetadataContributor.PDC_TIER, PdcTagValue.ofString("copper"),
                WateringCanMetadataContributor.PDC_WATER_USES, PdcTagValue.ofInt(12),
                WateringCanMetadataContributor.PDC_WATER_LEVEL, PdcTagValue.ofInt(12)
        );
        Map<String, Object> extracted = contributor.deserializeTypedMetadata(key, pdcTags);
        assertEquals("copper", extracted.get(WateringCanMetadataContributor.PROP_TIER));
        assertEquals(12, extracted.get(WateringCanMetadataContributor.PROP_WATER_USES));

        StoredItem stored = new StoredItem(key, 1, 0, extracted);
        assertTrue(contributor.supports(stored));

        Map<String, PdcTagValue> serialized = contributor.serializeTypedMetadata(stored);
        assertEquals(PdcTagType.STRING, serialized.get(WateringCanMetadataContributor.PDC_TIER).type());
        assertEquals(PdcTagType.INTEGER, serialized.get(WateringCanMetadataContributor.PDC_WATER_USES).type());
        assertEquals(12, serialized.get(WateringCanMetadataContributor.PDC_WATER_USES).asInt());
        assertEquals(12, serialized.get(WateringCanMetadataContributor.PDC_WATER_LEVEL).asInt());

        List<String> lore = contributor.formatLore(stored);
        assertEquals(4, lore.size());
        assertTrue(lore.get(1).contains("12/"));

        List<EditableItemField> fields = contributor.getEditableFields(stored);
        assertEquals(2, fields.size());

        Optional<StoredItem> edited = contributor.applyFieldEdit(stored, WateringCanMetadataContributor.FIELD_WATER_USES, 5);
        assertTrue(edited.isPresent());
        assertEquals(5, edited.get().properties().get(WateringCanMetadataContributor.PROP_WATER_USES));
    }

    @Test
    void itemFactoryAppliesTypedPdcTagsFromContributors() {
        DefaultItemRegistry itemReg = new DefaultItemRegistry();
        DefaultItemMetadataRegistry metaReg = new DefaultItemMetadataRegistry();
        metaReg.register(new DurabilityMetadataContributor());
        metaReg.register(new WateringCanMetadataContributor(null));

        ItemFactory factory = new ItemFactory(null, itemReg, metaReg, null);

        Map<NamespacedKey, Object> pdcStore = new LinkedHashMap<>();
        ItemMeta meta = createTypedMetaProxy(pdcStore);

        StoredItem stored = new StoredItem(
                Key.of("croppy", "copper_can"),
                1,
                2,
                Map.of(
                        WateringCanMetadataContributor.PROP_TIER, WateringCanTier.COPPER.id(),
                        WateringCanMetadataContributor.PROP_WATER_USES, 7,
                        DurabilityMetadataContributor.PROP_DURABILITY, 33
                )
        );

        factory.applyStoredMetadataToMeta(meta, stored);

        assertEquals(2, pdcStore.get(new NamespacedKey("croppy", "quality")));
        assertEquals("copper", pdcStore.get(new NamespacedKey("croppy", "watering_can_tier")));
        assertEquals(7, pdcStore.get(new NamespacedKey("croppy", "water_uses")));
        assertEquals(7, pdcStore.get(new NamespacedKey("croppy", "water_level")));
        assertEquals(33, pdcStore.get(new NamespacedKey("croppy", "durability")));

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Map<String, PdcTagValue> readBack = ItemFactory.readTypedPdcTags(pdc);
        assertEquals(PdcTagValue.ofInt(7), readBack.get("croppy:water_uses"));
        assertEquals(PdcTagValue.ofInt(33), readBack.get("croppy:durability"));
        assertEquals(PdcTagValue.ofString("copper"), readBack.get("croppy:watering_can_tier"));
    }

    private static ItemMeta createTypedMetaProxy(Map<NamespacedKey, Object> pdcStore) {
        PersistentDataContainer pdc = (PersistentDataContainer) Proxy.newProxyInstance(
                PersistentDataContainer.class.getClassLoader(),
                new Class<?>[]{PersistentDataContainer.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "set" -> {
                            pdcStore.put((NamespacedKey) args[0], args[2]);
                            return null;
                        }
                        case "get" -> {
                            Object v = pdcStore.get(args[0]);
                            PersistentDataType<?, ?> type = (PersistentDataType<?, ?>) args[1];
                            if (v == null) return null;
                            if (type.getComplexType().isInstance(v)) {
                                return v;
                            }
                            return null;
                        }
                        case "has" -> {
                            Object v = pdcStore.get(args[0]);
                            if (args.length == 1) return v != null;
                            PersistentDataType<?, ?> type = (PersistentDataType<?, ?>) args[1];
                            return v != null && type.getComplexType().isInstance(v);
                        }
                        case "getKeys" -> {
                            return pdcStore.keySet();
                        }
                        default -> {
                            return null;
                        }
                    }
                }
        );
        final List<Component>[] loreHolder = new List[]{null};
        return (ItemMeta) Proxy.newProxyInstance(
                ItemMeta.class.getClassLoader(),
                new Class<?>[]{ItemMeta.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getPersistentDataContainer" -> {
                            return pdc;
                        }
                        case "lore" -> {
                            if (args != null && args.length == 1) {
                                loreHolder[0] = (List<Component>) args[0];
                                return null;
                            }
                            return loreHolder[0];
                        }
                        default -> {
                            return null;
                        }
                    }
                }
        );
    }
}
