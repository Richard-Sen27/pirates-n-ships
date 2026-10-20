package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.core.ModModule;
import com.richardsenger.piratesnships.core.datagen.DataContributions;
import com.richardsenger.piratesnships.platform.Services;

import java.util.List;

/**
 * The {@code combat.cannon} module (G9, P2, docs/design.md §8.2, §4.6): the two-block cannon (also a crew station), loaded with
 * gunpowder and a cannonball, aimed in elevation steps and fired; the cannonball, which holes ship hulls (a breach
 * below the waterline floods through the hull runtime), hurts entities and splashes into water; and the swivel gun, a
 * small gun on a railing that follows the aiming player's view and fires on release (also a crew station). CAN3: chain
 * shot (tears sails, cuts rigging) and grapeshot (a cone of pellets at the people on a deck) load like a cannonball.
 * Config section {@code cannons} (with {@code cannons.swivel}, {@code chain_shot}, {@code grapeshot}); the block damage
 * toggle and damage multipliers are in {@code combat}.
 */
public final class CannonModule implements ModModule {

    @Override
    public String id() {
        return "combat.cannon";
    }

    @Override
    public void registerConfig() {
        CannonConfig.init();
        com.richardsenger.piratesnships.combat.cannon.npc.GunneryConfig.init();
    }

    @Override
    public void registerContent() {
        CannonContent.init();
        // CAN3: sails torn by chain shot mend at the cannon module's rate (the sailing module reads it through the hook)
        com.richardsenger.piratesnships.sailing.sail.SailMending.setInterval(CannonConfig.CHAIN_MEND_TICKS::get);
    }

    /** WS4a: NPC gunnery's level tick and clean-ups (the cannon module's own sub-package, no module of its own). */
    @Override
    public void registerEvents() {
        com.richardsenger.piratesnships.combat.cannon.npc.Gunnery.register();
        GunPorts.register(); // CAN4a: the crew shuts the gun ports when a storm sets in
        HandspikePayload.register(); // CAN4b: the handspike key's state per player
        CannonHands.register(); // CAN5: the holds of players moving guns by hand
    }

    @Override
    public void registerPayloads() {
        Services.NETWORK.registerToServer(SwivelReleasePayload.TYPE, SwivelReleasePayload.CODEC, SwivelReleasePayload::handle);
        Services.NETWORK.registerToServer(HandspikePayload.TYPE, HandspikePayload.CODEC, HandspikePayload::handle);
        Services.NETWORK.registerToServer(CannonHandlePayload.TYPE, CannonHandlePayload.CODEC, CannonHandlePayload::handle);
    }

    @Override
    public void initClient() {
        com.richardsenger.piratesnships.combat.cannon.client.CannonClient.init();
    }

    @Override
    public void gatherData(DataContributions data) {
        CannonData.gather(data);
        SwivelData.gather(data);
    }

    @Override
    public List<Class<?>> gameTestClasses() {
        return List.of(CannonGameTests.class, CannonOrderGameTests.class, SwivelGunGameTests.class, CannonFollowUpGameTests.class,
                CannonCrewGameTests.class, com.richardsenger.piratesnships.combat.cannon.npc.GunneryGameTests.class,
                CannonShotGameTests.class, CannonCarriageGameTests.class, CannonTraverseGameTests.class);
    }
}
