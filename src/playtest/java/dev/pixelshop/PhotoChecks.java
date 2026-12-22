package dev.pixelshop;

import java.io.IOException;
import java.nio.file.*;

public final class PhotoChecks {
    public static void main(String[] args) throws IOException {
        Path directory=Files.createTempDirectory("pixelshop-test-");
        Path first=Files.createFile(directory.resolve("first.png"));
        Path second=Files.createFile(directory.resolve("second.png"));
        Path ignored=Files.createFile(directory.resolve("pending.png.part"));
        var items=Photos.list(directory);
        if(items.size()!=2) throw new AssertionError("Filtering failed");
        var original=items.stream().filter(item->item.path().equals(first)).findFirst().orElseThrow();
        for(String name:new String[]{"../escape","second.PNG","bad:name","NUL","",".png"}) {
            try {
                original.rename(name);
                throw new AssertionError("Accepted "+name);
            } catch(IOException expected) {}
        }
        Path renamed=original.rename("Sunrise.png");
        if(Files.exists(first) || !Files.exists(renamed)) throw new AssertionError("Rename failed");
        var entry=Photos.list(directory).stream().filter(item->item.path().equals(renamed)).findFirst().orElseThrow();
        Files.writeString(renamed,"changed");
        try {
            entry.delete();
            throw new AssertionError("Deleted a changed file");
        } catch(IOException expected) {}
        for(var item:Photos.list(directory)) item.delete();
        if(Files.exists(second) || Files.exists(renamed)) throw new AssertionError("Delete failed");
        Files.delete(ignored);
        Files.delete(directory);
        if(args.length>0) for(var item:Photos.list(Path.of(args[0]))) {
            var picture=Photos.read(item);
            if(picture.image().getWidth()>1920 || picture.image().getHeight()>1080)
                throw new AssertionError("Preview exceeds display limit");
            System.out.println(item.name()+" -> "+picture.image().getWidth()+" x "+picture.image().getHeight());
        }
        System.out.println("Photo checks passed");
    }
}
