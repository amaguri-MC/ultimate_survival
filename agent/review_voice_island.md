# 検品: voice / island

## voice: 概ね合格
- SVC 型の参照は UsVoicePlugin / VoiceBridge のみ。VoiceInit は isModLoaded が true のときだけ VoiceBridge の static を呼ぶ。VoiceState は MC 型のみ。OK。
- 音声スレッド: MC への送信は server.execute 経由。decoder は BLOW 終了後と切断後に sweep で close（サーバー停止時は未 close だが軽微）。
- BlowScreen: 声モードの数値は SPEC どおり（帯0.15-0.85、0.5秒で失敗+1、3回失敗、3秒で1.5倍、-8%/秒、30秒、0.5秒で息なし）。キー版は分岐で残っている。

## island: FAIL（下の2点）
1. 建設中にログアウトした人（床 y=118 にいる）が、完成後に再ログインすると足場が無く y119 から落ちる。JOIN 時に島が建設済みかつ上空にいる人をスポーンへ送る処理が無い。
2. 建設が例外で失敗すると足場が消え、待機中の全員が空中に残る。checked=true のまま再試行もされない（再起動まで島が建たない）。
3. 軽微: 固定バイオーム ocean で海底遺跡・難破船が島の範囲に先に生成される可能性（建設で上書きされるが、範囲外にはみ出す）。
4. 軽微: /us start を建設中に押すと集合せず（島が未完成で null）、完成時に finish が全員を運ぶだけ。装備配布は建設中に済む。
- 二重建築防止（SavedData built）、再開（同一ブロックは置き直さない）、水を後パス、島なし世界は isIslandWorld で何もしない: OK。
