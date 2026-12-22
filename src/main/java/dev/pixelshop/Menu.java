package dev.pixelshop;

import com.terraformersmc.modmenu.api.*;

public final class Menu implements ModMenuApi {
    @Override public ConfigScreenFactory<?> getModConfigScreenFactory() { return Editor::new; }
}
