package com.richardsenger.piratesnships.mob.watch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.richardsenger.piratesnships.Constants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The village watches of the world (MOB7): per port id, its watchmen by slot (0..count-1). Saved with the overworld's
 * data ({@code data/pirates_n_ships_village_watch.dat}). Server thread only; world generation hands new watchmen over
 * through {@link Watch}. The {@code HarborMasterRegistry} and {@code ResidentRegistry} pattern.
 */
public final class WatchRegistry extends SavedData {

    public static final String FILE_ID = Constants.MOD_ID + "_village_watch";

    /**
     * One watchman's slot.
     *
     * @param id        the entity's UUID
     * @param alive     false once he died or was hired away
     * @param diedDay   the world day he was lost on; meaningless while alive
     * @param dimension the level of his post
     * @param post      the block he stands in by day
     * @param facing    the way he faces at his post
     * @param route     the village's night round (street waypoints in walking order, a loop); empty: he keeps his post
     * @param posts     MOB7b: the village's day posts ({@code WatchPosts#posts}), which the watch takes in turns
     *                  ({@link WatchDuty}); empty (a watch from before, a watchman put by command): his own post only
     */
    public record Entry(UUID id, boolean alive, long diedDay, ResourceKey<Level> dimension, BlockPos post, Direction facing,
                        List<BlockPos> route, List<WatchPosts.Post> posts) {

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Entry::id),
                Codec.BOOL.fieldOf("alive").forGetter(Entry::alive),
                Codec.LONG.optionalFieldOf("died_day", 0L).forGetter(Entry::diedDay),
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Entry::dimension),
                BlockPos.CODEC.fieldOf("post").forGetter(Entry::post),
                Direction.CODEC.fieldOf("facing").forGetter(Entry::facing),
                BlockPos.CODEC.listOf().optionalFieldOf("route", List.of()).forGetter(Entry::route),
                WatchPosts.Post.CODEC.listOf().optionalFieldOf("posts", List.of()).forGetter(Entry::posts)
        ).apply(i, Entry::new));

        public Entry {
            route = List.copyOf(route);
            posts = List.copyOf(posts);
        }

        /** A slot without the village's posts (his own post only). */
        public Entry(UUID id, boolean alive, long diedDay, ResourceKey<Level> dimension, BlockPos post, Direction facing,
                     List<BlockPos> route) {
            this(id, alive, diedDay, dimension, post, facing, route, List.of());
        }

        /** The same slot, lost on {@code day}. */
        public Entry gone(long day) {
            return new Entry(id, false, day, dimension, post, facing, route, posts);
        }

        /** The day posts the watch takes in turns: the village's, or his own post alone. */
        public List<WatchPosts.Post> dayPosts() {
            return posts.isEmpty() ? List.of(new WatchPosts.Post(post, facing)) : posts;
        }

        /** Whether a new watchman is due on world day {@code today}: lost {@code respawnDays} days ago or more. */
        public boolean respawnDue(long today, int respawnDays) {
            return !alive && today - diedDay >= Math.max(0, respawnDays);
        }
    }

    /** Where a watchman is registered: his port, his slot and its entry. */
    public record Located(ResourceLocation port, int slot, Entry entry) {
    }

    private static final Codec<Map<ResourceLocation, Map<String, Entry>>> MAP_CODEC =
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.unboundedMap(Codec.STRING, Entry.CODEC));

    private static final SavedData.Factory<WatchRegistry> FACTORY =
            new SavedData.Factory<>(WatchRegistry::new, WatchRegistry::load, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<ResourceLocation, Map<Integer, Entry>> watches = new TreeMap<>();

    public static WatchRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
    }

    public Optional<Entry> get(ResourceLocation port, int slot) {
        Map<Integer, Entry> w = watches.get(port);
        return Optional.ofNullable(w == null ? null : w.get(slot));
    }

    /** A port's watch by slot (a copy; empty for a port without one). */
    public Map<Integer, Entry> watch(ResourceLocation port) {
        Map<Integer, Entry> w = watches.get(port);
        return w == null ? Map.of() : Map.copyOf(w);
    }

    /** MOB7b: the slots of {@code port} whose watchman lives, ascending. */
    public List<Integer> livingSlots(ResourceLocation port) {
        Map<Integer, Entry> w = watches.get(port);
        if (w == null) return List.of();
        return w.entrySet().stream().filter(e -> e.getValue().alive()).map(Map.Entry::getKey).sorted().toList();
    }

    /** Every port's watch (copies). */
    public Map<ResourceLocation, Map<Integer, Entry>> all() {
        Map<ResourceLocation, Map<Integer, Entry>> out = new TreeMap<>();
        watches.forEach((k, v) -> out.put(k, Map.copyOf(v)));
        return out;
    }

    public void put(ResourceLocation port, int slot, Entry entry) {
        watches.computeIfAbsent(port, k -> new TreeMap<>()).put(slot, entry);
        setDirty();
    }

    public boolean remove(ResourceLocation port) {
        boolean removed = watches.remove(port) != null;
        if (removed) setDirty();
        return removed;
    }

    /** The slot of the watchman {@code id}, if he is registered (alive or not). */
    public @Nullable Located find(UUID id) {
        for (Map.Entry<ResourceLocation, Map<Integer, Entry>> w : watches.entrySet()) {
            for (Map.Entry<Integer, Entry> e : w.getValue().entrySet()) {
                if (e.getValue().id().equals(id)) return new Located(w.getKey(), e.getKey(), e.getValue());
            }
        }
        return null;
    }

    /** Marks the living watchman {@code id} lost on {@code day}; false if he holds no living slot. */
    public boolean markGone(UUID id, long day) {
        Located at = find(id);
        if (at == null || !at.entry().alive()) return false;
        put(at.port(), at.slot(), at.entry().gone(day));
        return true;
    }

    /** The first slot number not in use at {@code port}. */
    public int nextSlot(ResourceLocation port) {
        Map<Integer, Entry> w = watches.get(port);
        int n = 0;
        while (w != null && w.containsKey(n)) n++;
        return n;
    }

    public static WatchRegistry load(CompoundTag tag, HolderLookup.Provider registries) {
        WatchRegistry r = new WatchRegistry();
        if (tag.contains("watches", Tag.TAG_COMPOUND)) {
            MAP_CODEC.parse(NbtOps.INSTANCE, tag.get("watches"))
                    .resultOrPartial(e -> Constants.LOG.error("Could not read the village watches: {}", e))
                    .ifPresent(m -> m.forEach((port, slots) -> {
                        Map<Integer, Entry> w = new TreeMap<>();
                        slots.forEach((k, v) -> {
                            try {
                                w.put(Integer.parseInt(k), v);
                            } catch (NumberFormatException ignored) {
                                Constants.LOG.warn("Skipping village watch slot {} of {}", k, port);
                            }
                        });
                        r.watches.put(port, w);
                    }));
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        Map<ResourceLocation, Map<String, Entry>> out = new TreeMap<>();
        watches.forEach((port, slots) -> {
            Map<String, Entry> m = new TreeMap<>();
            slots.forEach((k, v) -> m.put(Integer.toString(k), v));
            out.put(port, m);
        });
        MAP_CODEC.encodeStart(NbtOps.INSTANCE, out)
                .resultOrPartial(e -> Constants.LOG.error("Could not save the village watches: {}", e))
                .ifPresent(t -> tag.put("watches", t));
        return tag;
    }
}
