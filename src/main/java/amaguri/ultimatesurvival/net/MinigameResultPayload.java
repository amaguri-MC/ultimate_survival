package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: ミニゲームの結果。score は 0〜1（ゲームごとの意味は SPEC.md）。 */
public record MinigameResultPayload(int session, boolean success, float score) implements CustomPacketPayload {
	public static final Type<MinigameResultPayload> TYPE = new Type<>(UltimateSurvival.id("minigame_result"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MinigameResultPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, MinigameResultPayload::session,
		ByteBufCodecs.BOOL, MinigameResultPayload::success,
		ByteBufCodecs.FLOAT, MinigameResultPayload::score,
		MinigameResultPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
