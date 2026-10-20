package com.richardsenger.piratesnships.trade.cargo;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.trade.good.TradeGoodIndex;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Cargo weight and load level (design.md §4.9). Units are the {@code crew.provisions} weight units (one food item =
 * 0.25, one water ration = 1, one rum bottle = 0.5): a trade good weighs its definition's {@code weight} per item; any
 * other item weighs by the stack (CARGO3): a full stack weighs {@link Params#weightPerStack()} whatever its size (64
 * sugar weigh as much as 16 eggs), and an item in {@link #HEAVY_CARGO} (ingots, ore, metal blocks, cannonballs)
 * {@link Params#heavyWeightPerStack()}. A trade good in {@link #HEAVY_CARGO} weighs the heavier of the two.
 *
 * <p><b>Ship total</b> = {@code CargoWeight.total(cargo stacks)} + {@code ProvisionStore.totalWeight()}, where the cargo
 * stacks are everything in cargo containers that is <i>not</i> in the provision store (so nothing is counted twice).
 * Then {@link #shipEffect} applies the toggle and the weight factor, and {@link LoadLevel#of} the capacity.
 */
public final class CargoWeight {

    /**
     * @param affectsShips       "cargo weight affects ships": off = {@link #shipEffect} is 0 (load level still shown)
     * @param weightFactor       multiplier from cargo weight to the weight applied to the ship
     * @param weightPerStack      weight of a full stack of an item that isn't a trade good (a part stack weighs its share)
     * @param heavyWeightPerStack weight of a full stack of an item in {@link #HEAVY_CARGO}
     * @param ladenAt            load ratio (weight / capacity) from which a ship is laden
     * @param heavyAt            ratio from which it is heavily laden
     * @param overloadedAt       ratio above which it is overloaded
     */
    public record Params(boolean affectsShips, double weightFactor, double weightPerStack, double heavyWeightPerStack,
                         double ladenAt, double heavyAt, double overloadedAt) {
        public static final Params DEFAULTS = new Params(true, 1.0, 16.0, 64.0, 0.33, 0.75, 1.0);
    }

    /** Items that weigh {@link Params#heavyWeightPerStack()} a stack: metal, ore, cannonballs (CARGO3, datagen). */
    public static final TagKey<Item> HEAVY_CARGO = TagKey.create(Registries.ITEM, Constants.id("heavy_cargo"));

    public enum LoadLevel {
        LIGHT, LADEN, HEAVILY_LADEN, OVERLOADED;

        /** Translation key for the HUD and helm GUI. */
        public String translationKey() {
            return "pirates_n_ships.load_level." + name().toLowerCase(Locale.ROOT);
        }

        /** The level for {@code weight} on a ship that carries {@code capacity} (≤ 0 capacity = overloaded if anything is aboard). */
        public static LoadLevel of(double weight, double capacity, Params p) {
            if (weight <= 0) return LIGHT;
            if (capacity <= 0) return OVERLOADED;
            double ratio = weight / capacity;
            if (ratio > p.overloadedAt()) return OVERLOADED;
            if (ratio >= p.heavyAt()) return HEAVILY_LADEN;
            if (ratio >= p.ladenAt()) return LADEN;
            return LIGHT;
        }
    }

    /**
     * Default ship capacity per block [weight units] (CW1, retuned for the honest container sizes of CARGO3): the starter
     * sloop (680 blocks) holds 3,468 units, so its six cargo containers at their nominal weight ({@link CargoMass}, nine
     * heavy stacks each, 3,456 units) make it heavily laden, and anything on top overloads it.
     */
    public static final double CAPACITY_PER_BLOCK = 5.1;

    private CargoWeight() {
    }

    /** A ship's cargo capacity: {@code blocks × perBlock} (0 for an empty ship). */
    public static double shipCapacity(int blocks, double perBlock) {
        return Math.max(0, blocks) * Math.max(0, perBlock);
    }

    /**
     * Weight of one item with id {@code item} whose full stack holds {@code maxStack} items: a trade good's weight, else
     * its share of a full stack's weight (heavy or not); a heavy trade good weighs the heavier of the two.
     */
    public static double perItem(ResourceLocation item, int maxStack, boolean heavy, TradeGoodIndex goods, Params p) {
        double share = Math.max(0, heavy ? p.heavyWeightPerStack() : p.weightPerStack()) / Math.max(1, maxStack);
        return goods.byItem(item).map(e -> heavy ? Math.max(e.good().weight(), share) : e.good().weight()).orElse(share);
    }

    /** Weight of {@code count} items with id {@code item} (see {@link #perItem}). */
    public static double weightOf(ResourceLocation item, int count, int maxStack, boolean heavy, TradeGoodIndex goods, Params p) {
        if (count <= 0) return 0;
        return perItem(item, maxStack, heavy, goods, p) * count;
    }

    /** Weight of {@code count} items with id {@code item} that stack to 64 and are not heavy. */
    public static double weightOf(ResourceLocation item, int count, TradeGoodIndex goods, Params p) {
        return weightOf(item, count, 64, false, goods, p);
    }

    /** Weight of a stack (its own items only, not what it carries). */
    public static double weightOf(ItemStack stack, TradeGoodIndex goods, Params p) {
        if (stack.isEmpty()) return 0;
        return weightOf(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.getCount(), stack.getMaxStackSize(), isHeavy(stack), goods, p);
    }

    /** Whether {@code stack} is {@link #HEAVY_CARGO} (false while the tags are not loaded yet). */
    public static boolean isHeavy(ItemStack stack) {
        return stack.is(HEAVY_CARGO);
    }

    /** Total weight of stacks (empty stacks weigh nothing). */
    public static double total(Iterable<ItemStack> stacks, TradeGoodIndex goods, Params p) {
        return total(stacks, s -> BuiltInRegistries.ITEM.getKey(s.getItem()), CargoWeight::isHeavy, goods, p);
    }

    static double total(Iterable<ItemStack> stacks, Function<ItemStack, ResourceLocation> idOf, Predicate<ItemStack> heavy,
                        TradeGoodIndex goods, Params p) {
        double w = 0;
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            w += weightOf(idOf.apply(s), s.getCount(), s.getMaxStackSize(), heavy.test(s), goods, p);
        }
        return w;
    }

    /** Cargo plus provisions (see the class comment). */
    public static double shipTotal(double cargoWeight, double provisionsWeight) {
        return Math.max(0, cargoWeight) + Math.max(0, provisionsWeight);
    }

    /** The weight the ship physics should apply: 0 when the toggle is off, else weight × factor. */
    public static double shipEffect(double totalWeight, Params p) {
        return p.affectsShips() ? Math.max(0, totalWeight) * Math.max(0, p.weightFactor()) : 0.0;
    }
}
