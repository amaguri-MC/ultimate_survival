package amaguri.ultimatesurvival.body;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: body のゲームテスト（CI の runGametest で走る）。 */
public class BodyTests {
	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}
}
