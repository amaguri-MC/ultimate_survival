# 指示書 art: テクスチャ・モデル・言語ファイル・プレビュー
先に agent/tasks/COMMON.md を読む。
目的: 全アイテムと2ブロックの見た目と名前を作り、ユーザーに見せるプレビュー画像を出す。
担当範囲: src/main/resources/assets/ultimate_survival/**（textures, models, items, blockstates, lang）と agent/art/**（生成スクリプト・プレビュー）。icon.png はそのまま
入力: agent/CONTRACT.md のアイテム表（ID と日本語名）, 26.2 の実例 /home/claude/ref/shiritori/src/main/resources/assets/shiritori/（items/*.json, models/item/*.json の形）, バニラ実物 /home/claude/ref/apidump/files/assets/minecraft/（items, models, blockstates, textures があれば参照）
成果物:
- agent/art/gen.py（Python＋PIL。決定的に全テクスチャ・JSON を生成）
- アイテム 18個の 16×16 テクスチャ（バニラに馴染むドット絵。縁取りは黒一色にせず、隣の色を暗くした色相の縁）。鋼のナイフ（木の柄＋鋼の刃）、石ころ、植物繊維、植物の紐（撚った束）、石の斧頭、石斧（紐で縛った跡）、薪（割れ面の見える四つ割り）、焚き付け（細い割り木の束）、フェザースティック（くるくるの削りくず）、弓きり式の道具、木の槍、生の土器（灰色がかった粘土色）、土器（焼けた赤茶）、水の入った土器3種（生水=濁った緑茶色の水面、ろ過=少し澄んだ、煮沸=澄んだ青＋湯気）、ろ過器（土器の中に層が見える）、寝床
- items/<id>.json と models/item/<id>.json（handheld が合う物はナイフ・石斧・木の槍・弓きり）
- fire_pit：blockstates（stage×style の6通り）と block モデル。teepee=薪3本を中心に立てかけた円錐、cabin=井桁に2段組んだ形、どちらも中に焚き付け。tinder=中心に白っぽい削りくずが乗る、ember=中心が橙に光る（テクスチャを明るく）。要素の座標は -16〜32 の範囲、UV は 0〜16（26.2 は texture_size を読まない）。テクスチャは独自（薪の側面・木口・削りくず・火種）
- leaf_bed：blockstates＋高さ3/16の板モデル（上面は葉と草を敷いた見た目）＋ item はブロックモデル参照
- lang/ja_jp.json と lang/en_us.json：同じ日本語名（item.ultimate_survival.<id>, block.ultimate_survival.fire_pit / leaf_bed）
- プレビュー：agent/art/preview.png（全アイテムを8倍で名前付き一覧）＋ agent/art/fire_pit_preview.png（6通りのモデルを要素から描いた斜め上の簡易レンダー。UV どおりにテクスチャを貼る）
- 検査：gen.py の最後に「全モデルの座標範囲・UV範囲・参照テクスチャの存在・lang に全IDがある」を assert
合格基準:
- [ ] 18アイテム＋2ブロックの JSON とテクスチャが揃い、検査が通る
- [ ] 縁が黒一色でない。題材が一目で分かる（特に薪・焚き付け・フェザースティックの違い）
- [ ] 焚き火の簡易レンダーで、ティピーと井桁の形の違いがはっきり分かる
返答: 「完了 / 成果物 / 不確かな点」を3行以内
