# 指示書 fire: 火起こし・薪・焚き火
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「火起こし」と、操作表の担当=fire の行を全部動かす。
担当範囲: src/fire/java/amaguri/ultimatesurvival/fire/**（FireInit, FirePitBlock の振る舞い追加, FireTests ほか新規クラス自由）、src/main/resources/data/ultimate_survival/recipe/**（焚き火調理レシピ）
入力: agent/SPEC.md, agent/CONTRACT.md, 中核 API（Minigames, KnifeData, UsItems, UsBlocks, UsConfig, Stats, Telop）
成果物:
- 操作の受付（UseBlockCallback 等）：SPLIT（斧で原木→薪×4、ブロックは消える、斧の耐久-1）、BATON（原木→薪×2／オフハンドの薪→焚き付け×3。extra=必要ヒット数 UsConfig.BATON_HITS_*）、FIRELAY（薪組み→fire_pit(laid, style=score<0.5?teepee:cabin) を上面に置く）、tinder、STRIKE（extra=着火率%：晴れ30/雨10、ティピー+10。difficulty=基本+なまくら+雨）、DRILL、BLOW、焚き火への薪追加、松明
- 各ミニゲームの label（作る物の日本語名）と、成功/失敗時の材料消費・効果音・アクションバーの一言（「パカッ！薪が割れた」等）
- fire_pit：ember は UsConfig.EMBER_TICKS で laid に戻る（scheduleTick 等。段階が変わった後の古い予約で誤って戻さない工夫）。形（低い当たり判定）、壊したら置いた材料の一部を返す程度でよい
- BLOW 成功でバニラ campfire（lit=true）に置換＋燃料の管理（レベルごとの SavedData に位置→残り tick。style で初期燃料。雨で空が見えたら FUEL_RAIN_MULT 倍で減る。0で lit=false）。Stats.FIRES_LIT +1、Telop で「火がついた！」程度
- 焚き火調理レシピ JSON（campfire_cooking）：raw_clay_pot→clay_pot、water_pot_raw→water_pot_boiled、water_pot_filtered→water_pot_boiled（時間は UsConfig）。形式はバニラ実物（apidump/files/data/minecraft/recipe/*campfire*）を見て合わせる
- FireTests：燃料計算や段階遷移の純粋関数を確かめるテスト数本
制約: 操作表どおりの条件分岐（スニーク・手・対象）で他担当と重ならない。クライアント側コードは書かない（演出は効果音・パーティクル・アクションバー）。
合格基準:
- [ ] 操作表の fire 行がすべて実装され、条件が表どおり
- [ ] ミニゲームの開始時と結果時の両方で材料を確認し、消費は結果で行う
- [ ] 燃料の SavedData が保存・読込され、雨・空で減り方が変わる
- [ ] 使った MC/Fabric API が apidump に存在する（引数も一致）
返答: 「完了 / 成果物 / 不確かな点」を3行以内
