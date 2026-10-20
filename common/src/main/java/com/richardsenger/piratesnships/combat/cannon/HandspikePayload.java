package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.Constants;
import com.richardsenger.piratesnships.platform.event.CommonEvents;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client → server (CAN4b): the player holds the handspike key (the sprint key) down or let it go. Vanilla sends the
 * sprint key only while the player runs, and a gunner stands at the gun, so {@code client/CannonClient} sends the key's
 * state whenever it changes. A use of a gun's rear while it is held trains the gun {@link CannonTraverse#JUMP} steps at
 * once ({@link #held}). Kept in memory; cleared when the player leaves and when the server stops.
 */
public record HandspikePayload(boolean held) implements CustomPacketPayload {

    public static final Type<HandspikePayload> TYPE = new Type<>(Constants.id("handspike"));
    public static final StreamCodec<ByteBuf, HandspikePayload> CODEC =
            ByteBufCodecs.BOOL.map(HandspikePayload::new, HandspikePayload::held);

    private static final Set<UUID> HELD = ConcurrentHashMap.newKeySet();

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Server handler (main thread). */
    public static void handle(HandspikePayload payload, Player player) {
        if (player != null) set(player, payload.held());
    }

    /** Whether {@code player} holds the handspike key (or runs, which needs the sprint key too). */
    public static boolean held(Player player) {
        return player.isSprinting() || HELD.contains(player.getUUID());
    }

    /** Sets the key's state for {@code player} (the payload, and the GameTests). */
    public static void set(Player player, boolean held) {
        if (held) HELD.add(player.getUUID());
        else HELD.remove(player.getUUID());
    }

    /** Clears a player's state when it leaves, and all of it when the server stops. Called from {@code CannonModule}. */
    static void register() {
        CommonEvents.PLAYER_LOGOUT.register(p -> HELD.remove(p.getUUID()));
        CommonEvents.SERVER_STOPPED.register(server -> HELD.clear());
    }
}
