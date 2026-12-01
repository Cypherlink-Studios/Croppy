package dev.darkblade.croppy.core.storage;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.process.ProcessInstance;
import dev.darkblade.croppy.api.process.ProcessState;
import dev.darkblade.croppy.api.station.StationDefinition;
import dev.darkblade.croppy.api.station.StationInstance;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.DisplayComponent;
import dev.darkblade.croppy.api.station.component.HeatSourceComponent;
import dev.darkblade.croppy.api.station.component.MultiSlotComponent;
import dev.darkblade.croppy.api.station.component.ProcessComponent;
import dev.darkblade.croppy.api.station.component.StationSlotState;
import dev.darkblade.croppy.api.station.component.StorageComponent;
import dev.darkblade.croppy.api.station.component.ThermalComponent;
import dev.darkblade.croppy.api.variable.DataTypeRegistry;
import dev.darkblade.croppy.api.variable.TypedVariableStore;
import dev.darkblade.croppy.api.world.BlockPosition;
import dev.darkblade.croppy.core.process.DefaultProcessInstance;
import dev.darkblade.croppy.core.station.DefaultStationInstance;
import dev.darkblade.croppy.core.station.component.DefaultDisplayComponent;
import dev.darkblade.croppy.core.station.component.DefaultHeatSourceComponent;
import dev.darkblade.croppy.core.station.component.DefaultMultiSlotComponent;
import dev.darkblade.croppy.core.station.component.DefaultProcessComponent;
import dev.darkblade.croppy.core.station.component.DefaultStorageComponent;
import dev.darkblade.croppy.core.station.component.DefaultThermalComponent;
import dev.darkblade.croppy.core.variable.DefaultDataTypeRegistry;
import dev.darkblade.croppy.core.variable.DefaultTypedVariableStore;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Compact binary serializer/deserializer for spatial station instances.
 */
public final class StationBinaryCodec {

    private static final int MAGIC = 0x53544154; // 'STAT'
    public static final int CURRENT_VERSION = 7;
    private static final byte TAG_STRING = 1;
    private static final byte TAG_INT = 2;
    private static final byte TAG_LONG = 3;
    private static final byte TAG_DOUBLE = 4;
    private static final byte TAG_BOOLEAN = 5;
    private static final DataTypeRegistry DEFAULT_DATA_TYPE_REGISTRY = new DefaultDataTypeRegistry();

    private StationBinaryCodec() {}

