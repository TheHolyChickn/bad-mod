package dev.badmod.client;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.concurrent.*;
import java.util.zip.*;

/** Bounded, opt-in local capture. All disk I/O is ordered on one background worker. */
public final class CaptureSession {
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    private final ExecutorService io=Executors.newSingleThreadExecutor(r -> {
        Thread t=new Thread(r,"badmod-capture-writer");t.setDaemon(true);return t;
    });
    private Path directory;
    private boolean recording;
    private boolean exporting;
    private int count;
    private int messages;
    private long started;
    private long bytes;
    private long nextPoll;
    private Screen lastScreen;
    private String lastPayload="";
    private volatile String ioError;
    private String status="Ready. No recording active.";

    public boolean recording() { return recording; }
    public String status() { return status; }
    public void start() {
        if (recording) { BadModClient.say("Already recording.");return; }
        if (exporting) { BadModClient.say("Wait for the previous export to finish.");return; }
        String name=DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC).format(Instant.now());
        directory=FabricLoader.getInstance().getGameDir().resolve("badmod-debug").resolve(name);
        count=0;messages=0;bytes=0;lastScreen=null;lastPayload="";ioError=null;
        started=System.currentTimeMillis();nextPoll=0;recording=true;
        status="Recording menus (0 snapshots)";
        BadModClient.say("Recording menu data locally. Browse Croesus, then /badmod capture stop. Auto-stops after 10 minutes.");
    }
    public void tick(Minecraft mc) {
        if (!recording) return;
        if (ioError!=null) { BadModClient.say("Capture write failed: "+ioError);stop();return; }
        if (mc.getConnection()==null || System.currentTimeMillis()-started>600_000) { stop();return; }
        if (System.currentTimeMillis()<nextPoll) return;
        nextPoll=System.currentTimeMillis()+500;
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) { lastScreen=null;lastPayload="";return; }
        try {
            String payload=JSON.toJson(MenuSnapshot.read(screen));
            if (screen==lastScreen && payload.equals(lastPayload)) return;
            lastScreen=screen;lastPayload=payload;
            if (count>=300 || bytes+payload.length()>32_000_000) { stop();return; }
            JsonObject envelope=new JsonObject();
            envelope.addProperty("formatVersion",1);
            envelope.addProperty("capturedAt",Instant.now().toString());
            envelope.addProperty("minecraftVersion","26.2");
            envelope.add("menu",JsonParser.parseString(payload));
            write(String.format("menu-%04d.json",++count),JSON.toJson(envelope));
            bytes+=payload.length();
            status="Recording menus ("+count+" snapshots)";
        } catch (RuntimeException e) {
            recording=false;status="Capture failed; see latest.log";
            BadModClient.LOG.error("Capture failed",e);
            BadModClient.say(status+". Existing files are in badmod-debug.");
        }
    }
    public void gameMessage(String text, boolean overlay) {
        if (!recording || overlay || messages>=200 || text.contains("[Bad Mod]")) return;
        // Retain only relevant server feedback, never arbitrary general chat history.
        if (!text.toLowerCase(java.util.Locale.ROOT).matches("(?s).*(chest|claimed|purchased|bought|essence).*")) return;
        JsonObject data=new JsonObject();data.addProperty("at",Instant.now().toString());data.addProperty("message",text);
        write(String.format("feedback-%04d.json",++messages),JSON.toJson(data));
    }
    private void write(String filename,String content) {
        Path destination=directory.resolve(filename);
        io.submit(() -> {
            try {
                Files.createDirectories(destination.getParent());
                Files.writeString(destination,content,StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            } catch (IOException e) { ioError=e.toString();BadModClient.LOG.error("Capture write failed",e); }
        });
    }
    public void stop() {
        if (!recording) { BadModClient.say(exporting ? "Export in progress." : status);return; }
        recording=false;exporting=true;status="Exporting "+count+" snapshots...";
        Path folder=directory;
        int snapshotCount=count;
        io.submit(() -> {
            try {
                Files.createDirectories(folder);
                Files.writeString(folder.resolve("README.txt"),
                    "Bad Mod 0.2.1-alpha diagnostic capture. Menu items exclude player inventory.\n"
                    +"Includes raw item components, lore, candidate parsing, and selected server feedback.\n"
                    +"Names/UUIDs embedded in items or server feedback may be present. No account token or API key is collected.\n"
                    +"Snapshot count: "+snapshotCount+"\n"
                    +"Write error: "+(ioError==null ? "none" : ioError)+"\n");
                Path zip=folder.resolveSibling(folder.getFileName()+".zip");
                try (ZipOutputStream stream=new ZipOutputStream(Files.newOutputStream(zip));var files=Files.list(folder)) {
                    for (Path file:files.sorted().toList()) {
                        stream.putNextEntry(new ZipEntry(file.getFileName().toString()));
                        Files.copy(file,stream);stream.closeEntry();
                    }
                }
                Minecraft.getInstance().execute(() -> {
                    exporting=false;
                    status="Saved "+snapshotCount+" snapshots to badmod-debug/"+zip.getFileName();
                    BadModClient.say(status);
                });
            } catch (IOException e) {
                BadModClient.LOG.error("Export failed",e);
                Minecraft.getInstance().execute(() -> {
                    exporting=false;status="ZIP export failed; raw captures remain in badmod-debug.";BadModClient.say(status);
                });
            }
        });
    }
}
