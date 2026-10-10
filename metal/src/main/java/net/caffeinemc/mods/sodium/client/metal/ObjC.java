package net.caffeinemc.mods.sodium.client.metal;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.FFIType;
import org.lwjgl.system.libffi.LibFFI;
import org.lwjgl.system.macosx.ObjCRuntime;

import java.nio.ByteBuffer;
import java.util.concurrent.ConcurrentHashMap;

public class ObjC {
    private static final long MSG_SEND = ObjCRuntime.getLibrary().getFunctionAddress("objc_msgSend");
    private static final long POOL_PUSH = ObjCRuntime.getLibrary().getFunctionAddress("objc_autoreleasePoolPush");
    private static final long POOL_POP = ObjCRuntime.getLibrary().getFunctionAddress("objc_autoreleasePoolPop");

    private static final ConcurrentHashMap<String, Long> SELECTORS = new ConcurrentHashMap<>();

    private static FFICIF rectCif;
    private static FFICIF sizeCif;
    private static FFICIF doubleCif;

    public static long cls(String name) {
        long cls = ObjCRuntime.objc_getClass(name);

        if (cls == 0L) {
            throw new IllegalStateException("Objective-C class not found: " + name);
        }

        return cls;
    }

    public static long sel(String name) {
        return SELECTORS.computeIfAbsent(name, ObjCRuntime::sel_getUid);
    }

    public static long send(long self, String sel) {
        return JNI.invokePPP(self, sel(sel), MSG_SEND);
    }

    public static long send(long self, String sel, long a) {
        return JNI.invokePPPP(self, sel(sel), a, MSG_SEND);
    }

    public static long send(long self, String sel, long a, long b) {
        return JNI.invokePPPPP(self, sel(sel), a, b, MSG_SEND);
    }

    public static long send(long self, String sel, long a, long b, long c) {
        return JNI.invokePPPPPP(self, sel(sel), a, b, c, MSG_SEND);
    }

    public static long send(long self, String sel, long a, long b, long c, long d) {
        return JNI.invokePPPPPPP(self, sel(sel), a, b, c, d, MSG_SEND);
    }

    public static void call(long self, String sel) {
        JNI.invokePPV(self, sel(sel), MSG_SEND);
    }

    public static void call(long self, String sel, long a) {
        JNI.invokePPPV(self, sel(sel), a, MSG_SEND);
    }

    public static void call(long self, String sel, long a, long b) {
        JNI.invokePPPPV(self, sel(sel), a, b, MSG_SEND);
    }

    public static void call(long self, String sel, long a, long b, long c) {
        JNI.invokePPPPPV(self, sel(sel), a, b, c, MSG_SEND);
    }

    public static long pushPool() {
        return JNI.invokeP(POOL_PUSH);
    }

    public static void popPool(long pool) {
        JNI.invokePV(pool, POOL_POP);
    }

    public static long string(String value) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer utf8 = stack.UTF8(value);
            return send(cls("NSString"), "stringWithUTF8String:", MemoryUtil.memAddress(utf8));
        }
    }

    public static String describe(long object) {
        if (object == 0L) {
            return "null";
        }

        long description = send(object, "localizedDescription");

        if (description == 0L) {
            description = send(object, "description");
        }

        long utf8 = send(description, "UTF8String");

        return utf8 == 0L ? "unknown" : MemoryUtil.memUTF8(utf8);
    }

    public static void release(long object) {
        if (object != 0L) {
            call(object, "release");
        }
    }

    public static synchronized void callRect(long self, String sel, double x, double y, double width, double height) {
        if (rectCif == null) {
            rectCif = prepare(LibFFI.ffi_type_void, LibFFI.ffi_type_pointer, LibFFI.ffi_type_pointer, struct(4));
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long values = stack.nmalloc(8, 48);
            MemoryUtil.memPutAddress(values, self);
            MemoryUtil.memPutAddress(values + 8, sel(sel));
            MemoryUtil.memPutDouble(values + 16, x);
            MemoryUtil.memPutDouble(values + 24, y);
            MemoryUtil.memPutDouble(values + 32, width);
            MemoryUtil.memPutDouble(values + 40, height);

            PointerBuffer arguments = stack.mallocPointer(3);
            arguments.put(0, values);
            arguments.put(1, values + 8);
            arguments.put(2, values + 16);

            LibFFI.ffi_call(rectCif, MSG_SEND, stack.malloc(16), arguments);
        }
    }

    public static synchronized void callSize(long self, String sel, double width, double height) {
        if (sizeCif == null) {
            sizeCif = prepare(LibFFI.ffi_type_void, LibFFI.ffi_type_pointer, LibFFI.ffi_type_pointer, struct(2));
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long values = stack.nmalloc(8, 32);
            MemoryUtil.memPutAddress(values, self);
            MemoryUtil.memPutAddress(values + 8, sel(sel));
            MemoryUtil.memPutDouble(values + 16, width);
            MemoryUtil.memPutDouble(values + 24, height);

            PointerBuffer arguments = stack.mallocPointer(3);
            arguments.put(0, values);
            arguments.put(1, values + 8);
            arguments.put(2, values + 16);

            LibFFI.ffi_call(sizeCif, MSG_SEND, stack.malloc(16), arguments);
        }
    }

    public static synchronized void callDouble(long self, String sel, double value) {
        if (doubleCif == null) {
            doubleCif = prepare(LibFFI.ffi_type_void, LibFFI.ffi_type_pointer, LibFFI.ffi_type_pointer, LibFFI.ffi_type_double);
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long values = stack.nmalloc(8, 24);
            MemoryUtil.memPutAddress(values, self);
            MemoryUtil.memPutAddress(values + 8, sel(sel));
            MemoryUtil.memPutDouble(values + 16, value);

            PointerBuffer arguments = stack.mallocPointer(3);
            arguments.put(0, values);
            arguments.put(1, values + 8);
            arguments.put(2, values + 16);

            LibFFI.ffi_call(doubleCif, MSG_SEND, stack.malloc(16), arguments);
        }
    }

    private static FFIType struct(int doubles) {
        PointerBuffer elements = MemoryUtil.memAllocPointer(doubles + 1);

        for (int i = 0; i < doubles; i++) {
            elements.put(i, LibFFI.ffi_type_double);
        }

        elements.put(doubles, 0L);

        return FFIType.calloc().type(LibFFI.FFI_TYPE_STRUCT).elements(elements);
    }

    private static FFICIF prepare(FFIType returnType, FFIType... argumentTypes) {
        FFICIF cif = FFICIF.calloc();
        PointerBuffer types = MemoryUtil.memAllocPointer(argumentTypes.length);

        for (int i = 0; i < argumentTypes.length; i++) {
            types.put(i, argumentTypes[i]);
        }

        int status = LibFFI.ffi_prep_cif(cif, LibFFI.FFI_DEFAULT_ABI, returnType, types);

        if (status != LibFFI.FFI_OK) {
            throw new IllegalStateException("ffi_prep_cif failed with status " + status);
        }

        return cif;
    }
}
