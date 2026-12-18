package in.sakthi.marblebypass;

/** No runtime input is ever used to construct a privileged command. */
final class Policy {
    static final int UNKNOWN = -1, NORMAL = 0, BYPASS = 2;
    private static final String NODE = "/sys/class/qcom-battery/smart_chg";
    private static final String CHECK =
        "export PATH=/system/bin; " +
        "[ \"$(/system/bin/id -u)\" = 0 ] || exit 41; " +
        "[ \"$(/system/bin/getenforce)\" = Enforcing ] || exit 42; " +
        "[ -f " + NODE + " ] && [ ! -L " + NODE + " ] || exit 43; " +
        "label=$(/system/bin/ls -Zd " + NODE + ") || exit 44; " +
        "case \"$label\" in u:object_r:vendor_sysfs_battery_supply:s0' '*) ;; *) exit 44 ;; esac; " +
        "domain=$(/system/bin/id -Z) || exit 45; " +
        "case \"$domain\" in u:r:*:s0*) ;; *) exit 45 ;; esac; ";
    private static final String READ =
        "v=$(/system/bin/cat " + NODE + ") || exit 46; " +
        "case \"$v\" in 0|2) ;; *) exit 47 ;; esac; ";
    private static final String REPORT = "printf 'MB %s %s\\n' \"$v\" \"$domain\"";
    static final String STATUS = CHECK + READ + REPORT;
    static final String ENABLE = CHECK + READ +
        "[ \"$v\" = 0 ] || exit 48; " +
        "[ \"$(/system/bin/cat /sys/class/power_supply/usb/online)\" = 1 ] || exit 49; " +
        "echo 3 > " + NODE + " || exit 50";
    static final String RESUME = CHECK + READ +
        "echo 2 > " + NODE + " || exit 50";

    static boolean supports(String device) {
        return "marble".equals(device) || "marblein".equals(device);
    }
    static String explain(int code) {
        switch (code) {
            case 42: return "SELinux must be enforcing. No policy was changed.";
            case 43: return "Charging control unavailable on this kernel.";
            case 44: return "Unexpected or unreadable SELinux label. Check the node in Termux.";
            case 45: return "Could not verify the root process context.";
            case 46: return "Cannot read smart_chg. Check root access.";
            case 47: return "Unrecognised charging flags. Controls locked.";
            case 48: return "The charging state changed. Check again.";
            case 49: return "USB power must be online to enable bypass.";
            case 50: return "Write failed. Check the charging state.";
            default: return "Root command failed. Check KernelSU access.";
        }
    }
}
