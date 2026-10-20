package com.richardsenger.piratesnships.audio.ambience.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * A looping ambience sound whose owner moves it and sets its volume every tick (AUD2; physical client only). It may
 * start silent, so a fade in begins at zero; {@link #finish} ends it.
 */
final class AmbienceLoop extends AbstractTickableSoundInstance {

    AmbienceLoop(SoundEvent event, Attenuation attenuation, double x, double y, double z) {
        super(event, SoundSource.AMBIENT, RandomSource.create());
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0f;
        this.attenuation = attenuation;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    void place(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    void volume(float volume) {
        this.volume = volume;
    }

    void finish() {
        stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
    }
}
