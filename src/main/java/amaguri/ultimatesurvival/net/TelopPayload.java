package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: 大テロップ。color は 0xRRGGBB、ticks は表示時間。 */
public record TelopPayload(String main, String sub, int color, int ticks) implements CustomPacketPayload {
	public static final Type<TelopPayload> TYPE = new Type<>(UltimateSurvival.id("telop"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TelopPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, TelopPayload::main,
		ByteBufCodecs.STRING_UTF8, TelopPayload::sub,
		ByteBufCodecs.INT, TelopPayload::color,
		ByteBufCodecs.VAR_INT, TelopPayload::ticks,
		TelopPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
