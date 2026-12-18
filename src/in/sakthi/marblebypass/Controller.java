package in.sakthi.marblebypass;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

final class Controller {
    enum Action { CHECK, ENABLE, RESUME, TOGGLE }
    interface Callback { void done(Result result); }
    static class Result {
        final int mode;
        final String domain, message;
        Result(int mode, String domain, String message) {
            this.mode = mode; this.domain = domain; this.message = message;
        }
        Result(String error) { this(Policy.UNKNOWN, "", error); }
    }
    static final AtomicBoolean busy = new AtomicBoolean();
    private static final ExecutorService io = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());
    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("consent", Context.MODE_PRIVATE);
    }
    static boolean ready(Context c) {
        return prefs(c).getBoolean("checked", false);
    }
    static boolean locked(Context c) {
        return c.getSystemService(KeyguardManager.class).isDeviceLocked();
    }
    static boolean supported() { return Policy.supports(Build.DEVICE); }

    static void run(Context context, Action action, Callback callback) {
        Context app = context.getApplicationContext();
        if (!busy.compareAndSet(false, true)) {
            callback.done(new Result("Another check is running. Try again."));
            return;
        }
        io.execute(() -> {
            Result r;
            try {
                r = perform(app, action);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                r = new Result("Interrupted. Check the state again.");
            } catch (Exception e) {
                r = new Result("Could not verify charging. Check root access and refresh.");
            }
            Result result = r;
            main.post(() -> {
                busy.set(false);
                callback.done(result);
            });
        });
    }
    private static Result perform(Context c, Action a) throws Exception {
        if (!supported()) return new Result("Only POCO F5 / Redmi Note 12 Turbo (marble) is supported.");
        if (locked(c)) return new Result("Unlock your phone first.");
        if (a != Action.CHECK && !ready(c)) return new Result("Check access in Marble Bypass first.");
        Result before = command(Policy.STATUS, true);
        if (before.mode == Policy.UNKNOWN) return before;
        if (a == Action.CHECK) {
            prefs(c).edit().putBoolean("checked", true).apply();
            return before;
        }
        boolean enable = a == Action.ENABLE || (a == Action.TOGGLE && before.mode == Policy.NORMAL);
        if (enable && before.mode != Policy.NORMAL) return new Result("Bypass already requested. Refresh.");
        if (locked(c)) return new Result("Unlock your phone first.");
        Result write = command(enable ? Policy.ENABLE : Policy.RESUME, false);
        if (write.message.length() != 0) return write;
        int wanted = enable ? Policy.BYPASS : Policy.NORMAL;
        for (int i=0; i<3; i++) {
            SystemClock.sleep(i==0 ? 450 : 850);
            Result after = command(Policy.STATUS, true);
            if (after.mode == wanted) return after;
            if (after.mode == Policy.UNKNOWN) break;
        }
        return new Result("Write sent, but the state was not confirmed. Check again or resume charging.");
    }
    private static Result command(String fixedCommand, boolean read) throws IOException, InterruptedException {
        Process p = new ProcessBuilder("su", "-c", fixedCommand)
            .redirectErrorStream(true).start();
        try {
            p.getOutputStream().close();
            if (!p.waitFor(read ? 20 : 6, TimeUnit.SECONDS))
                return new Result("Root request timed out. Check the state again.");
            if (p.exitValue()!=0) return new Result(Policy.explain(p.exitValue()));
            if (!read) return new Result(Policy.UNKNOWN, "", "");
            byte[] buf = new byte[512];
            int n=0, k;
            InputStream in = p.getInputStream();
            while (n<buf.length && (k=in.read(buf,n,buf.length-n))>0) n+=k;
            String line = new String(buf,0,n,StandardCharsets.US_ASCII).trim();
            if (n==buf.length || !line.matches("MB [02] u:r:[a-zA-Z0-9_]+:s0(:[a-zA-Z0-9_,.-]+)?"))
                return new Result("Unexpected response. Check the node in Termux.");
            return new Result(line.charAt(3)-'0',line.substring(5),"");
        } finally {
            if (p.isAlive()) p.destroyForcibly();
            p.getInputStream().close();
            p.getErrorStream().close();
        }
    }
}
