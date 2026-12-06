package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: ミニゲームを開く。gameType は MinigameType の名前。 */
public record OpenMinigamePayload(int session, String gameType, float difficulty, int extra, String label) implements CustomPacketPayload {
	public static final Type<OpenMinigamePayload> TYPE = new Type<>(UltimateSurvival.id("open_minigame"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenMinigamePayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, OpenMinigamePayload::session,
		ByteBufCodecs.STRING_UTF8, OpenMinigamePayload::gameType,
		ByteBufCodecs.FLOAT, OpenMinigamePayload::difficulty,
		ByteBufCodecs.VAR_INT, OpenMinigamePayload::extra,
		ByteBufCodecs.STRING_UTF8, OpenMinigamePayload::label,
		OpenMinigamePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
