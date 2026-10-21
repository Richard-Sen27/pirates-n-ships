package com.richardsenger.piratesnships.trade.cargo;

import com.richardsenger.piratesnships.crew.provisions.ProvisionSettings;
import com.richardsenger.piratesnships.trade.TradeFixtures;
import com.richardsenger.piratesnships.trade.good.TradeGoodIndex;
import com.richardsenger.piratesnships.trade.good.TradeGoods;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.richardsenger.piratesnships.trade.cargo.CargoWeight.LoadLevel;
import java.util.List;

import static com.richardsenger.piratesnships.trade.cargo.CargoWeight.LoadLevel.*;
import static org.junit.jupiter.api.Assertions.*;

class CargoWeightTest {

    private static final CargoWeight.Params W = CargoWeight.Params.DEFAULTS;
    private static TradeGoodIndex index;

    @BeforeAll
    static void bootstrap() {
        TradeFixtures.bootstrap();
        index = TradeGoodIndex.build(TradeFixtures.GOODS, id -> true, msg -> { });
    }

    @Test
    void weightOfStacks() {
        double w = CargoWeight.total(List.of(new ItemStack(Items.OAK_LOG, 64), new ItemStack(Items.SUGAR, 32),
                new ItemStack(Items.DIRT, 10), ItemStack.EMPTY), index, W);
        assertEquals(64 * 1.0 + 32 * 0.25 + 10 * W.weightPerStack() / 64, w, 1e-9);
        assertEquals(0.0, CargoWeight.weightOf(ResourceLocation.parse("minecraft:sugar"), 0, index, W));
        // Mod goods by id, without the item existing
        assertEquals(10 * 0.1, CargoWeight.weightOf(ResourceLocation.parse("pirates_n_ships:spices"), 10, index, W), 1e-12);
    }

    @Test
    void nonGoodsWeighByTheStack() {
        ResourceLocation egg = ResourceLocation.parse("minecraft:egg");
        // a full stack weighs weight_per_stack whatever its size: 16 eggs as much as 64 dirt
        assertEquals(W.weightPerStack(), CargoWeight.weightOf(egg, 16, 16, false, index, W), 1e-12);
        assertEquals(W.weightPerStack(), CargoWeight.weightOf(ResourceLocation.parse("minecraft:dirt"), 64, 64, false, index, W), 1e-12);
        assertEquals(W.weightPerStack() / 2, CargoWeight.weightOf(egg, 8, 16, false, index, W), 1e-12);
        // heavy cargo weighs heavy_weight_per_stack a stack
        ResourceLocation ironBlock = ResourceLocation.parse("minecraft:iron_block");
        assertEquals(W.heavyWeightPerStack(), CargoWeight.weightOf(ironBlock, 64, 64, true, index, W), 1e-12);
        assertTrue(W.heavyWeightPerStack() > W.weightPerStack(), "heavy cargo weighs more");
        // a heavy trade good weighs the heavier of its own weight and the heavy share: iron ingots stay at 1
        assertEquals(1.0, CargoWeight.perItem(ResourceLocation.parse("minecraft:iron_ingot"), 64, true, index, W), 1e-12);
        CargoWeight.Params heavier = new CargoWeight.Params(true, 1.0, 16.0, 128.0, 0.33, 0.75, 1.0);
        assertEquals(2.0, CargoWeight.perItem(ResourceLocation.parse("minecraft:iron_ingot"), 64, true, index, heavier), 1e-12);
        // a light trade good keeps its own weight whatever weight_per_stack says
        assertEquals(0.25, CargoWeight.perItem(ResourceLocation.parse("minecraft:sugar"), 64, false, index, heavier), 1e-12);
    }

    @Test
    void aFullCrateIsNineHeavyStacks() {
        assertEquals(9 * W.heavyWeightPerStack(), CargoMass.CRATE.nominalWeight(), 1e-12);
        assertEquals(CargoMass.CRATE.nominalWeight(), CargoMass.BARREL.nominalWeight(), 1e-12);
    }

    @Test
    void unitsMatchProvisions() {
        // A rum bottle weighs the same as cargo and as provisions; a non-good of a 64 stack weighs like one food item
        assertEquals(ProvisionSettings.DEFAULTS.rumWeightPerUnit(), TradeGoods.DEFAULTS.get(TradeGoods.RUM).weight());
        assertEquals(ProvisionSettings.DEFAULTS.foodWeightPerUnit(), W.weightPerStack() / 64);
        assertEquals(30.0, CargoWeight.shipTotal(20.0, 10.0));
        assertEquals(20.0, CargoWeight.shipTotal(20.0, -1.0));
    }

    @Test
    void loadLevels() {
        assertEquals(LIGHT, LoadLevel.of(0, 100, W));
        assertEquals(LIGHT, LoadLevel.of(32, 100, W));
        assertEquals(LADEN, LoadLevel.of(33, 100, W));
        assertEquals(LADEN, LoadLevel.of(74, 100, W));
        assertEquals(HEAVILY_LADEN, LoadLevel.of(75, 100, W));
        assertEquals(HEAVILY_LADEN, LoadLevel.of(100, 100, W));
        assertEquals(OVERLOADED, LoadLevel.of(101, 100, W));
        assertEquals(OVERLOADED, LoadLevel.of(1, 0, W));
        assertEquals(LIGHT, LoadLevel.of(0, 0, W));
        assertEquals("pirates_n_ships.load_level.heavily_laden", HEAVILY_LADEN.translationKey());
    }

    @Test
    void toggleAndFactor() {
        assertEquals(50.0, CargoWeight.shipEffect(50, W));
        assertEquals(100.0, CargoWeight.shipEffect(50, new CargoWeight.Params(true, 2.0, 16.0, 64.0, 0.33, 0.75, 1.0)));
        assertEquals(0.0, CargoWeight.shipEffect(50, new CargoWeight.Params(false, 2.0, 16.0, 64.0, 0.33, 0.75, 1.0)));
    }
}
