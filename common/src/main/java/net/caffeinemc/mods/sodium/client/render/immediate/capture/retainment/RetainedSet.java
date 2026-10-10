package net.caffeinemc.mods.sodium.client.render.immediate.capture.retainment;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureBatch;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.InstanceGroup;

import java.util.ArrayList;
import java.util.List;

// a set of draw datas (or otherwise instanced draws) which are retained
public class RetainedSet {
    public final List<CaptureBatch> batches = new ArrayList<>();
    public final List<InstanceGroup> groups = new ArrayList<>();
    public boolean valid;
    public int buffer;

    public boolean isValid() {
        return this.valid;
    }

    public void invalidate() {
        this.valid = false;
    }
}
