package com.richardsenger.piratesnships.mob;

import com.richardsenger.piratesnships.law.flag.ShipStance;
import org.jetbrains.annotations.Nullable;

/**
 * Who a humanoid mob attacks, keeps fighting or flees from (docs/design.md §9). Pure; the world adapter
 * ({@code entity.SeafarerMob#describe}) turns entities into {@link Target}s, and the law module answers whether the
 * navy wants a target ({@code LawService.navyShouldAttack}, threshold {@code law.world.navy_hostility_threshold}).
 *
 * <ul>
 *   <li>Pirates attack players ({@code mobs.pirates_hostile}) and navy mobs ({@code mobs.factions_fight}).</li>
 *   <li>Navy attacks pirates ({@code mobs.factions_fight}) and anyone the law wants ({@code mobs.navy_hostile}),
 *       never other navy.</li>
 *   <li>Sailors never attack; they flee from monsters, from pirates that are not peaceful and from anything that
 *       targets them.</li>
 *   <li>Armed sailors (MOB5) attack nobody on sight either: they {@link #defends defend} themselves and the people around
 *       them against attackers and villager-hunting monsters.</li>
 *   <li>Peaceful types ({@code mobs.<type>_peaceful}) attack nobody and don't retaliate.</li>
 *   <li>Creative and spectator players are never targets.</li>
 *   <li>Flags (FL2, docs/design.md §4.7): people aboard a ship that struck its colours ({@link ShipStance#SURRENDERED})
 *       are attacked by nobody on sight; the navy attacks people aboard a ship under the Jolly Roger or whose cover is
 *       blown ({@code mobs.navy_hostile}); pirates leave players aboard a Jolly Roger ship alone.</li>
 *   <li>Reputation (REP1, docs/design.md §15): pirates leave a player they like alone (pirate reputation above
 *       {@code reputation.pirate_friendly_threshold}) until it hits them; the navy's "wanted" input also covers a
 *       player whose navy reputation is below {@code reputation.navy_hostile_threshold}.</li>
 *   <li>Truce (BOS1, docs/design.md §15): a mob that granted someone a truce (a pirate captain's duel:
 *       {@code SeafarerMob#truce}) does not attack it on sight; it still fights back when hit.</li>
 *   <li>Retaliation: a fighter that is not peaceful keeps fighting an attacker outside its own faction for
 *       {@code mobs.grudge_ticks} after being hit, even one it would not attack on sight.</li>
 *   <li>Boarding (BRD3, docs/design.md §8.4): a fighter that is not a civilian attacks a boarding foe on sight (it
 *       boards that one's ship, or that one boards the deck it defends: {@code combat.boarding.order.BoardingFight}),
 *       whatever its faction, unless the foe is exempt, under a truce or aboard a ship that struck its colours.</li>
 * </ul>
 */
public final class HostilityRules {

    private HostilityRules() {
    }

    /** Config switches that apply to the deciding mob. {@code peaceful} is the deciding mob's own type toggle. */
    public record Params(boolean piratesHostile, boolean navyHostile, boolean factionsFight, boolean peaceful) {
    }

    /**
     * What the deciding mob knows about another entity.
     *
     * @param faction      the other's faction if it is one of our mobs or navy-tagged, else {@code null}
     * @param player       it is a player
     * @param exempt       a creative or spectator player
     * @param wantedByNavy the law wants it ({@code LawService.navyShouldAttack}); only asked by navy mobs
     * @param monster      a vanilla monster ({@code Enemy})
     * @param ship         what the ship it is aboard tells NPCs (FL2); {@link ShipStance#NONE} if not aboard or not a person
     * @param likedByPirates a player the pirates like (REP1: pirate reputation above
     *                     {@code reputation.pirate_friendly_threshold}); only asked by pirate mobs
     * @param truce        the deciding mob granted it a truce (BOS1: a duel with the pirate captain)
     * @param boardingFoe  a boarding foe of the deciding mob (BRD3): it boards the other's ship or the other boards its deck
     */
    public record Target(@Nullable MobFaction faction, boolean player, boolean exempt, boolean wantedByNavy, boolean monster,
                         ShipStance ship, boolean likedByPirates, boolean truce, boolean boardingFoe) {
        public Target(@Nullable MobFaction faction, boolean player, boolean exempt, boolean wantedByNavy, boolean monster,
                      ShipStance ship, boolean likedByPirates, boolean truce) {
            this(faction, player, exempt, wantedByNavy, monster, ship, likedByPirates, truce, false);
        }

        public Target(@Nullable MobFaction faction, boolean player, boolean exempt, boolean wantedByNavy, boolean monster,
                      ShipStance ship, boolean likedByPirates) {
            this(faction, player, exempt, wantedByNavy, monster, ship, likedByPirates, false);
        }

        public Target(@Nullable MobFaction faction, boolean player, boolean exempt, boolean wantedByNavy, boolean monster,
                      ShipStance ship) {
            this(faction, player, exempt, wantedByNavy, monster, ship, false);
        }

        public Target(@Nullable MobFaction faction, boolean player, boolean exempt, boolean wantedByNavy, boolean monster) {
            this(faction, player, exempt, wantedByNavy, monster, ShipStance.NONE);
        }

        /** The same target, liked by the pirates or not (REP1). */
        public Target withLikedByPirates(boolean liked) {
            return new Target(faction, player, exempt, wantedByNavy, monster, ship, liked, truce, boardingFoe);
        }

        /** The same target, under a truce with the deciding mob or not (BOS1). */
        public Target withTruce(boolean truce) {
            return new Target(faction, player, exempt, wantedByNavy, monster, ship, likedByPirates, truce, boardingFoe);
        }

        /** The same target, a boarding foe of the deciding mob or not (BRD3). */
        public Target withBoardingFoe(boolean foe) {
            return new Target(faction, player, exempt, wantedByNavy, monster, ship, likedByPirates, truce, foe);
        }

        public static Target ofPlayer(boolean exempt, boolean wanted) {
            return new Target(null, true, exempt, wanted, false);
        }

        public static Target ofPlayer(boolean exempt, boolean wanted, ShipStance ship) {
            return new Target(null, true, exempt, wanted, false, ship);
        }

        public Target withShip(ShipStance stance) {
            return new Target(faction, player, exempt, wantedByNavy, monster, stance, likedByPirates, truce, boardingFoe);
        }

        public static Target ofMob(MobFaction faction) {
            return new Target(faction, false, false, false, false);
        }

        public static Target ofMonster() {
            return new Target(null, false, false, false, true);
        }
    }

