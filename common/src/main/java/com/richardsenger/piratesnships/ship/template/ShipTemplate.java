package com.richardsenger.piratesnships.ship.template;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A prebuilt ship: a structure template (converted from a schematic by {@code tools/schem_to_structure.py}) and what
 * the game needs to know to put it on the water. Datapack file:
 * {@code data/<ns>/pirates_n_ships/ship_template/<name>.json}.
 *
 * <pre>{@code
 * {
 *   "structure": "pirates_n_ships:ships/starter_sloop",   // data/<ns>/structure/<path>.nbt
 *   "name": "ship_template.pirates_n_ships.starter_sloop", // translation key
 *   "helm": [4, 8, 22],    // optional: template position of the helm; missing = the first helm block in the template
 *   "waterline": 2,        // optional: the template row that sits at the water surface (top water block);
 *                          //           missing = helm y - 1, or 0 for a template without a helm
 *   "bow": "north",        // optional: where the bow points inside the template (default north)
 *   "price": 400,          // optional: doubloons at a shipwright (later), default 0
 *   "orderable": false,    // optional: whether shipwrights build it (default true; NPC-only ships say false)
 *   "nets": [              // optional (SHIP1): ratline nets strung when the template is placed, template positions
 *     {"a": [0, 10, 22], "b": [3, 25, 19]}   //   of the two fittings (railing latch, chainplate or mast hoop)
 *   ],
 *   "stays": [             // optional (SHIP4a): triangular sails' stays rigged when the template is placed, template
 *     {"head": [3, 19, 9], "tack": [3, 9, 19]}  // positions of the head cleat and the tack cleat
 *   ]
 * }
 * }</pre>
 * A structure template cannot carry a strung net or a rigged rope (its cells and fittings, its cleats, name each other
 * through block entity data the schematic lab does not write), so a template holds the fittings and names the nets and
 * stays between them; the placer strings and rigs them ({@link ShipTemplatePlacer}) as the ratline net item and the
 * rope would, before the ship is assembled.
 */
public record ShipTemplate(ResourceLocation structure, String name, Optional<BlockPos> helm, Optional<Integer> waterline,
                           Direction bow, int price, boolean orderable, List<Net> nets, List<Stay> stays) {

    /** A ratline net from fitting {@code a} to fitting {@code b} (template positions). */
    public record Net(BlockPos a, BlockPos b) {
        public static final Codec<Net> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("a").forGetter(Net::a),
                BlockPos.CODEC.fieldOf("b").forGetter(Net::b)
        ).apply(i, Net::new));
    }

    /**
     * The stay of a triangular sail (SHIP4a) from the head cleat {@code head} down to the tack cleat {@code tack}
     * (template positions); its clew (a cleat or a boom) stands below the head in the structure.
     */
    public record Stay(BlockPos head, BlockPos tack) {
        public static final Codec<Stay> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("head").forGetter(Stay::head),
                BlockPos.CODEC.fieldOf("tack").forGetter(Stay::tack)
        ).apply(i, Stay::new));
    }

    public ShipTemplate {
        nets = List.copyOf(nets);
        stays = List.copyOf(stays);
    }

    private static final Codec<Direction> HORIZONTAL = Direction.CODEC.comapFlatMap(
            d -> d.getAxis().isHorizontal() ? DataResult.success(d) : DataResult.error(() -> "bow must be horizontal: " + d),
            d -> d);

    public static final Codec<ShipTemplate> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("structure").forGetter(ShipTemplate::structure),
            Codec.STRING.fieldOf("name").forGetter(ShipTemplate::name),
            BlockPos.CODEC.optionalFieldOf("helm").forGetter(ShipTemplate::helm),
            Codec.intRange(0, 4096).optionalFieldOf("waterline").forGetter(ShipTemplate::waterline),
            HORIZONTAL.optionalFieldOf("bow", Direction.NORTH).forGetter(ShipTemplate::bow),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("price", 0).forGetter(ShipTemplate::price),
            Codec.BOOL.optionalFieldOf("orderable", true).forGetter(ShipTemplate::orderable),
            Net.CODEC.listOf().optionalFieldOf("nets", List.of()).forGetter(ShipTemplate::nets),
            Stay.CODEC.listOf().optionalFieldOf("stays", List.of()).forGetter(ShipTemplate::stays)
    ).apply(i, ShipTemplate::new));

    /** A template with nets and no stays. */
    public ShipTemplate(ResourceLocation structure, String name, Optional<BlockPos> helm, Optional<Integer> waterline,
                        Direction bow, int price, boolean orderable, List<Net> nets) {
        this(structure, name, helm, waterline, bow, price, orderable, nets, List.of());
    }

    /** A template without nets. */
    public ShipTemplate(ResourceLocation structure, String name, Optional<BlockPos> helm, Optional<Integer> waterline,
                        Direction bow, int price, boolean orderable) {
        this(structure, name, helm, waterline, bow, price, orderable, List.of());
    }

    /** A template shipwrights build. */
    public ShipTemplate(ResourceLocation structure, String name, Optional<BlockPos> helm, Optional<Integer> waterline,
                        Direction bow, int price) {
        this(structure, name, helm, waterline, bow, price, true);
    }

    /** The waterline row: the explicit one, else one row below the helm, else the bottom row. */
    public int waterlineFor(@Nullable BlockPos resolvedHelm) {
        return waterline.orElseGet(() -> resolvedHelm == null ? 0 : Math.max(0, resolvedHelm.getY() - 1));
    }
}
