package com.richardsenger.piratesnships.mob.village;

import com.richardsenger.piratesnships.mob.village.ResidentPosts.Bed;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Slot;
import com.richardsenger.piratesnships.trade.stall.StallKind;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The people of a placed seafarer village (LIFE1), pure: from the village's pieces (name, origin, rotation; the
 * jigsaw's order) to one {@link ResidentPlan} per resident of {@link ResidentPosts}, in world coordinates. Every chunk
 * of the village computes the same plan, so each resident is placed once, by the chunk that holds its first station.
 *
 * <ul>
 *   <li><b>Stations.</b> The slot's posts, turned with the piece. The fishwife's second station is the fish market's
 *       counter nearest her rack (her rack again in a village without one); the dockhand's second is the pier post
 *       nearest the warehouse (its second crate post without a pier).</li>
 *   <li><b>Beds.</b> A resident whose slot sleeps at home takes its own piece's bed of the same index first; then the
 *       others take the free bed nearest their first station, in slot order. Without a free bed a resident has none
 *       and stays at home at night.</li>
 *   <li><b>Seats.</b> The {@link #SEATS_PER_RESIDENT} seats nearest its first station, the tavern's and the inn's
 *       counted {@link #TAVERN_PULL} blocks nearer (the dusk is spent there when one is near).</li>
 *   <li><b>LIFE4.</b> The fisherman's second station is the pier's end nearest his cottage, the washerwoman's the
 *       laundry line within {@link #LAUNDRY_REACH} blocks, the chaplain's the square or well within
 *       {@link #SQUARE_REACH} (his pews, like the old salt's tavern seats, come before any other seat). Children
 *       ({@link Options#children}) live in the first houses: the doorstep, the nearest square, the nearest market; a free
 *       bed of their own house only, no seats, no stall. Every adult without a stall gets the village's market posts for
 *       the midday visit ({@link MarketVisit}).</li>
 * </ul>
 */
public final class VillagePlan {

    public static final int SEATS_PER_RESIDENT = 4;
    /** Blocks a tavern or inn seat counts as nearer than it is: within this distance it comes before any other seat. */
    public static final int TAVERN_PULL = 24;
    /** LIFE4: blocks within which a laundry line counts as near the washerwoman's well. */
    public static final int LAUNDRY_REACH = 32;
    /** LIFE4: blocks within which a square or well is the chaplain's and the children's place to stroll. */
    public static final int SQUARE_REACH = 64;
    /** LIFE4: the most children a village gets ({@code mobs.villagers.children}). */
    public static final int MAX_CHILDREN = 2;

    /**
     * What a plan holds besides LIFE1's people (LIFE4): the extra roles, and how many children (one per house in the
     * pieces' order, at most {@link #MAX_CHILDREN}).
     */
    public record Options(boolean extraRoles, int children) {
        /** Every role, no children: {@link #plan(List)}. */
        public static final Options ROLES = new Options(true, 0);
    }

    private VillagePlan() {
    }

    private record BedRef(String piece, BlockPos origin, int index, Bed bed) {
    }

    private record SeatRef(Post post, boolean tavern, String piece, BlockPos origin) {
    }

    private record Draft(PlacedPiece piece, int index, String slot, Slot spec, List<Post> work) {
    }

    /** The slot id of resident {@code index} of {@code piece}. */
    public static String slotId(PlacedPiece piece, int index) {
        return slotId(piece, String.valueOf(index));
    }

    /** The slot id of child {@code index} of house {@code piece}: {@code <piece>@<x>,<y>,<z>#c<index>}. */
    public static String childSlotId(PlacedPiece piece, int index) {
        return slotId(piece, "c" + index);
    }

    private static String slotId(PlacedPiece piece, String index) {
        BlockPos o = piece.origin();
        return piece.name() + "@" + o.getX() + "," + o.getY() + "," + o.getZ() + "#" + index;
    }

    /** The child's index of a child slot id ({@code #c1} is 1), or -1 for an adult's slot. */
    public static int childIndex(String slot) {
        int hash = slot.lastIndexOf("#c");
        if (hash < 0) return -1;
        try {
            return Integer.parseInt(slot.substring(hash + 2));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Whether a registered slot of {@code plan} is still to be filled under {@code options} (placement, respawns). */
    public static boolean allowed(ResidentPlan plan, Options options) {
        if (plan.role().isChild()) return childIndex(plan.slot()) < options.children();
        return options.extraRoles() || !plan.role().isExtra();
    }

    /** {@code local} of {@code piece} in the world, turned with it. */
    public static Post toWorld(PlacedPiece piece, Post local) {
        return new Post(GarrisonPosts.toWorld(piece, local.pos()), piece.rotation().rotate(local.facing()), local.kind());
    }

    public static Bed toWorld(PlacedPiece piece, Bed local) {
        return new Bed(GarrisonPosts.toWorld(piece, local.foot()), piece.rotation().rotate(local.facing()));
    }

    /** The plan of every resident of a village made of {@code pieces}: every role, no children. */
    public static List<ResidentPlan> plan(List<PlacedPiece> pieces) {
        return plan(pieces, Options.ROLES);
    }

    /** The plan of every resident of a village made of {@code pieces} under {@code options}. */
    public static List<ResidentPlan> plan(List<PlacedPiece> pieces, Options options) {
        List<Post> fishHelpers = new ArrayList<>();
        List<Post> pierPosts = new ArrayList<>();
        List<Post> pierEnds = new ArrayList<>();
        List<Post> laundry = new ArrayList<>();
        List<Post> squares = new ArrayList<>();
        List<Post> market = new ArrayList<>();
        List<Post> marketWatch = new ArrayList<>();
        List<SeatRef> seats = new ArrayList<>();
        List<BedRef> beds = new ArrayList<>();
        for (PlacedPiece p : pieces) {
            String name = p.name();
            if (ResidentPosts.FISH_MARKET.equals(name)) fishHelpers.add(toWorld(p, ResidentPosts.FISH_MARKET_HELPER));
            if (ResidentPosts.PIER.equals(name)) {
                ResidentPosts.PIER_POSTS.forEach(post -> pierPosts.add(toWorld(p, post)));
                pierEnds.add(toWorld(p, ResidentPosts.PIER_END));
            }
            if (ResidentPosts.LAUNDRY.equals(name)) laundry.add(toWorld(p, ResidentPosts.LAUNDRY_POST));
            Post square = ResidentPosts.SQUARE_POSTS.get(name);
            if (square != null) squares.add(toWorld(p, square));
            for (Post post : ResidentPosts.MARKET_POSTS.getOrDefault(name, List.of())) market.add(toWorld(p, post));
            Post watch = ResidentPosts.MARKET_WATCH.get(name);
            if (watch != null) marketWatch.add(toWorld(p, watch));
            boolean tavern = ResidentPosts.TAVERN.equals(name) || ResidentPosts.INN.equals(name);
            for (Post s : ResidentPosts.seatsOf(name)) seats.add(new SeatRef(toWorld(p, s), tavern, name, p.origin()));
            List<Bed> local = ResidentPosts.bedsOf(name);
            for (int i = 0; i < local.size(); i++) beds.add(new BedRef(name, p.origin(), i, toWorld(p, local.get(i))));
        }

        // the residents and their stations, in the pieces' order; then the children, one per house
        List<Draft> drafts = new ArrayList<>();
        for (PlacedPiece p : pieces) {
            List<Slot> slots = ResidentPosts.residentsOf(p.name());
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (slot.role().isExtra() && !options.extraRoles()) continue;
                List<Post> work = new ArrayList<>(slot.work().stream().map(w -> toWorld(p, w)).toList());
                BlockPos from = work.get(0).pos();
                switch (slot.role()) {
                    case FISHWIFE -> work.add(nearest(from, fishHelpers).orElse(work.get(0)));
                    case DOCKHAND -> {
                        Optional<Post> pier = nearest(from, pierPosts);
                        if (pier.isPresent()) work.set(Math.min(1, work.size() - 1), pier.get());
                        if (work.size() < 2 && pier.isPresent()) work.add(pier.get());
                    }
                    case FISHERMAN -> nearest(from, pierEnds).ifPresent(work::add);
                    case WASHERWOMAN -> nearestWithin(from, laundry, LAUNDRY_REACH).ifPresent(work::add);
                    case CHAPLAIN -> work.add(nearestWithin(from, squares, SQUARE_REACH).orElse(work.get(0)));
                    default -> {
                    }
                }
                drafts.add(new Draft(p, i, slotId(p, i), slot, work));
            }
        }
        int wanted = Math.max(0, Math.min(MAX_CHILDREN, options.children()));
        int index = 0;
        for (PlacedPiece p : pieces) {
            if (index >= wanted) break;
            Post doorstep = ResidentPosts.CHILD_HOMES.get(p.name());
            if (doorstep == null) continue;
            Post home = toWorld(p, doorstep);
            Post square = nearestWithin(home.pos(), squares, SQUARE_REACH).orElse(home);
            Post watch = nearest(home.pos(), marketWatch).orElse(square);
            Slot spec = new Slot(VillageRole.CHILD, List.of(doorstep), null, false);
            drafts.add(new Draft(p, -1, childSlotId(p, index), spec, List.of(home, square, watch)));
            index++;
        }

        // beds: own beds first, then the nearest free one; a child only a free one of its own house
        Set<BedRef> taken = new HashSet<>();
        Bed[] chosen = new Bed[drafts.size()];
        for (int d = 0; d < drafts.size(); d++) {
            Draft draft = drafts.get(d);
            if (!draft.spec().ownBed()) continue;
            for (BedRef b : beds) {
                if (ownPiece(b.piece(), b.origin(), draft.piece()) && b.index() == draft.index() && taken.add(b)) {
                    chosen[d] = b.bed();
                    break;
                }
            }
        }
        for (int d = 0; d < drafts.size(); d++) {
            if (chosen[d] != null || drafts.get(d).spec().role().isChild()) continue;
            BlockPos from = drafts.get(d).work().get(0).pos();
            BedRef best = null;
            for (BedRef b : beds) {
                if (taken.contains(b)) continue;
                if (best == null || b.bed().foot().distSqr(from) < best.bed().foot().distSqr(from)) best = b;
            }
            if (best != null) {
                taken.add(best);
                chosen[d] = best.bed();
            }
        }
        for (int d = 0; d < drafts.size(); d++) {
            Draft draft = drafts.get(d);
            if (!draft.spec().role().isChild()) continue;
            for (BedRef b : beds) {
                if (ownPiece(b.piece(), b.origin(), draft.piece()) && taken.add(b)) {
                    chosen[d] = b.bed();
                    break;
                }
            }
        }

        List<ResidentPlan> out = new ArrayList<>();
        for (int d = 0; d < drafts.size(); d++) {
            Draft draft = drafts.get(d);
            boolean child = draft.spec().role().isChild();
            BlockPos from = draft.work().get(0).pos();
            PlacedPiece own = draft.spec().ownSeats() ? draft.piece() : null;
            List<Post> near = child ? List.of() : seats.stream()
                    .sorted(Comparator.comparingDouble((SeatRef s) -> seatDistance(s, from, own)))
                    .limit(SEATS_PER_RESIDENT).map(SeatRef::post).toList();
            Optional<StallKind> stall = Optional.ofNullable(draft.spec().stall());
            List<Post> visits = child || stall.isPresent() ? List.of() : market;
            out.add(new ResidentPlan(draft.slot(), draft.spec().role(), draft.work(), Optional.ofNullable(chosen[d]), near,
                    stall, visits));
        }
        return out;
    }

    private static boolean ownPiece(String name, BlockPos origin, PlacedPiece piece) {
        return name.equals(piece.name()) && origin.equals(piece.origin());
    }

    /** A seat's distance as the plan weighs it; with {@code own} set, that piece's seats come before all others. */
    private static double seatDistance(SeatRef seat, BlockPos from, @Nullable PlacedPiece own) {
        double d = Math.sqrt(seat.post().pos().distSqr(from));
        if (own != null) return ownPiece(seat.piece(), seat.origin(), own) ? d - 10_000 : d;
        return seat.tavern() ? Math.max(0, d - TAVERN_PULL) : d;
    }

    private static Optional<Post> nearest(BlockPos from, List<Post> posts) {
        return posts.stream().min(Comparator.comparingDouble(p -> p.pos().distSqr(from)));
    }

    private static Optional<Post> nearestWithin(BlockPos from, List<Post> posts, int reach) {
        return nearest(from, posts).filter(p -> p.pos().distSqr(from) <= (double) reach * reach);
    }
}
