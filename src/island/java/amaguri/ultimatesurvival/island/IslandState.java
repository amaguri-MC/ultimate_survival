package amaguri.ultimatesurvival.island;

import amaguri.ultimatesurvival.UltimateSurvival;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** ワールドに1つ。島を建て終えたか・スポーン地点（二重に建てない・動物を二重に出さないための記録）。 */
public class IslandState extends SavedData {
	public static final Codec<IslandState> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.BOOL.optionalFieldOf("built", false).forGetter(s -> s.built),
		Codec.INT.optionalFieldOf("spawn_x", 0).forGetter(s -> s.spawnX),
		Codec.INT.optionalFieldOf("spawn_y", 0).forGetter(s -> s.spawnY),
		Codec.INT.optionalFieldOf("spawn_z", 0).forGetter(s -> s.spawnZ)
	).apply(i, IslandState::new));

	public static final SavedDataType<IslandState> TYPE = new SavedDataType<>(
		UltimateSurvival.id("island"), IslandState::new, CODEC, DataFixTypes.LEVEL);

	private boolean built;
	private int spawnX, spawnY, spawnZ;

	public IslandState() {}

	private IslandState(boolean built, int x, int y, int z) {
		this.built = built;
		this.spawnX = x;
		this.spawnY = y;
		this.spawnZ = z;
	}

	public static IslandState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	public boolean built() {
		return built;
	}

	public BlockPos spawn() {
		return new BlockPos(spawnX, spawnY, spawnZ);
	}

	public void markBuilt(BlockPos spawn) {
		this.built = true;
		this.spawnX = spawn.getX();
		this.spawnY = spawn.getY();
		this.spawnZ = spawn.getZ();
		setDirty();
	}
}
