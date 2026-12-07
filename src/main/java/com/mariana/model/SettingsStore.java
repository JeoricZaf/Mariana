package com.mariana.model;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/** Atomic, separate preference file; a trial never replaces the last confirmed display. */
public final class SettingsStore {
    private final Path path,trial;
    private String warning="";
    public SettingsStore(Path path){this.path=path;trial=path.resolveSibling(path.getFileName()+".trial");}
    public String warning(){return warning;}
    public Path path(){return path;}
    public boolean exists(){return Files.exists(path);}
    public GameSettings load(){GameSettings s=new GameSettings();if(Files.exists(path))try(InputStream in=Files.newInputStream(path)){Properties p=new Properties();p.load(in);s=GameSettings.from(p);}catch(Exception e){warning="Settings could not be read; using defaults. Your file is preserved.";}if(Files.exists(trial)){var d=s.display();s=s.withDisplay(new GameSettings.Display(false,d.windowWidth(),d.windowHeight(),d.monitor(),d.hz()));warning="Interrupted display trial: recovered in a safe window.";try{Files.delete(trial);}catch(IOException e){warning+=" Recovery marker could not be removed.";}}return s;}
    public void beginTrial() throws IOException {Files.createDirectories(path.toAbsolutePath().getParent());Files.writeString(trial,"Display trial pending; confirmed settings remain in the main file.");}
    public void endTrial() throws IOException {Files.deleteIfExists(trial);}
    public void save(GameSettings s) throws IOException {
        Path parent=path.toAbsolutePath().getParent();Files.createDirectories(parent);
        Path temp=Files.createTempFile(parent,"settings-",".tmp");
        try{try(OutputStream out=Files.newOutputStream(temp)){s.properties().store(out,"Mariana settings (separate from campaign)");}try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}
    }
}
