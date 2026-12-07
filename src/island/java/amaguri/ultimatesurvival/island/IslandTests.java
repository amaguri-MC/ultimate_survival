package amaguri.ultimatesurvival.island;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/** 担当: island のゲームテスト。 */
public class IslandTests {
	@GameTest
	public void loads(GameTestHelper h) {
		IslandData d = IslandData.get();
		if (d.sizeX < 150 || d.sizeZ < 150) { h.fail("島データが小さすぎる: " + d.sizeX + "x" + d.sizeZ); return; }
		if (!"minecraft:air".equals(d.palette.get(0))) { h.fail("パレット0番が空気でない"); return; }
		if (d.baseY > 38) { h.fail("列の開始 y が海底より上: " + d.baseY); return; }
		h.succeed();
	}

	@GameTest
	public void paletteBlocksExist(GameTestHelper h) {
		IslandData d = IslandData.get();
		for (String s : d.palette) {
			BlockState st;
			try {
				st = IslandBuilder.resolve(s);
			} catch (IllegalArgumentException e) {
				h.fail("パレットのブロックが無い: " + e.getMessage());
				return;
			}
			if (st.is(Blocks.AIR) && !s.equals("minecraft:air")) { h.fail("空気になってしまう: " + s); return; }
			if (s.contains("_leaves") && !s.contains("persistent=true")) { h.fail("葉が persistent でない: " + s); return; }
		}
		h.succeed();
	}

	@GameTest
	public void spawnOnSouthBeach(GameTestHelper h) {
		IslandData d = IslandData.get();
		if (!d.contains(d.spawnX, d.spawnZ)) { h.fail("スポーンが島データの外: " + d.spawnX + "," + d.spawnZ); return; }
		if (d.spawnZ <= 0) { h.fail("スポーンが南側でない: z=" + d.spawnZ); return; }
		if (!"minecraft:sand".equals(d.blockAt(d.spawnX, d.spawnY - 1, d.spawnZ))) { h.fail("スポーンの足元が砂でない: " + d.blockAt(d.spawnX, d.spawnY - 1, d.spawnZ)); return; }
		String at = d.blockAt(d.spawnX, d.spawnY, d.spawnZ); // 列の一番上より上は null（空気のまま）
		if (at != null && !"minecraft:air".equals(at)) { h.fail("スポーンの位置が埋まっている: " + at); return; }
		if (d.spawnY < 64) { h.fail("スポーンが海面より下: y=" + d.spawnY); return; }
		h.succeed();
	}

	@GameTest
	public void animalsAndCounts(GameTestHelper h) {
		IslandData d = IslandData.get();
		Map<String, Integer> n = new HashMap<>();
		for (IslandData.Animal a : d.animals) {
			Identifier id = Identifier.tryParse(a.id());
			if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) { h.fail("知らない動物: " + a.id()); return; }
			if (!d.contains(a.x(), a.z())) { h.fail("動物が島の外: " + a); return; }
			String below = d.blockAt(a.x(), a.y() - 1, a.z());
			if (!"minecraft:grass_block".equals(below)) { h.fail("動物の足元が草ブロックでない: " + a + " " + below); return; }
			n.merge(a.id(), 1, Integer::sum);
		}
		if (n.getOrDefault("minecraft:pig", 0) != 3 || n.getOrDefault("minecraft:chicken", 0) != 4 || n.getOrDefault("minecraft:sheep", 0) != 2) {
			h.fail("動物の数が違う: " + n);
			return;
		}
		if (d.countOf("minecraft:clay") < 30) { h.fail("粘土が少ない: " + d.countOf("minecraft:clay")); return; }
		h.succeed();
	}

	@GameTest
	public void chunkOrderCoversAll(GameTestHelper h) {
		IslandData d = IslandData.get();
		List<int[]> order = d.chunkOrder();
		Set<Long> seen = new HashSet<>();
		for (int[] c : order) {
			if (!seen.add(((long) c[0] << 32) ^ (c[1] & 0xFFFFFFFFL))) { h.fail("同じチャンクが2回"); return; }
		}
		// 全列がどれかのチャンクに入る
		for (int x = d.originX; x < d.originX + d.sizeX; x += 7) {
			for (int z = d.originZ; z < d.originZ + d.sizeZ; z += 7) {
				long key = ((long) Math.floorDiv(x, 16) << 32) ^ (Math.floorDiv(z, 16) & 0xFFFFFFFFL);
				if (!seen.contains(key)) { h.fail("列 " + x + "," + z + " がどのチャンクにも入らない"); return; }
			}
		}
		int[] first = order.get(0);
		if (Math.abs(first[0]) > 1 || Math.abs(first[1]) > 1) { h.fail("原点のチャンクから建てていない"); return; }
		if (IslandData.percent(0, 100) != 0 || IslandData.percent(50, 100) != 50 || IslandData.percent(5, 0) != 100) { h.fail("percent がおかしい"); return; }
		if (!IslandInit.isNearPlatform(0.5, 119, 0.5) || IslandInit.isNearPlatform(0.5, 66, 0.5) || IslandInit.isNearPlatform(30, 119, 0)) { h.fail("isNearPlatform がおかしい"); return; }
		IslandData.StateSpec s = IslandData.parseState("minecraft:oak_leaves[distance=2,persistent=true]");
		if (!s.id().equals("minecraft:oak_leaves") || !"2".equals(s.props().get("distance"))) { h.fail("parseState がおかしい"); return; }
		h.succeed();
	}

	@GameTest
	public void presetRegistered(GameTestHelper h) {
		Registry<NoiseGeneratorSettings> ns = h.getLevel().registryAccess().lookupOrThrow(Registries.NOISE_SETTINGS);
		if (!ns.containsKey(IslandInit.SETTINGS)) { h.fail("noise_settings ultimate_survival:island が無い"); return; }
		NoiseGeneratorSettings s = ns.getValue(IslandInit.SETTINGS);
		if (s == null || s.seaLevel() != 63 || s.aquifersEnabled() || s.oreVeinsEnabled()) { h.fail("noise_settings の中身が違う"); return; }
		Registry<WorldPreset> wp = h.getLevel().registryAccess().lookupOrThrow(Registries.WORLD_PRESET);
		if (!wp.containsKey(ResourceKey.create(Registries.WORLD_PRESET, Identifier.fromNamespaceAndPath("ultimate_survival", "island")))) {
			h.fail("world_preset ultimate_survival:island が無い");
			return;
		}
		h.succeed();
	}
}
