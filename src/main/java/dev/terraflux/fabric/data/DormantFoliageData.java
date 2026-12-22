package dev.terraflux.fabric.data;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** One overworld index. Keep insertion order independent of the per-chunk regrowth cursors. */
public final class DormantFoliageData extends SavedData {
	private static final int MAX_LEAVES = 262_144;
	private static final Factory<DormantFoliageData> FACTORY =
			new Factory<>(DormantFoliageData::new, DormantFoliageData::load, null);

	public record Leaf(long pos, ResourceLocation blockId, long anchorLogPos) {
	}

	private final Long2ObjectOpenHashMap<Long2ObjectLinkedOpenHashMap<Leaf>> chunks = new Long2ObjectOpenHashMap<>();
	private final LongLinkedOpenHashSet order = new LongLinkedOpenHashSet();

	public static DormantFoliageData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, "terraflux_dormant_foliage");
	}

	public boolean full() {
		return order.size() >= MAX_LEAVES;
	}

	public int count(long chunk) {
		var leaves = chunks.get(chunk);
		return leaves == null ? 0 : leaves.size();
	}

	public void store(Leaf leaf) {
		long chunk = ChunkPos.asLong(BlockPos.of(leaf.pos()));
		var leaves = chunks.computeIfAbsent(chunk, key -> new Long2ObjectLinkedOpenHashMap<>(4));
		leaves.put(leaf.pos(), leaf);
		order.add(leaf.pos());
		if (order.size() > MAX_LEAVES) {
			long oldest = order.firstLong();
			remove(ChunkPos.asLong(BlockPos.of(oldest)), oldest);
		}
		setDirty();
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
		order.remove(pos);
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
		tag.putLongArray("order", order.toLongArray());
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
		for (long pos : tag.getLongArray("order")) {
			if (data.order.contains(pos)) data.order.addAndMoveToLast(pos);
		}
		data.setDirty(false);
		return data;
	}
}
