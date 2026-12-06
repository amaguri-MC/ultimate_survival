package amaguri.ultimatesurvival;

import amaguri.ultimatesurvival.net.TelopPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** 大テロップ（バラエティ番組風）。color は 0xRRGGBB。 */
public final class Telop {
	public static final int YELLOW = 0xFFD800, RED = 0xFF3B30, BLUE = 0x2FA8FF, GREEN = 0x3DDC5A, WHITE = 0xFFFFFF, ORANGE = 0xFF8A00;

	private Telop() {}

	public static void send(ServerPlayer p, String main, String sub, int color, int ticks) {
		ServerPlayNetworking.send(p, new TelopPayload(main, sub == null ? "" : sub, color, ticks));
	}

	public static void sendAll(MinecraftServer server, String main, String sub, int color, int ticks) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, main, sub, color, ticks);
	}
}
