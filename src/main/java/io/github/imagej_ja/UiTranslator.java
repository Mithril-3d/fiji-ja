package io.github.imagej_ja;

import ij.IJ;
import ij.ImageJ;
import ij.Menus;

import java.awt.AWTEvent;
import java.awt.Button;
import java.awt.Checkbox;
import java.awt.CheckboxMenuItem;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dialog;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Label;
import java.awt.Menu;
import java.awt.MenuBar;
import java.awt.MenuComponent;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.WindowEvent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.plaf.FontUIResource;

/**
 * Non-destructive UI translator for Fiji / ImageJ 1.x AWT & Swing components.
 * Preserves original English ActionCommand on MenuItems so commands and macros keep working.
 */
public final class UiTranslator {

    private static final UiTranslator INSTANCE = new UiTranslator();

    /** Submenus whose dynamic children (file paths, sample names, window titles) should not be translated. */
    private static final Set<String> SKIP_CHILDREN_MENUS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "Open Recent",
            "Open Samples",
            "Window"
    )));

    private final TranslationCatalog catalog = new TranslationCatalog();
    private final Map<MenuItem, String> originalMenuLabels = Collections.synchronizedMap(new IdentityHashMap<>());
    private final Set<CheckboxMenuItem> proxiedCheckboxItems = Collections.synchronizedSet(
            Collections.newSetFromMap(new IdentityHashMap<>()));
    private volatile boolean enabled = false;
    private volatile boolean hookInstalled = false;
    private volatile String preferredFontFamily = null;
    private volatile boolean useSystemDefaultMenuFont = false;
    private volatile int menuFontSizeOverride = 13;
    private volatile boolean swingFontInstalled = false;

    private final AWTEventListener windowListener = event -> {
        if (!enabled) return;
        if (event instanceof WindowEvent) {
            WindowEvent we = (WindowEvent) event;
            if (we.getID() == WindowEvent.WINDOW_OPENED) {
                Window w = we.getWindow();
                if (w != null) {
                    EventQueue.invokeLater(() -> translateWindowSafe(w));
                }
            }
        }
    };

    private UiTranslator() {}

    public static UiTranslator getInstance() {
        return INSTANCE;
    }

    public TranslationCatalog getCatalog() {
        return catalog;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public synchronized void installHooks() {
        if (!hookInstalled) {
            Toolkit.getDefaultToolkit().addAWTEventListener(windowListener, AWTEvent.WINDOW_EVENT_MASK);
            hookInstalled = true;
            installSwingFontDefaults();
            boolean fontConfiguredNow = ensureWindowsMeiryoFontConfig();
            log("Hooks installed. catalogSize=" + catalog.size() + ", font=" + getPreferredFontFamily()
                    + ", fontConfigAutoCreated=" + fontConfiguredNow);
            if (fontConfiguredNow) {
                EventQueue.invokeLater(() -> IJ.showStatus(
                        "日本語フォント(Meiryo UI)を自動設定しました。次回起動から綺麗なフォントで表示されます。"));
            }
        }
    }

    /**
     * On Windows, Fiji's bundled OpenJDK maps Japanese logical fonts (SansSerif/Dialog) to MS Gothic.
     * Automatically generates fontconfig.properties mapped to Meiryo UI on first launch (backing up fontconfig.bfc).
     * Returns true if fontconfig.properties was newly created during this launch.
     */
    private boolean ensureWindowsMeiryoFontConfig() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ENGLISH);
        if (!os.contains("win")) {
            return false;
        }
        String javaHome = System.getProperty("java.home");
        if (javaHome == null || javaHome.isEmpty()) {
            return false;
        }
        try {
            Path libDir = Paths.get(javaHome, "lib");
            Path srcFile = libDir.resolve("fontconfig.properties.src");
            Path propFile = libDir.resolve("fontconfig.properties");
            Path bfcFile = libDir.resolve("fontconfig.bfc");
            Path bfcBak = libDir.resolve("fontconfig.bfc.bak");

            if (Files.isRegularFile(propFile) || !Files.isRegularFile(srcFile)) {
                return false;
            }
            if (!Files.isWritable(libDir)) {
                return false;
            }

            // Backup original binary fontconfig so OpenJDK reads fontconfig.properties
            if (Files.isRegularFile(bfcFile)) {
                if (!Files.isRegularFile(bfcBak)) {
                    Files.move(bfcFile, bfcBak, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.deleteIfExists(bfcFile);
                }
            }

            String content = new String(Files.readAllBytes(srcFile), StandardCharsets.US_ASCII);
            content = content
                    .replace("sansserif.plain.japanese=MS Gothic", "sansserif.plain.japanese=Meiryo UI")
                    .replace("sansserif.bold.japanese=MS Gothic", "sansserif.bold.japanese=Meiryo UI Bold")
                    .replace("sansserif.italic.japanese=MS Gothic", "sansserif.italic.japanese=Meiryo UI")
                    .replace("sansserif.bolditalic.japanese=MS Gothic", "sansserif.bolditalic.japanese=Meiryo UI Bold")
                    .replace("dialog.plain.japanese=MS Gothic", "dialog.plain.japanese=Meiryo UI")
                    .replace("dialog.bold.japanese=MS Gothic", "dialog.bold.japanese=Meiryo UI Bold")
                    .replace("dialog.italic.japanese=MS Gothic", "dialog.italic.japanese=Meiryo UI")
                    .replace("dialog.bolditalic.japanese=MS Gothic", "dialog.bolditalic.japanese=Meiryo UI Bold")
                    .replace("dialoginput.plain.japanese=MS Gothic", "dialoginput.plain.japanese=Meiryo UI")
                    .replace("dialoginput.bold.japanese=MS Gothic", "dialoginput.bold.japanese=Meiryo UI Bold")
                    .replace("dialoginput.italic.japanese=MS Gothic", "dialoginput.italic.japanese=Meiryo UI")
                    .replace("dialoginput.bolditalic.japanese=MS Gothic", "dialoginput.bolditalic.japanese=Meiryo UI Bold");

            if (!content.contains("filename.Meiryo_UI=")) {
                content += "\r\nfilename.Meiryo_UI=MEIRYO.TTC\r\nfilename.Meiryo_UI_Bold=MEIRYOB.TTC\r\n";
            }

            Files.write(propFile, content.getBytes(StandardCharsets.US_ASCII));
            return true;
        } catch (Exception e) {
            log("ensureWindowsMeiryoFontConfig skipped: " + e.getMessage());
            return false;
        }
    }

    private String getPreferredFontFamily() {
        if (preferredFontFamily != null) {
            return preferredFontFamily;
        }
        // Meiryo UI renders crisply with GDI ClearType in Java AWT menus (unlike Yu Gothic UI which looks thin/jagged in GDI)
        String[] candidates = { "Meiryo UI", "Meiryo", "BIZ UDPGothic", "Noto Sans JP", "Yu Gothic UI" };
        try {
            Set<String> available = new HashSet<>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(java.util.Locale.ENGLISH)));
            for (String c : candidates) {
                if (available.contains(c)) {
                    preferredFontFamily = c;
                    return preferredFontFamily;
                }
            }
        } catch (Exception ignored) {
        }
        preferredFontFamily = Font.SANS_SERIF;
        return preferredFontFamily;
    }

    public void setFontPreset(String preset) {
        if ("system".equalsIgnoreCase(preset)) {
            useSystemDefaultMenuFont = true;
        } else {
            useSystemDefaultMenuFont = false;
            preferredFontFamily = preset;
        }
        swingFontInstalled = false;
        installSwingFontDefaults();
        EventQueue.invokeLater(this::reapplyMenuFonts);
    }

    private void reapplyMenuFonts() {
        MenuBar mb = Menus.getMenuBar();
        if (mb != null) {
            applyMenuFontRecursive(mb);
        }
        ImageJ ij = IJ.getInstance();
        if (ij != null && ij.getMenuBar() != null && ij.getMenuBar() != mb) {
            applyMenuFontRecursive(ij.getMenuBar());
        }
    }

    private void applyMenuFontRecursive(MenuBar mb) {
        applyMenuFont(mb);
        for (int i = 0; i < mb.getMenuCount(); i++) {
            applyMenuFontRecursive(mb.getMenu(i));
        }
    }

    private void applyMenuFontRecursive(Menu menu) {
        if (menu == null) return;
        applyMenuFont(menu);
        for (int i = 0; i < menu.getItemCount(); i++) {
            MenuItem item = menu.getItem(i);
            if (item instanceof Menu) {
                applyMenuFontRecursive((Menu) item);
            } else {
                applyMenuFont(item);
            }
        }
    }

    private Font makeUiFont(Font base, int defaultSize) {
        String family = getPreferredFontFamily();
        int style = (base != null) ? base.getStyle() : Font.PLAIN;
        int size = (defaultSize > 0) ? defaultSize : ((base != null && base.getSize() > 0) ? base.getSize() : 13);
        if (base != null && family.equals(base.getFamily()) && base.getSize() == size) {
            return base;
        }
        return new Font(family, style, size);
    }

    private void applyMenuFont(MenuComponent mc) {
        if (mc == null) return;
        if (useSystemDefaultMenuFont) {
            mc.setFont(null);
            return;
        }
        int size = Menus.getFontSize();
        if (size <= 0) size = menuFontSizeOverride;
        Font cur = mc.getFont();
        Font next = makeUiFont(cur, size);
        if (next != cur) {
            mc.setFont(next);
        }
    }

    private void installSwingFontDefaults() {
        if (swingFontInstalled) return;
        swingFontInstalled = true;
        String family = getPreferredFontFamily();
        try {
            Enumeration<Object> keys = UIManager.getDefaults().keys();
            while (keys.hasMoreElements()) {
                Object key = keys.nextElement();
                Object val = UIManager.get(key);
                if (val instanceof FontUIResource) {
                    FontUIResource orig = (FontUIResource) val;
                    UIManager.put(key, new FontUIResource(family, orig.getStyle(), orig.getSize()));
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void scheduleMenuTranslations(String trigger) {
        log("scheduleMenuTranslations trigger=" + trigger);
        EventQueue.invokeLater(this::translateMenuBar);
        int[] delays = { 300, 1000, 2500, 5000 };
        for (int delay : delays) {
            Timer t = new Timer(delay, e -> translateMenuBar());
            t.setRepeats(false);
            t.start();
        }
    }

    private static final boolean DEBUG_LOG_ENABLED = Boolean.getBoolean("imagej.ja.debug");

    public void log(String msg) {
        if (!DEBUG_LOG_ENABLED) {
            return;
        }
        try {
            Path dir = Paths.get(System.getProperty("user.home"), ".imagej-ja");
            Files.createDirectories(dir);
            Path logFile = dir.resolve("debug.log");
            String line = LocalTime.now() + " [imagej-ja] " + msg + System.lineSeparator();
            Files.write(logFile, line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    public void setEnabled(boolean enable) {
        this.enabled = enable;
        EventQueue.invokeLater(() -> {
            if (enable) {
                translateMenuBar();
            } else {
                restoreMenuBar();
            }
        });
    }

    public void reloadAndApply() {
        catalog.reload();
        if (enabled) {
            EventQueue.invokeLater(this::translateMenuBar);
        }
    }

    public void translateMenuBar() {
        if (!enabled) return;
        MenuBar mb1 = Menus.getMenuBar();
        ImageJ ij = IJ.getInstance();
        MenuBar mb2 = (ij != null) ? ij.getMenuBar() : null;

        int translatedCount = 0;
        if (mb1 != null) {
            translatedCount += translateMenuBarInstance(mb1);
        }
        if (mb2 != null && mb2 != mb1) {
            translatedCount += translateMenuBarInstance(mb2);
        }

        PopupMenu popup = Menus.getPopupMenu();
        if (popup != null) {
            translateMenuRecursive(popup, false);
        }

        if (mb1 != null || mb2 != null) {
            log("translateMenuBar done: mb1=" + (mb1 != null ? mb1.getMenuCount() : -1)
                    + ", mb2=" + (mb2 != null ? mb2.getMenuCount() : -1)
                    + ", changed=" + translatedCount);
        }
    }

    private int translateMenuBarInstance(MenuBar mb) {
        applyMenuFont(mb);
        int count = 0;
        for (int i = 0; i < mb.getMenuCount(); i++) {
            Menu menu = mb.getMenu(i);
            count += translateMenuRecursive(menu, false);
        }
        return count;
    }

    private int translateMenuRecursive(Menu menu, boolean skipChildren) {
        if (menu == null) return 0;
        applyMenuFont(menu);
        int count = 0;

        String origMenuLabel = rememberOriginalLabel(menu);
        boolean shouldSkipChildren = skipChildren || SKIP_CHILDREN_MENUS.contains(origMenuLabel);

        String translatedMenu = catalog.translate(origMenuLabel);
        if (translatedMenu != null && !translatedMenu.equals(menu.getLabel())) {
            menu.setLabel(translatedMenu);
            count++;
        }

        if (shouldSkipChildren) {
            if ("Window".equals(origMenuLabel)) {
                count += translateStaticWindowMenuItems(menu);
            } else if ("Open Samples".equals(origMenuLabel)) {
                count += translateStaticOpenSamplesItems(menu);
            }
            return count;
        }

        for (int i = 0; i < menu.getItemCount(); i++) {
            MenuItem item = menu.getItem(i);
            if (item instanceof Menu) {
                count += translateMenuRecursive((Menu) item, false);
            } else if (item instanceof CheckboxMenuItem) {
                if (translateCheckboxMenuItem((CheckboxMenuItem) item)) {
                    count++;
                }
            } else {
                if (translateLeafMenuItem(item)) {
                    count++;
                }
            }
        }
        return count;
    }

    private int translateStaticOpenSamplesItems(Menu samplesMenu) {
        int count = 0;
        for (int i = 0; i < samplesMenu.getItemCount(); i++) {
            MenuItem item = samplesMenu.getItem(i);
            if (!(item instanceof Menu)) {
                String orig = rememberOriginalLabel(item);
                if ("Cache Sample Images".equals(orig)) {
                    if (translateLeafMenuItem(item)) {
                        count++;
                    }
                } else {
                    applyMenuFont(item);
                }
            }
        }
        return count;
    }

    private boolean translateCheckboxMenuItem(CheckboxMenuItem item) {
        if (item == null) return false;
        applyMenuFont(item);
        String label = item.getLabel();
        if (label == null || label.isEmpty() || "-".equals(label)) return false;

        String orig = rememberOriginalLabel(item);

        // Wrap existing ItemListeners so ij.ImageJ.itemStateChanged still receives the original English label!
        if (proxiedCheckboxItems.add(item)) {
            ItemListener[] existing = item.getItemListeners();
            if (existing != null && existing.length > 0) {
                for (ItemListener l : existing) {
                    item.removeItemListener(l);
                }
                item.addItemListener(e -> {
                    ItemEvent forwarded = new ItemEvent(
                            item,
                            e.getID(),
                            orig,
                            e.getStateChange());
                    for (ItemListener l : existing) {
                        l.itemStateChanged(forwarded);
                    }
                });
            }
        }

        String currentCmd = item.getActionCommand();
        if (currentCmd == null || currentCmd.isEmpty() || currentCmd.equals(item.getLabel())) {
            item.setActionCommand(orig);
        }

        String translated = catalog.translate(orig);
        if (translated != null && !translated.equals(item.getLabel())) {
            item.setLabel(translated);
            return true;
        }
        return false;
    }

    private int translateStaticWindowMenuItems(Menu windowMenu) {
        int count = 0;
        for (int i = 0; i < windowMenu.getItemCount(); i++) {
            MenuItem item = windowMenu.getItem(i);
            if (item instanceof CheckboxMenuItem) {
                continue;
            }
            if (!(item instanceof Menu)) {
                if (translateLeafMenuItem(item)) {
                    count++;
                }
            }
        }
        return count;
    }

    private boolean translateLeafMenuItem(MenuItem item) {
        if (item == null) return false;
        applyMenuFont(item);
        String label = item.getLabel();
        if (label == null || label.isEmpty() || "-".equals(label)) return false;

        String orig = rememberOriginalLabel(item);
        String currentCmd = item.getActionCommand();
        if (currentCmd == null || currentCmd.isEmpty() || currentCmd.equals(item.getLabel())) {
            item.setActionCommand(orig);
        }

        String translated = catalog.translate(orig);
        if (translated != null && !translated.equals(item.getLabel())) {
            item.setLabel(translated);
            return true;
        }
        return false;
    }

    private String rememberOriginalLabel(MenuItem item) {
        return originalMenuLabels.computeIfAbsent(item, MenuItem::getLabel);
    }

    public void restoreMenuBar() {
        MenuBar mb1 = Menus.getMenuBar();
        if (mb1 != null) {
            for (int i = 0; i < mb1.getMenuCount(); i++) {
                restoreMenuRecursive(mb1.getMenu(i));
            }
        }
        ImageJ ij = IJ.getInstance();
        MenuBar mb2 = (ij != null) ? ij.getMenuBar() : null;
        if (mb2 != null && mb2 != mb1) {
            for (int i = 0; i < mb2.getMenuCount(); i++) {
                restoreMenuRecursive(mb2.getMenu(i));
            }
        }
        PopupMenu popup = Menus.getPopupMenu();
        if (popup != null) {
            restoreMenuRecursive(popup);
        }
    }

    private void restoreMenuRecursive(Menu menu) {
        if (menu == null) return;
        String orig = originalMenuLabels.get(menu);
        if (orig != null) {
            menu.setLabel(orig);
        }
        for (int i = 0; i < menu.getItemCount(); i++) {
            MenuItem item = menu.getItem(i);
            if (item instanceof Menu) {
                restoreMenuRecursive((Menu) item);
            } else {
                String origLeaf = originalMenuLabels.get(item);
                if (origLeaf != null) {
                    item.setLabel(origLeaf);
                }
            }
        }
    }

    private void translateWindowSafe(Window w) {
        if (!enabled || w == null || !w.isDisplayable()) return;

        // Avoid touching image display windows (ImageWindow) or main ImageJ frame title
        String className = w.getClass().getName();
        if (className.equals("ij.ImageJ") || className.startsWith("ij.gui.ImageWindow") || className.startsWith("ij.gui.StackWindow")) {
            return;
        }

        boolean changed = false;

        if (w instanceof Dialog) {
            Dialog d = (Dialog) w;
            String t = catalog.translate(d.getTitle());
            if (t != null && !t.equals(d.getTitle())) {
                d.setTitle(t);
                changed = true;
            }
        } else if (w instanceof Frame) {
            Frame f = (Frame) w;
            String t = catalog.translate(f.getTitle());
            if (t != null && !t.equals(f.getTitle())) {
                f.setTitle(t);
                changed = true;
            }
        }

        if (translateContainer(w)) {
            changed = true;
        }

        if (changed) {
            int oldW = w.getWidth();
            int oldH = w.getHeight();
            w.pack();
            if (w.getWidth() < oldW || w.getHeight() < oldH) {
                w.setSize(Math.max(w.getWidth(), oldW), Math.max(w.getHeight(), oldH));
            }
            w.validate();
        }
    }

    private boolean translateContainer(Container container) {
        boolean changed = false;
        for (Component c : container.getComponents()) {
            // Apply clean Japanese UI font to dialog components
            Font curFont = c.getFont();
            if (curFont != null) {
                Font nextFont = makeUiFont(curFont, 12);
                if (nextFont != curFont) {
                    c.setFont(nextFont);
                    changed = true;
                }
            }

            // Note: Intentionally skip Choice, TextField, TextArea text to avoid breaking string-based logic!
            if (c instanceof Label) {
                Label l = (Label) c;
                String t = catalog.translate(l.getText());
                if (t != null && !t.equals(l.getText())) {
                    l.setText(t);
                    changed = true;
                }
            } else if (c instanceof Button) {
                Button b = (Button) c;
                String orig = b.getLabel();
                String cmd = b.getActionCommand();
                if (cmd == null || cmd.isEmpty() || cmd.equals(orig)) {
                    b.setActionCommand(orig);
                }
                String t = catalog.translate(orig);
                if (t != null && !t.equals(orig)) {
                    b.setLabel(t);
                    changed = true;
                }
            } else if (c instanceof Checkbox) {
                Checkbox cb = (Checkbox) c;
                String t = catalog.translate(cb.getLabel());
                if (t != null && !t.equals(cb.getLabel())) {
                    cb.setLabel(t);
                    changed = true;
                }
            } else if (c instanceof JLabel) {
                JLabel jl = (JLabel) c;
                String t = catalog.translate(jl.getText());
                if (t != null && !t.equals(jl.getText())) {
                    jl.setText(t);
                    changed = true;
                }
            } else if (c instanceof AbstractButton) {
                AbstractButton ab = (AbstractButton) c;
                String orig = ab.getText();
                if (orig != null && !orig.isEmpty()) {
                    String cmd = ab.getActionCommand();
                    if (cmd == null || cmd.isEmpty() || cmd.equals(orig)) {
                        ab.setActionCommand(orig);
                    }
                    String t = catalog.translate(orig);
                    if (t != null && !t.equals(orig)) {
                        ab.setText(t);
                        changed = true;
                    }
                }
            }

            if (c instanceof JComponent) {
                Border border = ((JComponent) c).getBorder();
                if (border instanceof TitledBorder) {
                    TitledBorder tb = (TitledBorder) border;
                    String t = catalog.translate(tb.getTitle());
                    if (t != null && !t.equals(tb.getTitle())) {
                        tb.setTitle(t);
                        changed = true;
                    }
                }
            }

            if (c instanceof JMenu) {
                if (translateContainer(((JMenu) c).getPopupMenu())) {
                    changed = true;
                }
            }
            if (c instanceof Container) {
                if (translateContainer((Container) c)) {
                    changed = true;
                }
            }
        }
        return changed;
    }
}
