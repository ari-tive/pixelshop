package dev.pixelshop;

import java.nio.file.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

final class FileAudit {
    static void check(boolean ok,String label) {
        if(!ok) throw new AssertionError(label);
    }
    static void run() throws Exception {
        var grade=new Grade();
        var o=grade.options;
        o.professional=true;
        for(int i=0;i<160;i++) {
            var c=Grade.controls.get(i);
            grade.set(i,c.max());
            check(grade.values[i]<=c.max(),"Maximum "+i);
            grade.set(i,c.min());
            check(grade.values[i]>=c.min(),"Minimum "+i);
            grade.set(i,c.start());
        }
        for(int k:new int[]{4,8,32}) {
            grade.resolution=k;
            check(o.width(grade)==k*960 && o.height(grade)==k*540,"Output "+k);
        }
        grade.resolution=4;
        if(!Options.LITE) {
            o.customWidth=1008; o.customHeight=503;
            int[] heights={567,1008,756,432,1792,503};
            for(int i=0;i<6;i++) {o.ratio=i;check(o.height(grade)==heights[i],"Aspect "+i);}
            var name="audit-"+System.nanoTime();
            grade.set(10,48);grade.fx[15]=53;grade.lut="Glacier";
            Library.save(name,grade);
            try {
                var read=Library.read(name);
                check(Arrays.equals(read.values,grade.values) && Arrays.equals(read.fx,grade.fx) && read.lut.equals(grade.lut),"Recipe");
                try {Library.save(name,grade); throw new AssertionError("Preset overwrite");}
                catch(FileAlreadyExistsException expected) {}
                Library.save(name+" copy",read);
                Files.move(Library.file(name+" copy"),Library.file(name+" renamed"));
                check(Library.read(name+" renamed").values[10]==48,"Rename");
            } finally {
                Files.deleteIfExists(Library.file(name));
                Files.deleteIfExists(Library.file(name+" copy"));
                Files.deleteIfExists(Library.file(name+" renamed"));
            }
            System.out.println("AUDIT recipe and ratios passed");
        }
        var dir=Files.createTempDirectory(Path.of("."),"pixelshop-check-");
        try {
            var path=dir.resolve("pixelshop_test.png");
            var blank=new BufferedImage(800,500,BufferedImage.TYPE_INT_RGB);
            ImageIO.write(blank,"png",path.toFile());
            var fields=new LinkedHashMap<String,String>();
            for(String key:Options.fields) fields.put(key,"example");
            Files.writeString(Feedback.side(path),Grade.gson.toJson(fields));
            for(String key:Options.fields) {
                o.hidden.clear();o.hidden.addAll(fields.keySet());o.hidden.remove(key);
                var single=Feedback.bitmap(800,500,fields,grade);
                check(single!=null && single.getHeight()==45,"Field "+key);
            }
            o.hidden.clear();
            for(var theme:Appearance.values()) for(int corner=0;corner<4;corner++) {
                grade.appearance=theme;o.corner=corner;
                var image=new BufferedImage(800,500,BufferedImage.TYPE_INT_RGB);
                Feedback.stamp(image,fields,grade);
                for(int i=0;i<4;i++) {
                    boolean painted=(image.getRGB((i&1)==0?740:60,i<2?40:460)&0xffffff)!=0;
                    check(painted==(i==corner),theme+" corner "+corner);
                }
            }
            var photo=Photos.list(dir).getFirst();
            try {photo.rename("../escape");throw new AssertionError("Invalid name");}
            catch(java.io.IOException expected) {}
            var dest=photo.rename("renamed");
            check(!Feedback.read(dest).isEmpty() && !Files.exists(Feedback.side(path)),"Metadata rename");
            if(!Options.LITE) {
                o.watermark="photo test";
                for(int format=0;format<=2;format++) {
                    o.format=format;
                    try {
                        var processed=Output.finish(dest,grade,800,500);
                        check(Files.size(processed)>100,"Output format "+format);
                        if(format==2) check(new String(Files.readAllBytes(processed),8,4).equals("WEBP"),"WebP header");
                        else check(ImageIO.read(processed.toFile()).getWidth()==800,"Output width");
                        System.out.println("AUDIT export format "+format+" passed");
                    } catch(java.io.IOException e) {
                        if(format!=2) throw e;
                        System.out.println("AUDIT WebP unavailable "+e);
                    }
                }
                grade.fx[2]=grade.fx[3]=grade.fx[4]=0;
                o.transparent=true;
                var keyed=new BufferedImage(100,100,BufferedImage.TYPE_INT_ARGB);
                keyed.setRGB(0,0,0xff000000);keyed.setRGB(1,0,0xffccff33);
                Output.decorate(keyed,grade);
                check(keyed.getRGB(0,0)==0 && keyed.getRGB(1,0)==0xffccff33,"Transparency");
            }
            Photos.list(dir).stream().filter(e->e.path().equals(dest)).findFirst().orElseThrow().delete();
            check(!Files.exists(dest) && !Files.exists(Feedback.side(dest)),"Delete");
            System.out.println("AUDIT fields, corners, gallery rename and delete passed");
            int w=7680,h=4608;
            try(var png=new Png(path,w,h)) {
                var rows=new byte[w*3*64];
                for(int y=0;y<h;y+=64) png.rows(rows,64);
            }
            Files.writeString(Feedback.side(path),Grade.gson.toJson(fields));
            var large=Photos.list(dir).stream().filter(e->e.path().equals(path)).findFirst().orElseThrow();
            var out=Export.copy(large,grade,true);
            check(Files.size(out)>Files.size(path),"Streaming card");
            System.out.println("AUDIT 35 MP streaming export passed");
        } finally {
            try(var entries=Files.list(dir)) {for(var file:entries.toList()) Files.deleteIfExists(file);}
            Files.delete(dir);
        }
    }
}
