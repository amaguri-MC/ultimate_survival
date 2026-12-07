package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: 声で吹く（Simple Voice Chat）。BLOW 中だけ送る。
 * available=この人のボイスチャットが使える（接続済み・無効化していない）。
 * level=息の強さ 0〜1（直近約0.1秒）。breath=息らしい雑音（声ではない）なら true。
 */
public record VoiceBreathPayload(boolean available, float level, boolean breath) implements CustomPacketPayload {
	public static final Type<VoiceBreathPayload> TYPE = new Type<>(UltimateSurvival.id("voice_breath"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VoiceBreathPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, VoiceBreathPayload::available,
		ByteBufCodecs.FLOAT, VoiceBreathPayload::level,
		ByteBufCodecs.BOOL, VoiceBreathPayload::breath,
		VoiceBreathPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
