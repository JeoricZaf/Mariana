package com.fifthtide;

import java.util.*;

public final class MonitorNameChecks {
    public static void verify() {
        if(!SettingsRuntime.monitorLabel(0,2,"Generic PnP Monitor").equals("1 of 2: Generic PnP Monitor (Primary)"))throw new AssertionError("Primary monitor label");
        if(!SettingsRuntime.monitorLabel(1,2,"Generic PnP Monitor").equals("2 of 2: Generic PnP Monitor"))throw new AssertionError("Duplicate names remain distinguishable");
        Map<String,String> names=new HashMap<>();Set<String> ambiguous=new HashSet<>();
        WindowsMonitorNames.add(names,ambiguous,"adapter1","Panel");WindowsMonitorNames.add(names,ambiguous,"adapter2","External");
        WindowsMonitorNames.add(names,ambiguous,"adapter1","Cloned panel");ambiguous.forEach(names::remove);
        if(names.containsKey("adapter1")||!"External".equals(names.get("adapter2")))throw new AssertionError("Ambiguous clone falls back without affecting other monitors");
    }
}
