package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: 記録画面。labels と values は同じ長さ（例「飲んだ回数」「12」）。 */
public record ResultPayload(boolean cleared, int dayReached, List<String> labels, List<String> values) implements CustomPacketPayload {
	public static final Type<ResultPayload> TYPE = new Type<>(UltimateSurvival.id("result"));
	private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());
	public static final StreamCodec<RegistryFriendlyByteBuf, ResultPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.BOOL, ResultPayload::cleared,
		ByteBufCodecs.VAR_INT, ResultPayload::dayReached,
		STRINGS, ResultPayload::labels,
		STRINGS, ResultPayload::values,
		ResultPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
