package amaguri.ultimatesurvival.net;

import amaguri.ultimatesurvival.UltimateSurvival;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: 体の状態（body が10tickごとに送る）。flags は BodyState.FLAG_*。 */
public record BodySyncPayload(float thirst, float temp, int stomachTicks, int flags) implements CustomPacketPayload {
	public static final Type<BodySyncPayload> TYPE = new Type<>(UltimateSurvival.id("body_sync"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BodySyncPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.FLOAT, BodySyncPayload::thirst,
		ByteBufCodecs.FLOAT, BodySyncPayload::temp,
		ByteBufCodecs.VAR_INT, BodySyncPayload::stomachTicks,
		ByteBufCodecs.VAR_INT, BodySyncPayload::flags,
		BodySyncPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
