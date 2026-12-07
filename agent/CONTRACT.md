# 契約（全担当共通）

MOD ID: `ultimate_survival`　パッケージ: `amaguri.ultimatesurvival`　MC 26.2 / Fabric（splitEnvironmentSourceSets）

## フォルダと担当（自分の担当フォルダ以外は触らない）
| 担当 | フォルダ（java） | パッケージ |
|---|---|---|
| 司令塔(core) | src/main/java, src/client/java | `amaguri.ultimatesurvival`, `.net`, `.client` |
| fire | src/fire/java ＋ src/main/resources/data/ultimate_survival/recipe/ | `.fire` |
| craft | src/craft/java ＋ src/main/resources/data/minecraft/tags/item/axes.json ＋ mixin `amaguri.ultimatesurvival.craft.mixin` | `.craft` |
| body | src/body/java（サーバー）, src/bodyclient/java（クライアント） | `.body`, `.bodyclient` |
| challenge | src/challenge/java ＋ mixin `amaguri.ultimatesurvival.challenge.mixin` | `.challenge` |
| hud | src/hud/java | `.hud` |
| gamesa | src/gamesa/java（KNAP, TWIST, LASH, SPLIT, CARVE, SHARPEN, BATON） | `.gamesa` |
| gamesb | src/gamesb/java（STRIKE, BLOW, DRILL, KNEAD, LAYER, FIRELAY） | `.gamesb` |
| art | src/main/resources/assets/ultimate_survival/**（textures, models, items, blockstates, lang） | — |
| voice | src/voice/java（サーバー・SVC プラグイン）＋ src/gamesb/java/.../gamesb/BlowScreen.java（声モードの追加だけ） | `.voice` |
| island | src/island/java ＋ src/main/resources/data/ultimate_survival/{island,worldgen}/** ＋ data/minecraft/tags/worldgen/world_preset/** ＋ agent/island/** | `.island` |

- 各担当の入口クラスは司令塔が用意済み（中身を書く）：`fire.FireInit.init()`, `craft.CraftInit.init()`, `body.BodyInit.init()`, `challenge.ChallengeInit.init()`, `hud.HudInit.init()`, `gamesa.GamesAInit.init()`, `gamesb.GamesBInit.init()`, `bodyclient.BodyClientInit.init()`, `voice.VoiceInit.init()`, `island.IslandInit.init()`。シグネチャは変えない
- ゲームテスト（サーバー）：`fire.FireTests`, `craft.CraftTests`, `body.BodyTests`, `challenge.ChallengeTests`, `voice.VoiceTests`, `island.IslandTests`（fabric.mod.json に登録済み。`net.fabricmc.fabric.api.gametest.v1.GameTest` 注釈のメソッド `public void xxx(GameTestHelper h)`）
- Mixin を使う担当は自分の mixin パッケージを使う。設定ファイルは司令塔が用意：`ultimate_survival.craft.mixins.json`, `ultimate_survival.challenge.mixins.json`, `ultimate_survival.bodyclient.mixins.json`（client）, `ultimate_survival.hud.mixins.json`（client）。mixins 配列に自分で足す（そのファイルだけは自分の担当）

## 中核 API（src/main/java、変更禁止。足りなければ返答の「不確かな点」に書く）
- `UsConfig`：数値の正本（SPEC.md と同じ値）
- `UsItems`：全アイテム（下表）。`UsBlocks`：`FIRE_PIT`, `LEAF_BED`
- `KnifeData`：`getSharp(stack)`, `setSharp(stack,int)`, `isDull(stack)`, `wear(ServerPlayer, InteractionHand, int sharpLoss, int durLoss)`, `knifeDifficultyBonus(stack)`
- `Minigames.start(ServerPlayer, MinigameType, float difficulty, int extra, String label, Minigames.Result cb)`：ミニゲームを開き、結果で `cb.accept(player, success, score)` をサーバースレッドで呼ぶ。材料は「開始時に確認、成功/失敗の結果で消費」。結果が来た時点でもう一度材料を確認すること
- `MinigameType`：KNAP, TWIST, LASH, SPLIT, CARVE, STRIKE, BLOW, DRILL, KNEAD, LAYER, SHARPEN, BATON, FIRELAY（`jaName`, `minMillis`）
- `BodyState`（プレイヤーごと、永続）：`Body.get(ServerPlayer)` で可変インスタンス。フィールド thirst / temp / stomachTicks / flags 等。ロジックは body 担当だけが書き換える（challenge はリセットのみ `reset()`）
- `Stats.add(ServerPlayer, String key, int n)` / `Stats.get` / `Stats.reset`。キーは `Stats.WATER_DRUNK, STOMACH, HEATSTROKE, HYPOTHERMIA, FIRES_LIT, MINIGAMES_WON`。該当する担当が加算する（火=fire、水と腹痛と体温=body、ミニゲーム成功は Minigames が自動加算）
- `Telop.send(ServerPlayer, String main, String sub, int color, int ticks)` / `Telop.sendAll(MinecraftServer, ...)`：大テロップ
- `Minigames.currentType(ServerPlayer)`：今のミニゲームの種類（無ければ null）
- `Island.spawnProvider`（island が差し替え）/ `Island.spawn(server)`
- 通信（`net` パッケージ、登録済み）：`VoiceBreathPayload`(S2C, voice→BLOW 画面。`ClientState.breath` / `breathReceivedAt`)、`OpenMinigamePayload`(S2C), `MinigameResultPayload`(C2S), `BodySyncPayload`(S2C), `ChallengeSyncPayload`(S2C), `TelopPayload`(S2C), `ResultPayload`(S2C), `DrinkPayload`(C2S)
  - 送信は `ServerPlayNetworking.send(player, payload)`。受信側の登録は司令塔が済ませている（DrinkPayload の受信処理だけ body が `BodyInit` で登録）
- クライアント（src/client/java）：
  - `ClientState`：受信した BodySync / ChallengeSync / Telop / Result を保持（hud が読む）
  - `MinigameScreen`（抽象 Screen）：ミニゲーム画面の土台。`finish(boolean success, float score)` で結果送信して閉じる。`elapsedMillis()`, `difficulty`, `extra`, `label`, `type`
  - `MinigameClient.register(MinigameType, Function<OpenMinigamePayload, MinigameScreen>)`

## アイテム（UsItems の定数名 / ID / 日本語名）
| 定数 | ID | 名前 | 備考 |
|---|---|---|---|
| STEEL_KNIFE | steel_knife | 鋼のナイフ | 耐久300、剣扱い（攻撃3） |
| PEBBLE | pebble | 石ころ | |
| PLANT_FIBER | plant_fiber | 植物繊維 | |
| CORDAGE | cordage | 植物の紐 | |
| STONE_AXE_HEAD | stone_axe_head | 石の斧頭 | |
| STONE_AXE | stone_axe | 石斧 | 斧（STONE）、#minecraft:axes に追加（craft） |
| FIREWOOD | firewood | 薪 | |
| KINDLING | kindling | 焚き付け | 細く割った薪 |
| FEATHER_STICK | feather_stick | フェザースティック | |
| BOW_DRILL | bow_drill | 弓きり式の道具 | 耐久12 |
| WOODEN_SPEAR | wooden_spear | 木の槍 | 剣扱い（WOOD） |
| RAW_CLAY_POT | raw_clay_pot | 生の土器 | |
| CLAY_POT | clay_pot | 土器 | 水を汲める（body の `ClayPotItem`） |
| WATER_POT_RAW | water_pot_raw | 土器の水（生水） | 飲める（body の `WaterPotItem`）、1個ずつ |
| WATER_POT_FILTERED | water_pot_filtered | 土器の水（ろ過） | 同上 |
| WATER_POT_BOILED | water_pot_boiled | 土器の水（煮沸） | 同上 |
| WATER_FILTER | water_filter | ろ過器 | 耐久10 |
| LEAF_BED | leaf_bed | 寝床 | ブロックアイテム |
| （ブロック）FIRE_PIT | fire_pit | 組んだ焚き火 | アイテム無し。状態 `stage` = laid / tinder / ember、`style` = teepee / cabin |

バニラで使う物：火打ち石 flint、棒 stick、粘土玉 clay_ball、砂利 gravel、砂 sand、木炭 charcoal、松明 torch、焚き火 campfire、生肉各種。

## 操作表（入力の取り合いを防ぐ。ここに無い操作は作らない）
「右クリック」＝ブロックに向けて（UseBlockCallback）か空中（UseItemCallback）。条件の上から順に判定される想定で、担当どうし重ならないよう分けてある。
| 担当 | 手（メイン／オフ） | スニーク | 対象 | 結果 |
|---|---|---|---|---|
| craft | 素手 | する | 石系ブロック・砂利の上面 | 石ころを拾う |
| craft | 石ころ(2以上) | しない | 石系ブロック | KNAP→石の斧頭 |
| craft | 植物繊維(3以上) | しない | どこでも | TWIST→紐 |
| challenge | 植物繊維(8以上)＋棒4本所持 | する | ブロック上面 | LASH→寝床を置く |
| craft | 石の斧頭（棒1・紐1所持） | どちらでも | どこでも | LASH→石斧 |
| craft | 紐（棒2・薪1所持） | どちらでも | どこでも | LASH→弓きり式 |
| craft | ナイフ／薪 | しない | どこでも（焚き火以外） | CARVE→フェザースティック |
| craft | ナイフ／棒(2以上) | しない | どこでも（焚き火以外） | CARVE→木の槍 |
| craft | ナイフ（オフ空） | する | 石系ブロック | SHARPEN |
| fire | ナイフ（オフ空・棒所持） | する | 原木ブロック | BATON→薪×2（ブロックは消える） |
| fire | ナイフ／薪（棒所持） | する | どこでも（焚き火以外） | BATON→焚き付け×3 |
| craft | 粘土玉(4以上) | しない | どこでも | KNEAD→生の土器 |
| craft | 土器（砂利・砂・木炭・繊維2所持） | する | どこでも | LAYER→ろ過器 |
| fire | 斧（#axes） | する | 原木ブロック | SPLIT→薪×4 |
| fire | 薪（薪3・焚き付け2所持） | する | ブロック上面（焚き火・原木以外） | FIRELAY→組んだ焚き火(laid)を置く |
| fire | フェザースティック | どちらでも | fire_pit(laid) | tinder に |
| fire | ナイフ／火打ち石 | どちらでも | fire_pit(tinder) | STRIKE→ember |
| fire | 弓きり式 | どちらでも | fire_pit(tinder) | DRILL→ember |
| fire | 素手 | どちらでも | fire_pit(ember) | BLOW→焚き火（点火）に置換 |
| fire | 薪 | どちらでも | 点火中の焚き火 | 燃料追加 |
| fire | 棒（植物繊維所持） | どちらでも | 点火中の焚き火 | 松明 |
| body | 素手 | する | 水（視線の先、クライアントが DrinkPayload） | 生水をすする |
| body | 土器 | しない | 水 | 生水の土器 |
| body | 土器の水（各種） | — | 長押し（飲む） | 渇き回復 |
| body | ろ過器／生水の土器 | どちらでも | どこでも | ろ過 |
| challenge | 素手 | しない | 寝床（夜） | 寝る |

石系ブロック＝ stone, cobblestone, andesite, diorite, granite, deepslate, cobbled_deepslate, tuff, sandstone, mossy_cobblestone（判定は `UsConfig.isStoneLike(BlockState)`）。
