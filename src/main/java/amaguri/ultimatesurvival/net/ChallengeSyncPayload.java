package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: チャレンジの状態（challenge が20tickごとに送る）。
 * status: 0=参加していない/開始前, 1=挑戦中, 2=脱落, 3=クリア。dayFraction は今日の進み 0〜1（朝6時=0）。
 */
public record ChallengeSyncPayload(boolean running, int day, int maxDay, int status, float dayFraction) implements CustomPacketPayload {
	public static final Type<ChallengeSyncPayload> TYPE = new Type<>(UltimateSurvival.id("challenge_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChallengeSyncPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, ChallengeSyncPayload::running,
		ByteBufCodecs.VAR_INT, ChallengeSyncPayload::day,
		ByteBufCodecs.VAR_INT, ChallengeSyncPayload::maxDay,
		ByteBufCodecs.VAR_INT, ChallengeSyncPayload::status,
		ByteBufCodecs.FLOAT, ChallengeSyncPayload::dayFraction,
		ChallengeSyncPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
