package dev.mcplayer;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class MusicPlayerMod implements ClientModInitializer {
    public static final String ID = "mcplayer";
    
    @Override
    public void onInitializeClient() {
        Config config = Config.load(FabricLoader.getInstance().getConfigDir());
        MediaBridge bridge = new MediaBridge();
        LyricsService lyrics = new LyricsService();
        PlayerView view = new PlayerView(config, bridge, lyrics);
        PlayerHud hud = new PlayerHud(view);

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        KeyMapping settings = key("settings", InputConstants.KEY_J, category);
        KeyMapping toggle = key("toggle", InputConstants.KEY_K, category);
        KeyMapping words = key("lyrics", InputConstants.KEY_H, category);
        KeyMapping play = key("play", InputConstants.KEY_DOWN, category);
        KeyMapping next = key("next", InputConstants.KEY_RIGHT, category);
        KeyMapping prev = key("prev", InputConstants.KEY_LEFT, category);

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(ID, "player"), hud::extract);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settings.consumeClick()) Screens.open(new EditorScreen(view));
            while (toggle.consumeClick()) { config.visible = !config.visible; config.save(); }
            while (words.consumeClick()) { config.lyrics = !config.lyrics; config.save(); }
            while (play.consumeClick()) bridge.send("play");
            while (next.consumeClick()) bridge.send("next");
            while (prev.consumeClick()) bridge.send("prev");

            Track track = bridge.track();
            if (track != null && config.visible && config.lyrics) lyrics.request(track);
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> bridge.stop());
        bridge.start();
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key." + ID + "." + name, code, category));
    }
}
