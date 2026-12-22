package dev.terraflux.fabric.data;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** One overworld limit across all per-chunk regrowth queues. */
public final class DormantFoliageData extends SavedData {
	public static final int MAX_LEAVES = 262_144;
	private static final Factory<DormantFoliageData> FACTORY =
			new Factory<>(DormantFoliageData::new, DormantFoliageData::load, null);

	public record Leaf(long pos, ResourceLocation blockId, long anchorLogPos) {
	}

	private final Long2ObjectOpenHashMap<Long2ObjectLinkedOpenHashMap<Leaf>> chunks = new Long2ObjectOpenHashMap<>();
	private int size;

	public static DormantFoliageData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, "terraflux_dormant_foliage");
	}

	public int size() {
		return size;
	}

	public boolean full() {
		return size >= MAX_LEAVES;
	}

	public int count(long chunk) {
		var leaves = chunks.get(chunk);
		return leaves == null ? 0 : leaves.size();
	}

	public boolean store(Leaf leaf) {
		if (full()) return false;
		long chunk = ChunkPos.asLong(BlockPos.of(leaf.pos()));
		var leaves = chunks.computeIfAbsent(chunk, key -> new Long2ObjectLinkedOpenHashMap<>(4));
		if (leaves.putIfAbsent(leaf.pos(), leaf) != null) return false;
		size++;
		setDirty();
		return true;
	}

	/** Rotate in O(1) so a cold or unloaded anchor cannot stall the rest of the chunk. */
	public Leaf next(long chunk) {
		var leaves = chunks.get(chunk);
		return leaves.getAndMoveToLast(leaves.firstLongKey());
	}

	public void remove(long chunk, long pos) {
		var leaves = chunks.get(chunk);
		if (leaves == null || leaves.remove(pos) == null) return;
		if (leaves.isEmpty()) chunks.remove(chunk);
		size--;
		setDirty();
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		// Store the namespaced ID once per species, followed by packed position pairs.
		Map<ResourceLocation, LongArrayList> groups = new HashMap<>();
		for (var chunk : chunks.values()) {
			for (Leaf leaf : chunk.values()) {
				LongArrayList pairs = groups.computeIfAbsent(leaf.blockId(), id -> new LongArrayList());
				pairs.add(leaf.pos());
				pairs.add(leaf.anchorLogPos());
			}
		}
		CompoundTag species = new CompoundTag();
		groups.forEach((id, pairs) -> species.putLongArray(id.toString(), pairs.toLongArray()));
		tag.put("species", species);
		return tag;
	}

	static DormantFoliageData load(CompoundTag tag, HolderLookup.Provider registries) {
		DormantFoliageData data = new DormantFoliageData();
		CompoundTag species = tag.getCompound("species");
		for (String key : species.getAllKeys()) {
			ResourceLocation id = ResourceLocation.tryParse(key);
			if (id == null) continue;
			long[] pairs = species.getLongArray(key);
			for (int i = 0; i + 1 < pairs.length; i += 2) {
				data.store(new Leaf(pairs[i], id, pairs[i + 1]));
			}
		}
		data.setDirty(false);
		return data;
	}
}
