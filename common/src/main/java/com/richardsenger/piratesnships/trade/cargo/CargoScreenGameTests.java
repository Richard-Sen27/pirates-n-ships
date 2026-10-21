package com.richardsenger.piratesnships.trade.cargo;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.ship.decor.ShipDecor;
import com.richardsenger.piratesnships.trade.TradeConfig;
import com.richardsenger.piratesnships.trade.TradeService;
import com.richardsenger.piratesnships.trade.coin.Wallet;
import com.richardsenger.piratesnships.trade.exchange.MarketTransactions;
import com.richardsenger.piratesnships.trade.exchange.TransactionResult;
import com.richardsenger.piratesnships.trade.good.TradeGoods;
import com.richardsenger.piratesnships.trade.market.Climate;
import com.richardsenger.piratesnships.trade.market.GoodRole;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.trade.market.PortProfile;
import com.richardsenger.piratesnships.trade.plunder.PlunderMark;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * CARGO3 (design.md §4.9, "Cargo blocks with an inventory screen and honest capacity"): cargo crates and barrels are
 * slot containers with a chest-style screen; hoppers, comparators and breaking work like a chest's; the weight comes
 * from the contents (heavy and light stacks); old bulk cargo loads as items; the market buys into and sells from the
 * slots.
 */
public final class CargoScreenGameTests {

    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private CargoScreenGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(CargoScreenGameTests.class);
    }

    // ------------------------------------------------------------------ fixtures

    private static CargoContainerBlockEntity place(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return (CargoContainerBlockEntity) helper.getBlockEntity(pos);
    }

    private static CargoContainerBlockEntity crate(GameTestHelper helper, BlockPos pos) {
        return place(helper, pos, ShipDecor.CARGO_CRATE.get());
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)), Direction.UP, helper.absolutePos(pos), false);
    }

    /** A player with a connection that swallows packets (not added to the level), standing on {@code pos}. */
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos, long coins) {
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "cargo_test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        ServerPlayer p = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, p, cookie);
        p.setPos(Vec3.atCenterOf(helper.absolutePos(pos.above())));
        p.getInventory().clearContent();
        Wallet.give(p, coins);
        return p;
    }

    private static ResourceLocation port(GameTestHelper helper) {
        ResourceLocation id = Constants.id("gametest/cargo_screen_" + UUID.randomUUID());
        TradeService.openMarket(helper.getLevel().getServer(), id,
                () -> new PortProfile(PortKind.SEAFARER_VILLAGE, Climate.TROPICAL, 1L, Map.of(TradeGoods.SUGAR, GoodRole.NEUTRAL)));
        return id;
    }

    // ------------------------------------------------------------------ the screen

    /** Using a crate or a barrel opens its screen: a chest menu of its nine slots, titled with the block's name. */
    @ModGameTest
    public static void usingACrateOrBarrelOpensItsScreen(GameTestHelper helper) {
        for (Block block : List.of(ShipDecor.CARGO_CRATE.get(), ShipDecor.CARGO_BARREL.get())) {
            CargoContainerBlockEntity be = place(helper, POS, block);
            ServerPlayer p = player(helper, POS, 0);
            helper.getBlockState(POS).useWithoutItem(helper.getLevel(), p, hit(helper, POS));
            helper.assertTrue(p.containerMenu instanceof CargoMenu, block + ": no cargo menu open: " + p.containerMenu);
            CargoMenu menu = (CargoMenu) p.containerMenu;
            helper.assertValueEqual(be.usableSlots(), be.kind().slots(), block + ": usable slots");
            helper.assertValueEqual(menu.getRowCount(), 1, block + ": one row of nine");
            helper.assertValueEqual(menu.slots.size(), 9 + 36, block + ": the container's and the player's slots");
            helper.assertValueEqual(be.getDisplayName().getString(), block.getName().getString(), block + ": the screen title is the block's name");
            p.closeContainer();
        }
        helper.succeed();
    }

    /**
     * CARGO3b: the menu opened is ours (a cargo menu type per row count, not vanilla's chest menu), and it tells the
     * client the usable slots, the content's weight and a full container's weight.
     */
    @ModGameTest
    public static void theScreenIsOursWithItsWeight(GameTestHelper helper) {
        CargoContainerBlockEntity be = crate(helper, POS);
        be.insert(new ItemStack(Items.IRON_BLOCK, 64)); // heavy cargo: one full stack weighs heavy_weight_per_stack
        ServerPlayer p = player(helper, POS, 0);
        p.openMenu(be);
        CargoMenu menu = (CargoMenu) p.containerMenu;
        helper.assertTrue(menu.getType() == CargoContainers.menuType(1), "our one-row cargo menu type: " + menu.getType());
        helper.assertFalse(menu.getType() == net.minecraft.world.inventory.MenuType.GENERIC_9x1, "not vanilla's chest menu");
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(menu.getType()).equals(Constants.id("cargo_container_9x1")),
                "registered as cargo_container_9x1");
        helper.assertValueEqual(menu.usableSlots(), 9, "usable slots");
        helper.assertValueEqual(menu.weight(), (int) Math.round(TradeConfig.cargoParams().heavyWeightPerStack()), "a stack of iron blocks");
        helper.assertValueEqual(menu.fullWeight(), (int) Math.round(CargoMass.CRATE.nominalWeight()), "a full crate's weight");
        p.closeContainer();
        helper.succeed();
    }

    /**
     * CARGO3b: with twelve crate slots the screen has two rows; the last six slots are locked (no item, inactive, so the
     * screen draws a hatch), and the client's copy of the menu has the same slots at the same places as the server's.
     */
    @ModGameTest
    public static void lockedTailSlotsAndTheClientCopyMatch(GameTestHelper helper) {
        ConfigOverrides.during(helper, TradeConfig.CRATE_SLOTS, 12);
        CargoContainerBlockEntity be = crate(helper, POS);
        ServerPlayer p = player(helper, POS, 0);
        p.openMenu(be);
        CargoMenu menu = (CargoMenu) p.containerMenu;
        helper.assertTrue(menu.getType() == CargoContainers.menuType(2), "the two-row cargo menu type");
        helper.assertValueEqual(menu.getRowCount(), 2, "two rows");
        for (int i = 0; i < 18; i++) {
            boolean locked = i >= 12;
            helper.assertValueEqual(menu.isLocked(i), locked, "slot " + i + " locked");
            helper.assertValueEqual(menu.slots.get(i).isActive(), !locked, "slot " + i + " active");
            helper.assertValueEqual(menu.slots.get(i).mayPlace(new ItemStack(Items.SUGAR)), !locked, "slot " + i + " takes sugar");
        }
        CargoMenu client = CargoMenu.client(2, menu.containerId, p.getInventory());
        helper.assertValueEqual(client.slots.size(), menu.slots.size(), "the client builds as many slots");
        for (int i = 0; i < menu.slots.size(); i++) {
            var a = menu.slots.get(i);
            var b = client.slots.get(i);
            helper.assertTrue(a.x == b.x && a.y == b.y && a.getContainerSlot() == b.getContainerSlot(), "slot " + i + " in the same place");
        }
        helper.assertValueEqual(menu.slots.get(18).y, CargoLayout.inventorySlotY(2, 0), "the inventory sits under the cargo panel");
        p.closeContainer();
        helper.succeed();
    }

    /** Shift-click moves a stack from the player into the crate, and back; a locked slot takes nothing. */
    @ModGameTest
    public static void shiftClickMovesStacksLikeAChest(GameTestHelper helper) {
        CargoContainerBlockEntity be = crate(helper, POS);
        ServerPlayer p = player(helper, POS, 0);
        p.getInventory().setItem(9, new ItemStack(Items.SUGAR, 64));
        p.openMenu(be);
        CargoMenu menu = (CargoMenu) p.containerMenu;
        int playerSlot = 9; // the first slot after the crate's row is the player's inventory slot 9
        helper.assertTrue(menu.slots.get(playerSlot).getItem().is(Items.SUGAR), "sugar in the player's first inventory slot");
        menu.quickMoveStack(p, playerSlot);
        helper.assertValueEqual(be.count(s -> s.is(Items.SUGAR)), 64, "shift-click moved the stack in");
        menu.quickMoveStack(p, 0);
        helper.assertValueEqual(be.count(), 0, "shift-click moved it back out");
        helper.assertTrue(menu.slots.get(0).mayPlace(new ItemStack(Items.DIAMOND_SWORD)), "any item fits, like a chest");
        p.closeContainer();
        helper.succeed();
    }

    // ------------------------------------------------------------------ automation

    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 200)
    public static void hoppersFillAndEmptyACrate(GameTestHelper helper) {
        BlockPos top = new BlockPos(2, 3, 2);
        BlockPos mid = new BlockPos(2, 2, 2);
        BlockPos bottom = new BlockPos(2, 1, 2);
        helper.setBlock(top, Blocks.HOPPER);
        CargoContainerBlockEntity be = crate(helper, mid);
        helper.setBlock(bottom, Blocks.HOPPER);
        HopperBlockEntity in = (HopperBlockEntity) helper.getBlockEntity(top);
        in.setItem(0, new ItemStack(Items.SUGAR, 6));
        in.setItem(1, new ItemStack(Items.COBBLESTONE, 3));
        helper.succeedWhen(() -> {
            HopperBlockEntity out = (HopperBlockEntity) helper.getBlockEntity(bottom);
            int sugar = 0, stone = 0;
            for (int i = 0; i < out.getContainerSize(); i++) {
                ItemStack s = out.getItem(i);
                if (s.is(Items.SUGAR)) sugar += s.getCount();
                if (s.is(Items.COBBLESTONE)) stone += s.getCount();
            }
            helper.assertValueEqual(sugar, 6, "sugar passed through the crate");
            helper.assertValueEqual(stone, 3, "cobblestone passed through the crate too");
            helper.assertValueEqual(be.count(), 0, "crate empty again");
        });
    }

    /** A comparator reads how full the slots are, like a chest's: 0 empty, 1 with one item, 15 with nine full stacks. */
    @ModGameTest
    public static void comparatorReadsTheFill(GameTestHelper helper) {
        CargoContainerBlockEntity be = crate(helper, POS);
        BlockPos abs = helper.absolutePos(POS);
        helper.assertValueEqual(helper.getBlockState(POS).getAnalogOutputSignal(helper.getLevel(), abs), 0, "empty");
        be.insert(new ItemStack(Items.SUGAR, 1));
        helper.assertValueEqual(helper.getBlockState(POS).getAnalogOutputSignal(helper.getLevel(), abs), 1, "one item");
        int slots = be.usableSlots();
        helper.assertTrue(be.insertAll(new ItemStack(Items.SUGAR), slots * 64 - 1), "the rest of nine stacks fits");
        helper.assertValueEqual(helper.getBlockState(POS).getAnalogOutputSignal(helper.getLevel(), abs), 15, "full");
        helper.assertValueEqual(be.room(new ItemStack(Items.SUGAR)), 0, "never more than its slots");
        helper.assertValueEqual(be.insert(new ItemStack(Items.SUGAR, 5)), 0, "a full crate takes nothing");
        helper.succeed();
    }

    /** Breaking a crate spills its contents like a chest; the crate drops empty. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void breakingACrateSpillsItsContents(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        CargoContainerBlockEntity be = crate(helper, pos);
        be.insert(new ItemStack(Items.SUGAR, 40));
        be.insert(PlunderMark.mark(new ItemStack(Items.SUGAR, 5)));
        be.insert(new ItemStack(Items.DIAMOND_SWORD));
        BlockPos abs = helper.absolutePos(pos);
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), abs, be, null, new ItemStack(Items.IRON_AXE));
        helper.assertValueEqual(drops.size(), 1, "the loot table drops the crate only");
        helper.assertTrue(drops.get(0).is(ShipDecor.CARGO_CRATE.get().asItem()) && !drops.get(0).has(CargoContainers.BULK_CARGO.get())
                && !drops.get(0).has(DataComponents.CONTAINER), "an empty crate: " + drops.get(0));
        helper.destroyBlock(pos);
        List<ItemEntity> items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2));
        int sugar = 0, plunder = 0, swords = 0;
        for (ItemEntity e : items) {
            ItemStack s = e.getItem();
            if (s.is(Items.SUGAR) && PlunderMark.isPlundered(s)) plunder += s.getCount();
            else if (s.is(Items.SUGAR)) sugar += s.getCount();
            if (s.is(Items.DIAMOND_SWORD)) swords++;
        }
        helper.assertValueEqual(sugar, 40, "clean sugar spilled");
        helper.assertValueEqual(plunder, 5, "plunder spilled, still marked");
        helper.assertValueEqual(swords, 1, "the sword spilled");
        items.forEach(ItemEntity::discard);
        helper.succeed();
    }

    // ------------------------------------------------------------------ old saves

    /**
     * A crate saved in bulk before CARGO3 (2,000 sugar and a residue stack) loads as that many sugar items: nine stacks in
     * its slots, the rest in the overflow, which drains as the slots empty; an old filled crate item unpacks the same way.
     */
    @ModGameTest(timeoutTicks = 60)
    public static void oldBulkCargoLoadsAsItems(GameTestHelper helper) {
        CargoContainerBlockEntity be = crate(helper, POS);
        var registries = helper.getLevel().registryAccess();
        CompoundTag old = be.saveWithFullMetadata(registries);
        old.put("cargo", BulkCargo.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE),
                new BulkCargo(new ItemStack(Items.SUGAR), 2000)).getOrThrow());
        old.put("residue", new ItemStack(Items.SUGAR, 7).save(registries));
        be.loadWithComponents(old, registries);
        helper.assertValueEqual(be.count(s -> s.is(Items.SUGAR)), 2007, "every old item is there");
        int inSlots = 0;
        for (int i = 0; i < be.getContainerSize(); i++) inSlots += be.getItem(i).getCount();
        helper.assertValueEqual(inSlots, be.usableSlots() * 64, "the slots are full");
        helper.assertValueEqual(be.overflow().stream().mapToInt(ItemStack::getCount).sum(), 2007 - inSlots, "the rest waits");
        // a save and a reload keep it all
        CompoundTag saved = be.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), saved, registries);
        helper.assertTrue(loaded instanceof CargoContainerBlockEntity c && c.count() == 2007, "after a reload: " + saved);
        // an old filled crate item unpacks into the slots when placed
        ItemStack filled = new ItemStack(ShipDecor.CARGO_CRATE.get());
        filled.set(CargoContainers.BULK_CARGO.get(), new BulkCargo(new ItemStack(Items.IRON_INGOT), 100));
        filled.set(DataComponents.MAX_STACK_SIZE, 1);
        CargoContainerBlockEntity placed = crate(helper, POS.east());
        placed.applyComponentsFromItemStack(filled);
        helper.assertValueEqual(placed.count(s -> s.is(Items.IRON_INGOT)), 100, "the old item's cargo unpacked");
        helper.assertFalse(placed.canPlaceItem(0, filled), "an old filled crate does not go into a crate");
        // taking a stack out of the slots lets the overflow drain into it
        be.removeItem(0, 64);
        int waiting = be.overflow().stream().mapToInt(ItemStack::getCount).sum();
        helper.runAfterDelay(3, () -> {
            helper.assertValueEqual(be.overflow().stream().mapToInt(ItemStack::getCount).sum(), waiting - 64, "the overflow drained");
            helper.assertValueEqual(be.getItem(0).getCount(), 64, "into the free slot");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ weight

    /** Weight from the contents: heavy cargo by its tag, other items by the stack whatever its size, trade goods by theirs. */
    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void weightOfHeavyAndLightStacks(GameTestHelper helper) {
        CargoWeight.Params w = TradeConfig.cargoParams();
        CargoContainerBlockEntity be = crate(helper, POS);
        be.insert(new ItemStack(Items.IRON_BLOCK, 64)); // heavy: a full stack weighs heavy_weight_per_stack
        be.insert(new ItemStack(Items.EGG, 16));        // light, stack of 16: a full stack weighs weight_per_stack
        be.insert(new ItemStack(Items.DIRT, 32));       // light: half a stack
        be.insert(new ItemStack(Items.SUGAR, 100));     // trade good: 0.25 each
        BlockPos chestPos = new BlockPos(3, 1, 1);
        helper.setBlock(chestPos, Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(chestPos)).setItem(0, new ItemStack(Items.OAK_LOG, 10)); // timber: 1.0 each
        BlockPos a = helper.absolutePos(POS);
        BlockPos c = helper.absolutePos(chestPos);
        double crate = w.heavyWeightPerStack() + w.weightPerStack() + w.weightPerStack() / 2 + 25.0;
        double total = CargoWeighing.weigh(helper.getLevel(), List.of(a, c, a, helper.absolutePos(new BlockPos(5, 1, 5))));
        helper.assertTrue(Math.abs(total - (crate + 10.0)) < 1e-9, "crate " + crate + " + 10 logs, got " + total);
        helper.assertTrue(CargoWeight.isHeavy(new ItemStack(Items.IRON_INGOT)) && !CargoWeight.isHeavy(new ItemStack(Items.SUGAR)),
                "the heavy cargo tag");
        double skipped = CargoWeighing.weigh(helper.getLevel(), List.of(a, c), b -> b instanceof ChestBlockEntity);
        helper.assertTrue(Math.abs(skipped - crate) < 1e-9, "skipping the chest (a pantry stand-in), got " + skipped);
        // an old filled crate item still weighs its cargo
        ItemStack filled = new ItemStack(ShipDecor.CARGO_CRATE.get());
        filled.set(CargoContainers.BULK_CARGO.get(), new BulkCargo(new ItemStack(Items.SUGAR), 40));
        filled.set(DataComponents.MAX_STACK_SIZE, 1);
        double nested = CargoWeighing.stackWeight(filled, TradeService.goods(false), 0);
        helper.assertTrue(Math.abs(nested - (w.weightPerStack() + 10.0)) < 1e-9, "an old filled crate item carries its cargo, got " + nested);
        helper.succeed();
    }

    // ------------------------------------------------------------------ market

    /** The market buys into a crate's slots up to their room and sells from them, plunder kept apart. */
    @ModGameTest
    public static void buyIntoAndSellFromACrate(GameTestHelper helper) {
        ResourceLocation port = port(helper);
        CargoContainerBlockEntity be = crate(helper, POS);
        ServerPlayer p = player(helper, POS, 1_000);
        TransactionResult r = MarketTransactions.buy(p, port, TradeGoods.SUGAR, 100, MarketTransactions.Holder.of(be));
        helper.assertValueEqual(r.status(), TransactionResult.Status.OK, "bought into the crate");
        helper.assertValueEqual(be.count(s -> s.is(Items.SUGAR)), 100, "crate filled");
        // the other slots full of dirt and one plundered sugar: no room for another stack of clean sugar
        be.insertAll(new ItemStack(Items.DIRT), (be.usableSlots() - 3) * 64);
        be.insert(PlunderMark.mark(new ItemStack(Items.SUGAR, 1)));
        long before = Wallet.count(p);
        helper.assertValueEqual(MarketTransactions.buy(p, port, TradeGoods.SUGAR, 64, MarketTransactions.Holder.of(be)).status(),
                TransactionResult.Status.NOT_ENOUGH_SPACE, "crate too full");
        helper.assertValueEqual(Wallet.count(p), before, "no coins taken");
        r = MarketTransactions.sell(p, port, TradeGoods.SUGAR, 80, false, MarketTransactions.Holder.of(be));
        helper.assertValueEqual(r.status(), TransactionResult.Status.OK, "sold from the crate");
        helper.assertValueEqual(be.count(s -> s.is(Items.SUGAR) && !PlunderMark.isPlundered(s)), 20, "clean sugar drained");
        helper.assertValueEqual(be.count(PlunderMark::isPlundered), 1, "the plundered sugar stays");
        helper.assertValueEqual(MarketTransactions.sell(p, port, TradeGoods.SUGAR, 21, false, MarketTransactions.Holder.of(be)).status(),
                TransactionResult.Status.NOT_ENOUGH_GOODS, "plunder is not sold as clean goods");
        helper.succeed();
    }

    // ------------------------------------------------------------------ config

    /** With {@code containers.accepts} = trade goods only, the slots take sugar but no dirt (screen, hopper, code alike). */
    @ModGameTest
    public static void tradeGoodsOnlyRefusesOtherItems(GameTestHelper helper) {
        ConfigOverrides.during(helper, TradeConfig.CONTAINER_ACCEPTS, TradeConfig.ContainerAccepts.TRADE_GOODS_ONLY);
        CargoContainerBlockEntity be = crate(helper, POS);
        helper.assertTrue(be.canPlaceItem(0, new ItemStack(Items.SUGAR)), "sugar is a trade good");
        helper.assertFalse(be.canPlaceItem(0, new ItemStack(Items.DIRT)), "dirt refused");
        helper.assertValueEqual(be.insert(new ItemStack(Items.DIRT, 5)), 0, "nothing inserted");
        helper.assertValueEqual(be.room(new ItemStack(Items.DIRT)), 0, "no room for dirt");
        helper.succeed();
    }
}
