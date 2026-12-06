# 全員共通ルール

## 最初に読む
- /home/claude/ultimate_survival/agent/SPEC.md（仕様・数値）と agent/CONTRACT.md（担当範囲・API・ID・操作表）
- 中核コード（読むだけ・変更禁止）：src/main/java/amaguri/ultimatesurvival/**, src/client/java/amaguri/ultimatesurvival/client/**
- 数値は `UsConfig` の定数を使う（直書きしない）。足りない数値は自分のクラスに private 定数で置き、返答の「不確かな点」に書く

## 環境（重要）
- ここでは Minecraft 26.2 をビルドできない（ネット不可）。ビルドは後で司令塔が CI で回す。**一発で通るよう API を必ず裏取りする**
- 26.2 の全 API（javap の出力）：/home/claude/ref/apidump/minecraft（サーバー側 net.minecraft）, /home/claude/ref/apidump/minecraft-client（クライアント込み）, /home/claude/ref/apidump/fabric（Fabric API）。使うクラス・メソッドは1つずつ grep で存在と引数を確かめてから書く
- バニラのデータ・アセット実物：/home/claude/ref/apidump/files/data, /home/claude/ref/apidump/files/assets
- 26.2 で動いている MOD の実例：/home/claude/ref/shiritori/src（アイテム登録・通信・Mixin・HUD・SavedData・コマンド）
- 26.2 の注意：`Identifier`（ResourceLocation ではない）。画面は `Minecraft.getInstance().gui.setScreen(..)` / `gui.screen()`。Screen の描画は `extractRenderState(GuiGraphicsExtractor, int, int, float)`。文字色は ARGB（0xFF を付ける）。CompoundTag は `getIntOr(key, def)`。`EntityTypes.ZOMBIE`（EntityType.ZOMBIE ではない）。Mixin の @Shadow はターゲット自身が宣言するメンバーだけ
- 間隔の判定に `player.tickCount` を使わない（死亡・次元移動で0に戻る）。サーバーの tick カウンタか gameTime を使う

## 書き方
- 自分の担当フォルダ（CONTRACT.md の表）以外は触らない。中核に足りない物があれば返答に書く
- 画面・メッセージの文字は全部日本語（`Component.literal("…")` で直書きしてよい。英語設定でも日本語で出す）
- Mixin は @Inject を基本にし、自分の mixin パッケージと mixins.json だけを使う
- サーバーのロジックは、MC に依存しない計算部分を static な純粋関数に分けておく（ゲームテストで確かめやすくする）
- Write が拒否されたら Bash のヒアドキュメントで書く。それも駄目なら返答本文にファイル全文を書く
- 終わる前に自己点検：使った MC/Fabric のメソッドを grep し直す、import 漏れ、パッケージ名、static/非static、ジェネリクス

## 返答
「完了 / 成果物（ファイル一覧）/ 不確かな点」を3行以内。不確かな点は具体的に（クラス名・メソッド名）
