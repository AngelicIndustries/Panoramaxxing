package industries.angelic.panoramaxxing.client;

import java.nio.file.Path;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.event.ClickEvent;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class PanoramaCapture extends CommandBase {

    private static final int DEFAULT_SIZE = 1024;
    private static final long SETTLE_WAIT_MS = 5000;
    private final KeyBinding key = new KeyBinding(
        "panoramaxxing.capture.key",
        Keyboard.KEY_NONE,
        "key.categories.misc");
    private EntityLivingBase pending;
    private int size;
    private long nextCheck;
    private long settleDeadline;
    private boolean saving;

    public static void init() {
        PanoramaCapture capture = new PanoramaCapture();
        ClientRegistry.registerKeyBinding(capture.key);
        ClientCommandHandler.instance.registerCommand(capture);
        FMLCommonHandler.instance()
            .bus()
            .register(capture);
        MinecraftForge.EVENT_BUS.register(capture);
    }

    @Override
    public String getCommandName() {
        return "panorama";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "panoramaxxing.capture.usage";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equals("reset")) {
            use(MenuPanorama.DEFAULT);
            return;
        }
        if (args.length >= 1 && args.length <= 2 && args[0].equals("use")) {
            List<String> choices = MenuPanorama.choices();
            if (args.length == 2) use(args[1]);
            else if (choices.size() > 1) use(choices.get(1));
            else message("empty");
            return;
        }
        if (args.length > 1) throw new WrongUsageException(getCommandUsage(sender));
        if (args.length == 0) {
            request(DEFAULT_SIZE);
            return;
        }
        String arg = args[0];
        switch (arg) {
            case "cancel":
                if (pending == null) message(saving ? "saving" : "idle");
                else cancel();
                break;
            case "512":
            case "1024":
            case "2048":
                request(Integer.parseInt(arg));
                break;
            default:
                throw new WrongUsageException(getCommandUsage(sender));
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (pending != null && (mc.theWorld != pending.worldObj || mc.renderViewEntity != pending
            || mc.currentScreen != null
            || mc.thePlayer == null
            || mc.thePlayer.isDead)) cancel();
        if (key.isPressed() && mc.currentScreen == null) {
            if (pending != null) cancel();
            else request(DEFAULT_SIZE);
        }
    }

    private void use(String name) {
        if (!MenuPanorama.load(name)) {
            message("invalid");
            return;
        }
        PanoramaConfig.select(name);
        if (MenuPanorama.DEFAULT.equals(name)) message("reset");
        else message("using", name);
    }

    private void request(int resolution) {
        Minecraft mc = Minecraft.getMinecraft();
        if (saving || pending != null) {
            message(saving ? "saving" : "pending");
            return;
        }
        if (mc.theWorld == null || mc.renderViewEntity == null) return;
        pending = mc.renderViewEntity;
        size = resolution;
        nextCheck = Minecraft.getSystemTime() + 2000;
        settleDeadline = 0;
        message("start", size);
    }

    private void cancel() {
        pending = null;
        message("cancelled");
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void hideHand(RenderHandEvent event) {
        if (CubeCapture.isRendering()) event.setCanceled(true);
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || pending == null) return;
        long now = Minecraft.getSystemTime();
        if (now < nextCheck) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || pending != mc.renderViewEntity || pending.worldObj != mc.theWorld) {
            cancel();
            return;
        }
        DistantTerrain terrain = DistantTerrain.status();
        boolean lighting = SupernovaLighting.pending(pending, mc.gameSettings.renderDistanceChunks);
        if (terrain == DistantTerrain.LOADING || lighting) {
            if (settleDeadline == 0) {
                settleDeadline = now + SETTLE_WAIT_MS;
                message(lighting ? "lightingWait" : "terrainWait");
            }
            // Leave normal frames running for light updates, terrain uploads and cancellation.
            if (now < settleDeadline) {
                nextCheck = Math.min(now + 250, settleDeadline);
                return;
            }
            if (lighting) message("lightingTimeout");
            if (terrain == DistantTerrain.LOADING) message("terrainTimeout");
        }
        pending = null;
        int maxSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        if (!OpenGlHelper.isFramebufferEnabled() || size > maxSize) {
            message("framebuffer");
            return;
        }
        try {
            int resolution = size;
            CubeCapture capture = CubeCapture
                .render(mc, resolution, maxSize, event.renderTickTime, terrain != DistantTerrain.OFF);
            Path root = mc.mcDataDir.toPath()
                .resolve("panoramas");
            saving = true;
            new Thread(() -> write(mc, root, resolution, capture), "Panoramaxxing PNG writer").start();
        } catch (RuntimeException e) {
            failed(e);
        }
    }

    private void write(Minecraft mc, Path root, int resolution, CubeCapture capture) {
        try {
            String name = PanoramaFiles.save(root, resolution, capture)
                .getFileName()
                .toString();
            mc.func_152344_a(() -> {
                saving = false;
                if (mc.thePlayer == null) return;
                ChatComponentTranslation link = new ChatComponentTranslation("panoramaxxing.capture.apply");
                link.getChatStyle()
                    .setColor(EnumChatFormatting.AQUA)
                    .setUnderlined(true)
                    .setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/panorama use " + name));
                mc.thePlayer.addChatMessage(
                    new ChatComponentTranslation("panoramaxxing.capture.saved", name).appendSibling(link));
            });
        } catch (Exception e) {
            mc.func_152344_a(() -> failed(e));
        }
    }

    private void failed(Exception e) {
        saving = false;
        LogManager.getLogger("Panoramaxxing")
            .error("Panorama capture failed", e);
        message("failed");
    }

    private static void message(String key, Object... args) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null)
            mc.thePlayer.addChatMessage(new ChatComponentTranslation("panoramaxxing.capture." + key, args));
    }
}
