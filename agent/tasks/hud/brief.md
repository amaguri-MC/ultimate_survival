# 指示書 hud: 画面表示（ゲージ・テロップ・ヒント・記録画面・状態の画面効果）
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「画面（HUD）」を作る。サーバーの値は client.ClientState から読む。
担当範囲: src/hud/java/amaguri/ultimatesurvival/hud/**（HudInit, 新規自由。mixin は hud.mixin）、src/client/resources/ultimate_survival.hud.mixins.json
入力: agent/SPEC.md, agent/CONTRACT.md, ClientState, 参考 /home/claude/ref/shiritori/src/client/java/amaguri/shiritori/client/hud/*（26.2 の HUD 描画の実例。HudElementRegistry 等）
成果物:
- 渇き：空腹ゲージのすぐ上に水滴10個（半分あり）。アイコンは fill でドット絵を描く（縁は黒一色にせず、隣の色を暗くした色）。20未満で点滅
- 体温計：ホットバーの左上に横長のバー（左=青い寒さ、中央=ふつう、右=赤い暑さ）と針。±40/±70/±100 の目盛り
- 状態チップ：flags から「暑い」「熱疲労」「熱中症」「寒い」「低体温」「重度の低体温」「腹痛 m:ss」「濡れ」「焚き火であたたかい」を小さな不透明の帯で並べる
- 左上：「DAY n / 7」（極太の縁取り文字）と時計（dayFraction から 時:分）。脱落/クリアの表示
- テロップ：ClientState.TELOPS を1つずつ取り出し、画面中央に大きく（縁取り8方向＋ポップして入る・ゆっくり消える）。sub は下に小さく
- 手に持ったアイテムのヒント：操作表から、メイン手のアイテムでできることを1〜2行、ホットバーの上に小さく（例 植物繊維「右クリック：撚って紐に（3本）」「スニーク右クリック：寝床を作る（8本＋棒4）」）。素手でも「スニーク右クリック：石ころ拾い／水をすする」
- 記録画面：ClientState.result が来たら全画面の結果（クリア/脱落、到達日、各記録）。閉じるボタン（または ESC）で result=null
- 画面効果：熱疲労以上で画面の端が赤くゆらぐ、低体温以上で霜の白い縁、腹痛で緑がかった縁（いずれも fill のグラデーションや半透明の枠で、視界を邪魔しすぎない）
- 見た目：バラエティ番組風（太い縁取り・不透明な帯・ポップな色）だが計器は読みやすさ優先。角丸カードを並べない
合格基準:
- [ ] 全要素が ClientState の値で動き、バニラHUD（空腹・体力・ホットバー）と重ならない位置
- [ ] テロップが重ならず順番に出る
- [ ] ヒントが操作表と一致
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
