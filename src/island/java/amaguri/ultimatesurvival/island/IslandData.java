package amaguri.ultimatesurvival.island;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * island.dat（agent/island/gen.py が作る）を読む。MC に依存しない純粋なデータ。
 * 形式は gen.py の先頭コメントを参照（gzip・ビッグエンディアン・パレット＋列ごとのランレングス）。
 */
public final class IslandData {
	public static final String RESOURCE = "/data/ultimate_survival/island/island.dat";
	private static final int MAGIC = ('U' << 24) | ('S' << 16) | ('I' << 8) | '1';

	public record Animal(String id, int x, int y, int z) {}

	/** "minecraft:oak_leaves[distance=1,persistent=true]" を分けたもの。 */
	public record StateSpec(String id, Map<String, String> props) {}

	public final int originX, originZ, sizeX, sizeZ, baseY;
	public final List<String> palette;
	public final int spawnX, spawnY, spawnZ;
	public final List<Animal> animals;
	/** 列 c のランは runBlock/runLen の [colStart[c], colStart[c+1]) */
	private final int[] colStart;
	private final byte[] runBlock;
	private final byte[] runLen;

	private IslandData(int originX, int originZ, int sizeX, int sizeZ, int baseY, List<String> palette,
			int spawnX, int spawnY, int spawnZ, List<Animal> animals, int[] colStart, byte[] runBlock, byte[] runLen) {
		this.originX = originX;
		this.originZ = originZ;
		this.sizeX = sizeX;
		this.sizeZ = sizeZ;
		this.baseY = baseY;
		this.palette = Collections.unmodifiableList(palette);
		this.spawnX = spawnX;
		this.spawnY = spawnY;
		this.spawnZ = spawnZ;
		this.animals = Collections.unmodifiableList(animals);
		this.colStart = colStart;
		this.runBlock = runBlock;
		this.runLen = runLen;
	}

	private static IslandData cached;