    /** Whether {@code self} attacks {@code t} on sight. */
    public static boolean attacksOnSight(MobFaction self, Target t, Params p) {
        if (p.peaceful() || t.exempt() || t.truce()) return false;
        if (t.ship() == ShipStance.SURRENDERED) return false; // struck colours: nobody attacks on sight
        if (t.boardingFoe() && self != MobFaction.CIVILIAN) return true; // BRD3: boarders and the deck's defenders
        return switch (self) {
            case CIVILIAN -> false;
            case PIRATE -> t.player()
                    ? p.piratesHostile() && t.ship() != ShipStance.JOLLY_ROGER && !t.likedByPirates()
                    : t.faction() == MobFaction.NAVY && p.factionsFight();
            case NAVY -> {
                if (t.faction() == MobFaction.NAVY) yield false;
                if (t.faction() == MobFaction.PIRATE) yield p.factionsFight();
                boolean hostileShip = t.ship() == ShipStance.JOLLY_ROGER || t.ship() == ShipStance.UNMASKED;
                yield p.navyHostile() && (t.wantedByNavy() || hostileShip);
            }
        };
    }

    /** Whether {@code self} fights back against an attacker described by {@code t}. */
    public static boolean retaliates(MobFaction self, Target t, Params p) {
        return self != MobFaction.CIVILIAN && !p.peaceful() && !t.exempt() && t.faction() != self;
    }

    /** Whether {@code self} keeps its current target: hostile on sight, or a grudge from being hit. */
    public static boolean keepsTarget(MobFaction self, Target t, Params p, boolean grudge) {
        return attacksOnSight(self, t, p) || grudge && retaliates(self, t, p);
    }

    /**
     * Whether a sailor ({@code self} civilian) runs from {@code t}.
     *
     * @param targetsMe          {@code t} currently targets the sailor
     * @param piratesThreatening pirates are not peaceful
     */
    public static boolean flees(MobFaction self, Target t, boolean targetsMe, boolean piratesThreatening) {
        if (self != MobFaction.CIVILIAN || t.exempt()) return false;
        return targetsMe || t.monster() || t.faction() == MobFaction.PIRATE && piratesThreatening;
    }

    /**
     * What an armed civilian (MOB5) knows about why it might fight {@code t}.
     *
     * @param attackedMe     {@code t} hit the civilian within {@code mobs.grudge_ticks} (its grudge)
     * @param attackedPeople {@code t} hit a civilian (sailor, villager, harbor master) or a crew member near it a moment ago
     * @param hunter         {@code t} is one of the monsters that hunt the mod's people ({@code #pirates_n_ships:hunts_npcs})
     * @param inRange        {@code t} is within {@code mobs.sailors.defend_range}
     */
    public record Provocation(boolean attackedMe, boolean attackedPeople, boolean hunter, boolean inRange) {
        public static final Provocation NONE = new Provocation(false, false, false, false);
    }

    /**
     * Whether an armed civilian ({@code self}: a sailor with a cutlass or a musket) fights {@code t} (MOB5). It keeps the
     * civilian stance: it never attacks anyone unprovoked, whatever their bounty, flag or faction. It fights its own
     * attacker (the grudge), anyone who attacked the people around it within range, and the villager-hunting monsters
     * within range. Creative and spectator players, and anyone it holds a truce with, are never fought; with
     * {@code defendPlayers} off ({@code mobs.sailors.defend_players}) no player is.
     */
    public static boolean defends(MobFaction self, Target t, Provocation why, boolean defendPlayers) {
        if (self != MobFaction.CIVILIAN || t.exempt() || t.truce()) return false;
        if (t.player() && !defendPlayers) return false;
        if (t.faction() == MobFaction.CIVILIAN) return false; // people never fight their own kind
        if (why.attackedMe()) return true;
        if (!why.inRange()) return false;
        if (why.attackedPeople()) return true;
        return why.hunter() && !t.player();
    }
}
