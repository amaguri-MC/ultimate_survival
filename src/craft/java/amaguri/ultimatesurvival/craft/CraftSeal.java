package amaguri.ultimatesurvival.craft;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** クラフト封印のお知らせ（初回だけ）。mixin から呼ばれる。 */
public final class CraftSeal {
	private static final Set<UUID> NOTIFIED = new HashSet<>();

	private CraftSeal() {}

	public static void onBlocked(ServerPlayer player) {
		if (NOTIFIED.add(player.getUUID())) {
			player.sendOverlayMessage(Component.literal("この世界ではクラフトできない。素材を手に持って右クリックで作ろう"));
		}
	}
}
