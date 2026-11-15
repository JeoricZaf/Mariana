package com.mariana.debug;

import com.badlogic.gdx.Input;
import java.util.*;
import java.util.function.Function;

/** Small bounded line editor; gameplay polling is disabled while open. */
public final class DeveloperConsole {
    private final Function<String,Object> execute;
    private final List<String> history=new ArrayList<>(), lines=new ArrayList<>();
    private String text="";
    private int index, scroll;
    private boolean open;

    public DeveloperConsole(Function<String,Object> execute) { this.execute=execute; }
    public boolean open() { return open; }
    public void open(boolean value) { open=value; index=history.size(); }
    public String text() { return text; }

    public List<String> lines() {
        int end=Math.max(0,lines.size()-scroll);
        return List.copyOf(lines.subList(Math.max(0,end-8),end));
    }

    public boolean typed(char c) {
        if(!open)return false;
        if(c>=32&&c!=127&&c!='`'&&text.length()<512)text+=c;
        return true;
    }

    public boolean key(int key) {
        if(!open)return false;
        if(key==Input.Keys.BACKSPACE&&!text.isEmpty()) {
            text=text.substring(0,text.length()-1);
        } else if(key==Input.Keys.UP&&!history.isEmpty()) {
            index=Math.max(0,index-1);
            text=history.get(index);
        } else if(key==Input.Keys.DOWN) {
            index=Math.min(history.size(),index+1);
            text=index==history.size()?"":history.get(index);
        } else if(key==Input.Keys.PAGE_UP) {
            scroll=Math.min(Math.max(0,lines.size()-8),scroll+8);
        } else if(key==Input.Keys.PAGE_DOWN) {
            scroll=Math.max(0,scroll-8);
        } else if(key==Input.Keys.TAB) {
            List<String> matches=complete(text);
            if(matches.size()==1)text=matches.get(0)+" ";
            else add(String.join("  ",matches));
        } else if(key==Input.Keys.ENTER&&!text.isBlank()) {
            String command=text.trim();
            history.add(command);
            if(history.size()>100)history.remove(0);
            index=history.size();
            text="";
            add("> "+command);
            try { show(execute.apply(command)); }
            catch(Exception e) { add("Refused: "+e.getMessage()); }
        }
        return true;
    }

    public static List<String> complete(String prefix) {
        return DeveloperCommands.HELP.keySet().stream().filter(s->s.startsWith(prefix)).sorted().toList();
    }

    private void show(Object result) {
        if(result instanceof Map<?,?> map)map.forEach((key,value)->add(key+": "+value));
        else if(result instanceof Iterable<?> list)list.forEach(value->add(String.valueOf(value)));
        else add(String.valueOf(result));
    }
    private void add(String line) {
        // Keep readable rows bounded even for a full state dump; Page Up reveals older rows.
        if(line.length()>560)line=line.substring(0,557)+"...";
        for(int start=0;start<line.length();start+=140)
            lines.add(line.substring(start,Math.min(line.length(),start+140)));
        while(lines.size()>100)lines.remove(0);
        scroll=0;
    }
}
