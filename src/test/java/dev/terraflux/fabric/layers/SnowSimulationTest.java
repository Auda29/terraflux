package dev.terraflux.fabric.layers;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SnowSimulationTest {
	@Test
	void onlyFullTopSlabsAndNoStairsCountAsFlatWood() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		var roofs = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("terraflux", "collapsible_roofs"));
		var registry = BuiltInRegistries.BLOCK;
		var tags = new HashMap<TagKey<Block>, List<Holder<Block>>>();
		registry.getTags().forEach(entry -> tags.put(entry.getFirst(), entry.getSecond().stream().toList()));
		var original = tags.getOrDefault(roofs, List.of());
		tags.put(roofs, List.of(registry.wrapAsHolder(Blocks.OAK_SLAB), registry.wrapAsHolder(Blocks.OAK_STAIRS)));
		try {
			registry.bindTags(tags);
			for (SlabType type : SlabType.values()) {
				var slab = Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type);
				var collision = slab.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
				assertEquals(type != SlabType.BOTTOM, Block.isFaceFull(collision, Direction.UP), type.name());
				assertEquals(type != SlabType.BOTTOM, RoofPhysics.flatWood(slab), type.name());
			}
			for (Half half : Half.values()) {
				for (StairsShape shape : StairsShape.values()) {
					var stair = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.HALF, half)
							.setValue(StairBlock.SHAPE, shape);
					var collision = stair.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
					assertEquals(half == Half.TOP, Block.isFaceFull(collision, Direction.UP), stair.toString());
					assertFalse(RoofPhysics.flatWood(stair));
				}
			}
		} finally {
			tags.put(roofs, original);
			registry.bindTags(tags);
		}
	}

	@Test
	void seasonalIceExtendsVanillasSnowExclusionTag() throws IOException {
		String path = "/data/minecraft/tags/block/snow_layer_cannot_survive_on.json";
		try (var stream = getClass().getResourceAsStream(path)) {
			assertNotNull(stream);
			var tag = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			assertFalse(tag.get("replace").getAsBoolean());
			var values = tag.getAsJsonArray("values");
			assertTrue(values.contains(new JsonPrimitive("terraflux:thin_ice")));
			assertTrue(values.contains(new JsonPrimitive("terraflux:thick_ice")));
		}
	}

	@Test
	void snowCapAdvancesOnlyAfterEachGroupOfEight() {
		BlockPos ground = new BlockPos(-16, 97, 31);
		assertEquals(ground, new SnowColumns.Column(ground, 0).top());
		for (int layers = 1; layers <= SnowColumns.MAX_SNOW_LAYERS; layers++) {
			int expected = layers <= 8 ? 1 : layers <= 16 ? 2 : 3;
			assertEquals(ground.above(expected), new SnowColumns.Column(ground, layers).top());
		}
	}

	@Test
	void queueDeduplicatesByColumnBoundsBacklogAndResets() {
		AvalancheScheduler queue = new AvalancheScheduler();
		queue.enqueueAround(BlockPos.ZERO);
		queue.enqueueAround(BlockPos.ZERO.above(3));
		assertEquals(5, queue.size());
		queue.enqueueAround(BlockPos.ZERO.east());
		assertEquals(8, queue.size());
		for (int i = 1; i <= 2000; i++) queue.enqueueAround(new BlockPos(i * 3, 64, 0));
		assertEquals(8192, queue.size());
		queue.reset();
		assertEquals(0, queue.size());
	}
}
