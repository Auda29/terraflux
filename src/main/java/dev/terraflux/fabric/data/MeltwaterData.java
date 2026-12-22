package dev.terraflux.fabric.data;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Overworld-owned source positions. Sampling order is independent of FIFO eviction. */
public final class MeltwaterData extends SavedData {
	private static final int CAP = 16384;
	private static final Factory<MeltwaterData> FACTORY = new Factory<>(MeltwaterData::new, MeltwaterData::load, null);
	private final LongLinkedOpenHashSet sources = new LongLinkedOpenHashSet();
	private final LongLinkedOpenHashSet rotation = new LongLinkedOpenHashSet();

	public static MeltwaterData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, "terraflux_meltwater");
	}

	public boolean track(long pos) {
		if (!sources.add(pos)) return false;
		rotation.add(pos);
		if (sources.size() > CAP) rotation.remove(sources.removeFirstLong());
		setDirty();
		return true;
	}

	public boolean contains(long pos) {
		return sources.contains(pos);
	}

	public void remove(long pos) {
		if (sources.remove(pos)) {
			rotation.remove(pos);
			setDirty();
		}
	}

	public int size() {
		return sources.size();
	}

	public long next() {
		long pos = rotation.firstLong();
		rotation.addAndMoveToLast(pos);
		return pos;
	}

	static MeltwaterData load(CompoundTag tag, HolderLookup.Provider registries) {
		var data = new MeltwaterData();
		long[] entries = tag.getLongArray("sources");
		for (long pos : entries) data.track(pos);
		if (tag.contains("next") && data.contains(tag.getLong("next"))) {
			while (data.rotation.firstLong() != tag.getLong("next")) data.next();
		}
		data.setDirty(false);
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		if (!rotation.isEmpty()) tag.putLong("next", rotation.firstLong());
		tag.putLongArray("sources", sources.toLongArray());
		return tag;
	}
}
