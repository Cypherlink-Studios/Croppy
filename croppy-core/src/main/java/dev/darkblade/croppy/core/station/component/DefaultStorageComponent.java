package dev.darkblade.croppy.core.station.component;

import dev.darkblade.croppy.api.identifier.Key;
import dev.darkblade.croppy.api.station.StoredItem;
import dev.darkblade.croppy.api.station.component.StorageComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

/**
 * Thread-safe default implementation of {@link StorageComponent}.
 */
public final class DefaultStorageComponent implements StorageComponent {

    private static final int DEFAULT_MAX_STACK_SIZE = 64;

    private final int inputCapacity;
    private final int outputCapacity;
    private final List<StoredItem> inputs = new ArrayList<>();
    private final List<StoredItem> outputs = new ArrayList<>();
    private volatile ToIntFunction<StoredItem> maxStackSizeResolver;

    public DefaultStorageComponent(int inputCapacity, int outputCapacity) {
        this(inputCapacity, outputCapacity, null);
    }

    public DefaultStorageComponent(
            int inputCapacity,
            int outputCapacity,
            ToIntFunction<StoredItem> maxStackSizeResolver
    ) {
        this.inputCapacity = Math.max(1, inputCapacity);
        this.outputCapacity = Math.max(1, outputCapacity);
        this.maxStackSizeResolver = maxStackSizeResolver;
    }

    /**
     * Attaches or updates the stack-size resolver used when merging stacks.
     */
    public void setMaxStackSizeResolver(ToIntFunction<StoredItem> maxStackSizeResolver) {
        this.maxStackSizeResolver = maxStackSizeResolver;
    }

    @Override
    public synchronized List<StoredItem> getInputs() {
        return List.copyOf(inputs);
    }

    @Override
    public synchronized List<StoredItem> getOutputs() {
        return List.copyOf(outputs);
    }

    @Override
    public synchronized boolean addInput(StoredItem item) {
        return addToSlotList(inputs, inputCapacity, item);
    }

    @Override
    public synchronized boolean removeInput(Key itemKey, int amount) {
        Objects.requireNonNull(itemKey, "itemKey cannot be null");
        if (amount <= 0) {
            return true;
        }

        int totalAvailable = 0;
        for (StoredItem stored : inputs) {
            if (stored.itemKey().equals(itemKey)) {
                totalAvailable += stored.amount();
            }
        }
        if (totalAvailable < amount) {
            return false;
        }

        int remaining = amount;
        for (int i = 0; i < inputs.size() && remaining > 0; i++) {
            StoredItem stored = inputs.get(i);
            if (stored.itemKey().equals(itemKey)) {
                if (stored.amount() <= remaining) {
                    remaining -= stored.amount();
                    inputs.remove(i);
                    i--;
                } else {
                    inputs.set(i, stored.withAmount(stored.amount() - remaining));
                    remaining = 0;
                }
            }
        }
        return true;
    }

    @Override
    public synchronized boolean addOutput(StoredItem item) {
        return addToSlotList(outputs, outputCapacity, item);
    }

    private boolean addToSlotList(List<StoredItem> slots, int capacity, StoredItem item) {
        Objects.requireNonNull(item, "item cannot be null");
        if (item.amount() <= 0) {
            return false;
        }

        int maxStack = resolveMaxStackSize(item);
        int availableSpace = 0;
        for (StoredItem existing : slots) {
            if (canStack(existing, item) && existing.amount() < maxStack) {
                availableSpace += (maxStack - existing.amount());
            }
        }
        int emptySlots = Math.max(0, capacity - slots.size());
        availableSpace += emptySlots * maxStack;
        if (availableSpace < item.amount()) {
            return false;
        }

        int remaining = item.amount();
        for (int i = 0; i < slots.size() && remaining > 0; i++) {
            StoredItem existing = slots.get(i);
            if (canStack(existing, item) && existing.amount() < maxStack) {
                int add = Math.min(remaining, maxStack - existing.amount());
                slots.set(i, existing.withAmount(existing.amount() + add));
                remaining -= add;
            }
        }

        while (remaining > 0 && slots.size() < capacity) {
            int add = Math.min(remaining, maxStack);
            slots.add(item.withAmount(add));
            remaining -= add;
        }
        return remaining == 0;
    }

    private int resolveMaxStackSize(StoredItem item) {
        ToIntFunction<StoredItem> resolver = this.maxStackSizeResolver;
        if (resolver == null) {
            return DEFAULT_MAX_STACK_SIZE;
        }
        int resolved = resolver.applyAsInt(item);
        return Math.max(1, Math.min(99, resolved));
    }

    private static boolean canStack(StoredItem existing, StoredItem incoming) {
        return existing.itemKey().equals(incoming.itemKey())
                && existing.quality() == incoming.quality()
                && existing.properties().equals(incoming.properties());
    }

    @Override
    public synchronized List<StoredItem> extractInputs() {
        List<StoredItem> extracted = new ArrayList<>(inputs);
        inputs.clear();
        return Collections.unmodifiableList(extracted);
    }

    @Override
    public synchronized List<StoredItem> extractOutputs() {
        List<StoredItem> extracted = new ArrayList<>(outputs);
        outputs.clear();
        return Collections.unmodifiableList(extracted);
    }

    @Override
    public synchronized void clear() {
        inputs.clear();
        outputs.clear();
    }

    @Override
    public int getInputCapacity() {
        return inputCapacity;
    }

    @Override
    public int getOutputCapacity() {
        return outputCapacity;
    }
}
