package dev.pixelshop;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import net.minecraft.client.Minecraft;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

public final class PhotoStorage {
    static final long RESERVE=128L*1024*1024;

    static String normalize(String folder) {
        if(folder==null || folder.isBlank()) return "";
        try {
            var path=Path.of(folder);
            return path.isAbsolute()?path.normalize().toString():"";
        } catch(InvalidPathException e) { return ""; }
    }
    static Path directory(Options options) {
        return options.screenshotFolder.isEmpty()
            ? Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots")
            : Path.of(options.screenshotFolder);
    }
    public static File vanilla(File original) {
        var grade=Pixelshop.current;
        if(grade==null || grade.options.screenshotFolder.isEmpty()) return original;
        return directory(grade.options).toFile();
    }
    static boolean choose(Options options) throws IOException {
        var start=directory(options).toAbsolutePath();
        String selected=TinyFileDialogs.tinyfd_selectFolderDialog("pixelshop · Save screenshots in",start.toString());
        if(selected==null) return false;
        select(options,selected);
        return true;
    }
    static void select(Options options,String selected) throws IOException {
        String folder=normalize(selected);
        if(folder.isEmpty() || !Files.isDirectory(Path.of(folder)) || !Files.isWritable(Path.of(folder)))
            throw new IOException("Choose a writable folder");
        options.screenshotFolder=folder;
    }
    static void check(FileStore store,Path path) throws IOException {
        long free=store.getUsableSpace();
        if(free<RESERVE)
            throw new IOException("Low space on "+path.toAbsolutePath().getRoot()+" ("+(free>>20)+" MiB free). Change Screenshot folder");
    }
}
