package amaguri.ultimatesurvival.voice;

import de.maxhenkel.voicechat.api.VoicechatPlugin;

/**
 * Simple Voice Chat のプラグイン（fabric.mod.json の "voicechat" エントリポイント）。
 * Simple Voice Chat が入っているときだけ読み込まれる。SVC の API クラスはこのパッケージの「SVC 専用クラス」だけで使い、
 * VoiceInit など SVC が無くても読まれるクラスからは直接参照しないこと。
 */
public class UsVoicePlugin implements VoicechatPlugin {
	@Override
	public String getPluginId() {
		return "ultimate_survival";
	}
}
