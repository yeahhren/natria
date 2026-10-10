package net.caffeinemc.mods.sodium.client.util.profiling;

import net.minecraft.client.Minecraft;

public class Profiler {
    private static ProfilerFiller instance;
    private static Thread renderThread;

    public static ProfilerFiller get() {
        ProfilerFiller filler = instance;

        if (filler == null) {
            Minecraft client = Minecraft.getInstance();

            if (client == null || !client.isOnSameThread()) {
                return ProfilerFiller.NOOP;
            }

            renderThread = Thread.currentThread();
            instance = filler = new ProfilerFiller(client.profiler);
        }

        if (Thread.currentThread() != renderThread) {
            return ProfilerFiller.NOOP;
        }

        return filler;
    }
}
