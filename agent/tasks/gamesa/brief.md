# 指示書 gamesa: ミニゲーム画面 A（打ち欠き・撚る・縛る・薪割り・削る・研ぐ・バトニング）
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「ミニゲーム」の KNAP, TWIST, LASH, SPLIT, CARVE, SHARPEN, BATON の画面を作り、GamesAInit で MinigameClient.register する。
担当範囲: src/gamesa/java/amaguri/ultimatesurvival/gamesa/**
入力: agent/SPEC.md, client.MinigameScreen（土台：drawFrame, finish, difficulty, extra, label, elapsedMillis）
成果物: 各ゲーム1クラス（MinigameScreen を継承）。共通の部品（帯付きゲージ、針、縁取り文字など）は gamesa 内の util に。
- 操作は画面内で完結（キーは keyPressed/keyReleased、マウスは mouseClicked/mouseDragged 等。26.2 の引数型を apidump の Screen/AbstractContainerEventHandler/GuiEventListener で確認）。上部に何を作るか、下に操作説明を必ず出す
- difficulty で帯の幅・針の速さ・制限時間を変える（0=やさしい、1=むずかしい）。基本0.3で、慣れた人が数回に1回失敗する程度
- 手触り：成功・ミスごとに効果音（クライアントで SoundEvents を鳴らす。例 打ち欠き=石を叩く音、薪割り=木の音）と、短い揺れ・光る演出
- KNAP は extra=0 の斧頭の形（5×5 のどこを残すかの見本を横に表示）。BATON は extra=必要ヒット数。CARVE は extra=0 フェザースティック（削りくずが増えていく絵）/1 槍（先が尖っていく絵）
- 成功・失敗は finish(success, score)。終わり方：成功なら「成功！」を0.6秒見せてから finish。失敗も「失敗…」を見せてから
- 見た目：木と石の手作業らしい色（土色の板・焦げ茶の線）。fill と text だけで描いてよい。読みやすさ優先、角丸カードを並べない
合格基準:
- [ ] 7種すべて登録され、SPEC の内容どおり遊べるロジック
- [ ] 時間はフレームでなく elapsedMillis/System 時刻基準で動く（FPSで難易度が変わらない）
- [ ] ESC で失敗、finish は1回だけ
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
