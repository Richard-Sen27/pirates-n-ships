package com.richardsenger.piratesnships.mob.village;

import com.mojang.serialization.Codec;
import com.richardsenger.piratesnships.crew.npc.CrewPose;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * What a villager does at a work post (LIFE7), so the rig plays a clip that fits the station instead of the crew's
 * generic {@code work} (clips in {@code crew_member.animation.json}, keyed in {@code crew_member_animations.js}; table in
 * {@code art/README.md}, "Work clips (LIFE7)"). Pure; every {@link ResidentPosts.Post} carries one.
 */
public enum WorkKind implements StringRepresentable {
    /** Hands at a waist-high surface: a crafting bench, a counter, a desk, the barrels. */
    BENCH(CrewPose.WORK_BENCH),
    /** Bend, lift and set down: the warehouse crates, the pier's cargo, the kitchen garden. */
    LIFT(CrewPose.WORK_LIFT),
    /** Hands in front pulling a line: the nets. */
    MEND(CrewPose.WORK_MEND),
    /** The rod held out over the water, a slow lift. */
    FISH(CrewPose.WORK_FISH),
    /** Behind the bar, one arm pouring. */
    POUR(CrewPose.WORK_POUR),
    /** The lectern and the ledger: hands on the book, leaning over it. */
    READ(CrewPose.WORK_READ),
    /** Bent over the tub, scrubbing. */
    WASH(CrewPose.WORK_WASH),
    /** The anvil: overhead strikes. */
    HAMMER(CrewPose.WORK_HAMMER),
    /** The forge: pumping the bellows. */
    FORGE(CrewPose.WORK_FORGE),
    /** Reaching up to the lantern. */
    LAMP(CrewPose.WORK_LAMP),
    /** Hanging fish (or washing) on the rack's rails, arms up. */
    RACK(CrewPose.WORK_RACK);

    public static final Codec<WorkKind> CODEC = StringRepresentable.fromEnum(WorkKind::values);

    private final CrewPose pose;

    WorkKind(CrewPose pose) {
        this.pose = pose;
    }

    /** The body pose (and so the clip) of this kind. */
    public CrewPose pose() {
        return pose;
    }

    /**
     * The crew's pose choice {@code chosen} with the synced work kind {@code kind} applied: {@code work} becomes the
     * kind's clip, {@code sit} with {@link #READ} becomes {@code sit_read} (the clerk at his desk); everything else, and
     * any pose without a kind, stays.
     */
    public static CrewPose apply(CrewPose chosen, @Nullable WorkKind kind) {
        if (kind == null) return chosen;
        if (chosen == CrewPose.WORK) return kind.pose();
        if (chosen == CrewPose.SIT && kind == READ) return CrewPose.SIT_READ;
        return chosen;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The synced code: 0 for none (the generic {@code work}), else the ordinal plus one. */
    public static int code(@Nullable WorkKind kind) {
        return kind == null ? 0 : kind.ordinal() + 1;
    }

    /** The kind of a synced code, null for 0 (or an unknown code). */
    public static @Nullable WorkKind byCode(int code) {
        return code >= 1 && code <= values().length ? values()[code - 1] : null;
    }

    /**
     * The kind of {@code role}'s station {@code station} in a plan saved before LIFE7 (no kinds): what the role's first
     * piece gives a fresh plan.
     */
    public static WorkKind fallback(VillageRole role, int station) {
        return switch (role) {
            case FISHWIFE -> station == 0 ? RACK : BENCH;
            case FISHERMAN -> station == 0 ? RACK : FISH;
            case NET_MENDER -> MEND;
            case DOCKHAND -> LIFT;
            case INNKEEPER -> POUR;
            case SERVING_MAID -> station == 0 ? POUR : BENCH;
            case LAMPLIGHTER -> LAMP;
            case CHAPLAIN, CLERK -> READ;
            case WASHERWOMAN -> station == 0 ? WASH : RACK;
            case SMITH -> station == 0 ? HAMMER : FORGE;
            default -> BENCH;
        };
    }
}
