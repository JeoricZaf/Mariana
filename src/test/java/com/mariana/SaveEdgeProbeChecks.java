package com.mariana;

import com.mariana.model.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.Properties;

/** Focused economy and save-boundary regression probes. */
public final class SaveEdgeProbeChecks {
    private SaveEdgeProbeChecks() {}
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void verify() throws Exception {
        Path dir = Files.createDirectories(Path.of("build/hunt4"));
        Path save = dir.resolve("probe.properties");
        try {
            GameSession shop = new GameSession(401);
            shop.startDay(); shop.finishDay(); shop.settle(); shop.save(save);
            Properties p = read(save);
            p.setProperty("coins", Integer.toString(UpgradeId.ROD.costAtLevel(0)));
            p.setProperty("settlement.balance", Integer.toString(UpgradeId.ROD.costAtLevel(0)));
            write(save,p);
            shop=GameSession.load(save);
            check(shop.buyUpgrade(UpgradeId.ROD) && shop.coins()==0, "exact price purchase succeeds and leaves zero");
            p.setProperty("coins", Integer.toString(UpgradeId.ROD.costAtLevel(0)-1));
            p.setProperty("settlement.balance", Integer.toString(UpgradeId.ROD.costAtLevel(0)-1));
            write(save,p);
            shop=GameSession.load(save);
            check(!shop.buyUpgrade(UpgradeId.ROD) && shop.coins()==UpgradeId.ROD.costAtLevel(0)-1
                && shop.upgradeLevel(UpgradeId.ROD)==0, "price minus one purchase changes nothing");
            check(shop.upgrades().stream().noneMatch(o -> o.id() == UpgradeId.CRATE)
                && !shop.buyUpgrade(UpgradeId.CRATE), "Retired crate upgrade stays hidden and cannot be bought");

            GameSession original = new GameSession(402); original.startDay(); original.save(save);
            String first=Files.readString(save);
            int money=original.coins(), day=original.dayNumber(), catches=original.catchCount(), purchases=original.upgradeLevel(UpgradeId.ROD);
            for(int i=0;i<3;i++) { GameSession loaded=GameSession.load(save); loaded.save(save); }
            String finalText=Files.readString(save);
            GameSession last=GameSession.load(save);
            check(first.lines().filter(line -> !line.startsWith("#")).toList()
                .equals(finalText.lines().filter(line -> !line.startsWith("#")).toList()),
                "three save/load round trips preserve saved properties");
            check(last.coins()==money && last.dayNumber()==day && last.catchCount()==catches
                && last.upgradeLevel(UpgradeId.ROD)==purchases, "three round trips preserve money/day/catches/purchases");

            String valid=first;
            String half=valid.substring(0, valid.length()/2);
            reject(dir,"empty",""); reject(dir,"truncated",half);
            reject(dir,"required",valid.replaceAll("(?m)^seed=.*(?:\\R|$)",""));
            reject(dir,"negative",replace(valid,"coins=0","coins=-1"));
            reject(dir,"max-int",replace(valid,"coins=0","coins=2147483647"));
            reject(dir,"unknown-schema",replace(valid,"schema=3","schema=999"));
        } finally { Files.deleteIfExists(save); }
        System.out.println("PASS SaveEdgeProbeChecks");
    }
    private static Properties read(Path path) throws IOException { Properties p=new Properties();try(var in=Files.newInputStream(path)){p.load(in);}return p; }
    private static void write(Path path, Properties p) throws IOException {try(var out=Files.newOutputStream(path)){p.store(out,"probe");}}
    private static String replace(String text,String a,String b) { return text.replaceFirst("(?m)^"+a+"$",b); }
    private static void reject(Path dir,String name,String text) throws Exception {
        Path path=dir.resolve("malformed-"+name+".properties"); Files.writeString(path,text);
        try { GameSession.load(path); throw new AssertionError(name+" save accepted"); }
        catch(IOException expected) { }
        finally { Files.deleteIfExists(path); }
    }
}
