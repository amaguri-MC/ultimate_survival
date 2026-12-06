package amaguri.ultimatesurvival.bodyclient;

import amaguri.ultimatesurvival.net.DrinkPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** 担当: bodyclient。スニーク＋素手で水を見て使用キー → DrinkPayload（入口。シグネチャは変えない）。 */
public final class BodyClientInit {
	private static final int COOLDOWN_TICKS = 8;
	private static int cooldown = 0;

	private BodyClientInit() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BodyClientInit::tick);
	}

	private static void tick(Minecraft mc) {
		if (cooldown > 0) cooldown--;
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null || cooldown > 0) return;
		if (mc.gui.screen() != null) return;
		if (p.isSpectator() || p.isCreative()) return;
		if (!mc.options.keyUse.isDown()) return;
		if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;

		HitResult hr = p.pick(p.blockInteractionRange(), 1.0f, true);
		if (hr.getType() != HitResult.Type.BLOCK || !(hr instanceof BlockHitResult bhr)) return;
		if (!mc.level.getFluidState(bhr.getBlockPos()).is(FluidTags.WATER)) return;

		cooldown = COOLDOWN_TICKS;
		ClientPlayNetworking.send(new DrinkPayload());
	}
}
