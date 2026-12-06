package amaguri.ultimatesurvival.challenge;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: challenge のゲームテスト（CI の runGametest で走る）。 */
public class ChallengeTests {
	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}
}
