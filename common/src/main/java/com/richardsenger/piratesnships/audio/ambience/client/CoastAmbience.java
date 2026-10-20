package com.richardsenger.piratesnships.audio.ambience.client;

import com.richardsenger.piratesnships.audio.AmbienceMix;
import com.richardsenger.piratesnships.audio.AudioConfig;
import com.richardsenger.piratesnships.audio.VillageSounds;
import com.richardsenger.piratesnships.audio.ambience.AmbiencePayload;
import com.richardsenger.piratesnships.audio.ambience.SeagullRules;
import com.richardsenger.piratesnships.audio.ambience.TavernRoom;
import com.richardsenger.piratesnships.platform.event.ClientEvents;
import com.richardsenger.piratesnships.ship.sable.ClientShipPoses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import org.jetbrains.annotations.Nullable;

/**
 * The coast and tavern ambience on the client (AUD2; physical client only, set up from {@code AudioModule.initClient}).
 * Every client tick it turns the server's last {@link AmbiencePayload}, the weather, the time and the client config into
 * two fading loops:
 * <ul>
 *   <li>the gulls ({@code ambience.seagulls}): {@link SeagullRules#volume}, drifting on {@link SeagullRules#orbit}
 *       around the player (no distance attenuation, the rules set the volume), with single
 *       {@code ambience.seagull_cry} calls at random points every 20 to 60 s;</li>
 *   <li>the tavern ({@code ambience.tavern}) at the room's centre: {@link TavernRoom#gain}, faded over
 *       {@link #TAVERN_FADE_TICKS}.</li>
 * </ul>
 * Minecraft's sound engine has no filters, so "muffled" is just quieter. A player on a ship counts as at sea when open
 * water is right below ({@link #AT_SEA_BLOCKS}).
 */
public final class CoastAmbience {

    /** The tavern's fade in and out, 2 s. */
    public static final int TAVERN_FADE_TICKS = 40;
    /** The gulls' fade, 3 s. */
    public static final int GULL_FADE_TICKS = 60;
    /** A ship within this many blocks of open sea water is at sea. */
    public static final double AT_SEA_BLOCKS = 16;

    private static final RandomSource RANDOM = RandomSource.create();
    private static @Nullable AmbienceLoop gulls;
    private static double gullGain;
    private static double phase = RANDOM.nextDouble() * Math.PI * 2;
    private static int cryIn = SeagullRules.cryInterval(RANDOM.nextDouble());
    private static @Nullable AmbienceLoop tavern;
    private static @Nullable TavernRoom tavernRoom;
    private static double tavernGain;
    private static long ticks;

    private CoastAmbience() {
    }

    public static void init() {
        ClientEvents.CLIENT_TICK_END.register(CoastAmbience::tick);
        ClientEvents.CLIENT_DISCONNECT.register(mc -> reset());
    }

    private static void reset() {
        AmbiencePayload.reset();
        if (gulls != null) gulls.finish();
        if (tavern != null) tavern.finish();
        gulls = null;
        tavern = null;
        tavernRoom = null;
        gullGain = 0;
        tavernGain = 0;
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            if (gulls != null || tavern != null) reset();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        AmbiencePayload state = AmbiencePayload.latest();
        double ambience = AudioConfig.AMBIENCE_VOLUME.get();
        tickGulls(mc.getSoundManager(), player, level, state, ambience);
        tickTavern(mc.getSoundManager(), player, state, ambience);
    }

    // --- gulls --------------------------------------------------------------------------------------------------

    private static void tickGulls(SoundManager sounds, LocalPlayer player, ClientLevel level, AmbiencePayload state, double ambience) {
        boolean atSea = ClientShipPoses.onShip(player) && state.seaDistance() >= 0 && state.seaDistance() <= AT_SEA_BLOCKS;
        int sky = level.getBrightness(LightLayer.SKY, BlockPos.containing(player.getEyePosition()));
        SeagullRules.Situation s = new SeagullRules.Situation(level.getDayTime(), level.getRainLevel(1f), level.getThunderLevel(1f),
                player.isEyeInFluid(FluidTags.WATER), SeagullRules.underground(player.getEyeY(), level.getSeaLevel(), sky),
                state.seaDistance(), state.nearPort() || state.nearWreck() || atSea);
        SeagullRules.Settings settings = new SeagullRules.Settings(AudioConfig.SEAGULLS.get(), AudioConfig.SEAGULL_VOLUME.get(),
                AudioConfig.SEAGULL_RANGE.get());
        double volume = SeagullRules.volume(s, settings) * ambience;
        double target = AmbienceMix.apply(AmbienceMix.Layer.GULLS, volume);
        gullGain = TavernRoom.fade(gullGain, target, GULL_FADE_TICKS);
        double[] o = SeagullRules.orbit(ticks, phase);
        if (gullGain > 0 && (gulls == null || !sounds.isActive(gulls))) {
            gulls = new AmbienceLoop(VillageSounds.SEAGULLS.get(), SoundInstance.Attenuation.NONE,
                    player.getX() + o[0], player.getY() + o[1], player.getZ() + o[2]);
            sounds.play(gulls);
        }
        if (gulls != null) {
            gulls.place(player.getX() + o[0], player.getY() + o[1], player.getZ() + o[2]);
            gulls.volume((float) gullGain);
            if (gullGain <= 0) {
                gulls.finish();
                gulls = null;
            }
        }
        if (volume <= 0) return;
        if (--cryIn > 0) return;
        cryIn = SeagullRules.cryInterval(RANDOM.nextDouble());
        double[] c = SeagullRules.orbit(ticks + RANDOM.nextInt(SeagullRules.ORBIT_TICKS), RANDOM.nextDouble() * Math.PI * 2);
        float cry = (float) (AmbienceMix.apply(AmbienceMix.Layer.CRIES, volume) * (0.6 + 0.4 * RANDOM.nextDouble()));
        float pitch = 0.9f + RANDOM.nextFloat() * 0.25f;
        sounds.play(new SimpleSoundInstance(VillageSounds.SEAGULL_CRY.id(), SoundSource.AMBIENT, cry, pitch, RANDOM,
                false, 0, SoundInstance.Attenuation.NONE, player.getX() + c[0], player.getY() + c[1], player.getZ() + c[2], false));
    }

    // --- tavern -------------------------------------------------------------------------------------------------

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
