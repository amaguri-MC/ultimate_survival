# 指示書 challenge: 1週間チャレンジ・寝床・デバッグコマンド
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「1週間チャレンジ」と寝床を動かす。
担当範囲: src/challenge/java/amaguri/ultimatesurvival/challenge/**（ChallengeInit, LeafBedBlock の振る舞い, ChallengeTests, 新規自由。mixin は challenge.mixin）、src/main/resources/ultimate_survival.challenge.mixins.json
入力: agent/SPEC.md, agent/CONTRACT.md, 中核 API（Body/BodyState.reset, Stats, Telop, UsItems, UsConfig, Minigames, net.ChallengeSyncPayload, net.ResultPayload）, SavedData の実例 /home/claude/ref/shiritori/src/main/java/amaguri/shiritori/ShiritoriState.java
成果物:
- サーバーの SavedData：running、開始時の dayTime、プレイヤーごとの状態（挑戦中/脱落/クリア）と到達日
- コマンド `/us`（OP）：start（全員の体・記録・インベントリをリセット、鋼のナイフ配布、時刻 START_TIME_OF_DAY、晴れ、サバイバル、大テロップ「1週間サバイバル開始！」）、stop、status、debug（thirst <値>, temp <値>, stomach <秒>, day <n> で時刻を進める, game <種類> でミニゲームを試す（結果をチャットに出すだけ）, kit で全アイテムを1個ずつ）
- 日付：day = (dayTime - start) / 24000 + 1。日が変わった朝に Telop「DAY n 突入！」（最終日は「最終日！」）。開始から CHALLENGE_DAYS 日経過で生存者はクリア（Telop「1週間 生き延びた！！」＋ ResultPayload）。挑戦中の死亡は脱落（Telop「脱落…」＋スペクテイター＋ResultPayload）。全員終わったら running=false
- 20tickごとに ChallengeSyncPayload を全員へ（dayFraction は朝6時=0）
- ResultPayload の labels/values：到達日、飲んだ回数、腹痛、熱中症、低体温、起こした火、ミニゲーム成功（Stats のキー）
- 寝床：操作表の行（植物繊維8以上を持ちスニークで上面＋棒4所持 → LASH → 成功で材料消費して寝床を置く）。寝床を夜に右クリックで寝る（バニラの「全員寝たら朝」に乗る。BedBlock 以外でも寝続けられるよう Mixin が要るかを apidump で調べて対処）。形は高さ3/16程度の板
- ChallengeTests：日付計算・クリア判定の純粋関数テスト数本
合格基準:
- [ ] start→DAY表示→毎朝テロップ→8日目の朝にクリア、の流れがコードで追える
- [ ] 死亡で脱落・スペクテイター・記録送信
- [ ] 寝床で寝られ、夜が明ける仕組みに乗っている
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
