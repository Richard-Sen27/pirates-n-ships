package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.core.datagen.DataContributions;
import com.richardsenger.piratesnships.ship.decor.wood.WoodFamily;
import com.richardsenger.piratesnships.core.datagen.LangBuilder;
import com.richardsenger.piratesnships.core.datagen.ModelContext;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import com.richardsenger.piratesnships.platform.registry.RegistryEntry;
import com.richardsenger.piratesnships.ship.decor.ShipDecor;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import com.richardsenger.piratesnships.ship.decor.FlagpoleBlock;
import net.minecraft.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.data.models.blockstates.PropertyDispatch;
import net.minecraft.data.models.blockstates.Variant;
import net.minecraft.data.models.blockstates.VariantProperties;
import net.minecraft.data.models.model.ModelLocationUtils;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.Map;

/**
 * Datagen for flags. The flagpole's block state shows only the pole (hand-made {@code block/flagpole} and, VIS1a,
 * {@code block/flagpole_<part>} by {@link FlagpolePart});
 * the cloth is drawn by the block entity renderer ({@code client/FlagClothRenderer}, geometry in
 * {@link FlagClothModel}) at the flag's continuous downwind yaw.
 */
public final class FlagData {

    private FlagData() {
    }

    public static void gather(DataContributions data) {
        data.lang(FlagData::lang);
        data.models(FlagData::models);
        data.recipes(FlagData::recipes);
        data.itemTags(tags -> tags.tag(Flags.FLAGS)
                .add(Flags.MERCHANT_FLAG.get(), Flags.NAVY_FLAG.get(), Flags.JOLLY_ROGER_FLAG.get())
                .addTag(ItemTags.BANNERS));
    }

    private static void lang(LangBuilder lang) {
        lang.item(Flags.MERCHANT_FLAG, "Merchant Flag")
                .item(Flags.NAVY_FLAG, "Navy Flag")
                .item(Flags.JOLLY_ROGER_FLAG, "Jolly Roger")
                .add(FlagpoleBlockEntity.kindKey(FlagKind.NONE), "no flag")
                .add(FlagpoleBlockEntity.kindKey(FlagKind.MERCHANT), "merchant flag")
                .add(FlagpoleBlockEntity.kindKey(FlagKind.NAVY), "navy flag")
                .add(FlagpoleBlockEntity.kindKey(FlagKind.JOLLY_ROGER), "Jolly Roger")
                .add(FlagpoleBlockEntity.kindKey(FlagKind.CUSTOM), "custom flag")
                .add(FactionFlagItem.FIELD_KEY, "Field: %s");
        // MSG1: only the feedback FlagpoleBlockEntity#shown puts on the action bar has a line
        Map<FlagpoleMachine.Feedback, String> feedback = Map.ofEntries(
                Map.entry(FlagpoleMachine.Feedback.NO_FLAG, "No flag: use a flag or banner on it"),
                Map.entry(FlagpoleMachine.Feedback.STRUCK, "Colors struck: you signal surrender"));
        feedback.forEach((f, text) -> lang.add(FlagpoleBlockEntity.feedbackKey(f), text));
        lang.add(FlagpoleBlock.TOO_TALL_KEY, "A flagpole is at most %s blocks tall");
        String k = FlagCommands.KEY;
        lang.add(k + "not_a_flagpole", "That block is not a flagpole")
                .add(k + "unknown_kind", "Unknown flag kind")
                .add(k + "no_flag", "That flagpole flies no flag")
                .add(k + "get", "Flag: %s, %s. Hoisted by: %s. Pending: %s")
                .add(k + "status.no_flag", "no flag")
                .add(k + "status.flying", "flying")
                .add(k + "status.struck", "struck")
                .add(k + "set", "Flagpole now flies: %s")
                .add(k + "struck", "Colors struck")
                .add(k + "raised", "Colors raised");
    }

    private static void models(ModelContext m) {
        // The flag items' models are hand-made folded bundles (art/models/<flag>.bbmodel, design.md §4.8, ART1b)
        // Hand-made Blockbench models (art/models/flagpole*.bbmodel), one per part of a tall pole (VIS1a), never
        // turned; the flag and facing do not show: the cloth is drawn by the FlagClothRenderer at the flag's exact
        // downwind yaw (FL1), not by the block model. WOOD3: log-only parents, a child per wood with the log as
        // particle; the item is the wood's single pole.
        WoodFamily<FlagpoleBlock> poles = ShipDecor.FLAGPOLES;
        for (FlagpolePart part : FlagpolePart.values()) poles.childModels(m, parentModel(part), WoodFamily.Particle.LOG);
        poles.itemModels(m, parentModel(FlagpolePart.SINGLE), WoodFamily.Particle.LOG);
        poles.forEach((wood, pole) -> m.blockStates().accept(MultiVariantGenerator.multiVariant(pole)
                .with(PropertyDispatch.property(FlagpoleBlock.PART)
                        .generate(part -> Variant.variant().with(VariantProperties.MODEL, partModel(pole, part))))));
    }

    /** The hand-made parent of a flagpole part: {@code block/flagpole} for a lone pole, {@code block/flagpole_<part>} otherwise. */
    public static ResourceLocation parentModel(FlagpolePart part) {
        return Constants.id(part == FlagpolePart.SINGLE ? "block/flagpole" : "block/flagpole_" + part.getSerializedName());
    }

    /** The model of a flagpole part in {@code pole}'s wood: {@code block/<wood>_flagpole[_<part>]} (WOOD3). */
    public static ResourceLocation partModel(FlagpoleBlock pole, FlagpolePart part) {
        return WoodFamily.child(pole.wood(), parentModel(part));
    }

    private static void recipes(RecipeOutput out) {
        flagRecipe(out, Flags.MERCHANT_FLAG, Items.WHITE_WOOL, Items.RED_DYE);
        flagRecipe(out, Flags.NAVY_FLAG, Items.BLUE_WOOL, Items.WHITE_DYE);
        flagRecipe(out, Flags.JOLLY_ROGER_FLAG, Items.BLACK_WOOL, Items.BONE);
        // FLG4: a faction flag and a banner (or a customised flag alone), like the shield's banner recipe
        SpecialRecipeBuilder.special(FlagBannerRecipe::new).save(out, Flags.FLAG_BANNER_RECIPE.id());
    }

    /** Shapeless: a stick, two wool and a marker item. */
    private static void flagRecipe(RecipeOutput out, RegistryEntry<Item, Item> flag, Item wool, Item marker) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.DECORATIONS, flag.get())
                .requires(Items.STICK).requires(wool, 2).requires(marker)
                .unlockedBy("has_" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(wool).getPath(),
                        InventoryChangeTrigger.TriggerInstance.hasItems(wool))
                .save(out, flag.id());
    }
}
