# 指示書 voice: 声で吹く（Simple Voice Chat 連携）
先に agent/tasks/COMMON.md を読む。
目的: SPEC.md「声で吹く」を作る。SVC が無い環境でも MOD が普通に動くこと（最重要）。
担当範囲: src/voice/java/amaguri/ultimatesurvival/voice/**（VoiceInit, UsVoicePlugin, VoiceTests, 新規自由）、src/gamesb/java/amaguri/ultimatesurvival/gamesb/BlowScreen.java（声モードの追加だけ。キー操作版はそのまま残す）
入力: agent/SPEC.md, agent/CONTRACT.md, net.VoiceBreathPayload, client.ClientState.breath/breathReceivedAt, Minigames.currentType
SVC API（compileOnly de.maxhenkel.voicechat:voicechat-api:2.6.0、ローカルに jar は無い。下の確定情報だけを使い、それ以外の API は使わない）:
- `de.maxhenkel.voicechat.api.VoicechatPlugin`：`String getPluginId()`, `default void initialize(VoicechatApi api)`, `default void registerEvents(EventRegistration registration)`（Fabric のエントリポイント名 "voicechat"、fabric.mod.json に登録済み）
- `de.maxhenkel.voicechat.api.events.EventRegistration`：`<T extends Event> void registerEvent(Class<T> eventClass, Consumer<T> onEvent)`
- `de.maxhenkel.voicechat.api.events.MicrophonePacketEvent`：`getPacket()`→`de.maxhenkel.voicechat.api.packets.MicrophonePacket`（`byte[] getOpusEncodedData()`）、`getSenderConnection()`→`de.maxhenkel.voicechat.api.VoicechatConnection`（null のことあり）、`getVoicechat()`→`VoicechatServerApi`
- `VoicechatConnection`：`de.maxhenkel.voicechat.api.ServerPlayer getPlayer()`（その `Object getPlayer()` が MC の ServerPlayer）、`boolean isDisabled()`, `boolean isConnected()`
- `VoicechatServerApi`（`VoicechatApi` を継承）：`OpusDecoder createDecoder()`, `VoicechatConnection getConnectionOf(UUID)`
- `de.maxhenkel.voicechat.api.opus.OpusDecoder`：`short[] decode(byte[] data)`, `void close()`, `void resetState()`, `boolean isClosed()`
- イベントは音声スレッドで来る。MC の処理（送信など）は `server.execute(...)` でサーバースレッドへ
成果物:
- 解析（MC 非依存の純粋クラス `BreathAnalyzer`）：960サンプルごとに RMS(dBFS)・ゼロ交差率・周期性（80〜400Hz の自己相関の最大値）→ level(0〜1) と breath(bool)。しきい値は定数でまとめる。VoiceTests で「白色雑音=breath true」「200Hz の正弦波（声のかわり）=false」「無音=level 0」を確かめる
- SVC 専用クラス（UsVoicePlugin とそこから使うクラスだけが SVC の型を触る）：プレイヤーごとの decoder（BLOW 中だけ作る、終わったら close）。BLOW 中のプレイヤーのマイク音を解析し、約100msごとに平均して VoiceBreathPayload(available=true, level, breath) を送る
- BLOW 開始を検知したら（VoiceInit 側の毎tick 見張りで Minigames.currentType==BLOW になった瞬間）、SVC があってその人が接続済み・無効でなければ available=true を1回送る。無ければ何も送らない。SVC の有無は FabricLoader.isModLoaded("voicechat") で判定し、SVC クラスへの参照は別クラスに隔離（無い環境で ClassNotFound を起こさない）
- `/usvoice`：直近のその人の RMS・ゼロ交差率・周期性・判定をチャットに表示（調整用）
- BlowScreen の声モード：開いてから届いた VoiceBreathPayload が available=true なら声モード。SPEC の数値どおり（ちょうどいい息を合計6秒＝difficulty で5〜8秒、3秒連続で以後1.5倍、強すぎ0.5秒で失敗+1・3回で失敗、止まると毎秒-8%、30秒）。マイクの強さメーター（帯つき）と「マイクに向かって『ふーー』と吹こう（プッシュトゥトークならキーを押しながら）」。最後の受信から0.5秒以上空いたら息なしとみなす。スペースは声モードでは使わない
合格基準:
- [ ] SVC が無くてもクラス読み込みエラーにならない構成（SVC 型の参照箇所が隔離されている）
- [ ] 解析が純粋関数で、VoiceTests の3条件が書かれている
- [ ] BlowScreen のキー版が壊れていない、声モードは SPEC の数値どおり
- [ ] 使った MC/Fabric API が apidump に存在する
返答: 「完了 / 成果物 / 不確かな点」を3行以内
