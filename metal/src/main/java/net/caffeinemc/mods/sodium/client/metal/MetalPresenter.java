package net.caffeinemc.mods.sodium.client.metal;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import org.lwjgl.opengl.ARBSync;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pl.tomgirl.pylon.window.DisplaySdl;
import pl.tomgirl.pylon.window.MainThread;

import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

public class MetalPresenter {
    private static final Logger LOGGER = LoggerFactory.getLogger("Natria/Metal");

    private static final int SURFACE_COUNT = 4;
    private static final int MTL_PIXEL_FORMAT_BGRA8 = 80;
    private static final int MTL_LOAD_ACTION_DONT_CARE = 0;
    private static final int MTL_STORE_ACTION_STORE = 1;
    private static final int MTL_PRIMITIVE_TRIANGLE = 3;
    private static final int LAYER_AUTORESIZE = 2 | 16;

    private static final String SHADER = """
            #include <metal_stdlib>
            using namespace metal;

            struct Varyings {
                float4 position [[position]];
                float2 uv;
            };

            vertex Varyings natria_present_vertex(uint id [[vertex_id]]) {
                float2 corner = float2((id << 1) & 2, id & 2);
                Varyings out;
                out.position = float4(corner * 2.0 - 1.0, 0.0, 1.0);
                out.uv = corner;
                return out;
            }

            fragment half4 natria_present_fragment(Varyings in [[stage_in]], texture2d<half> frame [[texture(0)]]) {
                constexpr sampler nearest(coord::normalized, filter::nearest, address::clamp_to_edge);
                return half4(frame.sample(nearest, in.uv).rgb, 1.0h);
            }
            """;

    private static MetalPresenter instance;
    private static boolean failed;

    private final long window;
    private final long device;
    private final long queue;
    private final long pipeline;
    private long layer;

    private final MetalSurface[] surfaces = new MetalSurface[SURFACE_COUNT];
    private final ArrayDeque<MetalSurface> submitted = new ArrayDeque<>();
    private final AtomicReference<MetalSurface> latest = new AtomicReference<>();
    private MetalSurface current;

    private int surfaceWidth;
    private int surfaceHeight;
    private int pointWidth;
    private int pointHeight;

    private volatile boolean running = true;
    private volatile boolean vsync;
    private final Thread thread;

    private MetalPresenter(long window, boolean vsync) {
        this.window = window;
        this.vsync = vsync;

        MacNative.load();

        long pool = ObjC.pushPool();

        try {
            this.device = MacNative.createSystemDefaultDevice();

            if (this.device == 0L) {
                throw new IllegalStateException("No Metal device available");
            }

            this.queue = ObjC.send(this.device, "newCommandQueue");
            this.pipeline = this.createPipeline();
        } finally {
            ObjC.popPool(pool);
        }

        try {
            MainThread.run(this::attachLayer);
            this.resize();
        } catch (Throwable t) {
            this.current = null;
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, 0);
            this.destroySurfaces();
            this.detachLayer();
            ObjC.release(this.pipeline);
            ObjC.release(this.queue);
            ObjC.release(this.device);
            throw t;
        }

