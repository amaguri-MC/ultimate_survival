package amaguri.ultimatesurvival;

import amaguri.ultimatesurvival.body.BodyInit;
import amaguri.ultimatesurvival.challenge.ChallengeInit;
import amaguri.ultimatesurvival.craft.CraftInit;
import amaguri.ultimatesurvival.fire.FireInit;
import amaguri.ultimatesurvival.island.IslandInit;
import amaguri.ultimatesurvival.voice.VoiceInit;
import amaguri.ultimatesurvival.net.Net;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 入口。登録の順番：アイテム/ブロック → 体の状態 → 通信 → ミニゲーム → 各担当。 */
public class UltimateSurvival implements ModInitializer {
	public static final String MOD_ID = "ultimate_survival";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		UsBlocks.init();
		UsItems.init();
		Body.init();
		Stats.init();
		Net.register();
		Minigames.init();

		ResourceKey<CreativeModeTab> tools = ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities"));
		CreativeModeTabEvents.modifyOutputEvent(tools).register(output -> UsItems.ALL.forEach(output::accept));

		FireInit.init();
		CraftInit.init();
		BodyInit.init();
		ChallengeInit.init();
		VoiceInit.init();
		IslandInit.init();
		LOGGER.info("Ultimate Survival loaded");
	}
}
