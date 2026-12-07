# 指示書 island: 無人島ワールド
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「無人島」を作る。ワールドタイプ「無人島」で作った世界に、1週間がちょうどいい難しさの島を建てる。
担当範囲: src/island/java/amaguri/ultimatesurvival/island/**（IslandInit, IslandTests, 新規自由）、src/main/resources/data/ultimate_survival/worldgen/**, data/ultimate_survival/island/**, data/minecraft/tags/worldgen/world_preset/**（normal タグに追加、replace=false）、agent/island/**。言語キーが要るなら agent/island/lang_add.json に書いて返答で知らせる（lang 本体は art 担当のファイルなので触らない）
入力: agent/SPEC.md, バニラ実物 /home/claude/ref/apidump/files/data/minecraft/worldgen/（world_preset/normal.json, noise_settings/overworld.json, density_function 等）、Island（spawnProvider）
成果物:
- ワールドプリセット ultimate_survival:island（ワールド作成画面に出る）：overworld は noise 生成で、独自 noise_settings（海底 y≈38 の平ら・海面63・洞窟/鉱脈/帯水層なし・水で満たす）と fixed バイオーム minecraft:ocean。ネザー・エンドはバニラのまま。JSON の形は 26.2 の実物に合わせる（キー名を実物で確かめる）
- agent/island/gen.py（Python＋PIL、乱数シード固定で決定的）：島の3Dデータを作り、src/main/resources/data/ultimate_survival/island/island.dat（独自の小さい形式：パレット＋列ごとのランレングス等。MOD が読みやすく、1MB 未満）と spawn・動物の位置を出力。地形は自然に（ノイズの海岸線・なめらかな高さ・浜→草地→森→丘）。木はバニラのオーク/白樺の形（幹4〜6、葉の塊の角を欠く）で、葉は persistent=true（消えないように）。小川は丘から池を通って海へ。川岸に粘土。洞穴は丘の南面に口
- プレビュー：agent/island/preview_top.png（見下ろし、1ブロック=4px、凡例と方角）、agent/island/preview_3d.png（斜め上から。高さに陰影）、agent/island/stats.txt（木の本数・真水ブロック数・粘土・砂利・洞穴の大きさ・動物）
- MOD 側：サーバー起動後、overworld がこのプリセットの noise_settings で、まだ建てていなければ（SavedData）原点付近に島を建てる。チャンクを読み込みながら1tickに少しずつ置く（サーバーが固まらない量）。建てている間はアクションバー「島を作っています… n%」、プレイヤーは島の上空に固定（または待機）。終わったらスポーン地点を南の砂浜にして全員をそこへ、動物を出す。Island.spawnProvider を差し替えて砂浜の位置を返す
- IslandTests：island.dat が読めてパレットのブロックIDが全部存在する、spawn が島の範囲内、など
合格基準:
- [ ] プリセットの JSON が 26.2 の実物の形に合っている（キー名）
- [ ] gen.py が決定的で、プレビュー3点が出る。見た目が自然（直線的な海岸・浮いた葉・水の流れ出しが無い）
- [ ] 建設が分割され、二重に建たない（SavedData）
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
