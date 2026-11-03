package com.fifthtide.platform;

import com.badlogic.gdx.*;
import com.badlogic.gdx.input.NativeInputConfiguration;
import java.util.*;
import org.lwjgl.glfw.*;
import static org.lwjgl.glfw.GLFW.*;

/** GLFW events translated once into LibGDX semantics; edges survive until the next game frame. */
public final class GlfwGameInput extends AbstractInput implements AutoCloseable {
    private final long window;
    private final ArrayDeque<Runnable> events=new ArrayDeque<>();
    private final boolean[] buttons=new boolean[8],justButtons=new boolean[8];
    private InputProcessor processor;
    private java.util.function.Consumer<Boolean> focusListener=focused->{};
    public void focusListener(java.util.function.Consumer<Boolean> listener){focusListener=listener;}
    private int x,y,dx,dy;private boolean touched,captured;private long eventTime;
    private final GLFWKeyCallback keyCallback;
    private final GLFWCharCallback charCallback;
    private final GLFWMouseButtonCallback buttonCallback;
    private final GLFWCursorPosCallback cursorCallback;
    private final GLFWScrollCallback scrollCallback;
    private final GLFWWindowFocusCallback focusCallback;
    public GlfwGameInput(long window){this.window=window;
        keyCallback=GLFWKeyCallback.create((w,key,scan,action,mods)->events.add(()->key(key,action)));glfwSetKeyCallback(window,keyCallback);
        charCallback=GLFWCharCallback.create((w,code)->events.add(()->{eventTime=System.nanoTime();if(processor!=null)for(char c:Character.toChars(code))processor.keyTyped(c);}));glfwSetCharCallback(window,charCallback);
        buttonCallback=GLFWMouseButtonCallback.create((w,button,action,mods)->events.add(()->button(button,action)));glfwSetMouseButtonCallback(window,buttonCallback);
        cursorCallback=GLFWCursorPosCallback.create((w,px,py)->events.add(()->{int nx=(int)px,ny=(int)py;dx+=nx-x;dy+=ny-y;x=nx;y=ny;eventTime=System.nanoTime();if(processor!=null){if(isTouched())processor.touchDragged(x,y,0);else processor.mouseMoved(x,y);}}));glfwSetCursorPosCallback(window,cursorCallback);
        scrollCallback=GLFWScrollCallback.create((w,sx,sy)->events.add(()->{eventTime=System.nanoTime();if(processor!=null)processor.scrolled(-(float)sx,-(float)sy);}));glfwSetScrollCallback(window,scrollCallback);
        focusCallback=GLFWWindowFocusCallback.create((w,focused)->events.add(()->{if(!focused)releaseAll();focusListener.accept(focused);}));glfwSetWindowFocusCallback(window,focusCallback);
    }
    public void beginFrame(){Arrays.fill(justPressedKeys,false);Arrays.fill(justButtons,false);keyJustPressed=false;touched=false;dx=dy=0;while(!events.isEmpty())events.removeFirst().run();}
    private void key(int nativeKey,int action){int code=keyCode(nativeKey);if(code==Input.Keys.UNKNOWN)return;eventTime=System.nanoTime();
        if(action==GLFW_PRESS){if(!pressedKeys[code]){pressedKeys[code]=true;pressedKeyCount++;justPressedKeys[code]=true;keyJustPressed=true;}if(processor!=null)processor.keyDown(code);}
        else if(action==GLFW_RELEASE){if(pressedKeys[code]){pressedKeys[code]=false;pressedKeyCount--;}if(processor!=null)processor.keyUp(code);}
        // GLFW_REPEAT is text-only; it must not retrigger menu/game action edges.
        if(action!=GLFW_RELEASE&&processor!=null){if(code==Input.Keys.BACKSPACE)processor.keyTyped('\b');else if(code==Input.Keys.ENTER)processor.keyTyped('\n');else if(code==Input.Keys.TAB)processor.keyTyped('\t');}
    }
    private void button(int nativeButton,int action){int code=buttonCode(nativeButton);if(code<0||code>=buttons.length)return;eventTime=System.nanoTime();if(action==GLFW_PRESS){if(!buttons[code])justButtons[code]=true;buttons[code]=true;touched=true;if(processor!=null)processor.touchDown(x,y,0,code);}else {buttons[code]=false;if(processor!=null)processor.touchUp(x,y,0,code);}}
    public void releaseAll(){for(int i=0;i<pressedKeys.length;i++)if(pressedKeys[i]){pressedKeys[i]=false;if(processor!=null)processor.keyUp(i);}pressedKeyCount=0;Arrays.fill(justPressedKeys,false);keyJustPressed=false;for(int i=0;i<buttons.length;i++)if(buttons[i]){buttons[i]=false;if(processor!=null)processor.touchUp(x,y,0,i);}Arrays.fill(justButtons,false);touched=false;setCursorCatched(false);}
    public static int buttonCode(int code){return switch(code){case GLFW_MOUSE_BUTTON_LEFT->Buttons.LEFT;case GLFW_MOUSE_BUTTON_RIGHT->Buttons.RIGHT;case GLFW_MOUSE_BUTTON_MIDDLE->Buttons.MIDDLE;default->code;};}
    public static int keyCode(int key){
        if(key>=GLFW_KEY_A&&key<=GLFW_KEY_Z)return Keys.A+key-GLFW_KEY_A;
        if(key>=GLFW_KEY_0&&key<=GLFW_KEY_9)return Keys.NUM_0+key-GLFW_KEY_0;
        if(key>=GLFW_KEY_F1&&key<=GLFW_KEY_F12)return Keys.F1+key-GLFW_KEY_F1;
        if(key>=GLFW_KEY_F13&&key<=GLFW_KEY_F24)return Keys.F13+key-GLFW_KEY_F13;
        if(key>=GLFW_KEY_KP_0&&key<=GLFW_KEY_KP_9)return Keys.NUMPAD_0+key-GLFW_KEY_KP_0;
        return switch(key){case GLFW_KEY_SPACE->Keys.SPACE;case GLFW_KEY_APOSTROPHE->Keys.APOSTROPHE;case GLFW_KEY_COMMA->Keys.COMMA;case GLFW_KEY_MINUS->Keys.MINUS;case GLFW_KEY_PERIOD->Keys.PERIOD;case GLFW_KEY_SLASH->Keys.SLASH;case GLFW_KEY_SEMICOLON->Keys.SEMICOLON;case GLFW_KEY_EQUAL->Keys.EQUALS;case GLFW_KEY_LEFT_BRACKET->Keys.LEFT_BRACKET;case GLFW_KEY_RIGHT_BRACKET->Keys.RIGHT_BRACKET;case GLFW_KEY_BACKSLASH->Keys.BACKSLASH;case GLFW_KEY_GRAVE_ACCENT->Keys.GRAVE;case GLFW_KEY_ESCAPE->Keys.ESCAPE;case GLFW_KEY_ENTER->Keys.ENTER;case GLFW_KEY_TAB->Keys.TAB;case GLFW_KEY_BACKSPACE->Keys.BACKSPACE;case GLFW_KEY_INSERT->Keys.INSERT;case GLFW_KEY_DELETE->Keys.FORWARD_DEL;case GLFW_KEY_RIGHT->Keys.RIGHT;case GLFW_KEY_LEFT->Keys.LEFT;case GLFW_KEY_DOWN->Keys.DOWN;case GLFW_KEY_UP->Keys.UP;case GLFW_KEY_PAGE_UP->Keys.PAGE_UP;case GLFW_KEY_PAGE_DOWN->Keys.PAGE_DOWN;case GLFW_KEY_HOME->Keys.HOME;case GLFW_KEY_END->Keys.END;case GLFW_KEY_CAPS_LOCK->Keys.CAPS_LOCK;case GLFW_KEY_SCROLL_LOCK->Keys.SCROLL_LOCK;case GLFW_KEY_NUM_LOCK->Keys.NUM_LOCK;case GLFW_KEY_PRINT_SCREEN->Keys.PRINT_SCREEN;case GLFW_KEY_PAUSE->Keys.PAUSE;case GLFW_KEY_KP_DECIMAL->Keys.NUMPAD_DOT;case GLFW_KEY_KP_DIVIDE->Keys.NUMPAD_DIVIDE;case GLFW_KEY_KP_MULTIPLY->Keys.NUMPAD_MULTIPLY;case GLFW_KEY_KP_SUBTRACT->Keys.NUMPAD_SUBTRACT;case GLFW_KEY_KP_ADD->Keys.NUMPAD_ADD;case GLFW_KEY_KP_ENTER->Keys.NUMPAD_ENTER;case GLFW_KEY_KP_EQUAL->Keys.NUMPAD_EQUALS;case GLFW_KEY_LEFT_SHIFT->Keys.SHIFT_LEFT;case GLFW_KEY_RIGHT_SHIFT->Keys.SHIFT_RIGHT;case GLFW_KEY_LEFT_CONTROL->Keys.CONTROL_LEFT;case GLFW_KEY_RIGHT_CONTROL->Keys.CONTROL_RIGHT;case GLFW_KEY_LEFT_ALT->Keys.ALT_LEFT;case GLFW_KEY_RIGHT_ALT->Keys.ALT_RIGHT;case GLFW_KEY_LEFT_SUPER->Keys.SYM;case GLFW_KEY_RIGHT_SUPER->Keys.SYM;case GLFW_KEY_MENU->Keys.MENU;default->Keys.UNKNOWN;};
    }
    public int getX(){return x;}public int getY(){return y;}public int getX(int pointer){return pointer==0?x:0;}public int getY(int pointer){return pointer==0?y:0;}
    public int getDeltaX(){return dx;}public int getDeltaY(){return dy;}public int getDeltaX(int pointer){return pointer==0?dx:0;}public int getDeltaY(int pointer){return pointer==0?dy:0;}
    public boolean isTouched(){for(boolean b:buttons)if(b)return true;return false;}public boolean isTouched(int pointer){return pointer==0&&isTouched();}public boolean justTouched(){return touched;}
    public float getPressure(){return isTouched()?1:0;}public float getPressure(int pointer){return isTouched(pointer)?1:0;}public int getMaxPointers(){return 1;}
    public boolean isButtonPressed(int button){return button>=0&&button<buttons.length&&buttons[button];}public boolean isButtonJustPressed(int button){return button>=0&&button<justButtons.length&&justButtons[button];}
    public void setInputProcessor(InputProcessor p){processor=p;}public InputProcessor getInputProcessor(){return processor;}public long getCurrentEventTime(){return eventTime;}
    public void setCursorCatched(boolean value){captured=value;glfwSetInputMode(window,GLFW_CURSOR,value?GLFW_CURSOR_DISABLED:GLFW_CURSOR_NORMAL);if(glfwRawMouseMotionSupported())glfwSetInputMode(window,GLFW_RAW_MOUSE_MOTION,value?GLFW_TRUE:GLFW_FALSE);dx=dy=0;}
    public boolean isCursorCatched(){return captured;}public void setCursorPosition(int x,int y){glfwSetCursorPos(window,x,y);this.x=x;this.y=y;dx=dy=0;}
    public boolean isPeripheralAvailable(Peripheral p){return p==Peripheral.HardwareKeyboard;}
    private UnsupportedOperationException unavailable(){return new UnsupportedOperationException("This desktop has no mobile input device / onscreen keyboard");}
    public float getAccelerometerX(){return 0;}public float getAccelerometerY(){return 0;}public float getAccelerometerZ(){return 0;}public float getGyroscopeX(){return 0;}public float getGyroscopeY(){return 0;}public float getGyroscopeZ(){return 0;}public float getAzimuth(){return 0;}public float getPitch(){return 0;}public float getRoll(){return 0;}public void getRotationMatrix(float[] matrix){throw unavailable();}public int getRotation(){return 0;}public Orientation getNativeOrientation(){return Orientation.Landscape;}
    public void getTextInput(TextInputListener l,String title,String text,String hint){throw unavailable();}public void getTextInput(TextInputListener l,String title,String text,String hint,OnscreenKeyboardType type){throw unavailable();}public void setOnscreenKeyboardVisible(boolean v){throw unavailable();}public void setOnscreenKeyboardVisible(boolean v,OnscreenKeyboardType type){throw unavailable();}public void openTextInputField(NativeInputConfiguration c){throw unavailable();}public void setKeyboardHeightObserver(KeyboardHeightObserver o){throw unavailable();}public void vibrate(int ms){throw unavailable();}public void vibrate(int ms,boolean fallback){throw unavailable();}public void vibrate(int ms,int amplitude,boolean fallback){throw unavailable();}public void vibrate(VibrationType type){throw unavailable();}
    public void close(){glfwSetKeyCallback(window,null);glfwSetCharCallback(window,null);glfwSetMouseButtonCallback(window,null);glfwSetCursorPosCallback(window,null);glfwSetScrollCallback(window,null);glfwSetWindowFocusCallback(window,null);keyCallback.free();charCallback.free();buttonCallback.free();cursorCallback.free();scrollCallback.free();focusCallback.free();}
}
