package dev.pixelshop;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageInputStream;

final class Photos {
    record Entry(Path path, BasicFileAttributes attributes) {
        String name() { return path.getFileName().toString(); }
        String stem() { return name().substring(0,name().length()-4); }
        long modified() { return attributes.lastModifiedTime().toMillis(); }
        void verify() throws IOException {
            var now=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(!now.isRegularFile() || now.size()!=attributes.size() ||
               !Objects.equals(now.fileKey(),attributes.fileKey()) ||
               !now.lastModifiedTime().equals(attributes.lastModifiedTime()))
                throw new IOException("File changed. Refresh the gallery.");
        }
        Path rename(String value) throws IOException {
            String base=value.strip();
            if(base.toLowerCase(Locale.ROOT).endsWith(".png")) base=base.substring(0,base.length()-4);
            if(base.isBlank() || base.endsWith(".") || base.endsWith(" ") || base.length()>180 ||
                base.chars().anyMatch(c -> c<32 || "<>:\"/\\|?*".indexOf(c)>=0) ||
                base.matches("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?"))
                throw new IOException("Choose a valid file name.");
            Path destination=path.resolveSibling(base+".png");
            verify();
            if(destination.getFileName().toString().equals(name())) return path;
            if(Files.exists(destination,LinkOption.NOFOLLOW_LINKS)) throw new IOException("Name already in use.");
            var side=Feedback.side(path);
            if(Files.exists(Feedback.side(destination))) throw new IOException("Details already exist");
            boolean move=!Feedback.read(path).isEmpty();
            if(move) Files.move(side,Feedback.side(destination));
            try { return Files.move(path,destination); }
            catch(IOException ex) { if(move) Files.move(Feedback.side(destination),side); throw ex; }
        }
        void delete() throws IOException {
            verify();
            Files.delete(path);
            if(!Feedback.read(path).isEmpty()) Files.delete(Feedback.side(path));
        }
    }
    record Picture(BufferedImage image,int width,int height) {}
    static List<Entry> list(Path directory) throws IOException {
        List<Entry> photos=new ArrayList<>();
        Files.createDirectories(directory);
        try(var stream=Files.newDirectoryStream(directory)) {
            for(Path path:stream) {
                if(!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) continue;
                try {
                    var attrs=Files.readAttributes(path,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                    if(attrs.isRegularFile()) photos.add(new Entry(path,attrs));
                } catch(NoSuchFileException ignored) {}
            }
        }
        photos.sort(Comparator.comparingLong(Entry::modified).reversed().thenComparing(Entry::name));
        return photos;
    }
    static Picture read(Entry photo) throws IOException {
        photo.verify();
        int extreme=ExtremePng.width(photo.path());
        if(extreme>0) return ExtremePng.preview(photo.path(),extreme);
        var reader=ImageIO.getImageReadersByFormatName("png").next();
        try(var input=new FileImageInputStream(photo.path().toFile())) {
            reader.setInput(input,true,true);
            int w=reader.getWidth(0),h=reader.getHeight(0);
            if(w<1 || h<1 || w>65536 || h>65536 || (long)w*h>1_000_000_000)
                throw new IOException("Unsupported image dimensions");
            var params=reader.getDefaultReadParam();
            int scale=Math.max(Math.ceilDiv(w,1920),Math.ceilDiv(h,1080));
            params.setSourceSubsampling(scale,scale,0,0);
            return new Picture(reader.read(0,params),w,h);
        } finally { reader.dispose(); }
    }
}
