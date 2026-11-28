package dev.badmod.data;
import com.google.gson.*;
import java.nio.file.*;
import java.io.*;
public final class JsonFiles {
    public static final Gson GSON=new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    public static <T> T read(Path file,Class<T> type) throws IOException {
        try(var reader=Files.newBufferedReader(file)) { return GSON.fromJson(reader,type); }
    }
    public static void write(Path file,Object object) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temp=Files.createTempFile(file.toAbsolutePath().getParent(),"badmod-",".tmp");
        try {
            Files.writeString(temp,GSON.toJson(object));
            try { Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch(AtomicMoveNotSupportedException e) { Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
