# 指示書 body: 渇き・体温・腹痛・飲み水
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「喉の渇き」「腹痛」「体温」と、操作表の担当=body の行を動かす。
担当範囲: src/body/java/amaguri/ultimatesurvival/body/**（BodyInit, ClayPotItem, WaterPotItem の中身, BodyTests, 新規クラス自由）、src/bodyclient/java/amaguri/ultimatesurvival/bodyclient/**（BodyClientInit：素手で水をすする入力だけ）、client の ultimate_survival.bodyclient.mixins.json
入力: agent/SPEC.md, agent/CONTRACT.md, 中核 API（BodyState, Body, Stats, UsConfig, UsItems, net.BodySyncPayload, net.DrinkPayload）
成果物:
- 毎tickの更新（サバイバル/アドベンチャーのプレイヤーのみ）：渇きの減少と倍率、0でダメージ、20未満でダッシュ不可。1秒ごとに体温の変化量を SPEC どおり計算（空が見えるか・昼夜・雨・バイオーム気温・濡れ・革防具・水中・近くの点火中の焚き火 CampfireBlock.LIT）、段階の flags とステータス効果（短い効果を更新し続ける、パーティクルは隠す）、温度ダメージ。腹痛の進行（吐き気・嘔吐・空腹の減り×3 は exhaustion を足す等）
- 段階に入った瞬間だけアクションバーで一言（「暑い…日陰に入ろう」「熱中症だ！」「体が冷えてきた」「お腹が痛い…」）。熱中症・低体温・腹痛に新しくなった回数を Stats に加算。飲んだら Stats.WATER_DRUNK
- 10tickごとに BodySyncPayload を本人へ送る。死亡・リスポーンで BodyState.reset()（Body は copyOnDeath しない設定。リスポーン時の値を確かめる）
- 水：DrinkPayload 受信で視線の先（届く距離）が水なら +HAND_SIP と腹痛判定（短いクールダウン・飲む音）。ClayPotItem：水に向けて使うと生水の土器（1個ずつ）。WaterPotItem：飲む動作（DEFAULT_DRINK の consumable を props に）→ 飲み終わりで回復・腹痛判定・空の土器を返す。ろ過器（メイン）＋生水の土器（オフ）で右クリック → ろ過した水の土器、ろ過器耐久-1
- 生肉の食中毒（食べ終わったときに確率。対象アイテムは SPEC）
- bodyclient：スニーク＋素手でメイン手が空、視線の先が水のときに使用キーで DrinkPayload（連打防止）
- BodyTests：体温変化量・渇き倍率の純粋関数テスト数本
合格基準:
- [ ] SPEC の数値どおり（UsConfig を使用）。平原の昼の日なたで約8分、砂漠で約3分で+100 になる式になっている
- [ ] 段階 flags と効果が ±40/±70/±100 で切り替わる
- [ ] 生水60%/ろ過30%/煮沸0%、生肉の確率どおり
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
