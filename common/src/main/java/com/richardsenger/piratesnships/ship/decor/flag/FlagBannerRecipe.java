package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.law.flag.FlagKind;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

import java.util.ArrayList;
import java.util.List;

/**
 * The special crafting recipe {@code pirates_n_ships:flag_banner} (FLG4, docs/design.md §4.7 "Custom faction flags"),
 * the flag's take on vanilla's shield-and-banner recipe: a faction flag and a banner, shapeless, give the flag with the
 * banner as its field ({@link FlagField}, the banner is used up); a customised flag alone in the grid comes back plain.
 * The rules are {@link FlagBannerRules}; nothing matches while {@code flags.custom_faction_flags} is off.
 * <p>
 * A special recipe (no recipe book entry, its JSON only names the type), but a {@link ShapelessRecipe} rather than a
 * bare {@code CustomRecipe}: its ingredients (any faction flag, any banner) and a sample result (a Jolly Roger on a red
 * field) are what the Almanac's recipe panel ({@code almanac/client/RecipeView}) draws, which shows nothing but the
 * result for any other recipe class. {@link #matches} and {@link #assemble} are this class's own.
 */
public class FlagBannerRecipe extends ShapelessRecipe {

    public FlagBannerRecipe(CraftingBookCategory category) {
        super("", category, sample(), NonNullList.of(Ingredient.EMPTY,
                Ingredient.of(Flags.MERCHANT_FLAG.get(), Flags.NAVY_FLAG.get(), Flags.JOLLY_ROGER_FLAG.get()),
                Ingredient.of(ItemTags.BANNERS)));
    }

    /** What the Almanac's panel shows as the result: a Jolly Roger on a red field. */
    private static ItemStack sample() {
        ItemStack flag = new ItemStack(Flags.JOLLY_ROGER_FLAG.get());
        flag.set(Flags.FLAG_BANNER.get(), new FlagField(DyeColor.RED, BannerPatternLayers.EMPTY));
        return flag;
    }

    /** What one grid slot holds, for {@link FlagBannerRules}. */
    static FlagBannerRules.Slot slot(ItemStack stack) {
        if (stack.getItem() instanceof BannerItem) return FlagBannerRules.Slot.BANNER;
        FlagKind kind = Flags.kindOf(stack);
        if (kind == null || !FlagField.faction(kind)) return FlagBannerRules.Slot.OTHER;
        return FlagField.of(stack) == null ? FlagBannerRules.Slot.PLAIN_FLAG : FlagBannerRules.Slot.CUSTOMISED_FLAG;
    }

    static FlagBannerRules.Result result(CraftingInput input) {
        List<FlagBannerRules.Slot> slots = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty()) slots.add(slot(stack));
        }
        return FlagBannerRules.match(slots, FlagConfig.CUSTOM_FACTION_FLAGS.get());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return result(input) != FlagBannerRules.Result.NONE;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        FlagBannerRules.Result result = result(input);
        if (result == FlagBannerRules.Result.NONE) return ItemStack.EMPTY;
        ItemStack flag = ItemStack.EMPTY;
        FlagField field = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof BannerItem) field = FlagField.ofBanner(stack);
            else flag = stack.copyWithCount(1);
        }
        if (result == FlagBannerRules.Result.STRIP) flag.remove(Flags.FLAG_BANNER.get());
        else if (field != null) flag.set(Flags.FLAG_BANNER.get(), field);
        return flag;
    }

    /** One slot is enough: a customised flag alone is stripped. */
    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Flags.FLAG_BANNER_RECIPE.get();
    }
}
