package com.richardsenger.piratesnships.ship.decor.flag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jetbrains.annotations.Nullable;

/**
 * The field of a customised faction flag (FLG4, docs/design.md §4.7 "Custom faction flags"): the banner a Jolly Roger,
 * navy or merchant flag was crafted with, as its base colour and pattern layers. Kept on the flag item as the
 * {@code pirates_n_ships:flag_banner} component ({@link Flags#FLAG_BANNER}); the flagpole keeps it because it keeps the
 * hoisted item ({@link FlagpoleState#flagItem()}). Only the look: the flag's kind, and so the law, the NPCs and
 * {@code ShipData.flag}, stays the faction's ({@link Flags#kindOf}).
 *
 * @param base     the banner's base colour, drawn as the tint of the plain cloth
 * @param patterns the banner's pattern layers, drawn over it as on a banner flag (FLG2, {@link FlagBanner})
 */
public record FlagField(DyeColor base, BannerPatternLayers patterns) {

    /** The component's id, {@code pirates_n_ships:flag_banner}. */
    public static final ResourceLocation ID = Constants.id("flag_banner");

    public static final Codec<FlagField> CODEC = RecordCodecBuilder.create(i -> i.group(
            DyeColor.CODEC.fieldOf("base").forGetter(FlagField::base),
            BannerPatternLayers.CODEC.optionalFieldOf("patterns", BannerPatternLayers.EMPTY).forGetter(FlagField::patterns)
    ).apply(i, FlagField::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FlagField> STREAM_CODEC = StreamCodec.composite(
            DyeColor.STREAM_CODEC, FlagField::base,
            BannerPatternLayers.STREAM_CODEC, FlagField::patterns,
            FlagField::new);

    /** Resolved once the component is registered; null before (and in JUnit, where nothing of ours is registered). */
    private static volatile @Nullable DataComponentType<FlagField> type;

    /** The field a banner gives a flag: its base colour and its pattern layers; null for anything but a banner. */
    public static @Nullable FlagField ofBanner(ItemStack banner) {
        if (!(banner.getItem() instanceof BannerItem item)) return null;
        return new FlagField(item.getColor(), banner.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY));
    }

    /** The field on a flag item, or null for a plain flag (or anything without the component). */
    public static @Nullable FlagField of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        DataComponentType<FlagField> t = type();
        return t == null ? null : stack.get(t);
    }

    /**
     * The field drawn for a flag of {@code kind} made from {@code item}: the item's field for a faction flag (merchant,
     * navy, Jolly Roger), null for a plain one, a banner flag or no flag.
     */
    public static @Nullable FlagField of(FlagKind kind, ItemStack item) {
        return faction(kind) ? of(item) : null;
    }

    /** Whether flags of {@code kind} can carry a field: the three faction flags. */
    public static boolean faction(FlagKind kind) {
        return kind == FlagKind.MERCHANT || kind == FlagKind.NAVY || kind == FlagKind.JOLLY_ROGER;
    }

    @SuppressWarnings("unchecked")
    private static @Nullable DataComponentType<FlagField> type() {
        DataComponentType<FlagField> t = type;
        if (t == null) {
            t = (DataComponentType<FlagField>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ID);
            type = t;
        }
        return t;
    }
}
