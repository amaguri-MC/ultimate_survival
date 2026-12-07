package amaguri.ultimatesurvival.voice;

import amaguri.ultimatesurvival.MinigameType;
import amaguri.ultimatesurvival.Minigames;
import amaguri.ultimatesurvival.net.VoiceBreathPayload;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 担当: voice。声で吹く（Simple Voice Chat 連携・任意）。入口（シグネチャは変えない）。
 * このクラスは SVC が無くても読まれる。SVC の型は VoiceBridge / UsVoicePlugin だけが触り、
 * ここからは isModLoaded が true のときにだけ VoiceBridge の static メソッドを呼ぶ。
 */
public final class VoiceInit {
	private VoiceInit() {}

	private static final String SVC_ID = "voicechat";
	private static final int SWEEP_INTERVAL_TICKS = 20;
	/** /usvoice が「直近」とみなす古さ。 */
	private static final long FRESH_MILLIS = 2000L;

	private static boolean svc;
	private static long tick;

	public static void init() {
		svc = FabricLoader.getInstance().isModLoaded(SVC_ID);
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> dispatcher.register(buildCommand()));
		if (!svc) return;
		ServerTickEvents.END_SERVER_TICK.register(VoiceInit::onTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID id = handler.getPlayer().getUUID();
			VoiceState.BLOWING.remove(id);
			VoiceState.DEBUG_UNTIL.remove(id);
			VoiceState.LAST.remove(id);
		});
	}

	// ===== BLOW の見張り =====

	private static void onTick(MinecraftServer server) {
		VoiceState.server = server;
		tick++;
		Set<UUID> now = new HashSet<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (Minigames.currentType(p) != MinigameType.BLOW) continue;
			UUID id = p.getUUID();
			now.add(id);
			if (VoiceState.BLOWING.add(id)) onBlowStart(p);
		}
		VoiceState.BLOWING.retainAll(now);
		if (tick % SWEEP_INTERVAL_TICKS == 0) VoiceBridge.sweep();
	}

	/** BLOW が始まった瞬間。SVC でその人が使えるときだけ available=true を1回送る（無ければ何も送らない）。 */
	private static void onBlowStart(ServerPlayer p) {
		if (VoiceBridge.isAvailable(p)) ServerPlayNetworking.send(p, new VoiceBreathPayload(true, 0f, false));
	}

	// ===== /usvoice =====

	private static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
		return Commands.literal("usvoice").executes(ctx -> {
			ServerPlayer p = ctx.getSource().getPlayerOrException();
			if (!svc) {
				ctx.getSource().sendFailure(Component.literal("Simple Voice Chat が入っていません"));
				return 0;
			}
			UUID id = p.getUUID();
			long nowMs = System.currentTimeMillis();
			VoiceState.DEBUG_UNTIL.put(id, nowMs + VoiceState.DEBUG_MILLIS);
			VoiceState.Seen seen = VoiceState.LAST.get(id);
			if (seen == null || nowMs - seen.atMillis() > FRESH_MILLIS) {
				ctx.getSource().sendSuccess(() -> Component.literal(
					"マイクの音がまだ届いていません。これから30秒間解析します。マイクに向かって吹く・話すなどしてから、もう一度 /usvoice を打ってください"), false);
				return 1;
			}
			BreathAnalyzer.Frame f = seen.frame();
			ctx.getSource().sendSuccess(() -> Component.literal(String.format(
				"音量 %.1f dBFS（強さ %.2f） / ゼロ交差率 %.3f（息は %.2f 以上） / 周期性 %.3f（息は %.2f 以下） → %s",
				f.rmsDb(), f.level(), f.zcr(), BreathAnalyzer.ZCR_MIN, f.periodicity(), BreathAnalyzer.PERIODICITY_MAX,
				f.breath() ? "息" : "息ではない")), false);
			return 1;
		});
	}
}
