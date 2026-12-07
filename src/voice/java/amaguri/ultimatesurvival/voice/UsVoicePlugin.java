package amaguri.ultimatesurvival.voice;

import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;

/**
 * Simple Voice Chat のプラグイン（fabric.mod.json の "voicechat" エントリポイント）。
 * Simple Voice Chat が入っているときだけ読み込まれる。SVC の API クラスはこのクラスと VoiceBridge だけで使い、
 * VoiceInit など SVC が無くても読まれるクラスからは直接参照しないこと。
 */
public class UsVoicePlugin implements VoicechatPlugin {
	@Override
	public String getPluginId() {
		return "ultimate_survival";
	}

	@Override
	public void initialize(VoicechatApi api) {
		VoiceBridge.onInitialize(api);
	}

	@Override
	public void registerEvents(EventRegistration registration) {
		registration.registerEvent(MicrophonePacketEvent.class, VoiceBridge::onMicrophone);
		// サーバー用 API はサーバー起動時に受け取る（initialize の api は共通 API のことがある）
		registration.registerEvent(VoicechatServerStartedEvent.class, e -> VoiceBridge.onInitialize(e.getVoicechat()));
	}
}
