package com.serverwelcome.teleport.homes;

import com.serverwelcome.teleport.TeleportDestination;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;

/**
 * Una casa salvata di un player: nome, dimensione e coordinate/rotazione.
 * Serializzata come sotto-compound in {@code PlayerPersisted} →
 * {@code serverwelcome:homes} → {@code <nome>} → tag.
 */
public record Home(String name, Identifier dimension, double x, double y, double z, float yaw, float pitch) {
    private static final String TAG_WORLD = "world";
    private static final String TAG_X = "x";
    private static final String TAG_Y = "y";
    private static final String TAG_Z = "z";
    private static final String TAG_YAW = "yaw";
    private static final String TAG_PITCH = "pitch";

    public TeleportDestination toDestination() {
        return new TeleportDestination(dimension, x, y, z, yaw, pitch);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_WORLD, dimension == null ? "minecraft:overworld" : dimension.toString());
        tag.putDouble(TAG_X, x);
        tag.putDouble(TAG_Y, y);
        tag.putDouble(TAG_Z, z);
        tag.putDouble(TAG_YAW, yaw);
        tag.putDouble(TAG_PITCH, pitch);
        return tag;
    }

    /** Legge una casa dal tag; vuoto se la dimensione non è un Identifier valido. */
    public static Optional<Home> fromTag(String name, CompoundTag tag) {
        if (tag == null) {
            return Optional.empty();
        }
        String world = tag.getStringOr(TAG_WORLD, "minecraft:overworld");
        Identifier dimension = Identifier.tryParse(world);
        if (dimension == null) {
            return Optional.empty();
        }
        return Optional.of(new Home(
                name,
                dimension,
                tag.getDoubleOr(TAG_X, 0.0),
                tag.getDoubleOr(TAG_Y, 0.0),
                tag.getDoubleOr(TAG_Z, 0.0),
                (float) tag.getDoubleOr(TAG_YAW, 0.0),
                (float) tag.getDoubleOr(TAG_PITCH, 0.0)));
    }
}
