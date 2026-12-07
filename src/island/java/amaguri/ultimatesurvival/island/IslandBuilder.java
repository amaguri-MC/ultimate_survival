package amaguri.ultimatesurvival.island;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * 島を少しずつ置く。1パス目＝水以外（下から上へ）、2パス目＝水。
 * 水を最後にするので、建てている途中で池や小川の水が隣の未完成の列へ流れ出さない。
 * 同じブロックが既にある位置は置かない（途中で止まっても最初からやり直せば同じ結果になる）。
 */
final class IslandBuilder {
	/** 近所への更新を出さない（形の更新もしない）。植物が途中で外れたり、葉が計算し直されたりしない。 */
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	/** 1tick に置く最大数（時間の上限と両方で止める） */
	private static final int MAX_PLACE_PER_TICK = 6000;

	private final ServerLevel level;
	private final IslandData data;
	private final BlockState[] states;
	private final boolean[] water;
	private final List<int[]> chunks;
	private final long total;
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

	private int pass = 0;
	private int chunkIdx = 0;
	private int local = 0;
	private boolean chunkLoaded = false;
	private long done = 0;

	IslandBuilder(ServerLevel level, IslandData data) {
		this.level = level;
		this.data = data;
		this.states = new BlockState[data.palette.size()];
		this.water = new boolean[states.length];
		for (int i = 0; i < states.length; i++) {
			states[i] = resolve(data.palette.get(i));
			water[i] = states[i].is(Blocks.WATER);
		}
		this.chunks = data.chunkOrder();
		this.total = data.countBlocks(false) + data.countBlocks(true);
	}

	int percent() {
		return IslandData.percent(done, total);
	}

	boolean finished() {
		return pass >= 2;
	}

	/** budgetNanos だけ働く。終わったら true。 */
	boolean tick(long budgetNanos) {
		long start = System.nanoTime();
		int placed = 0;
		while (pass < 2) {
			if (chunkIdx >= chunks.size()) {
				pass++;
				chunkIdx = 0;
				local = 0;
				chunkLoaded = false;
				continue;
			}
			int[] c = chunks.get(chunkIdx);
			if (!chunkLoaded) {
				level.getChunk(c[0], c[1]); // 読み込み（無ければ生成）
				chunkLoaded = true;
			}
			while (local < 256) {
				int x = c[0] * 16 + (local & 15);
				int z = c[1] * 16 + (local >> 4);
				placed += column(x, z);
				local++; // 例外で止まったら同じ列からやり直せるよう、終わってから進める
				if (placed >= MAX_PLACE_PER_TICK || (local & 15) == 0 && System.nanoTime() - start > budgetNanos) {
					return false;
				}
			}
			chunkIdx++;
			local = 0;
			chunkLoaded = false;
			if (System.nanoTime() - start > budgetNanos) return false;
		}
		return true;
	}

	/** 1列ぶん。置いた数を返す。 */
	private int column(int x, int z) {
		int col = data.column(x, z);
		if (col < 0) return 0;
		boolean wantWater = pass == 1;
		int y = data.baseY;
		int placed = 0;
		for (int r = 0, n = data.runCount(col); r < n; r++) {
			int p = data.runBlock(col, r);
			int len = data.runLength(col, r);
			if (water[p] == wantWater) {
				BlockState st = states[p];
				for (int j = 0; j < len; j++) {
					pos.set(x, y + j, z);
					if (level.getBlockState(pos) != st) {
						level.setBlock(pos, st, FLAGS);
						placed++;
					}
				}
				done += len;
			}
			y += len;
		}
		return placed;
	}

	// ------------------------------------------------------------ パレット → BlockState

	/** "minecraft:oak_leaves[distance=1,persistent=true]" を BlockState に。知らない ID・属性は例外。 */
	static BlockState resolve(String s) {
		IslandData.StateSpec spec = IslandData.parseState(s);
		Identifier id = Identifier.tryParse(spec.id());
		if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) throw new IllegalArgumentException("知らないブロック: " + s);
		Block block = BuiltInRegistries.BLOCK.getValue(id);
		BlockState st = block.defaultBlockState();
		for (Map.Entry<String, String> e : spec.props().entrySet()) {
			Property<?> prop = block.getStateDefinition().getProperty(e.getKey());
			if (prop == null) throw new IllegalArgumentException("知らない属性 " + e.getKey() + ": " + s);
			st = with(st, prop, e.getValue(), s);
		}
		return st;
	}

	private static <T extends Comparable<T>> BlockState with(BlockState st, Property<T> prop, String value, String src) {
		Optional<T> v = prop.getValue(value);
		if (v.isEmpty()) throw new IllegalArgumentException("属性の値が違う " + prop.getName() + "=" + value + ": " + src);
		return st.setValue(prop, v.get());
	}
}
