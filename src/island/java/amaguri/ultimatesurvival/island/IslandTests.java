package amaguri.ultimatesurvival.island;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** 担当: island のゲームテスト。 */
public class IslandTests {
	@GameTest
	public void loads(GameTestHelper h) {
		h.succeed();
	}
}
