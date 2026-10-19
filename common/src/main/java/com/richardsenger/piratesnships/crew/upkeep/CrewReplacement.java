package com.richardsenger.piratesnships.crew.upkeep;

import com.richardsenger.piratesnships.crew.hammock.CrewRest;
import com.richardsenger.piratesnships.crew.npc.CrewMember;
import com.richardsenger.piratesnships.crew.npc.CrewStations;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.entity.SeafarerMob;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

/**
 * Turns a crew member back into an ordinary seafarer mob (docs/design.md §7.3): desertion and dismissal give a neutral
 * sailor (a pirate of its kind for a hired pirate, MOB6), mutiny a hostile pirate (of its kind, too). Shared by the dawn upkeep ({@link ShipDayTick}) and the crew packages that let crew
 * go (hiring, desertion at a port).
 */
public final class CrewReplacement {

    private CrewReplacement() {
    }

    /**
     * Replaces {@code crew} by a {@code type} mob at its place: released from its station and hammock, dismounted,
     * position, rotation, custom name and AI flag carried over, the mob made persistent, then the crew member removed.
     * The mob's own look (GL1's seafarer rig) replaces the crew look. A villager's outfit has no sailor look: a plain
     * sailor comes back (MOB6).
     *
     * @return the new mob, or null when {@code type} could not be created (the crew member is removed anyway)
     */
    public static @Nullable SeafarerMob replace(ServerLevel level, CrewMember crew, EntityType<? extends SeafarerMob> type) {
        if (crew.assignment() != null) CrewStations.release(level, crew);
        CrewRest.getUp(crew, false);
        crew.stopRiding();
        // MOB6: a hired pirate (its outfit names a kind) comes back a pirate of that kind, not a sailor
        java.util.Optional<com.richardsenger.piratesnships.mob.pirate.PirateKind> kind =
                com.richardsenger.piratesnships.mob.pirate.PirateHiring.kindOf(crew);
        EntityType<? extends SeafarerMob> made = kind.isPresent() ? MobContent.PIRATE.get() : type;
        SeafarerMob mob = made.create(level);
        if (mob != null) {
            mob.moveTo(crew.getX(), crew.getY(), crew.getZ(), crew.getYRot(), crew.getXRot());
            mob.setYHeadRot(crew.getYHeadRot());
            if (crew.hasCustomName()) mob.setCustomName(crew.getCustomName());
            mob.setNoAi(crew.isNoAi());
            mob.setPersistenceRequired();
            // MOB5: a sailor again keeps the look of a sailor sheet and the arming of the weapon in hand
            if (mob instanceof com.richardsenger.piratesnships.mob.entity.Sailor sailor) {
                com.richardsenger.piratesnships.mob.sailor.SailorHiring.undress(sailor, crew);
            }
            if (kind.isPresent() && mob instanceof com.richardsenger.piratesnships.mob.entity.Pirate pirate) {
                pirate.setPirateKind(kind.get());
            }
            level.addFreshEntity(mob);
        }
        crew.discard();
        return mob;
    }
}
