package com.richardsenger.piratesnships.audio.ambience;

import com.richardsenger.piratesnships.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Server to client (AUD2): what the server knows of the player's surroundings for the tavern ambience, sent when it
 * changes ({@link AmbienceWatch}). The client decides what plays from it and its config. Until MOB8 it also carried the
 * sea, a port and a wreck nearby for a gull loop; the gulls are birds now and cry from where they are.
 *
 * @param tavern       the tavern room within reach (empty: none)
 * @param residents    villagers inside that room
 */
public record AmbiencePayload(Optional<TavernRoom> tavern, int residents) implements CustomPacketPayload {

    public static final Type<AmbiencePayload> TYPE = new Type<>(Constants.id("ambience"));

    public static final AmbiencePayload NONE = new AmbiencePayload(Optional.empty(), 0);

    public static final StreamCodec<ByteBuf, AmbiencePayload> CODEC = StreamCodec.of(AmbiencePayload::write, AmbiencePayload::read);

    /** The last state the client received (client thread; read by the ambience players). */
    private static volatile AmbiencePayload latest = NONE;

    private static void write(ByteBuf buf, AmbiencePayload p) {
        buf.writeBoolean(p.tavern.isPresent());
        if (p.tavern.isPresent()) {
            TavernRoom r = p.tavern.get();
            for (int v : new int[]{r.minX(), r.minY(), r.minZ(), r.maxX(), r.maxY(), r.maxZ()}) buf.writeInt(v);
        }
        buf.writeShort(Math.min(p.residents, Short.MAX_VALUE));
    }

    private static AmbiencePayload read(ByteBuf buf) {
        Optional<TavernRoom> room = buf.readBoolean()
                ? Optional.of(new TavernRoom(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()))
                : Optional.empty();
        return new AmbiencePayload(room, buf.readShort());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Client handler: keeps the state for the ambience players. Touches no client class. */
    public static void receive(AmbiencePayload payload, @Nullable Player player) {
        latest = payload;
    }

    /** The last received state ({@link #NONE} before the first or after a disconnect). */
    public static AmbiencePayload latest() {
        return latest;
    }

    /** Forgets the state (disconnect). */
    public static void reset() {
        latest = NONE;
    }
}
