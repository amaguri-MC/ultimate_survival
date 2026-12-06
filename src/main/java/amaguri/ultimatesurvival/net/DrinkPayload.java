package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: 素手で水をすくって飲みたい（サーバーで視線の先が水か確かめる）。 */
public record DrinkPayload() implements CustomPacketPayload {
	public static final Type<DrinkPayload> TYPE = new Type<>(UltimateSurvival.id("drink"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DrinkPayload> CODEC = StreamCodec.unit(new DrinkPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
