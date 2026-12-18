package in.sakthi.marblebypass;
public class Dump {
    public static void main(String[] args) {
        if (!Policy.supports("marble") || !Policy.supports("marblein") || Policy.supports("other")) throw new AssertionError();
        System.out.println(Policy.STATUS);
        System.out.println(Policy.ENABLE);
        System.out.println(Policy.RESUME);
    }
}
