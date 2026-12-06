package amaguri.ultimatesurvival.craft;

/** 担当: craft。入口（シグネチャは変えない）。クラフト封印は mixin、ここでは採取・操作・ナイフ表示を登録する。 */
public final class CraftInit {
	private CraftInit() {}

	public static void init() {
		Gather.init();
		Actions.init();
		KnifeLore.init();
	}
}
