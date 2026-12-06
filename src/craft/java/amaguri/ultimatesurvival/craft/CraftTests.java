package amaguri.ultimatesurvival.craft;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: craft のゲームテスト（CI の runGametest で走る）。 */
public class CraftTests {
	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}
}
