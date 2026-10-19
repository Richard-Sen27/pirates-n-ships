package com.richardsenger.piratesnships.crew.hiring;

import com.richardsenger.piratesnships.mob.pirate.PirateKind;
import com.richardsenger.piratesnships.mob.pirate.PirateKindConfig;
import com.richardsenger.piratesnships.mob.sailor.SailorConfig;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import net.minecraft.util.RandomSource;

import java.util.UUID;

/**
 * LIFE6: the look a desk candidate will wear, decided by its id alone (so the name made when the board is written and
 * the outfit made at the hire agree): an island pirate's kind ({@code mobs.pirate.kinds}), a village sailor's look
 * ({@code mobs.sailors.looks_enabled}). The navy ratings are men. The name is a woman's when the look is
 * ({@link PirateKind#woman()}, {@link SailorLooks#woman}).
 */
public final class CandidateLooks {

    private CandidateLooks() {
    }

    private static RandomSource random(UUID id) {
        return RandomSource.create(id.getLeastSignificantBits() ^ id.getMostSignificantBits() * 31L);
    }

    /** The kind the pirate candidate {@code id} signs on as. */
    public static PirateKind pirateKind(UUID id) {
        RandomSource r = random(id);
        return PirateKind.roll(r::nextDouble, PirateKindConfig.weights(), PirateKindConfig.ENABLED.get());
    }

    /** The look the sailor candidate {@code id} wears. */
    public static int sailorLook(UUID id) {
        return SailorLooks.roll(random(id), SailorConfig.LOOKS_ENABLED.get());
    }

    /** Whether candidate {@code id} of {@code kind} looks like a woman. */
    public static boolean woman(CandidateKind kind, UUID id) {
        return switch (kind) {
            case PIRATE -> pirateKind(id).woman();
            case SAILOR -> SailorLooks.woman(sailorLook(id));
            case NAVY -> false;
        };
    }
}
