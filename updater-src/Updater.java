package notebookrpg.updater;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;

/**
 * 공책 RPG modpack updater. Prism runs it as the instance's pre-launch command:
 *   "$INST_JAVA" -jar "$INST_MC_DIR/nrpg-updater.jar" "$INST_MC_DIR" <manifest url>
 *
 * The manifest is a UTF-8 text file, one entry per line (tab separated):
 *   file  <path in the game dir>  <sha512>  <size>  <download url>  [keep]
 * Files whose hash differs are downloaded (into a temp file, verified, then moved in place).
 * "keep" = install only if missing (settings the player may change).
 * Files this updater installed earlier that are no longer listed are deleted; nothing else is touched.
 * Offline / server down: shows a note and lets the game start with what is already installed.
 */
public final class Updater {
    static final String STATE = ".nrpg/installed.txt";

    record Entry(String path, String sha512, long size, String url, boolean keep) {}

    public static void main(String[] args) throws Exception {
        if (args.length < 2) { System.err.println("usage: <game dir> <manifest url>"); System.exit(2); }
        Path game = Paths.get(args[0]).toAbsolutePath().normalize();
        String manifestUrl = args[1];
        Ui ui = Ui.create();
        int code;
        try {
            code = run(game, manifestUrl, ui);
        } catch (Throwable t) {
            t.printStackTrace();
            ui.error("업데이트 중 오류가 났습니다:\n" + t);
            code = 1;
        }
        ui.close();
        System.exit(code);
    }

    static int run(Path game, String manifestUrl, Ui ui) throws Exception {
        HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15)).build();
        ui.status("모드팩 정보 확인 중…", 0);
        String text;
        try {
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(manifestUrl + (manifestUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis()))
                    .timeout(Duration.ofSeconds(20)).header("Cache-Control", "no-cache").build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
            text = r.body();
        } catch (Exception e) {
            System.out.println("[nrpg] manifest unavailable: " + e);
            ui.note("업데이트 서버에 연결하지 못했습니다. 지금 설치된 모드로 실행합니다.");
            return 0;
        }
        List<Entry> entries = parse(text);
        String packVersion = text.lines().filter(l -> l.startsWith("pack\t")).map(l -> l.substring(5).trim()).findFirst().orElse("?");
        System.out.println("[nrpg] pack " + packVersion + ", " + entries.size() + " files");

        // what to download
        List<Entry> todo = new ArrayList<>();
        for (Entry e : entries) {
            Path p = safe(game, e.path());
            if (Files.isRegularFile(p) && (e.keep() || (Files.size(p) == e.size() && sha512(p).equalsIgnoreCase(e.sha512())))) continue;
            todo.add(e);
        }
        long total = todo.stream().mapToLong(Entry::size).sum(), done = 0;
        for (Entry e : todo) {
            ui.status("받는 중: " + Paths.get(e.path()).getFileName(), total == 0 ? 0 : (int) (100 * done / total));
            download(http, e, safe(game, e.path()));
            done += e.size();
            System.out.println("[nrpg] updated " + e.path());
        }

        // remove files we installed before that are no longer in the pack
        Path state = game.resolve(STATE);
        Set<String> now = new LinkedHashSet<>();
        for (Entry e : entries) now.add(e.path());
        if (Files.isRegularFile(state)) {
            for (String old : Files.readAllLines(state, StandardCharsets.UTF_8)) {
                if (old.isBlank() || now.contains(old)) continue;
                Path p = safe(game, old);
                if (Files.deleteIfExists(p)) System.out.println("[nrpg] removed " + old);
            }
        }
        Files.createDirectories(state.getParent());
        Files.write(state, now, StandardCharsets.UTF_8);
        ui.status(todo.isEmpty() ? "최신 상태입니다 (모드팩 " + packVersion + ")" : "업데이트 완료 (모드팩 " + packVersion + ")", 100);
        Thread.sleep(todo.isEmpty() ? 300 : 900);
        return 0;
    }

    static List<Entry> parse(String text) {
        List<Entry> out = new ArrayList<>();
        for (String line : text.split("\\R")) {
            if (!line.startsWith("file\t")) continue;
            String[] f = line.split("\t");
            if (f.length < 5) throw new IllegalArgumentException("bad manifest line: " + line);
            out.add(new Entry(f[1], f[2], Long.parseLong(f[3]), f[4], f.length > 5 && f[5].equals("keep")));
        }
        return out;
    }

    /** a manifest path must stay inside the game dir */
    static Path safe(Path game, String rel) {
        Path p = game.resolve(rel).normalize();
        if (!p.startsWith(game) || rel.contains("..")) throw new SecurityException("path outside the game dir: " + rel);
        return p;
    }

    static void download(HttpClient http, Entry e, Path dest) throws Exception {
        Files.createDirectories(dest.getParent());
        Path tmp = dest.resolveSibling(dest.getFileName() + ".part");
        Exception last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpResponse<Path> r = http.send(HttpRequest.newBuilder(URI.create(e.url())).timeout(Duration.ofMinutes(5))
                        .header("User-Agent", "notebook-rpg-updater/1.0").build(), HttpResponse.BodyHandlers.ofFile(tmp));
                if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " " + e.url());
                String h = sha512(tmp);
                if (!h.equalsIgnoreCase(e.sha512())) throw new IOException("hash mismatch for " + e.path());
                Files.move(tmp, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (Exception ex) {
                last = ex;
                Files.deleteIfExists(tmp);
                System.out.println("[nrpg] retry " + attempt + " " + e.path() + ": " + ex);
            }
        }
        throw last;
    }

    static String sha512(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-512");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[1 << 16];
            for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
        }
        return HexFormat.of().formatHex(md.digest());
    }

    /** small progress window; falls back to the console when there is no display */
    static class Ui {
        JFrame frame; JLabel label; JProgressBar bar;

        static Ui create() {
            Ui u = new Ui();
            if (GraphicsEnvironment.isHeadless()) return u;
            try {
                SwingUtilities.invokeAndWait(() -> {
                    u.frame = new JFrame("공책 RPG 업데이트");
                    u.label = new JLabel("준비 중…");
                    u.bar = new JProgressBar(0, 100);
                    JPanel p = new JPanel(new BorderLayout(8, 8));
                    p.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
                    p.add(u.label, BorderLayout.NORTH); p.add(u.bar, BorderLayout.CENTER);
                    u.frame.setContentPane(p); u.frame.setSize(420, 110); u.frame.setLocationRelativeTo(null);
                    u.frame.setResizable(false); u.frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
                    u.frame.setVisible(true);
                });
            } catch (Exception ignored) { u.frame = null; }
            return u;
        }

        void status(String s, int pct) {
            if (frame == null) System.out.println("[nrpg] " + s);   // the launcher log is not always UTF-8: English lines are printed by run()
            if (frame != null) SwingUtilities.invokeLater(() -> { label.setText(s); bar.setValue(pct); });
        }

        void note(String s) {
            if (frame == null) System.out.println("[nrpg] " + s);
            if (frame != null) { status(s, 100); try { Thread.sleep(2500); } catch (InterruptedException ignored) {} }
        }

        void error(String s) {
            System.err.println("[nrpg] update failed");
            if (frame != null) JOptionPane.showMessageDialog(frame, s, "공책 RPG 업데이트", JOptionPane.ERROR_MESSAGE);
        }

        void close() { if (frame != null) SwingUtilities.invokeLater(frame::dispose); }
    }
}
