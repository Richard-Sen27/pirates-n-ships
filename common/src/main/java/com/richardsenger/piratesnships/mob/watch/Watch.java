package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.crew.hiring.CandidateKind;
import com.richardsenger.piratesnships.crew.hiring.HiringRules;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobContent;
import com.richardsenger.piratesnships.mob.MobKind;
import com.richardsenger.piratesnships.mob.entity.Sailor;
import com.richardsenger.piratesnships.mob.harbor.HarborMasters;
import com.richardsenger.piratesnships.mob.sailor.SailorArming;
import com.richardsenger.piratesnships.mob.sailor.SailorLooks;
import com.richardsenger.piratesnships.mob.watch.WatchPosts.Post;
import com.richardsenger.piratesnships.trade.market.PortKind;
import com.richardsenger.piratesnships.world.outpost.GarrisonPosts.PlacedPiece;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The watch of every seafarer village (MOB7, docs/design.md §10.1), the {@code HarborMasters} and {@code Residents}
 * pattern.
 *
 * <ul>
 *   <li><b>Placement:</b> {@link #place} from the village's {@code afterPlace} ({@code PortStructure}): {@code count}
 *       watchmen ({@code town_count} in a town, {@link WatchPosts#town}) on the posts of {@link WatchPosts}, each placed by
 *       the chunk that holds its post, with the village's night round ({@link WatchRoute#order} over the street
 *       waypoints from the dock head's post). Over a loaded world a slot whose watchman lives gets none.</li>
 *   <li><b>The watchman:</b> a plain sailor with the {@link Watchman#TAG}, persistent and stationary (no idle strolls),
 *       a cutlass or (by {@code musket_share}) a musket, the watch's coat ({@link SailorLooks#WATCH}) and a sailor's
 *       name.</li>
 *   <li><b>Registry:</b> {@link WatchRegistry} per port and slot; world generation hands entries to the server
 *       thread.</li>
 *   <li><b>Respawn:</b> a watchman that died or was hired away ({@code Sailor#remove}) leaves his slot free from that
 *       day; {@link #check} puts a new one on the post {@code respawn_days} later, once its chunk is ticking.</li>
 * </ul>
 */
public final class Watch {

    public static final int CHECK_INTERVAL = 100;
    /** Blocks round the round's waypoints in which the lamp posts are looked for. */
    public static final int LAMP_MARGIN = 8;

    private Watch() {
    }

    /** Whether new villages of {@code kind} get a watch now (config read when asked). */
    public static boolean placesAt(PortKind kind) {
        return kind == PortKind.SEAFARER_VILLAGE && WatchConfig.enabled() && MobConfig.enabled(MobKind.SAILOR).get();
    }

    /** The watch's count for a village of {@code pieces}. */
    public static int count(List<PlacedPiece> pieces) {
        return WatchPosts.count(pieces, WatchConfig.COUNT.get(), WatchConfig.TOWN_COUNT.get());
    }

    /** The village's night round: its street waypoints in walking order from {@code start}. */
    public static List<BlockPos> route(List<PlacedPiece> pieces, BlockPos start) {
        return WatchRoute.order(start, WatchPosts.waypoints(pieces));
    }

    // --- world generation ---------------------------------------------------------------------------------------

    /** Places the village's watchmen whose posts lie in {@code chunkBox}; returns how many. */
    public static int place(WorldGenLevel level, BoundingBox chunkBox, PiecesContainer pieces, Port port) {
        if (!placesAt(port.kind())) return 0;
        return place(level, chunkBox, HarborMasters.placedPieces(pieces), port.id());
    }

    /** {@link #place} over pieces already read (tests lay them out by hand). */
    public static int place(ServerLevelAccessor level, BoundingBox chunkBox, List<PlacedPiece> pieces, ResourceLocation port) {
        if (!WatchConfig.enabled()) return 0;
        List<Post> posts = WatchPosts.posts(pieces);
        if (posts.isEmpty()) return 0;
        List<BlockPos> route = route(pieces, posts.get(0).pos());
        ServerLevel server = level.getLevel();
        MinecraftServer ms = server.getServer();
        int placed = 0;
        int n = count(pieces);
        for (int slot = 0; slot < n; slot++) {
            Optional<Post> post = startPost(posts, route, slot);
            if (post.isEmpty() || !chunkBox.isInside(post.get().pos()) || !free(level, post.get().pos())) continue;
            if (ms.isSameThread() && living(ms, port, slot)) continue;
            Sailor w = create(server, level, post.get(), slot, MobSpawnType.STRUCTURE);
            if (w == null || !level.addFreshEntity(w)) continue;
            WatchRegistry.Entry entry = new WatchRegistry.Entry(w.getUUID(), true, 0L, server.dimension(), post.get().pos(),
                    post.get().facing(), route, posts);
            int s = slot;
            if (ms.isSameThread()) {
                WatchRegistry.get(ms).put(port, s, entry);
            } else {
                ms.execute(() -> WatchRegistry.get(ms).put(port, s, entry));
            }
            placed++;
        }
        return placed;
    }

    /**
     * Where watchman {@code slot} is placed: his own post while there are posts enough (MOB7b: one each), else (he
     * walks by day) a waypoint of the round, the extra ones spread over it, facing along it.
     */
    static Optional<Post> startPost(List<Post> posts, List<BlockPos> route, int slot) {
        Optional<Post> own = WatchPosts.postFor(posts, slot);
        if (own.isPresent() || route.isEmpty() || slot < 0) return own;
        int i = (slot - posts.size()) % route.size();
        BlockPos at = route.get(i), next = route.get((i + 1) % route.size());
        Direction facing = next.equals(at) ? Direction.NORTH
                : Direction.getNearest((double) (next.getX() - at.getX()), 0.0, (double) (next.getZ() - at.getZ()));
        return Optional.of(new Post(at, facing));
    }

    /** The post and the block above it have no collision (terrain may fill a post: then it stays empty). */
    private static boolean free(ServerLevelAccessor level, BlockPos post) {
        for (BlockPos p : List.of(post, post.above())) {
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return false;
        }
        return true;
    }

    private static boolean living(MinecraftServer server, ResourceLocation port, int slot) {
        return WatchRegistry.get(server).get(port, slot).map(WatchRegistry.Entry::alive).orElse(false);
    }

    // --- spawning -----------------------------------------------------------------------------------------------

    /** The arming of a new watchman: a musket with the chance {@code musket_share}, else a cutlass. */
    public static SailorArming arming(RandomSource random, double musketShare) {
        return random.nextDouble() < musketShare ? SailorArming.MUSKET : SailorArming.CUTLASS;
    }

    /** A new watchman on {@code post}, armed, dressed and named; not yet added. */
    static @Nullable Sailor create(ServerLevel level, ServerLevelAccessor accessor, Post post, int slot, MobSpawnType reason) {
        Sailor w = MobContent.SAILOR.get().create(level);
        if (w == null) return null;
        BlockPos pos = post.pos();
        float yaw = post.facing().toYRot();
        w.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0f);
        w.setYHeadRot(yaw);
        w.setYBodyRot(yaw);
        w.addTag(Watchman.TAG);
        w.setPersistenceRequired();
        w.setStationary(true);
        w.setArming(arming(level.getRandom(), WatchConfig.MUSKET_SHARE.get()));
        w.setLook(SailorLooks.WATCH);
        w.setCustomName(Component.literal(HiringRules.candidates(CandidateKind.SAILOR,
                w.getUUID().getLeastSignificantBits() ^ slot, 1, 0).get(0).name()));
        w.finalizeSpawn(accessor, accessor.getCurrentDifficultyAt(pos), reason, null);
        Watchman.arm(w);
        return w;
    }

    /**
     * Spawns {@code port}'s watchman of {@code slot} on {@code post} with the round {@code route} (respawns, commands,
     * GameTests), registered. Refused ({@code null}) while the watch is disabled, while the slot's watchman lives, or
     * when the level refuses him.
     */
    public static @Nullable Sailor spawn(ServerLevel level, ResourceLocation port, int slot, Post post, List<BlockPos> route) {
        return spawn(level, port, slot, post, route, List.of());
    }

    /** {@link #spawn} with the village's day posts (MOB7b), which the watch takes in turns. */
    public static @Nullable Sailor spawn(ServerLevel level, ResourceLocation port, int slot, Post post, List<BlockPos> route,
                                         List<Post> posts) {
        MinecraftServer server = level.getServer();
        if (!WatchConfig.enabled() || living(server, port, slot)) return null;
        Sailor w = create(level, level, post, slot, MobSpawnType.COMMAND);
        if (w == null || !level.addFreshEntity(w)) return null;
        WatchRegistry.get(server).put(port, slot, new WatchRegistry.Entry(w.getUUID(), true, 0L, level.dimension(),
                post.pos(), post.facing(), route, posts));
        return w;
    }

    /**
     * {@code /pirates village watch spawn}: a watchman at {@code pos} facing {@code facing}. Inside a registered port he
     * joins its watch in the next free slot (with the round of its other watchmen), else he stands alone, unregistered,
     * and keeps where he was put. {@code null} when disabled or refused.
     */
    public static @Nullable Sailor spawnAt(ServerLevel level, BlockPos pos, Direction facing) {
        if (!WatchConfig.enabled()) return null;
        Post post = new Post(pos, facing);
        Optional<Port> port = PortRegistry.get(level.getServer()).index().containing(level.dimension(), pos);
        if (port.isPresent()) {
            WatchRegistry r = WatchRegistry.get(level.getServer());
            List<BlockPos> route = r.watch(port.get().id()).values().stream().map(WatchRegistry.Entry::route)
                    .filter(l -> !l.isEmpty()).findFirst().orElse(List.of());
            List<Post> posts = r.watch(port.get().id()).values().stream().map(WatchRegistry.Entry::posts)
                    .filter(l -> !l.isEmpty()).findFirst().orElse(List.of());
            return spawn(level, port.get().id(), r.nextSlot(port.get().id()), post, route, posts);
        }
        Sailor w = create(level, level, post, 0, MobSpawnType.COMMAND);
        return w != null && level.addFreshEntity(w) ? w : null;
    }

    // --- loss and respawn ---------------------------------------------------------------------------------------

    /**
     * From {@code Sailor#remove}: a watchman killed or discarded (hired away, a command) leaves his slot free from today.
     * Anything else, and a watchman merely unloaded with his chunk, is ignored.
     */
    public static void onRemoved(Sailor sailor, Entity.RemovalReason reason) {
        if (sailor.level().isClientSide() || !reason.shouldDestroy() || !Watchman.is(sailor)) return;
        MinecraftServer server = sailor.level().getServer();
        if (server != null) WatchRegistry.get(server).markGone(sailor.getUUID(), HarborMasters.today(server));
    }

    /** Every {@link #CHECK_INTERVAL} ticks: new watchmen for slots free long enough. */
    public static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_INTERVAL != 0) return;
        check(server);
    }

    /** Fills every due slot whose post is loaded; returns how many. */
    public static int check(MinecraftServer server) {
        if (!WatchConfig.enabled()) return 0;
        long today = HarborMasters.today(server);
        int days = WatchConfig.RESPAWN_DAYS.get();
        int placed = 0;
        for (Map.Entry<ResourceLocation, Map<Integer, WatchRegistry.Entry>> port : WatchRegistry.get(server).all().entrySet()) {
            for (Map.Entry<Integer, WatchRegistry.Entry> e : port.getValue().entrySet()) {
                WatchRegistry.Entry entry = e.getValue();
                if (!entry.respawnDue(today, days)) continue;
                ServerLevel level = server.getLevel(entry.dimension());
                if (level == null || !level.isPositionEntityTicking(entry.post())) continue;
                if (spawn(level, port.getKey(), e.getKey(), new Post(entry.post(), entry.facing()), entry.route(),
                        entry.posts()) != null) placed++;
            }
        }
        return placed;
    }

    // --- lamps --------------------------------------------------------------------------------------------------

    /**
     * The lamp posts along {@code route}: standing lanterns on a fence in the loaded chunks round its waypoints
     * ({@link #LAMP_MARGIN} blocks, 6 up and down), as the lamplighter finds them.
     */
    public static List<BlockPos> lamps(ServerLevel level, List<BlockPos> route) {
        List<BlockPos> lamps = new ArrayList<>();
        if (route.isEmpty()) return lamps;
        BoundingBox box = BoundingBox.encapsulatingPositions(route).orElseThrow().inflatedBy(LAMP_MARGIN);
        for (int cx = SectionPos.blockToSectionCoord(box.minX()); cx <= SectionPos.blockToSectionCoord(box.maxX()); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(box.minZ()); cz <= SectionPos.blockToSectionCoord(box.maxZ()); cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(Blocks.LANTERN))) continue;
                    int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                    for (int y = 0; y < 16; y++) {
                        int wy = baseY + y;
                        if (wy < box.minY() || wy > box.maxY()) continue;
                        for (int x = 0; x < 16; x++) {
                            for (int z = 0; z < 16; z++) {
                                BlockState s = section.getBlockState(x, y, z);
                                if (!s.is(Blocks.LANTERN) || s.getValue(LanternBlock.HANGING)) continue;
                                BlockPos p = new BlockPos(chunk.getPos().getMinBlockX() + x, wy, chunk.getPos().getMinBlockZ() + z);
                                if (box.isInside(p) && level.getBlockState(p.below()).is(BlockTags.FENCES)) lamps.add(p);
                            }
                        }
                    }
                }
            }
        }
        return lamps;
    }

    /** The living watchmen of {@code port} loaded in {@code level}. */
    public static List<Sailor> loaded(ServerLevel level, ResourceLocation port) {
        List<Sailor> out = new ArrayList<>();
        for (WatchRegistry.Entry e : WatchRegistry.get(level.getServer()).watch(port).values()) {
            if (e.alive() && level.getEntity(e.id()) instanceof Sailor s && s.isAlive()) out.add(s);
        }
        return out;
    }
}
