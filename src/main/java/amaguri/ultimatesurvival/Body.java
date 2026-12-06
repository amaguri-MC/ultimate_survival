package amaguri.ultimatesurvival;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/** BodyState をプレイヤーに付ける（永続。死亡時は引き継がない＝初期値に戻る）。 */
public final class Body {
	public static final AttachmentType<BodyState> TYPE = AttachmentRegistry.<BodyState>builder()
		.persistent(BodyState.CODEC)
		.initializer(BodyState::new)
		.buildAndRegister(UltimateSurvival.id("body"));

	private Body() {}

	public static BodyState get(Player player) {
		return player.getAttachedOrCreate(TYPE);
	}

	public static void init() {}
}
