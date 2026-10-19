package com.richardsenger.piratesnships.mob.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.richardsenger.piratesnships.crew.npc.CrewPose;
import com.richardsenger.piratesnships.mob.village.ResidentPosts.Post;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** LIFE7: the work kinds' synced codes, their poses and the plans saved before LIFE7. */
class WorkKindTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void codesRoundTripAndFitThePoseByte() {
        assertNull(WorkKind.byCode(0));
        assertNull(WorkKind.byCode(99));
        for (WorkKind k : WorkKind.values()) {
            assertEquals(k, WorkKind.byCode(WorkKind.code(k)));
            int packed = (WorkKind.code(k) << VillageResident.POSE_BITS) | VillageResident.POSE_SLEEP;
            assertTrue(packed <= Byte.MAX_VALUE, "fits the synced byte: " + k);
        }
        assertEquals(0, WorkKind.code(null));
    }

    @Test
    void workBecomesTheKindsClipAndTheClerkReadsSeated() {
        assertEquals(CrewPose.WORK_HAMMER, WorkKind.apply(CrewPose.WORK, WorkKind.HAMMER));
        assertEquals(CrewPose.WORK_RACK, WorkKind.apply(CrewPose.WORK, WorkKind.RACK));
        assertEquals(CrewPose.WORK, WorkKind.apply(CrewPose.WORK, null), "station_animations off: the generic work");
        assertEquals(CrewPose.SIT_READ, WorkKind.apply(CrewPose.SIT, WorkKind.READ));
        assertEquals(CrewPose.SIT, WorkKind.apply(CrewPose.SIT, WorkKind.BENCH));
        assertEquals(CrewPose.WALK, WorkKind.apply(CrewPose.WALK, WorkKind.BENCH), "walking stays walking");
        assertEquals(CrewPose.SLEEP, WorkKind.apply(CrewPose.SLEEP, WorkKind.LIFT));
        for (WorkKind k : WorkKind.values()) {
            assertTrue(!k.pose().isStationPose(), "a village clip is no ship station pose: " + k);
            assertEquals(k.pose(), WorkKind.apply(CrewPose.WORK, k));
        }
    }

    @Test
    void aPlanSavedBeforeLife7GetsItsRolesKinds() {
        ResidentPlan smith = new ResidentPlan("smithy@0,0,0#0", VillageRole.SMITH,
                List.of(new Post(BlockPos.ZERO, Direction.SOUTH, WorkKind.HAMMER), new Post(new BlockPos(3, 0, 2), Direction.SOUTH, WorkKind.FORGE)),
                Optional.empty(), List.of(), Optional.empty());
        CompoundTag tag = (CompoundTag) ResidentPlan.CODEC.encodeStart(NbtOps.INSTANCE, smith).getOrThrow();
        assertEquals(smith, ResidentPlan.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow(), "kinds saved");
        tag.remove("kinds");
        ResidentPlan old = ResidentPlan.CODEC.parse(NbtOps.INSTANCE, (Tag) tag).getOrThrow();
        assertEquals(List.of(WorkKind.HAMMER, WorkKind.FORGE), old.work().stream().map(Post::kind).toList(), "the smith's fallback");
        assertEquals(WorkKind.FISH, WorkKind.fallback(VillageRole.FISHERMAN, 1));
        assertEquals(WorkKind.RACK, WorkKind.fallback(VillageRole.FISHWIFE, 0));
        assertEquals(WorkKind.BENCH, WorkKind.fallback(VillageRole.FISHWIFE, 1));
    }
}
