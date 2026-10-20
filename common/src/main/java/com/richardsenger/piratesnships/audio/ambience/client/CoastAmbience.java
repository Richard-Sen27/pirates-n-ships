package com.richardsenger.piratesnships.audio.ambience.client;

import com.richardsenger.piratesnships.audio.AmbienceMix;
import com.richardsenger.piratesnships.audio.AudioConfig;
import com.richardsenger.piratesnships.audio.VillageSounds;
import com.richardsenger.piratesnships.audio.ambience.AmbiencePayload;
import com.richardsenger.piratesnships.audio.ambience.TavernRoom;
import com.richardsenger.piratesnships.platform.event.ClientEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import org.jetbrains.annotations.Nullable;

/**
 * The tavern ambience on the client (AUD2; physical client only, set up from {@code AudioModule.initClient}). Every
 * client tick it turns the server's last {@link AmbiencePayload} and the client config into a fading loop: the tavern
 * ({@code ambience.tavern}) at the room's centre, {@link TavernRoom#gain}, faded over {@link #TAVERN_FADE_TICKS}.
 * Minecraft's sound engine has no filters, so "muffled" is just quieter.
 * <p>
 * Until MOB8 this also played a gull loop and single cries around the player near ports, ships and wrecks. The gulls are
 * birds now ({@code mob.seagull}); their cries and the flock layer come from them ({@code mob.seagull.client.SeagullVoices}).
 */
public final class CoastAmbience {

    /** The tavern's fade in and out, 2 s. */
    public static final int TAVERN_FADE_TICKS = 40;

    private static @Nullable AmbienceLoop tavern;
    private static @Nullable TavernRoom tavernRoom;
    private static double tavernGain;

    private CoastAmbience() {
    }

    public static void init() {
        ClientEvents.CLIENT_TICK_END.register(CoastAmbience::tick);
        ClientEvents.CLIENT_DISCONNECT.register(mc -> reset());
    }

    private static void reset() {
        AmbiencePayload.reset();
        if (tavern != null) tavern.finish();
        tavern = null;
        tavernRoom = null;
        tavernGain = 0;
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            if (tavern != null) reset();
            return;
        }
        if (mc.isPaused()) return;
        tickTavern(mc.getSoundManager(), player, AmbiencePayload.latest(), AudioConfig.AMBIENCE_VOLUME.get());
    }

    private static void tickTavern(SoundManager sounds, LocalPlayer player, AmbiencePayload state, double ambience) {
        TavernRoom room = state.tavern().orElse(null);
        double target = 0;
        if (room != null && AudioConfig.TAVERN.get()) {
            target = TavernRoom.gain(room.outside(player.getX(), player.getEyeY(), player.getZ()), state.residents(),
                    AudioConfig.TAVERN_MIN_RESIDENTS.get()) * AudioConfig.TAVERN_VOLUME.get() * ambience;
            target = AmbienceMix.apply(AmbienceMix.Layer.TAVERN, target);
        }
        if (room != null && !room.equals(tavernRoom) && tavern != null && tavernGain <= 0) {
            tavern.finish(); // another tavern: start over at its centre
            tavern = null;
        }
        tavernGain = TavernRoom.fade(tavernGain, target, TAVERN_FADE_TICKS);
        if (tavernGain > 0 && room != null && (tavern == null || !sounds.isActive(tavern))) {
            tavernRoom = room;
            tavern = new AmbienceLoop(VillageSounds.TAVERN.get(), SoundInstance.Attenuation.NONE, room.centreX(), room.centreY(), room.centreZ());
            sounds.play(tavern);
        }
        if (tavern != null) {
            tavern.volume((float) tavernGain);
            if (tavernGain <= 0) {
                tavern.finish();
                tavern = null;
                tavernRoom = null;
            }
        }
    }
}
