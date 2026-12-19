package io.github.imagej_ja;

import net.imagej.legacy.LegacyService;
import org.scijava.Priority;
import org.scijava.event.EventHandler;
import org.scijava.plugin.Parameter;
import org.scijava.plugin.Plugin;
import org.scijava.service.AbstractService;
import org.scijava.service.SciJavaService;
import org.scijava.service.Service;
import org.scijava.ui.event.UIShownEvent;

/**
 * SciJava Service that automatically activates Japanese UI translation AFTER LegacyService
 * has finished patching ImageJ 1.x classes and the UI is shown.
 */
@Plugin(type = Service.class, priority = Priority.LOW)
public class JapaneseLocalizationService extends AbstractService implements SciJavaService {

    /**
     * Injecting LegacyService guarantees this service initializes strictly AFTER
     * LegacyService finishes its Javassist patching of ij.* classes.
     */
    @Parameter(required = false)
    private LegacyService legacyService;

    @Override
    public void initialize() {
        // Intentionally do NOT touch ij.* classes here; wait for UIShownEvent.
    }

    @EventHandler
    protected void onEvent(final UIShownEvent event) {
        UiTranslator translator = UiTranslator.getInstance();
        translator.installHooks();
        translator.setEnabled(true);
        translator.scheduleMenuTranslations("UIShownEvent");
    }
}
