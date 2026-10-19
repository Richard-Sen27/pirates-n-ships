package com.richardsenger.piratesnships.mob.village;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Bed;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import com.richardsenger.piratesnships.trade.stall.StallKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.List;
import java.util.Optional;

/**
 * One villager of a placed village (LIFE1), in world coordinates: the slot it fills (stable per piece and index, so a
 * respawn fills the same one), its role, its workstations in schedule order, its bed, the seats nearest its work and
 * the stall it keeps. Made by {@link VillagePlan}, saved on the villager and in {@link ResidentRegistry}.
 *
 * @param slot  {@code <piece>@<x>,<y>,<z>#<index>}: the piece's name and origin and the resident's index in it
 * @param work  at least one post; the routine's station index counts into it
 * @param seats  nearest first; the dusk sit takes the first free one
 * @param market LIFE4: the stall posts of the village's markets (customers' side, facing the counter) for the midday
 *               visit ({@link MarketVisit}); empty for a child, a stall keeper, a village without a market
 */
public record ResidentPlan(String slot, VillageRole role, List<Post> work, Optional<Bed> bed, List<Post> seats,
                           Optional<StallKind> stall, List<Post> market) {

    public static final Codec<Post> POST_CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(Post::pos),
            Direction.CODEC.fieldOf("facing").forGetter(Post::facing)
    ).apply(i, Post::new));

    public static final Codec<Bed> BED_CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.fieldOf("foot").forGetter(Bed::foot),
            Direction.CODEC.fieldOf("facing").forGetter(Bed::facing)
    ).apply(i, Bed::new));

    public static final Codec<ResidentPlan> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("slot").forGetter(ResidentPlan::slot),
            VillageRole.CODEC.fieldOf("role").forGetter(ResidentPlan::role),
            POST_CODEC.listOf().fieldOf("work").forGetter(ResidentPlan::work),
            BED_CODEC.optionalFieldOf("bed").forGetter(ResidentPlan::bed),
            POST_CODEC.listOf().optionalFieldOf("seats", List.of()).forGetter(ResidentPlan::seats),
            StallKind.CODEC.optionalFieldOf("stall").forGetter(ResidentPlan::stall),
            POST_CODEC.listOf().optionalFieldOf("market", List.of()).forGetter(ResidentPlan::market),
            WorkKind.CODEC.listOf().optionalFieldOf("kinds").forGetter(p -> Optional.of(p.work().stream().map(Post::kind).toList()))
    ).apply(i, ResidentPlan::decode));

    /**
     * LIFE7: the work posts' kinds are saved as a list beside them ({@code kinds}); a plan saved before has none, so its
     * posts get {@link WorkKind#fallback} of the role.
     */
    private static ResidentPlan decode(String slot, VillageRole role, List<Post> work, Optional<Bed> bed, List<Post> seats,
                                       Optional<StallKind> stall, List<Post> market, Optional<List<WorkKind>> kinds) {
        List<Post> kinded = new java.util.ArrayList<>(work.size());
        for (int n = 0; n < work.size(); n++) {
            WorkKind kind = kinds.isPresent() && n < kinds.get().size() ? kinds.get().get(n) : WorkKind.fallback(role, n);
            kinded.add(work.get(n).with(kind));
        }
        return new ResidentPlan(slot, role, kinded, bed, seats, stall, market);
    }

    public ResidentPlan {
        work = List.copyOf(work);
        seats = List.copyOf(seats);
        market = List.copyOf(market);
        if (work.isEmpty()) throw new IllegalArgumentException("a resident needs a workstation: " + slot);
    }

    /** A plan without market posts (LIFE1's shape). */
    public ResidentPlan(String slot, VillageRole role, List<Post> work, Optional<Bed> bed, List<Post> seats,
                        Optional<StallKind> stall) {
        this(slot, role, work, bed, seats, stall, List.of());
    }

    /** This plan with role {@code role} and stall {@code stall} ({@code mobs.villagers.roles} off). */
    public ResidentPlan withRole(VillageRole role, Optional<StallKind> stall) {
        return new ResidentPlan(slot, role, work, bed, seats, stall, market);
    }

    /** The station of routine index {@code index}: an index past the last station means the last one. */
    public Post station(int index) {
        return work.get(Math.max(0, Math.min(index, work.size() - 1)));
    }

    /** Where the villager is at home: its first station. */
    public Post home() {
        return work.get(0);
    }

    /** A plan for a villager spawned by hand ({@code /pirates mob spawn villager}, a test): its own spot, nothing else. */
    public static ResidentPlan standalone(VillageRole role, BlockPos at, Direction facing) {
        return new ResidentPlan("standalone@" + at.getX() + "," + at.getY() + "," + at.getZ() + "#0", role,
                List.of(new Post(at.immutable(), facing, WorkKind.fallback(role, 0))), Optional.empty(), List.of(), Optional.ofNullable(role.defaultStall()));
    }
}
