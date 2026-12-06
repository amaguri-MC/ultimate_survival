# 指示書 craft: クラフト封印・採取・道具づくり
先に agent/tasks/COMMON.md を読む。
目的: バニラのクラフトを封印し、採取と、操作表の担当=craft の行（ナイフ研ぎ含む）を全部動かす。
担当範囲: src/craft/java/amaguri/ultimatesurvival/craft/**（mixin は craft.mixin）、src/main/resources/ultimate_survival.craft.mixins.json、src/main/resources/data/minecraft/tags/item/axes.json（stone_axe を追加、replace=false）
入力: agent/SPEC.md, agent/CONTRACT.md, 中核 API, 参考 /home/claude/ref/shiritori/src/main/java/amaguri/shiritori/mixin/CraftingGridMixin.java（26.2 でクラフト結果を空にする実例）
成果物:
- クラフト封印：作業台・インベントリ2×2の完成品を常に空に（初回だけアクションバー「この世界ではクラフトできない。素材を手に持って右クリックで作ろう」）。クラフターも封じる
- 原木は斧（#minecraft:axes）以外で壊せない（掘り速度0にする等。素手で叩いたらアクションバー「素手では木は切れない」）
- 採取：草→植物繊維、葉→棒、砂利→火打ち石の確率（LootTableEvents.MODIFY_DROPS 等。素手・道具どちらでも可。シルクタッチ等の扱いは自由）、石ころ拾い（スニーク素手で石系/砂利の上面、クールダウン）
- ミニゲームの受付と結果：KNAP（extra=0 斧頭）、TWIST、LASH（石斧・弓きり式）、CARVE（extra=0 フェザースティック / 1 木の槍、difficulty にナイフのなまくら補正）、KNEAD、LAYER、SHARPEN。失敗時の消費は SPEC.md どおり。ナイフを使うゲームは KnifeData.wear（SPEC の値）
- ナイフのツールチップに「切れ味 n/100」「なまくら」表示（ItemTooltipCallback はクライアント専用なので不可なら、サーバーで lore を更新する等。無理なら不確かな点へ）
- CraftTests：確率・材料判定などの純粋関数テスト数本
制約: 操作表どおりの条件分岐。fire の行（斧/ナイフで原木、薪でスニーク、焚き火への操作）を横取りしない。焚き火（fire_pit / campfire）に向けた右クリックは何もしない。
合格基準:
- [ ] クラフト結果が全レシピで空（shift クリックでも取れない）
- [ ] 操作表の craft 行がすべて実装され、条件が表どおり
- [ ] 開始時と結果時の両方で材料を確認、消費は結果で
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
