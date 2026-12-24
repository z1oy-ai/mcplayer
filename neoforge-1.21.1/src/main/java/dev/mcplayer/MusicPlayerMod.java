package dev.mcplayer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

@Mod(value = MusicPlayerMod.ID, dist = Dist.CLIENT)
public final class MusicPlayerMod {
    public static final String ID = "mcplayer";
    
    private final List<KeyMapping> keys = new ArrayList<>();

    public MusicPlayerMod(IEventBus modBus) {
        Config config = Config.load(FMLPaths.CONFIGDIR.get());
        MediaBridge bridge = new MediaBridge();
        LyricsService lyrics = new LyricsService();
        PlayerView view = new PlayerView(config, bridge, lyrics);
        PlayerHud hud = new PlayerHud(view);

        KeyMapping settings = key("settings", GLFW.GLFW_KEY_J);
        KeyMapping toggle = key("toggle", GLFW.GLFW_KEY_K);
        KeyMapping words = key("lyrics", GLFW.GLFW_KEY_H);
        KeyMapping play = key("play", GLFW.GLFW_KEY_DOWN);
        KeyMapping next = key("next", GLFW.GLFW_KEY_RIGHT);
        KeyMapping prev = key("prev", GLFW.GLFW_KEY_LEFT);

        modBus.addListener(RegisterKeyMappingsEvent.class, event -> keys.forEach(event::register));
        modBus.addListener(RegisterGuiLayersEvent.class, event ->
                event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(ID, "player"), hud::render));

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            while (settings.consumeClick()) Screens.open(new EditorScreen(view));
            while (toggle.consumeClick()) { config.visible = !config.visible; config.save(); }
            while (words.consumeClick()) { config.lyrics = !config.lyrics; config.save(); }
            while (play.consumeClick()) bridge.send("play");
            while (next.consumeClick()) bridge.send("next");
            while (prev.consumeClick()) bridge.send("prev");

            Track track = bridge.track();
            if (track != null && config.visible && config.lyrics) lyrics.request(track);
        });
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, event -> bridge.stop());

        bridge.start();
    }

    private KeyMapping key(String name, int code) {
        KeyMapping mapping = new KeyMapping("key." + ID + "." + name,
                InputConstants.Type.KEYSYM, code, "key.category." + ID + ".main");
        keys.add(mapping);
        return mapping;
    }
}
