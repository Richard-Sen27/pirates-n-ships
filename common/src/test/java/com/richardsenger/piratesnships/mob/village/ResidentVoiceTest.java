package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.ResidentVoice.Voice;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.VoiceSet;
import com.richardsenger.piratesnships.mob.village.ResidentVoice.WorkSound;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AUD2: the voice set follows the painted look, the work sound the station, the pitch the age. */
class ResidentVoiceTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theVoiceSetFollowsTheLook() {
        for (VillageRole role : VillageRole.values()) {
            for (int look = 0; look < VillagerOutfit.LOOKS; look++) {
                VoiceSet expected = VillagerOutfit.woman(role, look) ? VoiceSet.VOICE_B : VoiceSet.VOICE_A;
                assertEquals(expected, ResidentVoice.set(role, look), role + " look " + look);
            }
        }
        assertEquals(VoiceSet.VOICE_B, ResidentVoice.set(VillageRole.FISHWIFE, 0));
        assertEquals(VoiceSet.VOICE_B, ResidentVoice.set(VillageRole.SERVING_MAID, 2));
        assertEquals(VoiceSet.VOICE_A, ResidentVoice.set(VillageRole.SHIPWRIGHT, 1));
        assertEquals(VoiceSet.VOICE_B, ResidentVoice.set(VillageRole.CHILD, 1), "the girl");
        assertEquals(VoiceSet.VOICE_A, ResidentVoice.set(VillageRole.CHILD, 0), "the boy");
        assertEquals("voice_a", VoiceSet.VOICE_A.id());
    }

    @Test
    void theWorkSoundFollowsTheStation() {
        assertEquals(WorkSound.HAMMER, WorkSound.of(WorkKind.HAMMER));
        assertEquals(WorkSound.HAMMER, WorkSound.of(WorkKind.FORGE));
        assertEquals(WorkSound.SAW, WorkSound.of(WorkKind.BENCH));
        assertEquals(WorkSound.ROPE, WorkSound.of(WorkKind.MEND));
        assertEquals(WorkSound.FISHING, WorkSound.of(WorkKind.FISH));
        assertEquals(WorkSound.POUR, WorkSound.of(WorkKind.POUR));
        assertEquals(WorkSound.WASH, WorkSound.of(WorkKind.WASH));
        assertEquals(WorkSound.FLINT, WorkSound.of(WorkKind.LAMP));
        assertNull(WorkSound.of(WorkKind.READ), "reading is quiet");
        assertNull(WorkSound.of(null));
        Set<WorkSound> used = EnumSet.noneOf(WorkSound.class);
        for (WorkKind k : WorkKind.values()) if (WorkSound.of(k) != null) used.add(WorkSound.of(k));
        assertEquals(EnumSet.allOf(WorkSound.class), used, "every work sound has a station");
    }

    @Test
    void eachVoiceReplacesItsVanillaSound() {
        assertEquals(SoundEvents.VILLAGER_NO, Voice.NO.vanilla());
        assertEquals(SoundEvents.VILLAGER_YES, Voice.YES.vanilla());
        assertEquals(SoundEvents.VILLAGER_HURT, Voice.HURT.vanilla());
        assertEquals(SoundEvents.VILLAGER_DEATH, Voice.DEATH.vanilla());
        assertEquals(SoundEvents.VILLAGER_AMBIENT, Voice.HUM.vanilla());
        for (Voice v : Voice.values()) assertTrue(v.subtitle().startsWith("Villager "), v + ": " + v.subtitle());
    }

    @Test
    void aChildSpeaksHigher() {
        RandomSource r = RandomSource.create(4);
        for (int i = 0; i < 200; i++) {
            float adult = ResidentVoice.pitch(false, r), child = ResidentVoice.pitch(true, r);
            assertTrue(adult >= 0.9f && adult <= 1.1f, "adult " + adult);
            assertTrue(child >= 1.3f && child <= 1.5f, "child " + child);
        }
    }

    @Test
    void workSoundsComeEveryFewSeconds() {
        RandomSource r = RandomSource.create(9);
        for (int i = 0; i < 500; i++) {
            int t = ResidentVoice.workInterval(r);
            assertTrue(t >= ResidentVoice.WORK_MIN_TICKS && t <= ResidentVoice.WORK_MAX_TICKS, "interval " + t);
        }
    }
}
