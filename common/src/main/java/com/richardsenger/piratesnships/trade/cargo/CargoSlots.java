package com.richardsenger.piratesnships.trade.cargo;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The slot rules of a cargo container (CARGO3, design.md §4.9 "Cargo blocks with an inventory screen and honest
 * capacity"), pure: no world access, so JUnit covers them.
 *
 * <p>A container has {@code usable} slots like a chest's (at most {@link #MAX_SLOTS}, a single vanilla chest). Its
 * screen is a vanilla chest screen of whole rows of nine, so a slot count that is no multiple of nine leaves the last
 * row's tail locked ({@link #menuSize}). Goods that a container holds beyond its slots wait in an <b>overflow</b> list:
 * this only happens to a container that a save from before CARGO3 filled in bulk (up to 2,048 items of one kind) or
 * whose slot count the config lowered. Nothing is lost: the overflow drains into the slots as they come free, counts
 * for weight, trade and plunder, and drops when the block breaks; nothing new ever goes into it.
 */
public final class CargoSlots {

    /** The most slots a cargo container may have: a single vanilla chest's. */
    public static final int MAX_SLOTS = 27;

    private CargoSlots() {
    }

    /** {@code configured} clamped to 1..{@link #MAX_SLOTS}. */
    public static int clampSlots(int configured) {
        return Math.max(1, Math.min(MAX_SLOTS, configured));
    }

    /** Rows of nine the screen shows for {@code usable} slots (1..3). */
    public static int rows(int usable) {
        return (clampSlots(usable) + 8) / 9;
    }

    /** The container's slot count as the menu sees it: whole rows. */
    public static int menuSize(int usable) {
        return rows(usable) * 9;
    }

    /** How many items of {@code stack}'s kind still fit into the first {@code usable} slots (0 if {@code holds} refuses it). */
    public static int room(List<ItemStack> slots, int usable, ItemStack stack, Predicate<ItemStack> holds) {
        if (stack.isEmpty() || !holds.test(stack)) return 0;
        int max = stack.getMaxStackSize();
        long room = 0;
        for (int i = 0; i < Math.min(usable, slots.size()); i++) {
            ItemStack s = slots.get(i);
            if (s.isEmpty()) room += max;
            else if (ItemStack.isSameItemSameComponents(s, stack)) room += Math.max(0, max - s.getCount());
        }
        return (int) Math.min(Integer.MAX_VALUE, room);
    }

    /**
     * Puts as much of {@code stack} as fits into the first {@code usable} slots, topping up stacks of its kind before
     * empty slots. Never modifies {@code stack}; returns how many went in.
     */
    public static int insert(List<ItemStack> slots, int usable, ItemStack stack, Predicate<ItemStack> holds) {
        if (stack.isEmpty() || !holds.test(stack)) return 0;
        int left = stack.getCount();
        int max = stack.getMaxStackSize();
        int n = Math.min(usable, slots.size());
        for (int i = 0; i < n && left > 0; i++) {
            ItemStack s = slots.get(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, stack) && s.getCount() < max) {
                int t = Math.min(left, max - s.getCount());
                s.grow(t);
                left -= t;
            }
        }
        for (int i = 0; i < n && left > 0; i++) {
            if (slots.get(i).isEmpty()) {
                int t = Math.min(left, max);
                slots.set(i, stack.copyWithCount(t));
                left -= t;
            }
        }
        return stack.getCount() - left;
    }

    /** Items matching {@code which} in all of {@code lists}. */
    @SafeVarargs
    public static int count(Predicate<ItemStack> which, List<ItemStack>... lists) {
        long n = 0;
        for (List<ItemStack> list : lists) {
            for (ItemStack s : list) if (!s.isEmpty() && which.test(s)) n += s.getCount();
        }
        return (int) Math.min(Integer.MAX_VALUE, n);
    }

    /**
     * Takes up to {@code n} items matching {@code which}: first from {@code overflow} (so old bulk cargo leaves first),
     * then from the slots, last slot first. Emptied overflow entries are removed, emptied slots set to empty. Returns
     * the stacks taken (each at most a normal stack).
     */
    public static List<ItemStack> remove(List<ItemStack> slots, List<ItemStack> overflow, Predicate<ItemStack> which, int n) {
        List<ItemStack> out = new ArrayList<>();
        int left = n;
        for (int i = overflow.size() - 1; i >= 0 && left > 0; i--) {
            ItemStack s = overflow.get(i);
            if (s.isEmpty() || !which.test(s)) continue;
            int t = Math.min(left, s.getCount());
            out.add(s.split(t));
            left -= t;
            if (s.isEmpty()) overflow.remove(i);
        }
        for (int i = slots.size() - 1; i >= 0 && left > 0; i--) {
            ItemStack s = slots.get(i);
            if (s.isEmpty() || !which.test(s)) continue;
            int t = Math.min(left, s.getCount());
            out.add(s.split(t));
            left -= t;
            if (s.isEmpty()) slots.set(i, ItemStack.EMPTY);
        }
        return out;
    }

    /** {@code count} items of {@code kind}'s kind as normal stacks (the migration of an old bulk count). */
    public static List<ItemStack> split(ItemStack kind, long count) {
        List<ItemStack> out = new ArrayList<>();
        if (kind.isEmpty() || count <= 0) return out;
        int max = Math.max(1, kind.getMaxStackSize());
        for (long left = count; left > 0; ) {
            int t = (int) Math.min(max, left);
            out.add(kind.copyWithCount(t));
            left -= t;
        }
        return out;
    }

    /**
     * Stows {@code stacks} (taken over, not copied) into the first {@code usable} slots where they fit, the rest into
     * {@code overflow}. Used when loading, so it ignores what a container would accept today.
     */
    public static void stow(List<ItemStack> slots, int usable, List<ItemStack> overflow, List<ItemStack> stacks) {
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            int in = insert(slots, usable, s, x -> true);
            if (in < s.getCount()) overflow.add(s.copyWithCount(s.getCount() - in));
        }
    }

    /** Moves overflow into free room in the slots; returns whether anything moved. */
    public static boolean drain(List<ItemStack> slots, int usable, List<ItemStack> overflow) {
        boolean moved = false;
        for (int i = 0; i < overflow.size(); ) {
            ItemStack s = overflow.get(i);
            int in = s.isEmpty() ? 0 : insert(slots, usable, s, x -> true);
            if (in > 0) {
                s.shrink(in);
                moved = true;
            }
            if (s.isEmpty()) overflow.remove(i);
            else i++;
        }
        return moved;
    }

    /**
     * Comparator signal like vanilla's ({@code AbstractContainerMenu.getRedstoneSignalFromContainer}) over the
     * {@code usable} slots only: 0 when empty, 15 when every slot holds a full stack.
     */
    public static int signal(List<ItemStack> slots, int usable) {
        int n = Math.min(usable, slots.size());
        if (n <= 0) return 0;
        float f = 0;
        for (int i = 0; i < n; i++) {
            ItemStack s = slots.get(i);
            if (!s.isEmpty()) f += (float) s.getCount() / (float) Math.min(64, s.getMaxStackSize());
        }
        return Mth.lerpDiscrete(f / n, 0, 15);
    }
}
