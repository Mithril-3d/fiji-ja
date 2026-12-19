package io.github.imagej_ja;

import ij.IJ;
import ij.plugin.PlugIn;

import java.nio.file.Path;

/**
 * Manual control commands accessible from Plugins > Japanese UI (日本語化).
 */
public class JapaneseControlPlugin implements PlugIn {

    @Override
    public void run(String arg) {
        UiTranslator translator = UiTranslator.getInstance();
        translator.installHooks();

        if ("toggle".equalsIgnoreCase(arg)) {
            boolean next = !translator.isEnabled();
            translator.setEnabled(next);
            IJ.showStatus(next ? "日本語UIを有効にしました" : "English UI restored");
        } else if ("reload".equalsIgnoreCase(arg)) {
            translator.reloadAndApply();
            IJ.showStatus("日本語辞書を再読み込みしました (" + translator.getCatalog().size() + "件)");
        } else if ("dump".equalsIgnoreCase(arg)) {
            try {
                Path out = translator.getCatalog().dumpUntranslated();
                IJ.showMessage("未訳リスト出力完了",
                        "未訳の候補 (" + translator.getCatalog().getUntranslatedCount() + "件) を保存しました:\n" + out.toAbsolutePath());
            } catch (Exception e) {
                IJ.error("未訳リスト出力エラー", e.getMessage());
            }
        } else if (arg != null && arg.startsWith("font:")) {
            String preset = arg.substring("font:".length()).trim();
            translator.setFontPreset(preset);
            IJ.showStatus("UIフォントを変更しました: " + preset);
        } else {
            translator.setEnabled(true);
            translator.translateMenuBar();
        }
    }
}
