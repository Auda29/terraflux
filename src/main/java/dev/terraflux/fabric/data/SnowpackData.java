package dev.terraflux.fabric.data;

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Only full snow blocks placed by the simulation are mutable. Unknown positions fail closed. */
public final class SnowpackData extends SavedData {
	static final int CAP = 262_144;
	private static final Factory<SnowpackData> FACTORY = new Factory<>(SnowpackData::new, SnowpackData::load, null);
	private final LongLinkedOpenHashSet blocks = new LongLinkedOpenHashSet();

	public static SnowpackData get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, "terraflux_snowpack");
	}

	public void track(long pos) {
		if (!blocks.add(pos)) return;
		if (blocks.size() > CAP) blocks.removeFirstLong();
		setDirty();
	}

	public int size() {
		return blocks.size();
	}

	public boolean contains(long pos) {
		return blocks.contains(pos);
	}

	public void remove(long pos) {
		if (blocks.remove(pos)) setDirty();
	}

	static SnowpackData load(CompoundTag tag, HolderLookup.Provider registries) {
		var data = new SnowpackData();
		for (long pos : tag.getLongArray("blocks")) data.track(pos);
		data.setDirty(false);
		return data;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putLongArray("blocks", blocks.toLongArray());
		return tag;
	}
}
