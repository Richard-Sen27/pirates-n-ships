package com.richardsenger.piratesnships.mob.seagull;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.UUID;

/**
 * What a flock gathers at (MOB8): a port, a ship at sea, a wreck, or nothing in particular (a gull from a spawn egg
 * or the command circles where it was let go). {@code home} is the point over the water the flock circles (for a ship
 * it is refreshed from the ship every tick); {@code key} names the anchor for the per-anchor cap.
 */
public record SeagullAnchor(Kind kind, String key, Vec3 home, @Nullable UUID ship) {

    public enum Kind { PORT, SHIP, WRECK, FREE }

    public static SeagullAnchor free(Vec3 home) {
        return new SeagullAnchor(Kind.FREE, "free", home, null);
    }

    public static SeagullAnchor ship(UUID ship, Vec3 home) {
        return new SeagullAnchor(Kind.SHIP, "ship:" + ship, home, ship);
    }

    public SeagullAnchor withHome(Vec3 newHome) {
        return new SeagullAnchor(kind, key, newHome, ship);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("kind", kind.name().toLowerCase(Locale.ROOT));
        t.putString("key", key);
        t.putDouble("x", home.x);
        t.putDouble("y", home.y);
        t.putDouble("z", home.z);
        if (ship != null) t.putUUID("ship", ship);
        return t;
    }

    public static @Nullable SeagullAnchor load(CompoundTag t) {
        Kind kind;
        try {
            kind = Kind.valueOf(t.getString("kind").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
        return new SeagullAnchor(kind, t.getString("key"), new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")),
                t.hasUUID("ship") ? t.getUUID("ship") : null);
    }
}
