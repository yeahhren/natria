package net.caffeinemc.mods.sodium.client.metal;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.FFIType;
import org.lwjgl.system.libffi.LibFFI;
import org.lwjgl.system.macosx.DynamicLinkLoader;

public class MacNative {
    private static final int RTLD_LAZY = 0x1;
    private static final int RTLD_GLOBAL = 0x8;

    private static final int CF_NUMBER_SINT32 = 3;

    public static final int PIXEL_FORMAT_BGRA = 0x42475241;

    private static long metal;
    private static long ioSurface;
    private static long coreFoundation;
    private static long openGl;

    private static long createSystemDefaultDevice;
    private static long ioSurfaceCreate;
    private static long cfDictionaryCreateMutable;
    private static long cfDictionarySetValue;
    private static long cfNumberCreate;
    private static long cfRelease;
    private static long texImageIOSurface2D;
    private static long cglGetCurrentContext;

    private static long keyCallbacks;
    private static long valueCallbacks;
    private static long keyWidth;
    private static long keyHeight;
    private static long keyBytesPerElement;
    private static long keyPixelFormat;

    private static FFICIF texImageCif;

    private static boolean loaded;

    public static synchronized void load() {
        if (loaded) {
            return;
        }

        metal = open("/System/Library/Frameworks/Metal.framework/Metal");
        ioSurface = open("/System/Library/Frameworks/IOSurface.framework/IOSurface");
        coreFoundation = open("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation");
        openGl = open("/System/Library/Frameworks/OpenGL.framework/OpenGL");
        open("/System/Library/Frameworks/QuartzCore.framework/QuartzCore");

        createSystemDefaultDevice = symbol(metal, "MTLCreateSystemDefaultDevice");
        ioSurfaceCreate = symbol(ioSurface, "IOSurfaceCreate");
        cfDictionaryCreateMutable = symbol(coreFoundation, "CFDictionaryCreateMutable");
        cfDictionarySetValue = symbol(coreFoundation, "CFDictionarySetValue");
        cfNumberCreate = symbol(coreFoundation, "CFNumberCreate");
        cfRelease = symbol(coreFoundation, "CFRelease");
        texImageIOSurface2D = symbol(openGl, "CGLTexImageIOSurface2D");
        cglGetCurrentContext = symbol(openGl, "CGLGetCurrentContext");

        keyCallbacks = symbol(coreFoundation, "kCFTypeDictionaryKeyCallBacks");
        valueCallbacks = symbol(coreFoundation, "kCFTypeDictionaryValueCallBacks");
        keyWidth = MemoryUtil.memGetAddress(symbol(ioSurface, "kIOSurfaceWidth"));
        keyHeight = MemoryUtil.memGetAddress(symbol(ioSurface, "kIOSurfaceHeight"));
        keyBytesPerElement = MemoryUtil.memGetAddress(symbol(ioSurface, "kIOSurfaceBytesPerElement"));
        keyPixelFormat = MemoryUtil.memGetAddress(symbol(ioSurface, "kIOSurfacePixelFormat"));

        loaded = true;
    }

    private static long open(String path) {
        long handle = DynamicLinkLoader.dlopen(path, RTLD_LAZY | RTLD_GLOBAL);

        if (handle == 0L) {
            throw new IllegalStateException("Failed to load " + path);
        }

        return handle;
    }

    private static long symbol(long library, String name) {
        long address = DynamicLinkLoader.dlsym(library, name);

        if (address == 0L) {
            throw new IllegalStateException("Missing native symbol " + name);
        }

        return address;
    }

    public static long currentContext() {
        long context = JNI.invokeP(cglGetCurrentContext);

        if (context == 0L) {
            throw new IllegalStateException("No current CGL context");
        }

        return context;
    }

    public static long createSystemDefaultDevice() {
        return JNI.invokeP(createSystemDefaultDevice);
    }

    public static long createSurface(int width, int height) {
        long dictionary = JNI.invokePPPPP(0L, 0L, keyCallbacks, valueCallbacks, cfDictionaryCreateMutable);

        if (dictionary == 0L) {
            throw new IllegalStateException("CFDictionaryCreateMutable failed");
        }

        try {
            put(dictionary, keyWidth, width);
            put(dictionary, keyHeight, height);
            put(dictionary, keyBytesPerElement, 4);
            put(dictionary, keyPixelFormat, PIXEL_FORMAT_BGRA);

            long surface = JNI.invokePP(dictionary, ioSurfaceCreate);

            if (surface == 0L) {
                throw new IllegalStateException("IOSurfaceCreate failed for " + width + "x" + height);
            }

            return surface;
        } finally {
            release(dictionary);
        }
    }

    private static void put(long dictionary, long key, int value) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long storage = stack.nmalloc(4, 4);
            MemoryUtil.memPutInt(storage, value);

            long number = JNI.invokePPPP(0L, CF_NUMBER_SINT32, storage, cfNumberCreate);

            if (number == 0L) {
                throw new IllegalStateException("CFNumberCreate failed");
            }

            JNI.invokePPPV(dictionary, key, number, cfDictionarySetValue);
            release(number);
        }
    }

    public static void release(long object) {
        if (object != 0L) {
            JNI.invokePV(object, cfRelease);
        }
    }

    public static synchronized int texImageIOSurface2D(long context, int target, int internalFormat, int width, int height,
                                                       int format, int type, long surface, int plane) {
        if (texImageCif == null) {
            FFIType i32 = LibFFI.ffi_type_sint32;
            FFIType u32 = LibFFI.ffi_type_uint32;
            FFIType ptr = LibFFI.ffi_type_pointer;
            FFIType[] arguments = { ptr, u32, u32, i32, i32, u32, u32, ptr, u32 };

            PointerBuffer types = MemoryUtil.memAllocPointer(arguments.length);

            for (int i = 0; i < arguments.length; i++) {
                types.put(i, arguments[i]);
            }

            FFICIF cif = FFICIF.calloc();
            int status = LibFFI.ffi_prep_cif(cif, LibFFI.FFI_DEFAULT_ABI, LibFFI.ffi_type_sint32, types);

            if (status != LibFFI.FFI_OK) {
                throw new IllegalStateException("ffi_prep_cif failed with status " + status);
            }

            texImageCif = cif;
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long values = stack.nmalloc(8, 9 * 8);
            MemoryUtil.memPutAddress(values, context);
            MemoryUtil.memPutInt(values + 8, target);
            MemoryUtil.memPutInt(values + 16, internalFormat);
            MemoryUtil.memPutInt(values + 24, width);
            MemoryUtil.memPutInt(values + 32, height);
            MemoryUtil.memPutInt(values + 40, format);
            MemoryUtil.memPutInt(values + 48, type);
            MemoryUtil.memPutAddress(values + 56, surface);
            MemoryUtil.memPutInt(values + 64, plane);

            PointerBuffer arguments = stack.mallocPointer(9);

            for (int i = 0; i < 9; i++) {
                arguments.put(i, values + i * 8L);
            }

            long result = stack.nmalloc(8, 8);
            MemoryUtil.memPutLong(result, 0L);

            LibFFI.nffi_call(texImageCif.address(), texImageIOSurface2D, result, MemoryUtil.memAddress(arguments));

            return MemoryUtil.memGetInt(result);
        }
    }
}
