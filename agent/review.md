# 検品レポート（src/ 全体）

判定: **FAIL**（遊べなくなる不具合・担当間のずれが残っている）

## 指摘（重要度順）

### 1. [高・fire/gamesb] BLOW 中も火種の20秒タイマーが進み、クライアントは「成功！」なのにサーバーでは火種が消えている
- fire/.../FireInteractions.java:321-348（startBlow）, FirePitBlock.java:83-106（setEmber / tick）, gamesb/BlowScreen.java（FULL_SECONDS=15, timeLimit 24〜34秒）
- 火種の期限は STRIKE/DRILL の結果がサーバーに届いた時点から20秒。そのあと持ち物を素手に替えて（STRIKE はナイフ、DRILL は弓きりを持っている）右クリック → BLOW は帯の中に保っても最短15秒＋結果表示0.6秒。余裕は2〜3秒しかなく、帯を外すとほぼ確実に間に合わない。BLOW の制限時間（d=0.3で約31秒）は火種より長いので、画面では成功、サーバーでは「火種はもう消えてしまった」になり、フェザースティックだけが消える
- 直し方: fire 側で BLOW を始めた時点で火種を固定する（期限を消す、または「吹いている」印を FireData に置き、tick() で laid に戻さない）。結果で成功なら焚き火に、失敗（タイムアウトを含む）なら laid に戻す。最低でも、期限を BLOW の制限時間より長く延ばす

### 2. [高・gamesa/core] LASH（と KNAP）は minMillis より速く正しくクリアでき、サーバーで不正扱い→失敗→材料が消える
- gamesa/.../LashScreen.java:56, KnapScreen.java:99, util/GameBase.java:140（win）, main/.../MinigameType.java:5,7（KNAP/LASH = 2500ms）
- LASH は矢印8個を押すだけで待ち時間がない。慣れた人なら8キーで1.5秒前後、表示0.6秒を足しても2.5秒を切る → Minigames.onResult が失敗に変え、石斧なら紐が消える。KNAP（18クリック）も速い人だと境目
- 直し方: GameBase.win で `endAt = max(now+600, openedAt + type.minMillis + 300)` のように、minMillis を超えるまで「成功！」を見せ続けてから finish する（gamesb の GameBase.end にも同じ保険を入れると安全）

### 3. [中・challenge] 8日目の朝にオフラインの挑戦者がいると、チャレンジが永久に終わらない
- challenge/.../ChallengeInit.java:258-270（clearSurvivors / finishIfAllDone）, 302-313（onRespawnOrJoin）
- clearSurvivors はオンラインの人しかクリアにしない。オフラインの人は STATUS_RUNNING のまま残り、allDone が false のまま running=true が続く。lastDay は更新済みなので二度と判定されず、あとで入ってきても JOIN 側でクリア処理がない
- 直し方: JOIN 時に `status==RUNNING && isCleared(now,start,DAYS)` ならクリア処理（Telop＋ResultPayload）をする。あるいは clearSurvivors でオフラインの RUNNING もクリアにして、JOIN 時に結果を送る

### 4. [中・body] 「渇き20未満で走れない」が効かない
- body/.../BodyInit.java:190 `p.setSprinting(false)`
- ダッシュはクライアントが決める。サーバーで毎tick false にしても、ダッシュキーを押していればクライアントがまた走り始めてちらつくだけで、実際には走れてしまう
- 直し方: bodyclient の mixin（ultimate_survival.bodyclient.mixins.json は空のまま）で LocalPlayer のダッシュ可否（hasEnoughFoodToSprint / canStartSprinting 系。apidump で名前を確かめる）に `ClientState.body.thirst() >= THIRST_NO_SPRINT_BELOW` を加える。サーバー側の setSprinting は保険として残してよい

### 5. [中・craft/body] 浅い水辺で、スニーク＋素手の右クリック1回で「水をすする」と「石ころ拾い」が同時に起きる
- craft/.../Actions.java:72, bodyclient/.../BodyClientInit.java
- バニラの視線判定は水を素通りするので、水底の石・砂利の上面に UseItemOn が飛ぶ → craft が石ころを拾う。同時に bodyclient は流体込みの判定で DrinkPayload を送る
- 直し方: craft の石ころ拾いで `level.getFluidState(hit.getBlockPos().above()).isEmpty()` を条件に足す（水の中の上面は拾わない）

### 6. [中・craft] craft はクライアントで常に PASS を返すため、同じ右クリックが UseItem としてもう一度サーバーに届く
- craft/.../Actions.java:51
- サーバーでミニゲームを始めて SUCCESS を返しても、クライアントは PASS なのでバニラ処理を続け、UseItem パケットも送る。isPlaying ガードで二重開始は防げているが、そのあとバニラのアイテム使用は通ってしまう。例: スニーク＋土器（ろ過器材料あり）で水底を狙う → LAYER が始まったあと ClayPotItem.use が土器に水を汲む → 結果時に土器が足りず「材料が足りない」。扉やトラップドアを狙うと、クライアント側だけで開閉の予測がずれる
- 直し方: fire / challenge と同じく、条件判定はクライアントでもして、当てはまれば SUCCESS を返す（実処理はサーバーだけで）

### 7. [低・challenge] 脱落の大テロップが2回出る
- ChallengeInit.java:295-296（死亡時）と 308-310（リスポーン時）
- 記録画面は HudInit が死亡画面中は開かないので結局1回で済むが、Telop「脱落…」は2回キューに入る（死亡画面の裏で1回、リスポーン後にもう1回）
- 直し方: 死亡時は記録だけ保存し、Telop と ResultPayload はリスポーン時の1回にまとめる（immediateRespawn の場合も含めて1回になる）

