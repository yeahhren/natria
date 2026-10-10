package net.caffeinemc.mods.sodium.client.gpu.api.device;

public record DeviceInfo(String vendor, String renderer, String version, int majorVersion, int minorVersion,
                         DeviceFeatures features, DeviceLimits limits) {
}
