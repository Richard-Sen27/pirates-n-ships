package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.Constants;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A faction flag item (Jolly Roger, navy, merchant). FLG4: a customised one ({@link FlagField}) lists its field in
 * the tooltip like a shield lists its banner: the base colour, then the pattern layers (at most six, as vanilla's
 * {@code BannerItem.appendHoverTextFromBannerBlockEntityTag}).
 */
public class FactionFlagItem extends Item {

    /** Tooltip line of a customised flag's base colour: "Field: %s". */
    public static final String FIELD_KEY = "item." + Constants.MOD_ID + ".flag.field";
    /** Vanilla's tooltip shows at most this many pattern layers. */
    public static final int TOOLTIP_LAYERS = 6;

    public FactionFlagItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.addAll(fieldLines(FlagField.of(stack)));
    }

    /** The tooltip lines of a field (none for a plain flag). */
    public static List<Component> fieldLines(@Nullable FlagField field) {
        if (field == null) return List.of();
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.translatable(FIELD_KEY, Component.translatable("color.minecraft." + field.base().getName()))
                .withStyle(ChatFormatting.GRAY));
        List<BannerPatternLayers.Layer> layers = field.patterns().layers();
        for (int i = 0; i < Math.min(layers.size(), TOOLTIP_LAYERS); i++) {
            lines.add(layers.get(i).description().withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
