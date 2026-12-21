package dev.terraflux.fabric.data;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Overworld-owned source positions. Never evict a live entry to make room for a new one. */
public final class MeltwaterData extends SavedData {
	private static final int CAP = 16384;
	private static final Factory<MeltwaterData> FACTORY = new Factory<>(MeltwaterData::new, MeltwaterData::load, null);
	private final LongLinkedOpenHashSet sources = new LongLinkedOpenHashSet();

	public static MeltwaterData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, "terraflux_meltwater");
	}

	public boolean track(long pos) {
		if (sources.size() >= CAP || !sources.add(pos)) return false;
		setDirty();
		return true;
	}

	public boolean contains(long pos) {
		return sources.contains(pos);
	}

	public void remove(long pos) {
		if (sources.remove(pos)) setDirty();
	}

	public int size() {
		return sources.size();
	}

	public long next() {
		long pos = sources.firstLong();
		sources.addAndMoveToLast(pos);
		return pos;
	}

	static MeltwaterData load(CompoundTag tag, HolderLookup.Provider registries) {
		var data = new MeltwaterData();
		long[] entries = tag.getLongArray("sources");
		for (int i = 0; i < Math.min(entries.length, CAP); i++) data.sources.add(entries[i]);
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLongArray("sources", sources.toLongArray());
		return tag;
	}
}