    /**
     * Serializes a collection of station instances into a binary byte array.
     *
     * @param stations stations to serialize
     * @return byte array
     */
    public static byte[] serialize(Collection<StationInstance> stations) {
        if (stations == null || stations.isEmpty()) {
            return new byte[0];
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(baos)) {
            out.writeInt(MAGIC);
            out.writeInt(CURRENT_VERSION);
            out.writeInt(stations.size());

            for (StationInstance station : stations) {
                // Core identifier & position
                out.writeUTF(station.getStationKey().asString());
                BlockPosition pos = station.getPosition();
                out.writeUTF(pos.worldName());
                out.writeInt(pos.x());
                out.writeInt(pos.y());
                out.writeInt(pos.z());
                out.writeFloat(station.getYaw()); // Version 4+

                // 1. Storage Component
                Optional<StorageComponent> storageOpt = station.getComponent(StorageComponent.class);
                out.writeBoolean(storageOpt.isPresent());
                if (storageOpt.isPresent()) {
                    StorageComponent storage = storageOpt.get();
                    List<StoredItem> inputs = storage.getInputs();
                    out.writeInt(inputs.size());
                    for (StoredItem item : inputs) {
                        out.writeUTF(item.itemKey().asString());
                        out.writeInt(item.amount());
                        out.writeInt(item.quality());
                        writeScalarMap(out, item.properties());
                    }

                    List<StoredItem> outputs = storage.getOutputs();
                    out.writeInt(outputs.size());
                    for (StoredItem item : outputs) {
                        out.writeUTF(item.itemKey().asString());
                        out.writeInt(item.amount());
                        out.writeInt(item.quality());
                        writeScalarMap(out, item.properties());
                    }
                }

                // 2. Process Component
                Optional<ProcessComponent> processOpt = station.getComponent(ProcessComponent.class);
                boolean hasActiveProcess = processOpt.isPresent() && processOpt.get().hasActiveProcess();
                out.writeBoolean(hasActiveProcess);
                if (hasActiveProcess) {
                    ProcessInstance process = processOpt.get().getActiveProcess().orElseThrow();
                    out.writeUTF(process.getProcessKey().asString());
                    out.writeUTF(process.getState().name());
                    out.writeInt(process.getCurrentPhaseIndex());
                    out.writeLong(process.getPhaseElapsedTicks());
                    out.writeLong(process.getTotalElapsedTicks());
                    writeScalarMap(out, process.getContextVariables());
                }

                // 3. Display Component
                Optional<DisplayComponent> displayOpt = station.getComponent(DisplayComponent.class);
                out.writeBoolean(displayOpt.isPresent());
                if (displayOpt.isPresent()) {
                    DisplayComponent display = displayOpt.get();
                    Optional<Key> itemKey = display.getDisplayedItem();
                    out.writeBoolean(itemKey.isPresent());
                    if (itemKey.isPresent()) {
                        out.writeUTF(itemKey.get().asString());
                    }
                    out.writeUTF(display.getStatusText());
                }

                // 4. Thermal Component
                Optional<ThermalComponent> thermalOpt = station.getComponent(ThermalComponent.class);
                out.writeBoolean(thermalOpt.isPresent());
                if (thermalOpt.isPresent()) {
                    ThermalComponent thermal = thermalOpt.get();
                    out.writeDouble(thermal.getTemperature());
                    out.writeDouble(thermal.getTargetTemperature());
                    out.writeBoolean(thermal.isHeated());
                }

                // 5. Heat Source Component (version 3+)
                Optional<HeatSourceComponent> heatSourceOpt = station.getComponent(HeatSourceComponent.class);
                out.writeBoolean(heatSourceOpt.isPresent());
                if (heatSourceOpt.isPresent()) {
                    HeatSourceComponent heatSource = heatSourceOpt.get();
                    out.writeBoolean(heatSource.isActive());
                    out.writeDouble(heatSource.getTargetTemperature());
                    out.writeDouble(heatSource.getOutputTemperature());
                    out.writeLong(heatSource.getBurnTicksRemaining());
                    out.writeLong(heatSource.getMaxBurnTicks());
                    out.writeDouble(heatSource.getMinTemperature());
                    out.writeDouble(heatSource.getMaxTemperature());
                    out.writeDouble(heatSource.getHeatingRate());
                    out.writeDouble(heatSource.getCoolingRate());
                    out.writeDouble(heatSource.getFuelBurnMultiplier());
                }

                // 6. Typed Variable Store (version 5+)
                Optional<TypedVariableStore> varStoreOpt = station.getVariableStore();
                boolean hasVariables = varStoreOpt.isPresent() && !varStoreOpt.get().isEmpty();
                out.writeBoolean(hasVariables);
                if (hasVariables) {
                    VariableStoreBinaryCodec.write(out, varStoreOpt.get());
                }

                // 7. Multi-Slot Component (version 7+)
                Optional<MultiSlotComponent> multiSlotOpt = station.getComponent(MultiSlotComponent.class);
                out.writeBoolean(multiSlotOpt.isPresent());
                if (multiSlotOpt.isPresent()) {
                    MultiSlotComponent multiSlot = multiSlotOpt.get();
                    List<StationSlotState> slots = multiSlot.getSlots();
                    out.writeInt(slots.size());
                    for (StationSlotState slot : slots) {
                        Optional<StoredItem> itemOpt = slot.getItem();
                        out.writeBoolean(itemOpt.isPresent());
                        if (itemOpt.isPresent()) {
                            StoredItem item = itemOpt.get();
                            out.writeUTF(item.itemKey().asString());
                            out.writeInt(item.amount());
                            out.writeInt(item.quality());
                            writeScalarMap(out, item.properties());
                        }
                        out.writeLong(slot.getElapsedTicks());
                        out.writeUTF(slot.getPhase());
                        writeScalarMap(out, slot.getAttributes());
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to serialize station collection", e);
        }

        return baos.toByteArray();
    }

    /**
     * Deserializes binary data into a list of station instances using the default data type registry.
     *
     * @param data             binary data bytes
     * @param definitionLookup function resolving definitions for keys
     * @return list of restored station instances
     */
    public static List<StationInstance> deserialize(byte[] data, Function<Key, Optional<StationDefinition>> definitionLookup) {
        return deserialize(data, definitionLookup, DEFAULT_DATA_TYPE_REGISTRY);
    }

    /**
     * Deserializes binary data into a list of station instances using the provided data type registry.
     *
     * @param data             binary data bytes
     * @param definitionLookup function resolving definitions for keys
     * @param dataTypeRegistry registry resolving custom and standard data types
     * @return list of restored station instances
     */
    public static List<StationInstance> deserialize(
            byte[] data,
            Function<Key, Optional<StationDefinition>> definitionLookup,
            DataTypeRegistry dataTypeRegistry
    ) {
        return deserialize(data, definitionLookup, dataTypeRegistry, null);
    }

    /**
     * Deserializes binary data into a list of station instances using the provided data type registry
     * and optional stack-size resolver for restored station storage.
     *
     * @param data                 binary data bytes
     * @param definitionLookup     function resolving definitions for keys
     * @param dataTypeRegistry     registry resolving custom and standard data types
     * @param maxStackSizeResolver optional stack-size resolver attached to restored storage components
     * @return list of restored station instances
     */
    public static List<StationInstance> deserialize(
            byte[] data,
            Function<Key, Optional<StationDefinition>> definitionLookup,
            DataTypeRegistry dataTypeRegistry,
            ToIntFunction<StoredItem> maxStackSizeResolver
    ) {
        if (data == null || data.length == 0) {
            return Collections.emptyList();
        }
        DataTypeRegistry effectiveRegistry = (dataTypeRegistry != null) ? dataTypeRegistry : DEFAULT_DATA_TYPE_REGISTRY;

        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int magic = in.readInt();
            if (magic != MAGIC) {
                throw new IllegalArgumentException("Invalid binary station header: " + Integer.toHexString(magic));
            }
            int version = in.readInt();
            if (version < 1 || version > CURRENT_VERSION) {
                throw new IllegalArgumentException("Unsupported binary station data version: " + version);
            }

            int count = in.readInt();
            List<StationInstance> list = new ArrayList<>(count);

            for (int i = 0; i < count; i++) {
                Key stationKey = Key.parse(in.readUTF());
                String world = in.readUTF();
                int x = in.readInt();
                int y = in.readInt();
                int z = in.readInt();
                float yaw = (version >= 4) ? in.readFloat() : 0.0f;
                BlockPosition pos = new BlockPosition(world, x, y, z);

                Optional<StationDefinition> defOpt = definitionLookup.apply(stationKey);
                if (defOpt.isEmpty()) {
                    // Definition no longer exists, skip restoring invalid station
                    skipPayload(in, version);
                    continue;
                }
                StationDefinition def = defOpt.get();
                DefaultStationInstance station = new DefaultStationInstance(stationKey, pos, def, yaw);

                // 1. Storage
                boolean hasStorage = in.readBoolean();
                if (hasStorage) {
                    DefaultStorageComponent storage = new DefaultStorageComponent(
                            def.inputCapacity(), def.outputCapacity(), maxStackSizeResolver);
                    int inputCount = in.readInt();
                    for (int j = 0; j < inputCount; j++) {
                        Key itemKey = Key.parse(in.readUTF());
                        int amount = in.readInt();
                        int quality = in.readInt();
                        Map<String, Object> props = (version >= 6) ? readScalarMap(in) : Map.of();
                        storage.addInput(new StoredItem(itemKey, amount, quality, props));
                    }
                    int outputCount = in.readInt();
                    for (int j = 0; j < outputCount; j++) {
                        Key itemKey = Key.parse(in.readUTF());
                        int amount = in.readInt();
                        int quality = in.readInt();
                        Map<String, Object> props = (version >= 6) ? readScalarMap(in) : Map.of();
                        storage.addOutput(new StoredItem(itemKey, amount, quality, props));
                    }
                    station.setComponent(StorageComponent.class, storage);
                }

                // 2. Process
                boolean hasProcess = in.readBoolean();
                if (hasProcess) {
                    Key processKey = Key.parse(in.readUTF());
                    ProcessState state = ProcessState.valueOf(in.readUTF());
                    int phaseIndex = in.readInt();
                    long phaseTicks = in.readLong();
                    long totalTicks = in.readLong();
                    DefaultProcessInstance process = new DefaultProcessInstance(processKey, state, phaseIndex, phaseTicks, totalTicks);
                    if (version >= 6) {
                        readScalarMap(in).forEach(process::setContextVariable);
                    }
                    station.setComponent(ProcessComponent.class, new DefaultProcessComponent(process));
                } else {
                    station.setComponent(ProcessComponent.class, new DefaultProcessComponent());
                }

                // 3. Display
                boolean hasDisplay = in.readBoolean();
                if (hasDisplay) {
                    DefaultDisplayComponent display = new DefaultDisplayComponent();
                    boolean hasItem = in.readBoolean();
                    if (hasItem) {
                        display.setDisplayedItem(Key.parse(in.readUTF()));
                    }
                    display.setStatusText(in.readUTF());
                    display.setDirty(false);
                    station.setComponent(DisplayComponent.class, display);
                }

                // 4. Thermal Component (version 2+)
                if (version >= 2) {
                    boolean hasThermal = in.readBoolean();
                    if (hasThermal) {
                        double temp = in.readDouble();
                        double targetTemp = in.readDouble();
                        boolean heated = in.readBoolean();
                        station.setComponent(ThermalComponent.class, new DefaultThermalComponent(temp, targetTemp, heated));
                    }
                }

                // 5. Heat Source Component (version 3+)
                if (version >= 3) {
                    boolean hasHeatSource = in.readBoolean();
                    if (hasHeatSource) {
                        boolean active = in.readBoolean();
                        double targetTemp = in.readDouble();
                        double outputTemp = in.readDouble();
                        long burnTicks = in.readLong();
                        long maxBurnTicks = in.readLong();
                        double minTemp = in.readDouble();
                        double maxTemp = in.readDouble();
                        double heatingRate = in.readDouble();
                        double coolingRate = in.readDouble();
                        double fuelMult = in.readDouble();
                        station.setComponent(HeatSourceComponent.class, new DefaultHeatSourceComponent(
                                active, targetTemp, outputTemp, burnTicks, maxBurnTicks, minTemp, maxTemp, heatingRate, coolingRate, fuelMult
                        ));
                    }
                }

                // 6. Typed Variable Store (version 5+)
                if (version >= 5) {
                    boolean hasVariables = in.readBoolean();
                    if (hasVariables) {
                        VariableStoreBinaryCodec.read(in, station.ensureVariableStore(), effectiveRegistry);
                    }
                }
                if (!def.defaultVariables().isEmpty()) {
                    ((DefaultTypedVariableStore) station.ensureVariableStore())
                            .initializeFromSpecs(def.defaultVariables(), effectiveRegistry);
                }

                // 7. Multi-Slot Component (version 7+)
                if (version >= 7) {
                    boolean hasMultiSlot = in.readBoolean();
                    if (hasMultiSlot) {
                        int slotCount = in.readInt();
                        DefaultMultiSlotComponent multiSlot = new DefaultMultiSlotComponent(Math.max(1, slotCount));
                        for (int s = 0; s < slotCount; s++) {
                            boolean hasSlotItem = in.readBoolean();
                            StoredItem slotItem = null;
                            if (hasSlotItem) {
                                Key itemKey = Key.parse(in.readUTF());
                                int amount = in.readInt();
                                int quality = in.readInt();
                                Map<String, Object> props = readScalarMap(in);
                                slotItem = new StoredItem(itemKey, amount, quality, props);
                            }
                            long elapsed = in.readLong();
                            String phase = in.readUTF();
                            Map<String, Object> attrs = readScalarMap(in);
                            final StoredItem finalItem = slotItem;
                            multiSlot.getSlot(s).ifPresent(slot -> {
                                slot.setItem(finalItem);
                                slot.setElapsedTicks(elapsed);
                                slot.setPhase(phase);
                                attrs.forEach(slot::setAttribute);
                            });
                        }
                        multiSlot.setDirty(multiSlot.hasAnyItems());
                        station.setComponent(MultiSlotComponent.class, multiSlot);
                    }
                }

                list.add(station);
            }

            return list;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to deserialize station data", e);
        }
    }

    private static void skipPayload(DataInputStream in, int version) throws IOException {
        boolean hasStorage = in.readBoolean();
        if (hasStorage) {
            int inCount = in.readInt();
            for (int i = 0; i < inCount; i++) {
                in.readUTF(); in.readInt(); in.readInt();
                if (version >= 6) readScalarMap(in);
            }
            int outCount = in.readInt();
            for (int i = 0; i < outCount; i++) {
                in.readUTF(); in.readInt(); in.readInt();
                if (version >= 6) readScalarMap(in);
            }
        }
        boolean hasProcess = in.readBoolean();
        if (hasProcess) {
            in.readUTF(); in.readUTF(); in.readInt(); in.readLong(); in.readLong();
            if (version >= 6) readScalarMap(in);
        }
        boolean hasDisplay = in.readBoolean();
        if (hasDisplay) {
            boolean hasItem = in.readBoolean();
            if (hasItem) in.readUTF();
            in.readUTF();
        }
        if (version >= 2) {
            boolean hasThermal = in.readBoolean();
            if (hasThermal) {
                in.readDouble();
                in.readDouble();
                in.readBoolean();
            }
        }
        if (version >= 3) {
            boolean hasHeatSource = in.readBoolean();
            if (hasHeatSource) {
                in.readBoolean();
                in.readDouble();
                in.readDouble();
                in.readLong();
                in.readLong();
                in.readDouble();
                in.readDouble();
                in.readDouble();
                in.readDouble();
                in.readDouble();
            }
        }
        if (version >= 5) {
            boolean hasVariables = in.readBoolean();
            if (hasVariables) {
                VariableStoreBinaryCodec.skip(in);
            }
        }
        if (version >= 7) {
            boolean hasMultiSlot = in.readBoolean();
            if (hasMultiSlot) {
                int slotCount = in.readInt();
                for (int s = 0; s < slotCount; s++) {
                    boolean hasSlotItem = in.readBoolean();
                    if (hasSlotItem) {
                        in.readUTF();
                        in.readInt();
                        in.readInt();
                        readScalarMap(in);
                    }
                    in.readLong();
                    in.readUTF();
                    readScalarMap(in);
                }
            }
        }
    }

    private static void writeScalarMap(DataOutputStream out, Map<String, Object> map) throws IOException {
        if (map == null || map.isEmpty()) {
            out.writeInt(0);
            return;
        }
        List<Map.Entry<String, Object>> serializable = new ArrayList<>();
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object v = entry.getValue();
            if (v instanceof String || v instanceof Integer || v instanceof Long
                    || v instanceof Double || v instanceof Float || v instanceof Boolean) {
                serializable.add(entry);
            }
        }
        out.writeInt(serializable.size());
        for (Map.Entry<String, Object> entry : serializable) {
            out.writeUTF(entry.getKey());
            Object v = entry.getValue();
            if (v instanceof String s) {
                out.writeByte(TAG_STRING);
                out.writeUTF(s);
            } else if (v instanceof Integer i) {
                out.writeByte(TAG_INT);
                out.writeInt(i);
            } else if (v instanceof Long l) {
                out.writeByte(TAG_LONG);
                out.writeLong(l);
            } else if (v instanceof Double d) {
                out.writeByte(TAG_DOUBLE);
                out.writeDouble(d);
            } else if (v instanceof Float f) {
                out.writeByte(TAG_DOUBLE);
                out.writeDouble(f.doubleValue());
            } else if (v instanceof Boolean b) {
                out.writeByte(TAG_BOOLEAN);
                out.writeBoolean(b);
            }
        }
    }

    private static Map<String, Object> readScalarMap(DataInputStream in) throws IOException {
        int count = in.readInt();
        if (count <= 0) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>(count);
        for (int i = 0; i < count; i++) {
            String key = in.readUTF();
            byte tag = in.readByte();
            Object val = switch (tag) {
                case TAG_STRING -> in.readUTF();
                case TAG_INT -> in.readInt();
                case TAG_LONG -> in.readLong();
                case TAG_DOUBLE -> in.readDouble();
                case TAG_BOOLEAN -> in.readBoolean();
                default -> throw new IOException("Unknown scalar tag: " + tag);
            };
            result.put(key, val);
        }
        return result;
    }
}