### 8. [低・fire] 火打ち石が欠ける判定はミニゲーム1回につき1回
- FireInteractions.java:282
- SPEC は「1回ごとに10%で欠けてなくなる」。打つたび（最大8回）なのかミニゲーム1回ごとなのか、文面だけでは決まらない。今はミニゲーム1回ごと。打つたびのつもりなら、score に打った回数を入れて返すなどの取り決めが要る（司令塔で決める）

### 9. [低・hud] 体温計がバニラの表示と少し重なることがある
- hud/.../GaugeHud.java:128-162
- 針の下端（h-47）が防具の列（h-49〜）に2px入る。体力が20を超えて（衝撃吸収など）ハートが2段になると防具の列が上がって、体温計と重なる。手に持ったアイテム名（h-59付近、中央）とも横に重なる
- 直し方: 体力の段数（`ceil((maxHealth+absorption)/20)`）に応じて y を上げる

## 合格基準ごとの判定

### fire
- [OK] 操作表の fire 行がすべて実装され、条件が表どおり（焚き火・原木・上面・スニークの分け方も表どおり）
- [OK] 開始時と結果時の両方で材料を確認し、消費は結果で（FIRELAY / BATON / STRIKE / DRILL / BLOW）
- [OK] 燃料の SavedData（FireData・CODEC・setDirty）、雨＋空が見えると FUEL_RAIN_MULT 倍で減る
- [OK] API は抜き取りで apidump と一致（SavedDataType, isFaceSturdy, placeItemBackInInventory, hasInfiniteMaterials ほか）
- [NG] SPEC の流れ：火種→吹く が時間的にほぼ成立しない（指摘1）

### craft
- [OK] クラフト結果が空（CraftingMenu.slotChangedCraftingGrid の RETURN、クラフターの getPotentialResults も封じている。参考 MOD と同じ形）
- [OK] 操作表の craft 行がすべてあり、条件が表どおり（焚き火向けは PASS）
- [OK] 開始時と結果時の両方で材料を確認、消費は結果で
- [OK] API / mixin のターゲットは apidump と一致（CraftingMenu・CrafterBlock・Player.getDestroySpeed）
- [NG] 担当間：水辺の重なり（指摘5）、クライアントで PASS を返すこと（指摘6）

### body
- [OK] 数値は UsConfig どおり。平原 100/480 → 8分、砂漠 ×8/3 → 3分、寒さ・雨・濡れ・革・水中・焚き火の式も SPEC どおり
- [OK] 段階 flags と効果が ±40/±70/±100 で切り替わる（hud の flags の読み方とも一致）
- [OK] 生水60%／ろ過30%／煮沸0%、生肉の確率どおり
- [OK] API は apidump と一致（getOverworldClockTime, isRainingAt, hurtServer, sendSystemMessage(Component,boolean) ほか）
- [NG] 成果物「20未満でダッシュ不可」が実際には効かない（指摘4）

### challenge
- [OK] start → DAY 表示 → 毎朝テロップ → 8日目の朝にクリア、の流れがコードで追える
- [OK] 死亡で脱落・スペクテイター・記録送信（Telop が二重：指摘7）
- [OK] 寝床で寝られる（ServerPlayer.startSleepInBed・LivingEntity.checkBedExists はどちらもターゲット自身に宣言あり。眠ったあとの「全員寝たら朝」はバニラの処理に乗る）
- [OK] API は apidump と一致（clockManager, defaultClock, setWeatherParameters, BedRule, BedSleepingProblem は record の定数）
- [NG] オフラインの挑戦者がいると終わらない（指摘3）

### hud
- [OK] 全要素が ClientState の値で動く。空腹・体力・ホットバーとはほぼ重ならない（細かい点は指摘9）
- [OK] テロップは1つずつ順番に出る
- [OK] ヒントは操作表と一致
- [OK] API は apidump と一致（HudElementRegistry, VanillaHudElements, Screen.extractBackground ほか）

### gamesa
- [OK] 7種すべて登録、SPEC どおりのロジック（KNAP の見本・CARVE の extra 0/1・BATON の extra=必要ヒット数）
- [OK] 時間は nanoTime の差で進む（FPS によらない）
- [OK] ESC で失敗、finish は1回だけ
- [OK] API は apidump と一致（KeyEvent, MouseButtonEvent）
- [NG] minMillis とのずれで、正しく遊んでも失敗にされる（指摘2）

### gamesb
- [OK] 6種すべて登録、SPEC どおり（STRIKE は extra=着火率%、FIRELAY は score 0=ティピー/1=井桁で、fire の isTeepee と一致、LAYER は砂利→砂→木炭→繊維）
- [OK] 時間は System 時刻の差で進む
- [OK] ESC で失敗、finish は1回だけ（isEscape はある）
- [OK] API は apidump と一致
- [注] BLOW の長さ（最短15秒、制限時間31秒）が火種20秒と合わない（指摘1。主に fire 側で直す）

## 問題なしを確認した点（抜粋）
- 操作の受付順は Fire → Craft → Body → Challenge。同じ条件の行を2つの担当が取る箇所は見つからなかった（上の水辺の件を除く）。焚き火・組んだ焚き火への右クリックは fire だけが処理し、ほかは PASS
- 記録画面は HudInit が「画面が何も開いていないとき」だけ開き、新しい ResultPayload が来たら差し替えるので、二重には開かない
- 渡している extra の意味（STRIKE=着火率%、BATON=ヒット数、CARVE 0/1、LASH は extra を使わない）と score の意味（FIRELAY）は、サーバーとクライアントで一致している
- 古い予約 tick で火種を戻してしまう件は、FireData の期限で正しく防いでいる
