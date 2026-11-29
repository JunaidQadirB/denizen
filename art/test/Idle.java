// Prints "idle" and sleeps for args[0] milliseconds: the footprint check
// samples the CPU time of a VM that has nothing to do.
public class Idle {
    public static void main(String[] args) throws Exception {
        System.out.println("idle");
        System.out.flush();
        Thread.sleep(Long.parseLong(args[0]));
    }
}
