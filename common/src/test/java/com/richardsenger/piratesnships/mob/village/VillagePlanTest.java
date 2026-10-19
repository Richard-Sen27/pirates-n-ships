package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import com.richardsenger.piratesnships.trade.stall.StallKind;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** LIFE1: a village's pieces to its people, their stations, beds and seats. */
class VillagePlanTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static PlacedPiece piece(String name, int x, int z, Rotation r) {
        return new PlacedPiece(name, new BlockPos(x, 64, z), r);
    }

    private static ResidentPlan only(List<ResidentPlan> plans, VillageRole role) {
        List<ResidentPlan> of = plans.stream().filter(p -> p.role() == role).toList();
        assertEquals(1, of.size(), role + " plans: " + of);
        return of.get(0);
    }

    @Test
    void theFishwifeWorksHerRackThenTheFishMarketAndSleepsAtHome() {
        List<PlacedPiece> pieces = List.of(piece("dock_head", 0, 0, Rotation.NONE), piece("house_fisher", 20, 0, Rotation.NONE),
                piece("fish_market", 40, 0, Rotation.NONE), piece("street", 10, 10, Rotation.NONE));
        List<ResidentPlan> plans = VillagePlan.plan(pieces);
        assertEquals(3, plans.size(), "the fishwife, the fisherman (LIFE4) and the fish market's vendor: " + plans);
        ResidentPlan fishwife = only(plans, VillageRole.FISHWIFE);
        assertEquals(new Post(new BlockPos(29, 65, 4), Direction.EAST, WorkKind.RACK), fishwife.station(0), "the drying rack");
        assertEquals(new Post(new BlockPos(42, 65, 3), Direction.NORTH), fishwife.station(1), "the fish market's counter");
        assertEquals(new BlockPos(21, 65, 4), fishwife.bed().orElseThrow().foot(), "her own bed");
        assertEquals(Direction.SOUTH, fishwife.bed().orElseThrow().facing());
        assertEquals(new Post(new BlockPos(22, 65, 3), Direction.WEST), fishwife.seats().get(0), "her chair at home");
        ResidentPlan vendor = only(plans, VillageRole.VENDOR);
        assertEquals(Optional.of(StallKind.FISH), vendor.stall());
        assertEquals(new BlockPos(44, 65, 3), vendor.home().pos());
        assertEquals("house_fisher@20,64,0#0", fishwife.slot());
    }

    @Test
    void withoutAFishMarketTheFishwifeStaysAtHerRack() {
        ResidentPlan f = only(VillagePlan.plan(List.of(piece("house_fisher", 0, 0, Rotation.NONE))), VillageRole.FISHWIFE);
        assertEquals(f.station(0), f.station(1));
        assertEquals(f.station(0), f.station(7), "an index past the last means the last");
    }

    @Test
    void postsTurnWithTheirPiece() {
        // turned clockwise 90: local (x, z) -> (-z, x); north -> east
        ResidentPlan v = VillagePlan.plan(List.of(piece("house_small", 100, 100, Rotation.CLOCKWISE_90))).get(0);
        assertEquals(new Post(new BlockPos(98, 65, 102), Direction.NORTH), v.home(), "the bench post, west turned to north");
        assertEquals(new BlockPos(95, 65, 105), v.bed().orElseThrow().foot());
        assertEquals(Direction.WEST, v.bed().orElseThrow().facing(), "south turned clockwise is west");
    }

    @Test
    void residentsWithoutABedOfTheirOwnTakeTheNearestFreeOne() {
        List<PlacedPiece> pieces = List.of(piece("house_small", 0, 0, Rotation.NONE), piece("house_tall", 30, 0, Rotation.NONE),
                piece("net_loft", 40, 0, Rotation.NONE), piece("warehouse", 200, 0, Rotation.NONE), piece("lighthouse", 300, 0, Rotation.NONE));
        List<ResidentPlan> plans = VillagePlan.plan(pieces);
        ResidentPlan small = only(plans, VillageRole.NET_MENDER);
        // house_tall's second bed (5, 5, 5) is free: the net mender, nearest, takes it
        assertEquals(new BlockPos(35, 69, 5), small.bed().orElseThrow().foot());
        // the dockhand finds the last free bed (house_small's is taken by its villager)
        Set<BlockPos> beds = new HashSet<>();
        for (ResidentPlan p : plans) p.bed().ifPresent(b -> assertTrue(beds.add(b.foot()), "one sleeper per bed: " + b));
        assertEquals(3, beds.size(), "three beds, three sleepers");
        assertTrue(only(plans, VillageRole.LAMPLIGHTER).bed().isEmpty() || only(plans, VillageRole.DOCKHAND).bed().isEmpty(),
                "four sleepers for three beds: one stays at home");
    }

    @Test
    void theDockhandWorksTheWarehouseThenThePier() {
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece("warehouse", 0, 0, Rotation.NONE), piece("pier", 0, -40, Rotation.NONE)));
        ResidentPlan d = only(plans, VillageRole.DOCKHAND);
        assertEquals(new BlockPos(3, 65, 2), d.station(0).pos(), "the crates");
        assertTrue(d.station(1).pos().getZ() < -20 && d.station(1).pos().getY() == 70, "on the pier's deck: " + d.station(1));
    }

    @Test
    void theMarketSquareHasTwoVendorsAndTheirStalls() {
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece("street_square_market", 0, 0, Rotation.NONE)));
        assertEquals(2, plans.size());
        assertEquals(Optional.of(StallKind.PROVISIONS), plans.get(0).stall());
        assertEquals(Optional.of(StallKind.CHANDLERY), plans.get(1).stall());
        // the notice board's free spot (NB2) is clear of both stalls' posts
        for (ResidentPlan p : plans) {
            BlockPos at = p.home().pos();
            assertTrue(at.getX() < 3 || at.getX() > 4 || at.getZ() < 11 || at.getZ() > 12, "a vendor on the notice board spot");
        }
    }

    @Test
    void theTavernsSeatsComeFirstAtDusk() {
        List<ResidentPlan> plans = VillagePlan.plan(List.of(piece("house_small", 0, 0, Rotation.NONE), piece("tavern", 16, 0, Rotation.NONE)));
        ResidentPlan v = only(plans, VillageRole.VILLAGER);
        assertEquals(VillagePlan.SEATS_PER_RESIDENT, v.seats().size());
        assertTrue(v.seats().get(0).pos().getX() >= 16, "a tavern chair before its own: " + v.seats());
    }

    @Test
    void thePlanSurvivesTheCodec() {
        for (ResidentPlan p : VillagePlan.plan(List.of(piece("house_fisher", 0, 0, Rotation.NONE), piece("shipwright", 30, 0, Rotation.NONE)))) {
            var tag = ResidentPlan.CODEC.encodeStart(NbtOps.INSTANCE, p).getOrThrow();
            assertEquals(p, ResidentPlan.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
        }
        ResidentPlan s = ResidentPlan.standalone(VillageRole.SHIPWRIGHT, new BlockPos(1, 2, 3), Direction.EAST);
        assertEquals(Optional.of(StallKind.SHIPWRIGHT), s.stall());
        assertTrue(s.bed().isEmpty() && s.seats().isEmpty());
    }

    // --- LIFE4 --------------------------------------------------------------------------------------------------

    private static List<PlacedPiece> village() {
        return List.of(piece("chapel", 0, 0, Rotation.NONE), piece("warehouse", 20, 0, Rotation.NONE),
                piece("house_fisher", 40, 0, Rotation.NONE), piece("tavern", 0, 20, Rotation.NONE), piece("inn", 20, 20, Rotation.NONE),
                piece("street_square_well", 40, 20, Rotation.NONE), piece("house_small", 0, 40, Rotation.NONE),
                piece("house_tall", 20, 40, Rotation.NONE), piece("deco_laundry", 40, 40, Rotation.NONE),
                piece("pier", 60, 0, Rotation.NONE), piece("street_square_market", 60, 40, Rotation.NONE),
                piece("fish_market", 80, 0, Rotation.NONE));
    }

    @Test
    void theNewRolesFindTheirPlaces() {
        List<ResidentPlan> plans = VillagePlan.plan(village());
        ResidentPlan chaplain = only(plans, VillageRole.CHAPLAIN);
        assertEquals(new Post(new BlockPos(5, 65, 8), Direction.NORTH, WorkKind.READ), chaplain.station(0), "beside the lectern, facing the pews");
        assertEquals(new Post(new BlockPos(47, 65, 31), Direction.NORTH), chaplain.station(1), "the well square to stroll");
        assertTrue(chaplain.seats().stream().allMatch(s -> s.pos().getX() < 9 && s.pos().getZ() < 11 && s.facing() == Direction.SOUTH),
                "the pews, facing the altar: " + chaplain.seats());
        ResidentPlan salt = only(plans, VillageRole.OLD_SALT);
        assertTrue(salt.seats().stream().allMatch(s -> s.pos().getX() < 11 && s.pos().getZ() >= 20 && s.pos().getZ() < 31),
                "the tavern's own seats: " + salt.seats());
        assertEquals(new BlockPos(9, 70, 27), salt.bed().orElseThrow().foot(), "the tavern's second bed");
        assertEquals(new BlockPos(26, 69, 25), only(plans, VillageRole.SERVING_MAID).bed().orElseThrow().foot(), "the inn's second bed");
        assertEquals(3, only(plans, VillageRole.SERVING_MAID).work().size(), "the bar and two tables");
        assertEquals(new BlockPos(28, 65, 3), only(plans, VillageRole.COOPER).home().pos(), "the barrels");
        ResidentPlan wash = only(plans, VillageRole.WASHERWOMAN);
        assertEquals(new BlockPos(47, 65, 30), wash.station(0).pos(), "at the well");
        assertEquals(new Post(new BlockPos(43, 65, 42), Direction.NORTH, WorkKind.RACK), wash.station(1), "at the laundry line");
        ResidentPlan fisher = only(plans, VillageRole.FISHERMAN);
        assertEquals(new Post(new BlockPos(48, 65, 6), Direction.SOUTH, WorkKind.RACK), fisher.station(0), "the net in the yard");
        assertEquals(new Post(new BlockPos(62, 70, 0), Direction.NORTH, WorkKind.FISH), fisher.station(1), "the pier's end, facing the sea");
    }

    @Test
    void withoutALaundryLineTheWasherwomanStaysAtTheWell() {
        ResidentPlan w = only(VillagePlan.plan(List.of(piece("street_square_well", 0, 0, Rotation.NONE))), VillageRole.WASHERWOMAN);
        assertEquals(w.station(0), w.station(1));
    }

    @Test
    void extraRolesOffLeavesLife1sPeople() {
        List<ResidentPlan> plans = VillagePlan.plan(village(), new VillagePlan.Options(false, 0));
        assertTrue(plans.stream().allMatch(p -> p.role().isLife1()), "only LIFE1's roles: " + plans);
        assertTrue(plans.stream().anyMatch(p -> p.role() == VillageRole.FISHWIFE));
    }

    @Test
    void childrenLiveInTheFirstHousesUpToTheirNumber() {
        for (int n = 0; n <= VillagePlan.MAX_CHILDREN; n++) {
            List<ResidentPlan> kids = VillagePlan.plan(village(), new VillagePlan.Options(true, n)).stream()
                    .filter(p -> p.role().isChild()).toList();
            assertEquals(n, kids.size(), n + " children");
        }
        assertEquals(VillagePlan.MAX_CHILDREN, VillagePlan.plan(village(), new VillagePlan.Options(true, 9)).stream()
                .filter(p -> p.role().isChild()).count(), "capped");
        List<ResidentPlan> plans = VillagePlan.plan(village(), new VillagePlan.Options(true, 2));
        List<ResidentPlan> kids = plans.stream().filter(p -> p.role().isChild()).toList();
        ResidentPlan first = kids.get(0);
        assertEquals("house_fisher@40,64,0#c0", first.slot(), "the first house in the pieces' order");
        assertEquals(0, VillagePlan.childIndex(first.slot()));
        assertEquals(1, VillagePlan.childIndex(kids.get(1).slot()));
        assertEquals(-1, VillagePlan.childIndex("house_small@0,64,0#0"));
        assertEquals(new Post(new BlockPos(43, 65, 0), Direction.NORTH), first.home(), "the doorstep beside the door");
        assertTrue(first.stall().isEmpty() && first.seats().isEmpty() && first.market().isEmpty(), "no stall, seat or visit");
        assertTrue(first.bed().isEmpty(), "the fisher's cottage's one bed is the fishwife's: the child stands at home");
        ResidentPlan second = kids.get(1);
        assertTrue(second.slot().startsWith("house_small@"), second.slot());
        // beds: one sleeper each, the children last
        Set<BlockPos> beds = new HashSet<>();
        for (ResidentPlan p : plans) p.bed().ifPresent(b -> assertTrue(beds.add(b.foot()), "one sleeper per bed: " + b));
        assertFalse(VillagePlan.allowed(second, new VillagePlan.Options(true, 1)), "the second child with children 1");
        assertTrue(VillagePlan.allowed(first, new VillagePlan.Options(false, 1)));
    }

    @Test
    void adultsWithoutAStallVisitTheMarkets() {
        List<ResidentPlan> plans = VillagePlan.plan(village());
        ResidentPlan cooper = only(plans, VillageRole.COOPER);
        assertEquals(4, cooper.market().size(), "the square's two stalls and the fish market's two places: " + cooper.market());
        for (ResidentPlan p : plans) {
            if (p.stall().isPresent()) assertTrue(p.market().isEmpty(), p.role() + " keeps a stall and does not visit");
        }
        assertTrue(cooper.market().contains(new Post(new BlockPos(66, 65, 47), Direction.WEST)), "the provisions counter's customer side");
    }

    @Test
    void theMarketVisitIsOnceAroundNoonAndRespectsTheCrowd() {
        ResidentPlan cooper = only(VillagePlan.plan(village()), VillageRole.COOPER);
        int start = MarketVisit.startOf(cooper.slot());
        assertTrue(start >= MarketVisit.WINDOW_START && start < MarketVisit.WINDOW_START + MarketVisit.SPREAD);
        long day = 24000L * 5;
        assertFalse(MarketVisit.due(cooper, day + start - 1, -1, VillageRoutine.Activity.WORK), "not before its time");
        assertTrue(MarketVisit.due(cooper, day + start, -1, VillageRoutine.Activity.WORK), "at its time");
        assertTrue(MarketVisit.due(cooper, day + 8000, 4, VillageRoutine.Activity.SIT), "yesterday's visit does not count");
        assertFalse(MarketVisit.due(cooper, day + 8000, 5, VillageRoutine.Activity.WORK), "once a day");
        assertFalse(MarketVisit.due(cooper, day + MarketVisit.WINDOW_END, -1, VillageRoutine.Activity.WORK), "too late today");
        assertFalse(MarketVisit.due(cooper, day + 7000, -1, VillageRoutine.Activity.SLEEP), "not out of bed");
        assertEquals(5, MarketVisit.day(day + 7000));
        ResidentPlan child = VillagePlan.plan(village(), new VillagePlan.Options(true, 1)).stream().filter(p -> p.role().isChild())
                .findFirst().orElseThrow();
        assertFalse(MarketVisit.due(child, day + 7000, -1, VillageRoutine.Activity.STAND), "children do not visit");
        List<Post> posts = cooper.market();
        Post nearest = MarketVisit.choose(posts, new BlockPos(66, 65, 47), 3, p -> 0);
        assertEquals(new BlockPos(66, 65, 47), nearest.pos());
        Post other = MarketVisit.choose(posts, new BlockPos(66, 65, 47), 3, p -> p.equals(nearest) ? 3 : 0);
        assertTrue(other != null && !other.equals(nearest), "a full post is skipped");
        assertEquals(null, MarketVisit.choose(posts, BlockPos.ZERO, 3, p -> 3), "all full");
    }

    @Test
    void lampsAreWalkedNearestFirst() {
        BlockPos start = BlockPos.ZERO;
        List<BlockPos> lamps = List.of(new BlockPos(30, 0, 0), new BlockPos(5, 0, 0), new BlockPos(10, 0, 0), new BlockPos(-40, 0, 0));
        assertEquals(List.of(new BlockPos(5, 0, 0), new BlockPos(10, 0, 0), new BlockPos(30, 0, 0)), LampRoute.order(start, lamps, 3));
        assertEquals(4, LampRoute.order(start, lamps, 10).size());
        assertTrue(LampRoute.order(start, List.of(), 5).isEmpty());
    }
}
