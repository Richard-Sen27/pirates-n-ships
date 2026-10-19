package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import com.richardsenger.piratesnships.core.gametest.GameTestTemplates;
import com.richardsenger.piratesnships.core.gametest.ModGameTest;
import com.richardsenger.piratesnships.core.gametest.ModGameTests;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobTestSupport;
import com.richardsenger.piratesnships.mob.entity.SeafarerMob;
import com.richardsenger.piratesnships.sailing.ship.SailingGameTestsShips;
import com.richardsenger.piratesnships.ship.ShipData;
import com.richardsenger.piratesnships.ship.ShipRegistry;
import com.richardsenger.piratesnships.ship.decor.ShipDecor;
import com.richardsenger.piratesnships.ship.hull.runtime.DryHullGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Custom faction flags in a world (FLG4, docs/design.md §4.7 "Custom faction flags"): the {@code flag_banner} recipe
 * through the recipe manager, the field kept by the pole (hoisting, saving, striking, taking down), the law still
 * reading a customised Jolly Roger as the Jolly Roger, and the config toggle.
 */
public final class FlagBannerGameTests {

    private static final net.minecraft.resources.ResourceLocation RECIPE = FlagField.ID;
    /** The flagpole on the deck, relative to the helm (as in {@code law.world.FlagWorldGameTests}). */
    private static final BlockPos POLE_FROM_HELM = new BlockPos(-1, 0, -1);

    private FlagBannerGameTests() {
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.of(FlagBannerGameTests.class);
    }

    // --- helpers ---

