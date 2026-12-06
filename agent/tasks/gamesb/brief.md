# 指示書 gamesb: ミニゲーム画面 B（火打ち・吹く・弓きり・こねる・重ねる・薪組み）
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「ミニゲーム」の STRIKE, BLOW, DRILL, KNEAD, LAYER, FIRELAY の画面を作り、GamesBInit で MinigameClient.register する。
担当範囲: src/gamesb/java/amaguri/ultimatesurvival/gamesb/**
入力: agent/SPEC.md, client.MinigameScreen（土台：drawFrame, finish, difficulty, extra, label, elapsedMillis）
成果物: 各ゲーム1クラス（MinigameScreen を継承）。共通の部品（帯付きゲージ、針、縁取り文字など）は gamesb 内の util に。
- 操作は画面内で完結（キーは keyPressed/keyReleased、マウスは mouseClicked/mouseDragged 等。26.2 の引数型を apidump の Screen/AbstractContainerEventHandler/GuiEventListener で確認）。上部に何を作るか、下に操作説明を必ず出す
- difficulty で帯の幅・針の速さ・制限時間を変える（0=やさしい、1=むずかしい）。基本0.3で、慣れた人が数回に1回失敗する程度
- 手触り：成功・ミスごとに効果音（クライアントで SoundEvents を鳴らす。例 打ち欠き=石を叩く音、薪割り=木の音）と、短い揺れ・光る演出
- STRIKE：extra=着火率%。良いタイミングの火花ごとに extra% で着火→成功。火花が火口に飛ぶ・煙が出る演出。8回で着火しなければ失敗
- BLOW：火の強さの帯と、息ゲージ（吹き続けると減る・離すと回復）。火種の育ち 0→100%
- DRILL：A/D交互の速さを帯に保つと熱が溜まる。速すぎで紐が外れる（失敗回数）。煙→赤い粉が出る演出
- KNEAD：マウスで円を描く速さを一定に保つと土器の壁が上がっていく絵
- LAYER：4つの材料（砂利・砂・木炭・植物繊維）をクリック順で上から積む。説明は「水は上から下へ流れる。大きいゴミから順に取り、最後は布代わりの繊維で受ける」程度のヒント。間違えた時点で失敗
- FIRELAY：最初に「ティピー型（つきやすい・早く燃え尽きる）」「井桁型（長持ち・つきにくい）」を選ぶ。見下ろしの盤面に焚き付け2本→薪3本をドラッグで置く（ティピー＝中心に向けて立てかける位置、井桁＝交互に直角の位置。置き場所の目安は薄く表示）。ずれたら崩れる演出で置き直し、崩れ3回で失敗。score は ティピー=0 / 井桁=1
- 成功・失敗は finish(success, score)。終わり方：成功なら「成功！」を0.6秒見せてから finish。失敗も「失敗…」を見せてから
- 見た目：木と石の手作業らしい色（土色の板・焦げ茶の線）。fill と text だけで描いてよい。読みやすさ優先、角丸カードを並べない
合格基準:
- [ ] 6種すべて登録され、SPEC の内容どおり遊べるロジック
- [ ] 時間はフレームでなく elapsedMillis/System 時刻基準で動く（FPSで難易度が変わらない）
- [ ] ESC で失敗、finish は1回だけ
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
