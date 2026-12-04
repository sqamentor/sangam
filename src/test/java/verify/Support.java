package verify;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** Shared helpers: plain engine construction, environment banner, a per-test log file. No OneIFMS code. */
final class Support {

    private Support() {}

    /** Flowable-documented standalone in-memory configuration, defaults only (optionally async executor on). */
    static ProcessEngineConfiguration defaultConfig(boolean asyncExecutorOn) {
        ProcessEngineConfiguration cfg = ProcessEngineConfiguration.createStandaloneInMemProcessEngineConfiguration();
        if (asyncExecutorOn) {
            cfg.setAsyncExecutorActivate(true);
        }
        return cfg;
    }

    static String describe(ProcessEngineConfiguration cfg) {
        return "config=" + cfg.getClass().getName()
                + " jdbcUrl=" + cfg.getJdbcUrl()
                + " jdbcDriver=" + cfg.getJdbcDriver()
                + " databaseSchemaUpdate=" + cfg.getDatabaseSchemaUpdate()
                + " asyncExecutorActivate=" + cfg.isAsyncExecutorActivate()
                + " enableSafeBpmnXml=" + ((org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl) cfg).isEnableSafeBpmnXml();
    }

    static byte[] fixture(String path) {
        try (InputStream in = Support.class.getResourceAsStream("/fixtures/" + path)) {
            if (in == null) throw new IllegalStateException("missing fixture " + path);
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String sha256(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static String stack(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    static String causeChain(Throwable t) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Throwable c = t; c != null && i < 12; c = c.getCause(), i++) {
            sb.append("  [").append(i).append("] ").append(c.getClass().getName()).append(": ")
              .append(String.valueOf(c.getMessage()).replace('\n', ' ')).append('\n');
        }
        return sb.toString();
    }

    /** Tees System.err (where slf4j-simple writes the engine log) so a test can see errors the engine only logs. */
    static final java.io.ByteArrayOutputStream ERR = new java.io.ByteArrayOutputStream();
    static {
        java.io.PrintStream orig = System.err;
        System.setErr(new java.io.PrintStream(new java.io.OutputStream() {
            @Override public void write(int b) { orig.write(b); synchronized (ERR) { ERR.write(b); } }
            @Override public void write(byte[] b, int o, int l) { orig.write(b, o, l); synchronized (ERR) { ERR.write(b, o, l); } }
        }, true));
    }

    static String takeErr() {
        synchronized (ERR) {
            String s = ERR.toString(StandardCharsets.UTF_8);
            ERR.reset();
            return s;
        }
    }

    static String threadDump() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread th = e.getKey();
            if (th.isDaemon() && !th.getName().startsWith("junit") && !th.getName().contains("flowable")) continue;
            sb.append('"').append(th.getName()).append("\" state=").append(th.getState()).append('\n');
            StackTraceElement[] st = e.getValue();
            for (int i = 0; i < Math.min(st.length, 40); i++) sb.append("    at ").append(st[i]).append('\n');
        }
        return sb.toString();
    }

    /** Writes to stdout (captured by surefire) and to logs/&lt;name&gt;-flowable-&lt;version&gt;.txt. */
    static final class Log implements AutoCloseable {
        private final List<String> lines = new ArrayList<>();
        private final Path file;

        Log(String name) {
            String v = flowableVersion().split(" ")[0];
            this.file = Path.of("logs", name + "-flowable-" + v + ".txt");
            line("=== " + name + " ===");
            line("time=" + OffsetDateTime.now());
            line("java.version=" + System.getProperty("java.version") + " java.vendor=" + System.getProperty("java.vendor")
                    + " java.home=" + System.getProperty("java.home"));
            line("flowable.version(engine jar)=" + v + " (pom property=" + System.getProperty("verify.flowable.version") + ")");
            line("h2.version=" + org.h2.engine.Constants.FULL_VERSION);
        }

        void line(String s) {
            System.out.println(s);
            lines.add(s);
        }

        void flush() {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void close() {
            flush();
        }
    }

    static String flowableVersion() {
        // read at run time from the jar actually on the class path (ProcessEngine.VERSION is a compile-time constant
        // and would be inlined into these classes, which is wrong when the version is switched with -Dflowable.version)
        try (InputStream in = ProcessEngine.class.getResourceAsStream("/META-INF/maven/org.flowable/flowable-engine/pom.properties")) {
            java.util.Properties p = new java.util.Properties();
            p.load(in);
            return p.getProperty("version") + " (jar " + ProcessEngine.class.getProtectionDomain().getCodeSource().getLocation().getPath()
                    .replaceAll(".*/", "") + ")";
        } catch (Exception e) {
            return "unknown(" + e + ")";
        }
    }
}
