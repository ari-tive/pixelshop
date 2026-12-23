package dev.pixelshop;

import java.nio.file.Path;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;

final class PortFiles {
    static String choose(Path start,boolean folder) throws java.io.IOException {
        var result=new java.util.concurrent.atomic.AtomicReference<String>();
        try {
            SwingUtilities.invokeAndWait(()->{
                var dialog=new JFileChooser(start.toFile());
                dialog.setFileSelectionMode(folder?JFileChooser.DIRECTORIES_ONLY:JFileChooser.FILES_ONLY);
                if(dialog.showOpenDialog(null)==JFileChooser.APPROVE_OPTION)
                    result.set(dialog.getSelectedFile().getAbsolutePath());
            });
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch(java.lang.reflect.InvocationTargetException e) {
            throw new java.io.IOException("File picker unavailable",e);
        }
        return result.get();
    }
    static void open(Path path) throws java.io.IOException {
        java.awt.Desktop.getDesktop().open(path.toFile());
    }
}
