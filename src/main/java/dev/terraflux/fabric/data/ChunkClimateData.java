package dev.terraflux.fabric.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;

/** Persist a coarse climate timestamp per recently simulated chunk, never a block history. */
public final class ChunkClimateData extends SavedData {
	private static final int CAP = 16384;
	private static final Factory<ChunkClimateData> FACTORY = new Factory<>(ChunkClimateData::new, ChunkClimateData::load, null);
	private final LinkedHashMap<Long, Long> lastSimulatedDayTime = new LinkedHashMap<>();

	public static ChunkClimateData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, "terraflux_chunks");
	}

	public boolean visit(long chunk, long time, long seasonTicks) {
		Long previous = lastSimulatedDayTime.get(chunk);
		if (previous != null && Math.abs(time - previous) < 1200) return false;
		lastSimulatedDayTime.putLast(chunk, time);
		if (lastSimulatedDayTime.size() > CAP) lastSimulatedDayTime.pollFirstEntry();
		setDirty();
		return previous != null && Math.abs(time - previous) >= seasonTicks / 2;
	}

	static ChunkClimateData load(CompoundTag tag, HolderLookup.Provider registries) {
		ChunkClimateData data = new ChunkClimateData();
		long[] entries = tag.getLongArray("lastSimulatedDayTime");
		for (int i = 0; i + 1 < entries.length && i < CAP * 2; i += 2) {
			data.lastSimulatedDayTime.put(entries[i], entries[i + 1]);
		}
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		long[] entries = new long[lastSimulatedDayTime.size() * 2];
		int i = 0;
		for (var entry : lastSimulatedDayTime.entrySet()) {
			entries[i++] = entry.getKey();
			entries[i++] = entry.getValue();
		}
		tag.putLongArray("lastSimulatedDayTime", entries);
		return tag;
	}
}
