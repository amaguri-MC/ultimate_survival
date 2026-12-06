package amaguri.ultimatesurvival.fire;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: fire のゲームテスト（CI の runGametest で走る）。 */
public class FireTests {
	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}
}
