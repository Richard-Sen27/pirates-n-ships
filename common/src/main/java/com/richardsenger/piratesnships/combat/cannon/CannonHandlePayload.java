package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;

/**
 * Client → server (CAN5): the player holding a carriage gun walks toward {@code (x, z)} (world frame, the movement input
 * turned by the player's yaw, at most 1 long), sent every tick while use stays down; {@code release} when the button is
 * let go (vanilla sends nothing when a held block use ends). The server applies it only to the player's own hold
 * ({@link CannonHands}).
 */
public record CannonHandlePayload(float x, float z, boolean release) implements CustomPacketPayload {

    public static final Type<CannonHandlePayload> TYPE = new Type<>(Constants.id("cannon_handle"));
    public static final StreamCodec<ByteBuf, CannonHandlePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, CannonHandlePayload::x,
            ByteBufCodecs.FLOAT, CannonHandlePayload::z,
            ByteBufCodecs.BOOL, CannonHandlePayload::release,
            CannonHandlePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Server handler (main thread). */
    public static void handle(CannonHandlePayload payload, Player player) {
        if (player == null) return;
        if (payload.release()) {
            CannonHands.release(player);
        } else {
            CannonHands.input(player, payload.x(), payload.z());
        }
    }
}