	/** jar 内の island.dat を読む（1回だけ）。 */
	public static synchronized IslandData get() {
		if (cached == null) {
			try (InputStream in = IslandData.class.getResourceAsStream(RESOURCE)) {
				if (in == null) throw new IOException("島データが見つからない: " + RESOURCE);
				cached = parse(in);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return cached;
	}

	public static IslandData parse(InputStream raw) throws IOException {
		DataInputStream in = new DataInputStream(new GZIPInputStream(raw));
		if (in.readInt() != MAGIC) throw new IOException("island.dat の形式が違う");
		int ox = in.readInt(), oz = in.readInt(), sx = in.readInt(), sz = in.readInt(), by = in.readInt();
		if (sx <= 0 || sz <= 0 || sx > 1024 || sz > 1024) throw new IOException("島の大きさがおかしい: " + sx + "x" + sz);
		int pc = in.readShort();
		List<String> palette = new ArrayList<>(pc);
		for (int i = 0; i < pc; i++) palette.add(in.readUTF());
		int spx = in.readInt(), spy = in.readInt(), spz = in.readInt();
		int ac = in.readShort();
		List<Animal> animals = new ArrayList<>(ac);
		for (int i = 0; i < ac; i++) animals.add(new Animal(in.readUTF(), in.readInt(), in.readInt(), in.readInt()));
		int cols = sx * sz;
		int[] start = new int[cols + 1];
		byte[] rb = new byte[cols * 4];
		byte[] rl = new byte[cols * 4];
		int n = 0;
		for (int c = 0; c < cols; c++) {
			start[c] = n;
			int runs = in.readUnsignedByte();
			for (int r = 0; r < runs; r++) {
				if (n == rb.length) {
					rb = java.util.Arrays.copyOf(rb, rb.length * 2);
					rl = java.util.Arrays.copyOf(rl, rl.length * 2);
				}
				int p = in.readUnsignedByte();
				if (p >= pc) throw new IOException("パレット番号がはみ出している: " + p);
				rb[n] = (byte) p;
				rl[n] = (byte) in.readUnsignedByte();
				n++;
			}
		}
		start[cols] = n;
		return new IslandData(ox, oz, sx, sz, by, palette, spx, spy, spz, animals, start, rb, rl);
	}

	// ------------------------------------------------------------ 列の読み出し

	public boolean contains(int x, int z) {
		return x >= originX && x < originX + sizeX && z >= originZ && z < originZ + sizeZ;
	}

	/** ワールド座標 → 列番号（範囲外は -1）。 */
	public int column(int x, int z) {
		if (!contains(x, z)) return -1;
		return (z - originZ) * sizeX + (x - originX);
	}

	public int runCount(int col) {
		return colStart[col + 1] - colStart[col];
	}

	public int runBlock(int col, int r) {
		return runBlock[colStart[col] + r] & 0xFF;
	}

	public int runLength(int col, int r) {
		return runLen[colStart[col] + r] & 0xFF;
	}

	/** その位置のパレット番号。島データが触らない位置は -1。 */
	public int paletteAt(int x, int y, int z) {
		int col = column(x, z);
		if (col < 0 || y < baseY) return -1;
		int yy = baseY;
		for (int r = 0, n = runCount(col); r < n; r++) {
			int len = runLength(col, r);
			if (y < yy + len) return runBlock(col, r);
			yy += len;
		}
		return -1;
	}

	/** その位置のブロック文字列（触らない位置は null）。 */
	public String blockAt(int x, int y, int z) {
		int p = paletteAt(x, y, z);
		return p < 0 ? null : palette.get(p);
	}

	/** 全列のブロック数（water=true なら水だけ、false なら水以外だけ）。 */
	public long countBlocks(boolean water) {
		int w = palette.indexOf("minecraft:water");
		long sum = 0;
		for (int c = 0; c < sizeX * sizeZ; c++) {
			for (int r = 0, n = runCount(c); r < n; r++) {
				if ((runBlock(c, r) == w) == water) sum += runLength(c, r);
			}
		}
		return sum;
	}

	public long countOf(String block) {
		int p = palette.indexOf(block);
		if (p < 0) return 0;
		long sum = 0;
		for (int c = 0; c < sizeX * sizeZ; c++) {
			for (int r = 0, n = runCount(c); r < n; r++) {
				if (runBlock(c, r) == p) sum += runLength(c, r);
			}
		}
		return sum;
	}

	// ------------------------------------------------------------ 純粋な計算（ゲームテスト用）

	/** "minecraft:oak_leaves[distance=1,persistent=true]" → id と属性。 */
	public static StateSpec parseState(String s) {
		int b = s.indexOf('[');
		if (b < 0) return new StateSpec(s, Map.of());
		if (!s.endsWith("]")) throw new IllegalArgumentException("ブロック状態の書き方が違う: " + s);
		Map<String, String> props = new LinkedHashMap<>();
		String body = s.substring(b + 1, s.length() - 1);
		if (!body.isEmpty()) {
			for (String kv : body.split(",")) {
				int eq = kv.indexOf('=');
				if (eq <= 0) throw new IllegalArgumentException("属性の書き方が違う: " + s);
				props.put(kv.substring(0, eq), kv.substring(eq + 1));
			}
		}
		return new StateSpec(s.substring(0, b), props);
	}

	/** 進み具合 0..100（total=0 なら 100）。 */
	public static int percent(long done, long total) {
		if (total <= 0) return 100;
		return (int) Math.max(0, Math.min(100, done * 100 / total));
	}

	/** 島データを覆うチャンク（ワールドのチャンク座標 {cx, cz}）を原点に近い順に。 */
	public static List<int[]> chunkOrder(int originX, int originZ, int sizeX, int sizeZ) {
		int cx0 = Math.floorDiv(originX, 16), cx1 = Math.floorDiv(originX + sizeX - 1, 16);
		int cz0 = Math.floorDiv(originZ, 16), cz1 = Math.floorDiv(originZ + sizeZ - 1, 16);
		List<int[]> out = new ArrayList<>();
		for (int cz = cz0; cz <= cz1; cz++) {
			for (int cx = cx0; cx <= cx1; cx++) out.add(new int[] {cx, cz});
		}
		out.sort((a, b) -> {
			long da = (long) (a[0] * 16 + 8) * (a[0] * 16 + 8) + (long) (a[1] * 16 + 8) * (a[1] * 16 + 8);
			long db = (long) (b[0] * 16 + 8) * (b[0] * 16 + 8) + (long) (b[1] * 16 + 8) * (b[1] * 16 + 8);
			if (da != db) return Long.compare(da, db);
			return a[1] != b[1] ? Integer.compare(a[1], b[1]) : Integer.compare(a[0], b[0]);
		});
		return out;
	}

	public List<int[]> chunkOrder() {
		return chunkOrder(originX, originZ, sizeX, sizeZ);
	}
}
