package amaguri.ultimatesurvival.hud;

import amaguri.ultimatesurvival.client.ClientState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** 担当: hud。入口（シグネチャは変えない）。 */
public final class HudInit {
	private HudInit() {}

	public static void init() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS,
			Identifier.fromNamespaceAndPath("ultimate_survival", "hud_effects"), new EffectsHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.HELD_ITEM_TOOLTIP,
			Identifier.fromNamespaceAndPath("ultimate_survival", "hud_main"), new GaugeHud());
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE,
			Identifier.fromNamespaceAndPath("ultimate_survival", "hud_telop"), new TelopHud());

		// 記録画面：result が届いたら、ほかの画面が開いていない時に開く
		ClientTickEvents.END_CLIENT_TICK.register(HudInit::tick);
	}

	private static void tick(Minecraft mc) {
		var r = ClientState.result;
		if (r == null || mc.player == null) return;
		var cur = mc.gui.screen();
		if (cur == null) {
			mc.gui.setScreen(new ResultScreen(r));
		} else if (cur instanceof ResultScreen rs && rs.data() != r) {
			mc.gui.setScreen(new ResultScreen(r));
		}
	}
}