    /** A red banner with a white middle stripe (the playtest's flag). */
    private static ItemStack stripedRedBanner(GameTestHelper h) {
        ItemStack banner = new ItemStack(Items.RED_BANNER);
        var stripe = h.getLevel().registryAccess().registryOrThrow(Registries.BANNER_PATTERN).getHolderOrThrow(BannerPatterns.STRIPE_MIDDLE);
        banner.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder().add(stripe, DyeColor.WHITE).build());
        return banner;
    }

    /** A Jolly Roger with the field of {@link #stripedRedBanner}. */
    private static ItemStack customisedJollyRoger(GameTestHelper h) {
        ItemStack flag = new ItemStack(Flags.JOLLY_ROGER_FLAG.get());
        flag.set(Flags.FLAG_BANNER.get(), FlagField.ofBanner(stripedRedBanner(h)));
        return flag;
    }

    private static Optional<RecipeHolder<CraftingRecipe>> recipe(GameTestHelper h, CraftingInput input) {
        return h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
    }

    private static ItemStack craft(GameTestHelper h, CraftingInput input) {
        RecipeHolder<CraftingRecipe> holder = recipe(h, input)
                .orElseThrow(() -> new GameTestAssertException("no recipe takes " + input.items()));
        h.assertValueEqual(holder.id(), RECIPE, "the recipe");
        return holder.value().assemble(input, h.getLevel().registryAccess());
    }

    private static int delay() {
        return Math.max(0, FlagConfig.HOIST_DELAY_TICKS.get());
    }

    // --- the recipe ---

    @ModGameTest
    public static void aFlagCraftedWithABannerTakesItsField(GameTestHelper h) {
        ItemStack banner = stripedRedBanner(h);
        for (var entry : Flags.flagItems()) {
            CraftingInput input = CraftingInput.of(3, 3, List.of(ItemStack.EMPTY, new ItemStack(entry.get()), ItemStack.EMPTY,
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, banner.copy(), ItemStack.EMPTY, ItemStack.EMPTY));
            ItemStack out = craft(h, input);
            h.assertTrue(out.is(entry.get()) && out.getCount() == 1, entry.id() + ": got " + out);
            FlagField field = out.get(Flags.FLAG_BANNER.get());
            h.assertValueEqual(field, FlagField.ofBanner(banner), entry.id() + " field");
            h.assertValueEqual(Flags.kindOf(out), Flags.kindOf(new ItemStack(entry.get())), entry.id() + ": still the faction's flag");
            NonNullList<ItemStack> left = recipe(h, input).orElseThrow().value().getRemainingItems(input);
            h.assertTrue(left.stream().allMatch(ItemStack::isEmpty), "the banner is used up: " + left);
        }
        // a customised flag takes a new field; two banners or an extra item are refused
        CraftingInput again = CraftingInput.of(2, 1, List.of(customisedJollyRoger(h), new ItemStack(Items.BLUE_BANNER)));
        h.assertValueEqual(craft(h, again).get(Flags.FLAG_BANNER.get()), new FlagField(DyeColor.BLUE, BannerPatternLayers.EMPTY), "re-customised");
        h.assertTrue(recipe(h, CraftingInput.of(3, 1, List.of(new ItemStack(Flags.NAVY_FLAG.get()), banner.copy(), banner.copy())))
                .filter(r -> r.id().equals(RECIPE)).isEmpty(), "two banners");
        h.assertTrue(recipe(h, CraftingInput.of(3, 1, List.of(new ItemStack(Flags.NAVY_FLAG.get()), banner.copy(), new ItemStack(Items.STICK))))
                .filter(r -> r.id().equals(RECIPE)).isEmpty(), "an extra stick");
        h.succeed();
    }

    @ModGameTest
    public static void aCustomisedFlagCraftedAloneComesBackPlain(GameTestHelper h) {
        ItemStack out = craft(h, CraftingInput.of(1, 1, List.of(customisedJollyRoger(h))));
        h.assertTrue(out.is(Flags.JOLLY_ROGER_FLAG.get()), "got " + out);
        h.assertTrue(!out.has(Flags.FLAG_BANNER.get()), "the field is gone: " + out.getComponents());
        h.assertTrue(ItemStack.isSameItemSameComponents(out, new ItemStack(Flags.JOLLY_ROGER_FLAG.get())), "a plain Jolly Roger");
        h.assertTrue(recipe(h, CraftingInput.of(1, 1, List.of(new ItemStack(Flags.NAVY_FLAG.get()))))
                .filter(r -> r.id().equals(RECIPE)).isEmpty(), "a plain flag alone makes nothing");
        h.succeed();
    }

    @ModGameTest(batch = "pirates_n_ships_config_flags_custom_faction_flags")
    public static void theRecipeIsRefusedWhileSwitchedOff(GameTestHelper h) {
        ConfigOverrides.during(h, FlagConfig.CUSTOM_FACTION_FLAGS, false);
        h.assertTrue(recipe(h, CraftingInput.of(2, 1, List.of(new ItemStack(Flags.MERCHANT_FLAG.get()), stripedRedBanner(h))))
                .filter(r -> r.id().equals(RECIPE)).isEmpty(), "customising while off");
        h.assertTrue(recipe(h, CraftingInput.of(1, 1, List.of(customisedJollyRoger(h))))
                .filter(r -> r.id().equals(RECIPE)).isEmpty(), "stripping while off");
        h.succeed();
    }

    // --- the pole ---

    @ModGameTest(template = GameTestTemplates.EMPTY_9)
    public static void thePoleKeepsTheFieldAcrossSaveAndSync(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ShipDecor.FLAGPOLE.get());
        FlagpoleBlockEntity be = h.getBlockEntity(rel);
        ItemStack flag = customisedJollyRoger(h);
        be.commandSet(flag, false, null);
        h.assertValueEqual(be.reading(), FlagReading.flying(FlagKind.JOLLY_ROGER), "reading");
        h.assertValueEqual(be.clothTint(), FlagTint.rgb(DyeColor.RED), "the cloth takes the field's colour");
        HolderLookup.Provider registries = h.getLevel().registryAccess();
        for (CompoundTag tag : List.of(be.saveWithFullMetadata(registries), be.getUpdateTag(registries))) {
            // as a chunk load or a client's block entity update does: a fresh block entity reads the tag
            FlagpoleBlockEntity pole = new FlagpoleBlockEntity(h.absolutePos(rel), h.getBlockState(rel));
            pole.loadWithComponents(tag, registries);
            h.assertValueEqual(pole.state().kind(), FlagKind.JOLLY_ROGER, "kind after loading");
            h.assertTrue(ItemStack.isSameItemSameComponents(pole.state().flagItem(), flag), "item after loading: " + pole.state().flagItem());
            h.assertValueEqual(FlagField.of(pole.state().flagItem()), FlagField.of(flag), "field after loading");
            h.assertValueEqual(pole.clothTint(), FlagTint.rgb(DyeColor.RED), "tint after loading");
            h.assertValueEqual(FlagBanner.layers(FlagKind.JOLLY_ROGER, pole.state().flagItem()).size(), 1, "the stripe is drawn");
        }
        h.succeed();
    }

    @ModGameTest(template = GameTestTemplates.EMPTY_9, timeoutTicks = 1200)
    public static void hoistStrikeAndTakeDownGiveTheFieldBack(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ShipDecor.FLAGPOLE.get());
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack flag = customisedJollyRoger(h);
        FlagpoleBlockEntity be = h.getBlockEntity(rel);
        int wait = delay() + 3;
        h.startSequence()
                .thenExecute(() -> {
                    be.interact(player, new FlagpoleMachine.Input.Hoist(FlagKind.JOLLY_ROGER, flag.copy()));
                    // VIS1a: the flag being hoisted is drawn in its field's colour while it runs up
                    FlagHoist.Frame f = FlagHoist.frame(be.state(), h.getLevel().getGameTime(), 3, true);
                    if (be.state().pending().isPresent()) {
                        h.assertValueEqual(f.kind(), FlagKind.JOLLY_ROGER, "frame kind during the hoist");
                        h.assertValueEqual(f.tint(), FlagTint.rgb(DyeColor.RED), "frame tint during the hoist");
                        h.assertValueEqual(FlagBanner.layers(f.kind(), f.item()).size(), 1, "frame layers during the hoist");
                    }
                })
                .thenExecuteAfter(wait, () -> {
                    h.assertValueEqual(be.reading(), FlagReading.flying(FlagKind.JOLLY_ROGER), "after hoisting");
                    h.assertValueEqual(FlagField.of(be.state().flagItem()), FlagField.of(flag), "the pole's field");
                    be.interact(player, new FlagpoleMachine.Input.Toggle());
                })
                .thenExecuteAfter(wait, () -> {
                    h.assertValueEqual(be.reading(), FlagReading.struck(FlagKind.JOLLY_ROGER), "after striking");
                    h.assertValueEqual(FlagField.of(be.state().flagItem()), FlagField.of(flag), "a struck flag keeps its field");
                    be.interact(player, new FlagpoleMachine.Input.TakeDown());
                })
                .thenExecuteAfter(wait, () -> {
                    h.assertValueEqual(be.reading(), FlagReading.NO_FLAG, "after taking down");
                    ItemStack back = ItemStack.EMPTY;
                    for (ItemStack s : player.getInventory().items) if (s.is(Flags.JOLLY_ROGER_FLAG.get())) back = s;
                    h.assertTrue(ItemStack.isSameItemSameComponents(back, flag), "taken down: " + back + " " + back.getComponents());
                })
                .thenSucceed();
    }

    // --- the law ---

    /**
     * A customised Jolly Roger on a ship (the fixture of {@code law.world.FlagWorldGameTests}: basin, land with a navy
     * soldier about 12 blocks off) is the Jolly Roger to the ship's record, the allegiance cache and the navy, which
     * goes for the player aboard. Its own batch: the navy watches 48 blocks.
     */
    @ModGameTest(template = GameTestTemplates.EMPTY_24, timeoutTicks = 400, batch = "pirates_n_ships_flags_world_custom_faction")
    public static void aCustomisedJollyRogerIsTheJollyRogerToTheNavy(GameTestHelper h) {
        DryHullGameTests.basin(h, 0, 13, true);
        for (int x = 14; x < 24; x++) {
            for (int z = 0; z < 24; z++) {
                for (int y = 1; y <= 8; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
        SailingGameTestsShips.openSky(h, 24);
        BlockPos helm = DryHullGameTests.hull(h, 4, false);
        BlockPos pole = helm.offset(POLE_FROM_HELM);
        h.setBlock(pole, ShipDecor.FLAGPOLE.get());
        FlagpoleBlockEntity be = h.getBlockEntity(pole);
        ItemStack flag = customisedJollyRoger(h);
        be.commandSet(flag, false, null);
        DryHullGameTests.Fixture f = DryHullGameTests.assemble(h, helm);
        BlockPos plotPole = f.helmPlot().offset(POLE_FROM_HELM);
        if (!(h.getLevel().getBlockEntity(plotPole) instanceof FlagpoleBlockEntity aboard)) {
            throw new GameTestAssertException("the flagpole was not assembled at " + plotPole);
        }
        h.assertValueEqual(FlagField.of(aboard.state().flagItem()), FlagField.of(flag), "the field after assembly");
        ShipRegistry registry = ShipRegistry.get(h.getLevel().getServer());
        ShipData d = registry.find(f.ship().id()).orElseThrow(() -> new GameTestAssertException("no ship record"));
        h.assertValueEqual(d.flag(), FlagReading.flying(FlagKind.JOLLY_ROGER), "the ship's flag");
        h.assertValueEqual(ShipAllegiance.of(f.ship()), FlagReading.flying(FlagKind.JOLLY_ROGER), "cached allegiance");

        Player player = MobTestSupport.playerInLevel(h, new Vec3(1.5, 12, 1.5), 0f);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
        Runnable put = () -> {
            if (!f.ship().isRemoved()) {
                Vec3 at = f.ship().toWorld(Vec3.atBottomCenterOf(f.helmPlot().east()));
                player.setPos(at.x, at.y, at.z);
            }
        };
        put.run();
        h.onEachTick(put);
        registry.put(new ShipData(d.id(), d.name(), Optional.of(player.getUUID()), d.crew(), d.flag(), d.dimension(), d.blownCoverUntil()));
        SeafarerMob soldier = h.spawn(MobContent.NAVY_SOLDIER.get(), new BlockPos(19, 9, 11));
        soldier.setYRot(90f);
        soldier.setYHeadRot(90f);
        soldier.yBodyRot = 90f;
        soldier.setStationary(true);
        h.succeedWhen(() -> h.assertTrue(soldier.getTarget() == player,
                "the navy ignores the crew of a customised Jolly Roger: target " + soldier.getTarget()));
    }
}
