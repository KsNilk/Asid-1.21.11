package dev.asia.client.itemcounter;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class ItemCounterInventory {
    private static final int OFFHAND_INDEX = PlayerInventory.MAIN_SIZE;
    private static final int[] EMPTY_COUNTS = new int[0];

    private final Slot[] slots = new Slot[PlayerInventory.MAIN_SIZE + 1];
    private final Map<Item, Integer> trackedIndexes = new IdentityHashMap<>();
    private List<Item> trackedItems = List.of();
    private PlayerInventory inventory;
    private int[] totals = EMPTY_COUNTS;

    public ItemCounterInventory() {
        Arrays.setAll(slots, index -> new Slot());
    }

    // Pass the same immutable selection until the tracked items change.
    public boolean update(PlayerInventory inventory, List<Item> trackedItems) {
        if (inventory == null || trackedItems.isEmpty()) {
            boolean hadInventory = this.inventory != null;
            reset();
            return hadInventory;
        }

        boolean changed = this.inventory != inventory || this.trackedItems != trackedItems;
        if (changed) {
            reset();
            this.inventory = inventory;
            this.trackedItems = trackedItems;
            for (Item item : trackedItems) {
                trackedIndexes.putIfAbsent(item, trackedIndexes.size());
            }
            totals = new int[trackedIndexes.size()];
        }

        // Slot replacements and in-place stack changes can bypass the inventory's dirty counter.
        List<ItemStack> main = inventory.getMainStacks();
        for (int index = 0; index < PlayerInventory.MAIN_SIZE; index++) {
            changed |= updateSlot(slots[index], main.get(index));
        }
        changed |= updateSlot(slots[OFFHAND_INDEX], inventory.getStack(PlayerInventory.OFF_HAND_SLOT));
        return changed;
    }

    public int getCount(Item item) {
        Integer index = trackedIndexes.get(item);
        return index == null ? 0 : totals[index];
    }

    public void reset() {
        if (inventory == null) {
            return;
        }
        inventory = null;
        trackedItems = List.of();
        trackedIndexes.clear();
        totals = EMPTY_COUNTS;
        for (Slot slot : slots) {
            slot.clear();
        }
    }

    private boolean updateSlot(Slot slot, ItemStack stack) {
        int count = stack.getCount();
        Item item = count == 0 ? null : stack.getItem();
        if (slot.item == item && slot.count == count) {
            return false;
        }

        Integer previousIndex = trackedIndexes.get(slot.item);
        if (previousIndex != null) {
            totals[previousIndex] -= slot.count;
        }
        Integer nextIndex = trackedIndexes.get(item);
        if (nextIndex != null) {
            totals[nextIndex] += count;
        }

        slot.item = item;
        slot.count = count;
        return previousIndex != null || nextIndex != null;
    }

    private static final class Slot {
        private Item item;
        private int count;

        private void clear() {
            item = null;
            count = 0;
        }
    }
}
