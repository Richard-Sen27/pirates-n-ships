package com.richardsenger.piratesnships.trade.cargo;

import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** CARGO3: the slot rules of cargo containers, the overflow of old bulk cargo and the comparator signal. */
class CargoSlotsTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static NonNullList<ItemStack> slots(int usable) {
        return NonNullList.withSize(CargoSlots.menuSize(usable), ItemStack.EMPTY);
    }

    @Test
    void neverMoreThanAChest() {
        assertEquals(27, CargoSlots.MAX_SLOTS);
        assertEquals(27, CargoSlots.clampSlots(4096));
        assertEquals(1, CargoSlots.clampSlots(0));
        assertEquals(1, CargoSlots.rows(9));
        assertEquals(2, CargoSlots.rows(10));
        assertEquals(3, CargoSlots.rows(27));
        assertEquals(9, CargoSlots.menuSize(4));
        // nine slots hold nine stacks: 576 sugar, not the 2,048 a crate held in bulk
        assertEquals(576, CargoSlots.room(slots(9), 9, new ItemStack(Items.SUGAR), s -> true));
        assertEquals(144, CargoSlots.room(slots(9), 9, new ItemStack(Items.EGG), s -> true));
        assertEquals(9, CargoSlots.room(slots(9), 9, new ItemStack(Items.DIAMOND_SWORD), s -> true));
    }

    @Test
    void insertTopsUpThenFillsEmptySlotsAndStopsAtTheUsableOnes() {
        NonNullList<ItemStack> s = slots(4);
        s.set(2, new ItemStack(Items.SUGAR, 60));
        assertEquals(150, CargoSlots.insert(s, 4, new ItemStack(Items.SUGAR, 150), x -> true));
        assertEquals(64, s.get(2).getCount(), "topped up first");
        assertEquals(64, s.get(0).getCount());
        assertEquals(64, s.get(1).getCount());
        assertEquals(18, s.get(3).getCount(), "the rest in the last usable slot");
        assertEquals(46, CargoSlots.insert(s, 4, new ItemStack(Items.SUGAR, 64), x -> true), "only the room left goes in");
        for (int i = 4; i < s.size(); i++) assertTrue(s.get(i).isEmpty(), "locked slot " + i + " stays empty");
        assertEquals(0, CargoSlots.insert(slots(9), 9, new ItemStack(Items.DIRT, 5), x -> false), "refused by the accepts rule");
    }

    @Test
    void plunderAndCleanGoodsStayApart() {
        NonNullList<ItemStack> s = slots(9);
        ItemStack marked = new ItemStack(Items.SUGAR, 10);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("marked"));
        CargoSlots.insert(s, 9, new ItemStack(Items.SUGAR, 10), x -> true);
        CargoSlots.insert(s, 9, marked, x -> true);
        assertEquals(10, s.get(0).getCount());
        assertEquals(10, s.get(1).getCount(), "different components never merge");
        assertEquals(10, CargoSlots.count(x -> x.has(DataComponents.CUSTOM_NAME), s));
    }

    @Test
    void oldBulkCargoSplitsAndWaitsInTheOverflow() {
        List<ItemStack> stacks = CargoSlots.split(new ItemStack(Items.SUGAR), 2000);
        assertEquals(32, stacks.size());
        assertEquals(2000, CargoSlots.count(x -> true, stacks));
        NonNullList<ItemStack> s = slots(9);
        List<ItemStack> overflow = new ArrayList<>();
        CargoSlots.stow(s, 9, overflow, stacks);
        assertEquals(576, CargoSlots.count(x -> true, s));
        assertEquals(2000 - 576, CargoSlots.count(x -> true, overflow), "nothing is lost");
        // taking goods out takes the overflow first, then the overflow drains into free slots
        List<ItemStack> taken = CargoSlots.remove(s, overflow, x -> x.is(Items.SUGAR), 100);
        assertEquals(100, CargoSlots.count(x -> true, taken));
        assertEquals(2000 - 576 - 100, CargoSlots.count(x -> true, overflow));
        s.set(0, ItemStack.EMPTY);
        assertTrue(CargoSlots.drain(s, 9, overflow));
        assertEquals(576, CargoSlots.count(x -> true, s));
        assertEquals(2000 - 576 - 100 - 64, CargoSlots.count(x -> true, overflow));
        assertFalse(CargoSlots.drain(s, 9, overflow), "full: nothing moves");
    }

    @Test
    void removeTakesFromTheLastSlotFirst() {
        NonNullList<ItemStack> s = slots(9);
        s.set(0, new ItemStack(Items.SUGAR, 64));
        s.set(5, new ItemStack(Items.SUGAR, 10));
        s.set(6, new ItemStack(Items.DIRT, 10));
        List<ItemStack> out = CargoSlots.remove(s, new ArrayList<>(), x -> x.is(Items.SUGAR), 20);
        assertEquals(20, CargoSlots.count(x -> true, out));
        assertTrue(s.get(5).isEmpty());
        assertEquals(54, s.get(0).getCount());
        assertEquals(10, s.get(6).getCount(), "other goods untouched");
    }

    @Test
    void comparatorLikeAChest() {
        NonNullList<ItemStack> s = slots(9);
        assertEquals(0, CargoSlots.signal(s, 9));
        s.set(0, new ItemStack(Items.SUGAR, 1));
        assertEquals(1, CargoSlots.signal(s, 9));
        for (int i = 0; i < 9; i++) s.set(i, new ItemStack(Items.SUGAR, 64));
        assertEquals(15, CargoSlots.signal(s, 9));
        // the locked tail of the last row does not count: 4 usable slots full is full
        NonNullList<ItemStack> four = slots(4);
        for (int i = 0; i < 4; i++) four.set(i, new ItemStack(Items.EGG, 16));
        assertEquals(15, CargoSlots.signal(four, 4));
    }
}
