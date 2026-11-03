package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import com.fifthtide.model.GameSettings;
import com.fifthtide.ui.HudCanvas;
import java.util.List;

/** Gameplay-facing presentation contract, independent of a GPU API. */
public interface WorldView extends Disposable {
    record WaterSample(String name,float x,float z,float height) { }
    record Diagnostics(long frame,float time,List<Float> matrix,List<WaterSample> samples,List<Float> cameraPosition,List<Float> cameraDirection,Boolean castClear,List<Float> castOrigin,List<Float> castDirection,List<Float> castEnd) {
        public Diagnostics{matrix=List.copyOf(matrix);samples=List.copyOf(samples);cameraPosition=List.copyOf(cameraPosition);cameraDirection=List.copyOf(cameraDirection);if(castOrigin!=null)castOrigin=List.copyOf(castOrigin);if(castDirection!=null)castDirection=List.copyOf(castDirection);if(castEnd!=null)castEnd=List.copyOf(castEnd);}
    }
    void render(PerspectiveCamera camera,SceneState state,float dt);
    /** A load/retry/scenario/player-camera discontinuity must not reuse temporal history. */
    default void resetHistory(){}
    void resize(int width,int height); void configure(GameSettings settings);
    void setDebugEnabled(boolean enabled); void setDebugOverlays(boolean spatial,boolean water,boolean fishing);
    Diagnostics diagnostics();
    Vector3 worldViewDirection(PerspectiveCamera camera,Vector3 out);
    void aimAtWater(PerspectiveCamera camera,float x,float z,float above,Vector3 out);
    boolean clearCastAim(PerspectiveCamera camera);
    default boolean waterQueriesAvailable(){return true;}
    HudCanvas.Image toolIcon(int tool,int rodLevel);
}
