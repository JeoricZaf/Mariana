package com.mariana.debug;

import java.util.*;

/** Per-frame, bounded inventory of actual immediate-mode draw calls. */
public final class HudInventory {
    private final List<Map<String,Object>> buttons=new ArrayList<>();
    private final Set<String> text=new LinkedHashSet<>();
    private boolean truncated;
    private String toast="";
    public void begin() {buttons.clear();text.clear();toast="";truncated=false;}
    private String bounded(String value) {if(value.length()<=192)return value;truncated=true;return value.substring(0,192);}
    public void text(String value) {if(text.size()<96)text.add(bounded(value));else truncated=true;}
    public void toast(String value) {toast=bounded(value);}
    public void button(String label,float x,float y,float w,float h,boolean enabled) {
        if(buttons.size()==64){truncated=true;return;}
        buttons.add(Map.of("label",bounded(label),"x",Math.round(x),"y",Math.round(y),"w",Math.round(w),"h",Math.round(h),"enabled",enabled));
    }
    public Map<String,Object> snapshot() {return Map.of("buttons",List.copyOf(buttons),"text",List.copyOf(text),"toast",toast,"truncated",truncated);}
    public List<Map<String,Object>> buttons(){return List.copyOf(buttons);}
    public List<String> labels() {return buttons.stream().map(b->(String)b.get("label")).toList();}
    public Map<String,Object> resolve(String label) {
        var matches=buttons.stream().filter(b->((String)b.get("label")).equalsIgnoreCase(label)).toList();
        if(matches.isEmpty())matches=buttons.stream().filter(b->((String)b.get("label")).toLowerCase(Locale.ROOT).startsWith(label.toLowerCase(Locale.ROOT))).toList();
        if(matches.size()!=1)throw new IllegalArgumentException(matches.isEmpty()?"Label is not on screen: "+label:"Ambiguous label: "+label);
        if(!(boolean)matches.get(0).get("enabled"))throw new IllegalArgumentException("Button is disabled: "+label);
        return matches.get(0);
    }
}
