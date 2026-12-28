package industries.angelic.panoramaxxing.client;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CancellationException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class PanoramaCapture extends CommandBase {

    private static final int DEFAULT_SIZE = 1024;
    private static final long SETTLE_WAIT_MS = 5000;
    private static PanoramaCapture instance;
    private final KeyBinding key = CaptureKey.create();
    private String previewName;
    private EntityLivingBase pending;
    private int size;
    private long nextCheck;
    private long settleDeadline;
    private final CaptureToast toast = new CaptureToast();
    private PanoramaFiles.Writer writer;

    public static boolean click(int x, int y) {
        return instance != null && instance.toast.click(instance, x, y);
    }

    void preview(String name) {
        if (pending == null && writer == null) previewName = name;
    }

    public static void init() {
        PanoramaCapture capture = new PanoramaCapture();
        instance = capture;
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
        if (args.length >= 1 && args.length <= 2 && (args[0].equals("use") || args[0].equals("preview"))) {
            String name;
            if (args.length == 2) name = args[1];
            else {
                List<String> choices = MenuPanorama.choices();
                if (choices.size() < 2) {
                    notice("empty");
                    return;
                }
                name = choices.get(1);
            }
            if (args[0].equals("use")) use(name);
            else preview(name);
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
                if (pending == null && writer == null) notice("idle");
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
    public void unload(WorldEvent.Unload event) {
        if (event.world.isRemote) PanoramaRenderer.leaveWorld();
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        toast.endInputTick();
        Minecraft mc = Minecraft.getMinecraft();
        if (pending != null && (mc.theWorld != pending.worldObj || mc.renderViewEntity != pending
            || (mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat))
            || mc.thePlayer == null
            || mc.thePlayer.isDead)) cancel();
        // GuiChat closes itself after dispatching a typed command. Open the viewer on the next tick.
        if (previewName != null) {
            String name = previewName;
            previewName = null;
            if (mc.theWorld != null && mc.renderViewEntity != null
                && (mc.currentScreen == null || mc.currentScreen instanceof GuiChat)) {
                if (MenuPanorama.DEFAULT.equals(name) || !MenuPanorama.preview.read(name)) notice("invalid");
                else mc.displayGuiScreen(new PanoramaPreview(name, mc.renderViewEntity));
            }
        }
        if (key.isPressed() && mc.currentScreen == null) {
            if (pending != null || writer != null) cancel();
            else request(DEFAULT_SIZE);
        }
    }

    void use(String name) {
        if (pending != null || writer != null) return;
        if (!MenuPanorama.load(name)) {
            notice("invalid");
            return;
        }
        PanoramaConfig.select(name);
        toast.finish(MenuPanorama.DEFAULT.equals(name) ? "reset" : "using", null);
    }

    private void request(int resolution) {
        Minecraft mc = Minecraft.getMinecraft();
        if (writer != null || pending != null) return;
        if (mc.theWorld == null || mc.renderViewEntity == null) return;
        pending = mc.renderViewEntity;
        size = resolution;
        nextCheck = Minecraft.getSystemTime() + 2000;
        settleDeadline = 0;
        toast.start();
    }

    void cancel() {
        if (writer != null && !writer.cancel()) return;
        pending = null;
        toast.finish("cancelled", null);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void thumbnail(RenderGameOverlayEvent.Pre event) {
        if (pending != null && event.type == RenderGameOverlayEvent.ElementType.ALL) toast.thumbnail();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void hideHand(RenderHandEvent event) {
        if (CubeCapture.isRendering()) event.setCanceled(true);
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            toast.draw();
            return;
        }
        if (pending == null) return;
        long now = Minecraft.getSystemTime();
        if (now < nextCheck) return;
        Minecraft mc = Minecraft.getMinecraft();
        if ((mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat)) || pending != mc.renderViewEntity
            || pending.worldObj != mc.theWorld) {
            cancel();
            return;
        }
        DistantTerrain terrain = DistantTerrain.status();
        boolean lighting = SupernovaLighting.pending(pending, mc.gameSettings.renderDistanceChunks);
        if (terrain == DistantTerrain.LOADING || lighting) {
            if (settleDeadline == 0) settleDeadline = now + SETTLE_WAIT_MS;
            toast.waiting();
            // Leave normal frames running for light updates, terrain uploads and cancellation.
            if (now < settleDeadline) {
                nextCheck = Math.min(now + 250, settleDeadline);
                return;
            }
            toast.timeout(lighting);
        }
        pending = null;
        int maxSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        if (!OpenGlHelper.isFramebufferEnabled() || size > maxSize) {
            toast.finish("framebuffer", null);
            return;
        }
        try {
            int resolution = size;
            CubeCapture capture = CubeCapture
                .render(mc, resolution, maxSize, event.renderTickTime, terrain != DistantTerrain.OFF, toast);
            Path root = mc.mcDataDir.toPath()
                .resolve("panoramas");
            writer = new PanoramaFiles.Writer();
            toast.writing(writer);
            new Thread(() -> write(mc, root, resolution, capture), "Panoramaxxing PNG writer").start();
        } catch (CancellationException e) {
            cancel();
        } catch (RuntimeException e) {
            failed(e);
        }
    }

    private void write(Minecraft mc, Path root, int resolution, CubeCapture capture) {
        try {
            String name = PanoramaFiles.save(root, resolution, capture, writer)
                .getFileName()
                .toString();
            mc.func_152344_a(() -> {
                writer = null;
                if (mc.thePlayer != null) toast.finish("saved", name);
            });
        } catch (CancellationException e) {
            mc.func_152344_a(() -> { writer = null; });
        } catch (Exception e) {
            mc.func_152344_a(() -> failed(e));
        }
    }

    private void failed(Exception e) {
        writer = null;
        LogManager.getLogger("Panoramaxxing")
            .error("Panorama capture failed", e);
        toast.finish("failed", null);
    }

    static void applied() {
        instance.toast.finish("using", null);
    }

    private void notice(String key) {
        if (writer == null && pending == null) {
            toast.clear();
            toast.finish(key, null);
        }
    }
}
