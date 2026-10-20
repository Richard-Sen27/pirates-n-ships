package com.richardsenger.piratesnships.mob.client;

import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobKind;
import com.richardsenger.piratesnships.mob.kraken.KrakenContent;
import com.richardsenger.piratesnships.mob.kraken.client.KrakenRenderer;
import com.richardsenger.piratesnships.platform.event.ClientEvents;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.SpawnEggItem;

/** Client registration of the mobs (physical client only): the humanoids share one renderer class, a texture each; the shark and the kraken have their own (the kraken's hit-box parts render nothing). */
public final class MobClient {

    private MobClient() {
    }

    public static void init() {
        ClientEvents.registerEntityRenderer(MobContent.PIRATE, ctx -> new HumanoidGeoRenderer<>(ctx, new PirateModel())); // MOB4: per-kind look
        ClientEvents.registerEntityRenderer(MobContent.SAILOR, ctx -> new HumanoidGeoRenderer<>(ctx, new SailorModel())); // MOB5: looks
        ClientEvents.registerEntityRenderer(MobContent.NAVY_SOLDIER, ctx -> new HumanoidGeoRenderer<>(ctx, new SeafarerModel<>(MobKind.NAVY_SOLDIER.id())));
        ClientEvents.registerEntityRenderer(MobContent.NAVY_OFFICER, ctx -> new HumanoidGeoRenderer<>(ctx, new SeafarerModel<>(MobKind.NAVY_OFFICER.id())));
        // ART6: the captain's own model and texture (MobKind.artId), named by his custom name
        ClientEvents.registerEntityRenderer(MobContent.PIRATE_CAPTAIN, ctx -> new HumanoidGeoRenderer<>(ctx, new SeafarerModel<>(MobKind.PIRATE_CAPTAIN.artId())));
        // PRT1a: the harbor master is a texture variant on the sailor's geometry (MobKind.geoId)
        ClientEvents.registerEntityRenderer(MobContent.HARBOR_MASTER, ctx -> new HumanoidGeoRenderer<>(ctx,
                new SeafarerModel<>(MobKind.HARBOR_MASTER.geoId(), MobKind.HARBOR_MASTER.artId())));
        ClientEvents.registerEntityRenderer(MobContent.SHARK, SharkRenderer::new);
        ClientEvents.registerEntityRenderer(MobContent.SEAGULL, com.richardsenger.piratesnships.mob.seagull.client.SeagullRenderer::new); // MOB8
        com.richardsenger.piratesnships.mob.seagull.client.SeagullVoices.init();
        ClientEvents.registerEntityRenderer(KrakenContent.KRAKEN, KrakenRenderer::new);
        ClientEvents.registerEntityRenderer(KrakenContent.PART, NoopRenderer::new);
        // KRK2: vanilla tints one egg per entity type (the plain kraken's); the elder's egg gets its tint here
        ClientEvents.registerItemColor((stack, layer) -> FastColor.ARGB32.opaque(
                ((SpawnEggItem) stack.getItem()).getColor(layer)), KrakenContent.ELDER_SPAWN_EGG);
    }
}
