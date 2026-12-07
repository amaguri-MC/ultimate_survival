package amaguri.ultimatesurvival;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;

/** 無人島のつなぎ口。island 担当が spawnProvider を差し替える（島が無い世界では null を返す）。challenge が /us start で使う。 */
public final class Island {
	public static volatile Function<MinecraftServer, BlockPos> spawnProvider = server -> null;

	private Island() {}

	/** 島のスタート地点（浜辺）。島が無い・まだ出来ていないなら null。 */
	public static BlockPos spawn(MinecraftServer server) {
		return spawnProvider.apply(server);
	}
}
