package com.fifthtide.platform;

import com.fifthtide.render.WorldView;
import com.fifthtide.ui.GameHud;
import com.fifthtide.model.GameSettings;
import java.nio.IntBuffer;
import java.nio.file.Path;

/** Window, GPU and capture seam; coordinator and domain do not select GPU APIs. */
public interface GamePlatform {
    WorldView createWorld(); GameHud createHud();
    long window(); String renderer(); String vendor(); String version();
    void beforeHud(); default void present() { }
    void capture(Path target)throws Exception;
    void viewport(IntBuffer target);
    int maxSamples();int actualSamples();int maxAnisotropy();
    default boolean supportsSamples(int count){return count<=maxSamples();}
    void positionWindow(int x,int y);
    default boolean supports(GameSettings.Key key){return true;}
    default boolean preserveDesiredQuality(){return false;}
    default String limitation(){return "";}
}
