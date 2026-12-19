package io.github.imagej_ja;

import net.imagej.legacy.plugin.LegacyPostRefreshMenus;
import org.scijava.Priority;
import org.scijava.plugin.Plugin;

import java.awt.EventQueue;

/**
 * Automatically re-applies Japanese menu translation whenever Fiji builds or refreshes menus.
 */
@Plugin(type = LegacyPostRefreshMenus.class, priority = Priority.LOW)
public class JapaneseMenuRefreshHook implements LegacyPostRefreshMenus {

    @Override
    public void run() {
        UiTranslator translator = UiTranslator.getInstance();
        translator.installHooks();
        translator.scheduleMenuTranslations("LegacyPostRefreshMenus");
    }
}
