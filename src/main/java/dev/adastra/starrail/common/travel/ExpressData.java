package dev.adastra.starrail.common.travel;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Stored in overworld data, never in static player fields; survives disconnect and restart. */
public final class ExpressData extends SavedData {
    public final CompoundTag players;
    public final CompoundTag stations;
    public final CompoundTag journals;
    public final CompoundTag instances;
    public ExpressData() { this(new CompoundTag()); }
    private ExpressData(CompoundTag tag) {
        players = tag.getCompound("players"); stations = tag.getCompound("stations");
        journals = tag.getCompound("journals"); instances = tag.getCompound("instances");
    }
    public static ExpressData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ExpressData::new,
            (tag, registries) -> new ExpressData(tag),null), "adastra_starrail");
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("data_version", 1); tag.put("players", players); tag.put("stations", stations);
        tag.put("journals", journals); tag.put("instances", instances); return tag;
    }
    public void flush(MinecraftServer server) { setDirty(); server.overworld().getDataStorage().save(); }
}