        this.thread = new Thread(this::presentLoop, "Natria Metal Presenter");
        this.thread.setDaemon(true);
        this.thread.setPriority(Thread.MAX_PRIORITY);
        this.thread.start();
    }

    public static boolean isSupported() {
        return Platform.get() == Platform.MACOSX;
    }

    public static boolean isActive() {
        return instance != null && instance.current != null;
    }

    public static int resolveFramebuffer(int framebuffer) {
        MetalPresenter presenter = instance;

        if (framebuffer == 0 && presenter != null && presenter.current != null) {
            return presenter.current.framebuffer;
        }

        return framebuffer;
    }

    public static boolean present(long window, boolean vsync) {
        boolean wanted = isSupported() && !failed && SodiumClientMod.isConfigAvailable()
                && SodiumClientMod.options().advanced.useMetalPresentation;

        if (!wanted) {
            if (instance != null) {
                shutdown();
            }

            return false;
        }

        if (instance == null) {
            if (!GL.getCapabilities().GL_ARB_sync || !GL.getCapabilities().GL_ARB_framebuffer_object) {
                failed = true;
                LOGGER.warn("Metal presentation requires ARB_sync and ARB_framebuffer_object, using OpenGL presentation");
                return false;
            }

            try {
                instance = new MetalPresenter(window, vsync);
                LOGGER.info("Using Metal presentation");
            } catch (Throwable t) {
                failed = true;
                instance = null;
                LOGGER.error("Failed to initialize Metal presentation, using OpenGL presentation", t);
            }

            return false;
        }

        try {
            instance.presentFrame();
            return true;
        } catch (Throwable t) {
            failed = true;
            LOGGER.error("Metal presentation failed, using OpenGL presentation", t);
            shutdown();
            return false;
        }
    }

    public static void setVSync(boolean enabled) {
        MetalPresenter presenter = instance;

        if (presenter != null) {
            presenter.vsync = enabled;
            MainThread.run(() -> ObjC.call(presenter.layer, "setDisplaySyncEnabled:", enabled ? 1L : 0L));
        }
    }

    public static void shutdown() {
        MetalPresenter presenter = instance;
        instance = null;

        if (presenter != null) {
            presenter.destroy();
        }
    }

    private long createPipeline() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long error = stack.nmalloc(8, 8);
            MemoryUtil.memPutAddress(error, 0L);

            long library = ObjC.send(this.device, "newLibraryWithSource:options:error:", ObjC.string(SHADER), 0L, error);

            if (library == 0L) {
                throw new IllegalStateException("Failed to compile presentation shader: " + ObjC.describe(MemoryUtil.memGetAddress(error)));
            }

            long vertex = ObjC.send(library, "newFunctionWithName:", ObjC.string("natria_present_vertex"));
            long fragment = ObjC.send(library, "newFunctionWithName:", ObjC.string("natria_present_fragment"));

            long descriptor = ObjC.send(ObjC.send(ObjC.cls("MTLRenderPipelineDescriptor"), "alloc"), "init");
            ObjC.call(descriptor, "setVertexFunction:", vertex);
            ObjC.call(descriptor, "setFragmentFunction:", fragment);

            long attachment = ObjC.send(ObjC.send(descriptor, "colorAttachments"), "objectAtIndexedSubscript:", 0L);
            ObjC.call(attachment, "setPixelFormat:", MTL_PIXEL_FORMAT_BGRA8);

            MemoryUtil.memPutAddress(error, 0L);
            long state = ObjC.send(this.device, "newRenderPipelineStateWithDescriptor:error:", descriptor, error);

            ObjC.release(descriptor);
            ObjC.release(vertex);
            ObjC.release(fragment);
            ObjC.release(library);

            if (state == 0L) {
                throw new IllegalStateException("Failed to create presentation pipeline: " + ObjC.describe(MemoryUtil.memGetAddress(error)));
            }

            return state;
        }
    }

    private void attachLayer() {
        long pool = ObjC.pushPool();

        try {
            int properties = SDLVideo.SDL_GetWindowProperties(this.window);
            long nsWindow = SDLProperties.SDL_GetPointerProperty(properties, SDLVideo.SDL_PROP_WINDOW_COCOA_WINDOW_POINTER, 0L);

            if (nsWindow == 0L) {
                throw new IllegalStateException("Window has no Cocoa handle");
            }

            long contentView = ObjC.send(nsWindow, "contentView");
            ObjC.call(contentView, "setWantsLayer:", 1L);
            long hostLayer = ObjC.send(contentView, "layer");

            if (hostLayer == 0L) {
                throw new IllegalStateException("Window content view is not layer-backed");
            }

            long layer = ObjC.send(ObjC.cls("CAMetalLayer"), "layer");
            ObjC.call(layer, "retain");
            this.layer = layer;

            ObjC.call(layer, "setDevice:", this.device);
            ObjC.call(layer, "setPixelFormat:", MTL_PIXEL_FORMAT_BGRA8);
            ObjC.call(layer, "setFramebufferOnly:", 1L);
            ObjC.call(layer, "setOpaque:", 1L);
            ObjC.call(layer, "setDisplaySyncEnabled:", this.vsync ? 1L : 0L);
            ObjC.call(layer, "setMaximumDrawableCount:", 3L);
            ObjC.call(layer, "setAutoresizingMask:", LAYER_AUTORESIZE);

            ObjC.call(ObjC.cls("CATransaction"), "begin");
            ObjC.call(ObjC.cls("CATransaction"), "setDisableActions:", 1L);
            ObjC.call(hostLayer, "addSublayer:", layer);
            ObjC.call(ObjC.cls("CATransaction"), "commit");
        } finally {
            ObjC.popPool(pool);
        }
    }

    private void updateLayerGeometry() {
        long layer = this.layer;
        int pointWidth = this.pointWidth;
        int pointHeight = this.pointHeight;
        int pixelWidth = this.surfaceWidth;
        int pixelHeight = this.surfaceHeight;

        MainThread.run(() -> {
            long pool = ObjC.pushPool();

            try {
                ObjC.call(ObjC.cls("CATransaction"), "begin");
                ObjC.call(ObjC.cls("CATransaction"), "setDisableActions:", 1L);
                ObjC.callRect(layer, "setFrame:", 0.0, 0.0, pointWidth, pointHeight);
                ObjC.callDouble(layer, "setContentsScale:", pointWidth > 0 ? (double) pixelWidth / pointWidth : 1.0);
                ObjC.callSize(layer, "setDrawableSize:", pixelWidth, pixelHeight);
                ObjC.call(ObjC.cls("CATransaction"), "commit");
            } finally {
                ObjC.popPool(pool);
            }
        });
    }

    private void resize() {
        int width = Math.max(1, DisplaySdl.instance().getWidth());
        int height = Math.max(1, DisplaySdl.instance().getHeight());

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);

            MainThread.run(() -> SDLVideo.SDL_GetWindowSize(this.window, w, h));

            this.pointWidth = Math.max(1, w.get(0));
            this.pointHeight = Math.max(1, h.get(0));
        }

        this.drain();
        this.destroySurfaces();

        this.surfaceWidth = width;
        this.surfaceHeight = height;

        long pool = ObjC.pushPool();

        try {
            for (int i = 0; i < SURFACE_COUNT; i++) {
                this.surfaces[i] = new MetalSurface(this.device, width, height);
            }
        } finally {
            ObjC.popPool(pool);
        }

        this.updateLayerGeometry();

        this.current = this.surfaces[0];
        this.current.state = MetalSurface.RENDERING;
        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, this.current.framebuffer);
    }

    private void presentFrame() {
        MetalSurface frame = this.current;

        frame.fence = ARBSync.glFenceSync(ARBSync.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        GL11.glFlush();
        frame.state = MetalSurface.SUBMITTED;
        this.submitted.addLast(frame);

        this.collectCompleted(false);

        if (this.vsync) {
            while (!this.submitted.isEmpty()) {
                this.collectCompleted(true);
            }

            while (this.latest.get() != null && this.running) {
                LockSupport.parkNanos(100_000L);
            }
        }

        if (Math.max(1, DisplaySdl.instance().getWidth()) != this.surfaceWidth || Math.max(1, DisplaySdl.instance().getHeight()) != this.surfaceHeight) {
            this.current = null;
            this.resize();
            return;
        }

        MetalSurface next = this.acquire();
        next.state = MetalSurface.RENDERING;
        this.current = next;

        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, next.framebuffer);
    }

    private void collectCompleted(boolean block) {
        MetalSurface newest = null;

        while (!this.submitted.isEmpty()) {
            MetalSurface surface = this.submitted.peekFirst();
            int result = ARBSync.glClientWaitSync(surface.fence, block ? ARBSync.GL_SYNC_FLUSH_COMMANDS_BIT : 0, block ? 1_000_000_000L : 0L);

            if (result != ARBSync.GL_ALREADY_SIGNALED && result != ARBSync.GL_CONDITION_SATISFIED) {
                break;
            }

            this.submitted.pollFirst();
            surface.deleteFence();

            if (newest != null) {
                newest.state = MetalSurface.FREE;
            }

            newest = surface;
            block = false;
        }

        if (newest != null) {
            newest.state = MetalSurface.READY;
            MetalSurface replaced = this.latest.getAndSet(newest);

            if (replaced != null) {
                replaced.state = MetalSurface.FREE;
            }

            LockSupport.unpark(this.thread);
        }
    }

    private MetalSurface acquire() {
        while (true) {
            for (MetalSurface surface : this.surfaces) {
                if (surface.state == MetalSurface.FREE) {
                    return surface;
                }
            }

            if (!this.submitted.isEmpty()) {
                this.collectCompleted(true);
            } else {
                LockSupport.parkNanos(50_000L);
            }
        }
    }

    private void presentLoop() {
        while (this.running) {
            MetalSurface surface = this.latest.getAndSet(null);

            if (surface == null) {
                LockSupport.park(this);
                continue;
            }

            surface.state = MetalSurface.PRESENTING;

            long pool = ObjC.pushPool();

            try {
                this.encodePresent(surface);
            } catch (Throwable t) {
                LOGGER.error("Metal presentation error", t);
            } finally {
                ObjC.popPool(pool);
                surface.state = MetalSurface.FREE;
            }
        }
    }

    private void encodePresent(MetalSurface surface) {
        long drawable = ObjC.send(this.layer, "nextDrawable");

        if (drawable == 0L) {
            return;
        }

        long commandBuffer = ObjC.send(this.queue, "commandBuffer");
        long pass = ObjC.send(ObjC.cls("MTLRenderPassDescriptor"), "renderPassDescriptor");
        long attachment = ObjC.send(ObjC.send(pass, "colorAttachments"), "objectAtIndexedSubscript:", 0L);
        ObjC.call(attachment, "setTexture:", ObjC.send(drawable, "texture"));
        ObjC.call(attachment, "setLoadAction:", MTL_LOAD_ACTION_DONT_CARE);
        ObjC.call(attachment, "setStoreAction:", MTL_STORE_ACTION_STORE);

        long encoder = ObjC.send(commandBuffer, "renderCommandEncoderWithDescriptor:", pass);
        ObjC.call(encoder, "setRenderPipelineState:", this.pipeline);
        ObjC.call(encoder, "setFragmentTexture:atIndex:", surface.metalTexture, 0L);
        ObjC.call(encoder, "drawPrimitives:vertexStart:vertexCount:", MTL_PRIMITIVE_TRIANGLE, 0L, 3L);
        ObjC.call(encoder, "endEncoding");

        ObjC.call(commandBuffer, "presentDrawable:", drawable);
        ObjC.call(commandBuffer, "commit");
        ObjC.call(commandBuffer, "waitUntilCompleted");
    }

    private void drain() {
        MetalSurface pending = this.latest.getAndSet(null);

        if (pending != null) {
            pending.state = MetalSurface.FREE;
        }

        if (!this.submitted.isEmpty()) {
            GL11.glFinish();

            for (MetalSurface surface : this.submitted) {
                surface.deleteFence();
                surface.state = MetalSurface.FREE;
            }

            this.submitted.clear();
        }

        for (MetalSurface surface : this.surfaces) {
            while (surface != null && (surface.state == MetalSurface.PRESENTING || surface.state == MetalSurface.READY)) {
                LockSupport.parkNanos(100_000L);
            }
        }
    }

    private void destroySurfaces() {
        for (int i = 0; i < SURFACE_COUNT; i++) {
            if (this.surfaces[i] != null) {
                this.surfaces[i].destroy();
                this.surfaces[i] = null;
            }
        }
    }

    private void destroy() {
        this.current = null;
        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, 0);

        this.drain();
        this.running = false;
        LockSupport.unpark(this.thread);

        try {
            this.thread.join(1000L);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }

        this.destroySurfaces();

        this.detachLayer();

        ObjC.release(this.pipeline);
        ObjC.release(this.queue);
        ObjC.release(this.device);
    }

    private void detachLayer() {
        long layer = this.layer;
        this.layer = 0L;

        if (layer == 0L) {
            return;
        }

        MainThread.run(() -> {
            long pool = ObjC.pushPool();

            try {
                ObjC.call(layer, "removeFromSuperlayer");
                ObjC.release(layer);
            } finally {
                ObjC.popPool(pool);
            }
        });
    }
}
