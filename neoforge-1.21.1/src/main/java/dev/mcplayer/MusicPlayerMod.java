package dev.mcplayer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

@Mod(value = MusicPlayerMod.ID, dist = Dist.CLIENT)
public final class MusicPlayerMod {
    public static final String ID = "mcplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(ID);

    private final List<KeyMapping> keys = new ArrayList<>();

    public MusicPlayerMod(IEventBus modBus) {
        Config config = Config.load();
        MediaBridge bridge = new MediaBridge();
        LyricsService lyrics = new LyricsService();
        PlayerHud hud = new PlayerHud(config, bridge, lyrics);

        KeyMapping corner = key("corner", GLFW.GLFW_KEY_J);
        KeyMapping toggle = key("toggle", GLFW.GLFW_KEY_K);
        KeyMapping words = key("lyrics", GLFW.GLFW_KEY_H);
        KeyMapping play = key("play", GLFW.GLFW_KEY_DOWN);
        KeyMapping next = key("next", GLFW.GLFW_KEY_RIGHT);
        KeyMapping prev = key("prev", GLFW.GLFW_KEY_LEFT);

        modBus.addListener(RegisterKeyMappingsEvent.class, event -> keys.forEach(event::register));
        modBus.addListener(RegisterGuiLayersEvent.class, event ->
                event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(ID, "player"), hud::render));

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
            while (corner.consumeClick()) { config.corner = (config.corner + 1) % 4; config.save(); }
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
