package com.richardsenger.piratesnships.world.structure;

import java.util.List;

/**
 * Level streets, trails and lanes (STR8, the human: "the paths are often very curly because of the original terrain";
 * his screenshots showed the village's cobbled streets riding every bump, the kerb stepping up and down every few
 * blocks). Vanilla lays a terrain-matching piece block by block on the surface (its gravity processor), so a street on
 * uneven ground is a wavy ramp. Since STR8 each trail piece is laid level ({@link TrailBedProcessor}) on its own bed
 * row, and this class picks the rows (pure, no world access; {@code PortStructure.plan} feeds it):
 *
 * <ul>
 *     <li>a trail piece's natural row is the surface row under the centre of its box;</li>
 *     <li>its row is the natural row clamped to its parent's row ± {@value #MAX_STEP} when it hangs from the start or
 *     from another trail piece, so neighbouring pieces differ by at most one block (a trail hanging from anything else
 *     keeps its natural row);</li>
 *     <li>a trail piece whose row would lie more than {@value #MAX_CUT} blocks off its natural row (a steep hill, a
 *     gully) is dropped with everything hanging from it: the bed would sit in a cutting or on an embankment;</li>
 *     <li>a building or decoration hanging from a trail piece moves so that its connector row (the surface row at the
 *     joint, after the ST1 sink) lies on the trail's row; anything hanging from it moves with it; the start and the
 *     pieces hanging from rigid pieces do not move.</li>
 * </ul>
 */
public final class TrailLevels {

    /** The largest step between a trail piece's row and its parent's. */
    public static final int MAX_STEP = 1;
    /**
     * STR8's largest distance between a trail piece's row and its natural row (beyond it the piece was dropped). Since
     * STR9 the limit is {@code world.structures.max_trail_step_rows} (default {@value #DEFAULT_MAX_STEP_ROWS}); a piece
     * between the two is kept as a step of a terraced ramp (each piece one row above or below the one before it, the
     * step a slab, {@link TrailSlabs}) and counted as a ramp.
     */
    public static final int MAX_CUT = 4;
    /** The default of {@code world.structures.max_trail_step_rows} (STR9). */
    public static final int DEFAULT_MAX_STEP_ROWS = 8;

    /** What a piece is for the levelling. */
    public enum Kind {
        /** The start piece: its {@link Node#row} is its foundation row. */
        START,
        /** A terrain-matching piece (street, trail, lane, their ends): {@link Node#row} is its bed row as planned. */
        TRAIL,
        /** Anything else (a building, a decoration, the pier, a wall): {@link Node#row} is its connector row as planned. */
        OTHER
    }

    /**
     * One piece: its kind, the index of the piece it hangs from (-1 for the start), its planned row (see {@link Kind})
     * and, for a trail, the surface row under its centre ({@code natural}; ignored for the others). STR13: a stair piece
     * ({@link TrailStairs}) has a {@code rise}: its out joint lies that many rows above (below, negative) the joint it
     * hangs from; its {@code row} is its bed row at its low end ({@code box.minY() - 1}).
     */
    public record Node(Kind kind, int parent, int row, int natural, int rise) {

        public Node(Kind kind, int parent, int row, int natural) {
            this(kind, parent, row, natural, 0);
        }
    }

    /**
     * Per piece: the vertical move, whether it is dropped, and (STR13) the row its children's joint lies on: a trail's
     * bed row, a stair's row at its far end, the start's and the other pieces' own row.
     */
    public record Result(int[] delta, boolean[] dropped, int[] out) {

        public int levelled(Node node, int i) {
            return node.row() + delta[i];
        }
    }

    private TrailLevels() {
    }

    /** The moves and drops for {@code nodes} with STR8's limit ({@value #MAX_CUT} rows off the ground). */
    public static Result solve(List<Node> nodes) {
        return solve(nodes, MAX_CUT);
    }

    /**
     * The moves and drops for {@code nodes} (a parent always comes before its children, jigsaw order): a trail piece more
     * than {@code maxCut} rows off its natural row is dropped with what hangs from it.
     */
    public static Result solve(List<Node> nodes, int maxCut) {
        return solve(nodes, maxCut, Integer.MAX_VALUE);
    }

    /**
     * As {@link #solve(List, int)}; STR10: a building or decoration hanging from a trail takes the trail's row only while
     * it lies within {@code maxPadStep} of its own connector row (the ground at its door, {@link Node#natural}); beyond it,
     * {@code maxPadStep} from that ground ({@link TerraformRules#padRow}). {@code Integer.MAX_VALUE}: always the trail's row
     * (STR8, and with {@code world.structures.terraform} off).
     */
    public static Result solve(List<Node> nodes, int maxCut, int maxPadStep) {
        return solve(nodes, maxCut, maxPadStep, Integer.MAX_VALUE);
    }

    /**
     * As {@link #solve(List, int, int)}; STR13: a building or decoration hanging from a trail stands at most
     * {@code maxAbove} rows above the trail's row at the joint (its door steps climb that far, {@link HillRules#doorSteps}),
     * cut deeper into the hill instead. {@code Integer.MAX_VALUE}: no bound (terraces off).
     */
    public static Result solve(List<Node> nodes, int maxCut, int maxPadStep, int maxAbove) {
        int n = nodes.size();
        int[] delta = new int[n];
        int[] out = new int[n];
        boolean[] dropped = new boolean[n];
        for (int i = 0; i < n; i++) {
            Node node = nodes.get(i);
            int p = node.parent();
            boolean hasParent = p >= 0 && p < i;
            if (hasParent && dropped[p]) {
                dropped[i] = true;
                continue;
            }
            switch (node.kind()) {
                case START -> out[i] = node.row();
                case TRAIL -> {
                    Kind parentKind = hasParent ? nodes.get(p).kind() : Kind.OTHER;
                    // STR13: a stair's joint with its parent lies half its rise from its centre
                    int half = node.rise() / 2;
                    int in = node.natural() - half;
                    if (parentKind == Kind.START || parentKind == Kind.TRAIL) {
                        in = Math.max(out[p] - MAX_STEP, Math.min(out[p] + MAX_STEP, in));
                    }
                    if (Math.abs(in + half - node.natural()) > maxCut) {
                        dropped[i] = true;
                        continue;
                    }
                    out[i] = in + node.rise();
                    delta[i] = Math.min(in, out[i]) - node.row();
                }
                case OTHER -> {
                    if (hasParent && nodes.get(p).kind() == Kind.TRAIL) {
                        int target = maxPadStep == Integer.MAX_VALUE ? out[p] : TerraformRules.padRow(out[p], node.natural(), maxPadStep);
                        if (maxAbove != Integer.MAX_VALUE) target = Math.min(target, out[p] + maxAbove);
                        delta[i] = target - node.row();
                    } else if (hasParent && nodes.get(p).kind() == Kind.OTHER) {
                        delta[i] = delta[p];
                    }
                    out[i] = node.row() + delta[i];
                }
            }
        }
        return new Result(delta, dropped, out);
    }
}
