package com.mariana.debug;

import com.badlogic.gdx.*;
import com.mariana.MarianaGame.HomecomingView;
import com.mariana.model.GameSession.Phase;
import java.lang.reflect.Proxy;
import java.util.*;

public final class VirtualInputChecks {
    public static void verify() {
        check(ScriptedInput.key("w")==Input.Keys.W&&ScriptedInput.key("1")==Input.Keys.NUM_1,"key names");
        reject(()->ScriptedInput.key("not-a-key"));
        for(String action:List.of("look","scroll"))reject(()->ScriptedInput.validate(action,"NaN"));
        Input original=Gdx.input;
        InputProcessor[] processor={new InputAdapter(){}};
        Input backend=(Input)Proxy.newProxyInstance(Input.class.getClassLoader(),new Class<?>[]{Input.class},(p,m,a)->{
            if(m.getName().equals("getInputProcessor"))return processor[0];
            if(m.getName().equals("setInputProcessor")){processor[0]=(InputProcessor)a[0];return null;}
            throw new AssertionError("Hardware input or cursor access: "+m.getName());
        });
        Gdx.input=backend;ScriptedInput input=new ScriptedInput();
        try {
            input.install();check(processor[0]==null,"native callbacks detached");
            input.queue("hold","W");check(!Gdx.input.isKeyPressed(Input.Keys.W),"input waits for step");
            input.beginFrame(true);check(Gdx.input.isKeyPressed(Input.Keys.W)&&Gdx.input.isKeyJustPressed(Input.Keys.W),"real Input API receives held edge");
            input.endFrame();input.beginFrame(true);check(Gdx.input.isKeyPressed(Input.Keys.W)&&!Gdx.input.isKeyJustPressed(Input.Keys.W),"hold persists without duplicate edges");
            input.endFrame();input.queue("release","W");input.queue("press","2");input.beginFrame(true);
            check(!Gdx.input.isKeyPressed(Input.Keys.W)&&Gdx.input.isKeyJustPressed(Input.Keys.NUM_2),"release and pulse");
            check(Gdx.input.getDeltaX()==0&&Gdx.input.getPressure()==0&&Gdx.input.getCurrentEventTime()==0,"typed neutral defaults");
            Gdx.input.setCursorCatched(true);Gdx.input.setCursorPosition(900,500);check(Gdx.input.isCursorCatched(),"virtual cursor ownership");
            input.endFrame();input.beginFrame(true);check(!Gdx.input.isKeyPressed(Input.Keys.NUM_2),"press lasts one step");input.endFrame();
        } finally {input.close();check(Gdx.input==backend&&processor[0]!=null,"backend restored");Gdx.input=original;}
        HudInventory ui=new HudInventory();ui.begin();ui.button("Day 1",0,0,10,10,true);ui.button("Day 2",10,10,10,10,true);ui.button("Locked",0,0,1,1,false);
        check(ui.resolve("day 1").get("label").equals("Day 1"),"case-insensitive exact label");
        reject(()->ui.resolve("Day"));reject(()->ui.resolve("missing"));reject(()->ui.resolve("Locked"));
        for(int i=0;i<200;i++){ui.text("Text "+i);ui.button("Button "+i,0,0,1,1,true);}
        check(((List<?>)ui.snapshot().get("buttons")).size()==64&&((List<?>)ui.snapshot().get("text")).size()==96&&(boolean)ui.snapshot().get("truncated"),"bounded UI");
        for(Phase phase:Phase.values())for(HomecomingView view:HomecomingView.values())check(!AgentScreen.name(phase,view,false,false,false,false,false,false).isBlank(),"all screens named");
        check(AgentScreen.name(Phase.STORY,HomecomingView.NONE,true,true,false,false,false,false).equals("practice-menu"),"picker screen");
        List<Object> actions=new ArrayList<>();actions.add(Map.of("action","title"));
        for(var entry:Map.of("press","W","hold","D","release","D","look","10 -5","click","Practice a day","scroll","1").entrySet())actions.add(Map.of("action",entry.getKey(),"argument",entry.getValue()));
        actions.add(Map.of("action","quit"));String json=DebugEvidence.json(Map.of("version",2,"commands",actions));
        check(DebugScript.parse(json).agentInput()&&DebugScript.parse(json).commands().size()==8,"input replay round trip");
        reject(()->DebugScript.parse(json.replace("\"version\":2","\"version\":1")));
    }
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static void reject(Runnable call){try{call.run();throw new AssertionError("Expected input rejection");}catch(IllegalArgumentException expected){}}
}
