package com.richardsenger.piratesnships.ship.decor.flag;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.richardsenger.piratesnships.law.flag.FlagKind;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** FLG4: the {@code flag_banner} component's value: codecs, taking it from a banner, which kinds carry one. */
class FlagFieldTest {

    private static HolderLookup.Provider registries;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createLookup();
    }

    private static Holder<BannerPattern> pattern(net.minecraft.resources.ResourceKey<BannerPattern> key) {
        return registries.lookupOrThrow(Registries.BANNER_PATTERN).getOrThrow(key);
    }

    @Test
    void codecRoundTripKeepsBaseAndLayersInOrder() {
        FlagField field = new FlagField(DyeColor.RED, new BannerPatternLayers.Builder()
                .add(pattern(BannerPatterns.STRIPE_MIDDLE), DyeColor.WHITE)
                .add(pattern(BannerPatterns.BORDER), DyeColor.BLACK).build());
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonElement json = FlagField.CODEC.encodeStart(ops, field).getOrThrow();
        assertEquals("red", json.getAsJsonObject().get("base").getAsString());
        FlagField back = FlagField.CODEC.parse(ops, json).getOrThrow();
        assertEquals(field.base(), back.base());
        assertEquals(2, back.patterns().layers().size());
        assertEquals(DyeColor.WHITE, back.patterns().layers().get(0).color());
        assertTrue(back.patterns().layers().get(0).pattern().is(BannerPatterns.STRIPE_MIDDLE));
        assertTrue(back.patterns().layers().get(1).pattern().is(BannerPatterns.BORDER));
    }

    @Test
    void aFieldWithoutPatternsSavesOnlyItsBase() {
        FlagField plain = new FlagField(DyeColor.BLUE, BannerPatternLayers.EMPTY);
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonElement json = FlagField.CODEC.encodeStart(ops, plain).getOrThrow();
        assertFalse(json.getAsJsonObject().has("patterns"), json.toString());
        assertEquals(plain, FlagField.CODEC.parse(ops, json).getOrThrow());
    }

    @Test
    void streamCodecRoundTrip() {
        Holder<BannerPattern> stripe = Holder.direct(new BannerPattern(ResourceLocation.withDefaultNamespace("stripe_bottom"), "block.minecraft.banner.stripe_bottom"));
        FlagField field = new FlagField(DyeColor.LIME, new BannerPatternLayers.Builder().add(stripe, DyeColor.PURPLE).build());
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        FlagField.STREAM_CODEC.encode(buf, field);
        assertEquals(field, FlagField.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void aBannerGivesItsBaseColourAndPatterns() {
        ItemStack banner = new ItemStack(Items.ORANGE_BANNER);
        BannerPatternLayers layers = new BannerPatternLayers.Builder().add(pattern(BannerPatterns.SKULL), DyeColor.BLACK).build();
        banner.set(DataComponents.BANNER_PATTERNS, layers);
        assertEquals(new FlagField(DyeColor.ORANGE, layers), FlagField.ofBanner(banner));
        assertEquals(new FlagField(DyeColor.GRAY, BannerPatternLayers.EMPTY), FlagField.ofBanner(new ItemStack(Items.GRAY_BANNER)));
        assertNull(FlagField.ofBanner(new ItemStack(Items.RED_WOOL)));
        assertNull(FlagField.ofBanner(ItemStack.EMPTY));
    }

    @Test
    void onlyTheFactionFlagsCarryAField() {
        assertTrue(FlagField.faction(FlagKind.JOLLY_ROGER));
        assertTrue(FlagField.faction(FlagKind.NAVY));
        assertTrue(FlagField.faction(FlagKind.MERCHANT));
        assertFalse(FlagField.faction(FlagKind.CUSTOM), "a banner flag is its banner");
        assertFalse(FlagField.faction(FlagKind.NONE));
        assertNull(FlagField.of(FlagKind.CUSTOM, new ItemStack(Items.RED_BANNER)));
        assertNull(FlagField.of(ItemStack.EMPTY));
    }
}
