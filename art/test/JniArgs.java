// Native calls whose arguments spill onto the stack. Apple's arm64 ABI packs
// stack arguments at their natural size (AAPCS64 gives each an 8-byte slot),
// which ART's generic JNI trampoline must follow. Exits with the failure count.
public class JniArgs {
    static native long sumInts(int a, int b, int c, int d, int e, int f, int g, int h, int i, int j);
    static native double sumDoubles(double a, double b, double c, double d, double e, double f,
                                    double g, double h, double i, double j);
    static native long sumBytes(byte a, byte b, byte c, byte d, byte e, byte f, byte g, byte h,
                                byte i, byte j);
    // Six ints fill x2..x7 (after JNIEnv*, jclass); the rest go to the stack with mixed sizes.
    static native long mixed(int a, int b, int c, int d, int e, int f,
                             byte g, short h, int i, long j, char k, boolean l);
    // Eight floats fill s0..s7; the rest go to the stack (float 4 bytes, double 8).
    static native double mixedFloats(float a, float b, float c, float d, float e, float f,
                                     float g, float h, float i, double j, float k);

    private static int failures = 0;

    private static void expect(String name, String got, String want) {
        boolean ok = got.equals(want);
        if (!ok) failures++;
        System.out.println((ok ? "ok " : "FAIL ") + name + " = " + got
                + (ok ? "" : " (want " + want + ")"));
    }

    public static void main(String[] args) {
        System.load(args[0]);
        expect("ints", Long.toString(sumInts(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)), "55");
        expect("doubles", Double.toString(sumDoubles(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)), "55.0");
        expect("bytes", Long.toString(sumBytes((byte) 1, (byte) 2, (byte) 3, (byte) 4, (byte) 5,
                (byte) 6, (byte) 7, (byte) 8, (byte) 9, (byte) -10)), "35");
        // 1+2+3+4+5+6 - 7 + 300 + 70000 + 5000000000 + 'A'(65) + true(1)
        expect("mixed", Long.toString(mixed(1, 2, 3, 4, 5, 6, (byte) -7, (short) 300, 70000,
                5000000000L, 'A', true)), "5000070380");
        // 1+..+8 + 9.5 + 10.25 + 11
        expect("mixedFloats",
                Double.toString(mixedFloats(1, 2, 3, 4, 5, 6, 7, 8, 9.5f, 10.25, 11)), "66.75");
        System.exit(failures);
    }
}
