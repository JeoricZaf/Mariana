package com.mariana.debug;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record DebugScript(List<Command> commands) {
    public enum Action { SCENARIO, OVERLAY, STEP, TITLE, SUNSET, RADIO, CAPTURE, QUIT, PRESS, HOLD, RELEASE, LOOK, CLICK, SCROLL }
    public record Command(Action action, String name, boolean enabled, int count) {}
    public boolean agentInput() {return commands.stream().anyMatch(c->switch(c.action()){case PRESS,HOLD,RELEASE,LOOK,CLICK,SCROLL -> true;default -> false;});}
    public DebugScript { commands = List.copyOf(commands); }
    public static DebugScript parse(Path path) throws IOException {
        if (Files.size(path) > 16777216) throw new IllegalArgumentException("Script exceeds 16 MiB");
        byte[] bytes;
        try (var input = Files.newInputStream(path)) { bytes = input.readNBytes(16777217); }
        if (bytes.length > 16777216) throw new IllegalArgumentException("Script exceeds 16 MiB");
        return parse(StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString());
    }
    public static DebugScript parse(String json) {
        if (json.getBytes(StandardCharsets.UTF_8).length > 16777216) throw new IllegalArgumentException("Script exceeds 16 MiB");
        new StrictJson(json).validate();
        JsonValue root;
        try { root = new JsonReader().parse(json); }
        catch (RuntimeException e) { throw new IllegalArgumentException("Malformed JSON", e); }
        fields(root, Set.of("version", "commands"));
        JsonValue version = root.get("version"), list = root.get("commands");
        if (version == null || !version.isLong() || (version.asLong() != 1 && version.asLong() != 2)) throw new IllegalArgumentException("Expected version 1 or 2");
        if (version.asLong()==1 && json.getBytes(StandardCharsets.UTF_8).length>65536) throw new IllegalArgumentException("Version 1 script exceeds 64 KiB");
        if (list == null || !list.isArray() || (version.asLong()==1 && list.size > 128)) throw new IllegalArgumentException("Expected at most 128 commands");
        List<Command> commands = new ArrayList<>();
        int index = 0;
        for (JsonValue item : list) {
            try {
                if (!item.isObject()) throw new IllegalArgumentException("Expected object");
                JsonValue actionValue = item.get("action");
                if (actionValue == null || !actionValue.isString()) throw new IllegalArgumentException("Missing action");
                Action action;
                try { action = Action.valueOf(actionValue.asString().toUpperCase(java.util.Locale.ROOT)); }
                catch (IllegalArgumentException e) { throw new IllegalArgumentException("Unknown action: " + actionValue.asString()); }
                String name = null; boolean enabled = false; int count = 0;
                switch (action) {
                    case SCENARIO -> { fields(item, Set.of("action", "name")); name = string(item, "name"); DebugScenario.parse(name); }
                    case OVERLAY -> {
                        fields(item, Set.of("action", "name", "enabled")); name = string(item, "name");
                        DebugController.Overlay overlay = DebugController.Overlay.parse(name);
                        if (!overlay.name().toLowerCase(java.util.Locale.ROOT).equals(name)) throw new IllegalArgumentException("Invalid overlay name");
                        JsonValue value = item.get("enabled");
                        if (value == null || !value.isBoolean()) throw new IllegalArgumentException("enabled must be boolean");
                        enabled = value.asBoolean();
                    }
                    case STEP -> {
                        fields(item, Set.of("action", "count")); JsonValue value = item.get("count");
                        if (value == null || !value.isLong() || value.asLong() < 1 || value.asLong() > 600)
                            throw new IllegalArgumentException("count must be integer 1..600");
                        count = (int) value.asLong();
                    }
                    case TITLE -> { if(version.asLong()!=2)throw new IllegalArgumentException("title requires version 2"); fields(item, Set.of("action")); }
                    case RADIO -> { if(version.asLong()!=2)throw new IllegalArgumentException("radio requires version 2"); fields(item,Set.of("action")); }
                    case PRESS,HOLD,RELEASE,LOOK,CLICK,SCROLL -> {if(version.asLong()!=2)throw new IllegalArgumentException("Virtual input requires version 2");fields(item,Set.of("action","argument"));name=string(item,"argument");ScriptedInput.validate(actionValue.asString(),name);}
                    case SUNSET, CAPTURE, QUIT -> fields(item, Set.of("action"));
                }
                if (!action.name().toLowerCase(java.util.Locale.ROOT).equals(actionValue.asString())) throw new IllegalArgumentException("Invalid action spelling");
                if (action == Action.QUIT && index != list.size - 1) throw new IllegalArgumentException("quit must be last");
                commands.add(new Command(action, name, enabled, count));
            } catch (IllegalArgumentException e) { throw new IllegalArgumentException("Command " + index + ": " + e.getMessage(), e); }
            index++;
        }
        if (commands.isEmpty() || commands.get(commands.size() - 1).action() != Action.QUIT) throw new IllegalArgumentException("Script requires final quit");
        return new DebugScript(commands);
    }
    private static String string(JsonValue value, String key) {
        JsonValue field = value.get(key);
        if (field == null || !field.isString()) throw new IllegalArgumentException(key + " must be a string");
        return field.asString();
    }
    private static void fields(JsonValue value, Set<String> allowed) {
        if (value == null || !value.isObject()) throw new IllegalArgumentException("Expected object");
        Set<String> seen = new HashSet<>();
        for (JsonValue child : value) if (!allowed.contains(child.name) || !seen.add(child.name))
            throw new IllegalArgumentException("Unknown or duplicate field: " + child.name);
        if (seen.size() != allowed.size()) throw new IllegalArgumentException("Missing required field");
    }
    /** JsonReader accepts JavaScript extensions, so validate JSON syntax first. */
    private static final class StrictJson {
        private final String text;
        private int pos;
        StrictJson(String text) { this.text = text; }
        void validate() { value(0); whitespace(); if (pos != text.length()) fail(); }
        private void value(int depth) {
            if (depth > 16) fail();
            whitespace();
            if (pos >= text.length()) fail();
            char c = text.charAt(pos);
            if (c == '{') {
                pos++; whitespace(); if (take('}')) return;
                do { whitespace(); string(); whitespace(); require(':'); value(depth + 1); whitespace(); } while (take(','));
                require('}');
            } else if (c == '[') {
                pos++; whitespace(); if (take(']')) return;
                do { value(depth + 1); whitespace(); } while (take(','));
                require(']');
            } else if (c == '"') string();
            else if (c == 't') literal("true");
            else if (c == 'f') literal("false");
            else if (c == 'n') literal("null");
            else number();
        }
        private void string() {
            require('"');
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') return;
                if (c < 32) fail();
                if (c == '\\') {
                    if (pos == text.length()) fail();
                    char escape = text.charAt(pos++);
                    if (escape == 'u') {
                        for (int i = 0; i < 4; i++) if (pos == text.length() || "0123456789abcdefABCDEF".indexOf(text.charAt(pos++)) < 0) fail();
                    } else if ("\"\\/bfnrt".indexOf(escape) < 0) fail();
                }
            }
            fail();
        }
        private void number() {
            take('-');
            if (!take('0')) { if (!digit19()) fail(); while (digit()) {} }
            if (take('.')) { if (!digit()) fail(); while (digit()) {} }
            if (take('e') || take('E')) { if (!take('+')) take('-'); if (!digit()) fail(); while (digit()) {} }
        }
        private boolean digit() { if (pos < text.length() && text.charAt(pos) >= '0' && text.charAt(pos) <= '9') { pos++; return true; } return false; }
        private boolean digit19() { if (pos < text.length() && text.charAt(pos) >= '1' && text.charAt(pos) <= '9') { pos++; return true; } return false; }
        private void literal(String value) { if (!text.startsWith(value, pos)) fail(); pos += value.length(); }
        private boolean take(char c) { if (pos < text.length() && text.charAt(pos) == c) { pos++; return true; } return false; }
        private void require(char c) { if (!take(c)) fail(); }
        private void whitespace() { while (pos < text.length() && " \t\r\n".indexOf(text.charAt(pos)) >= 0) pos++; }
        private void fail() { throw new IllegalArgumentException("Malformed JSON at character " + pos); }
    }
}
