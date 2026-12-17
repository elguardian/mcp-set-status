package io.github.elguardian.mcpsetstatus.connectors;

import io.github.elguardian.mcpsetstatus.commons.json.Json;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/** JSON navigation and time-parsing helpers shared across all connectors. */
public final class ConnectorJson {

    private static final DateTimeFormatter JIRA_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSZ");

    private ConnectorJson() {}

    public static Object at(Object root, String... path) { return Json.at(root, path); }

    public static String str(Object root, String... path) {
        Object v = at(root, path);
        return v == null ? null : v.toString();
    }

    public static List<?> list(Object root, String... path) {
        return at(root, path) instanceof List<?> l ? l : List.of();
    }

    public static boolean bool(Object root, String... path) {
        return Boolean.TRUE.equals(at(root, path));
    }

    public static int integer(Object v, int defaultVal) {
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s) {
            try { return Integer.parseInt(s); } catch (NumberFormatException e) { return defaultVal; }
        }
        return defaultVal;
    }

    public static Instant time(Object v) {
        if (v == null) return null;
        String s = v.toString();
        try { return OffsetDateTime.parse(s).toInstant(); }
        catch (DateTimeParseException e) {
            try { return OffsetDateTime.parse(s, JIRA_TIME).toInstant(); }
            catch (DateTimeParseException e2) { return null; }
        }
    }

    public static LocalDate date(Object v) {
        if (v == null) return null;
        try { return LocalDate.parse(v.toString().substring(0, Math.min(10, v.toString().length()))); }
        catch (DateTimeParseException e) { return null; }
    }

    public static Instant max(Instant a, Instant b) {
        return a == null ? b : b == null ? a : a.isAfter(b) ? a : b;
    }

    public static String bodyText(Object v) {
        if (v == null) return "";
        if (v instanceof String s) return s.strip();
        return adfText(v).strip();
    }

    private static String adfText(Object node) {
        if (node == null) return "";
        if (node instanceof String s) return s;
        Object text = Json.at(node, "text");
        if (text instanceof String s) return s;
        Object content = Json.at(node, "content");
        if (!(content instanceof List<?> children)) return "";
        StringBuilder sb = new StringBuilder();
        String type = str(node, "type");
        for (Object child : children) sb.append(adfText(child));
        if ("paragraph".equals(type) || (type != null && type.startsWith("heading"))) sb.append("\n\n");
        else if ("hardBreak".equals(type)) sb.append("\n");
        else if ("listItem".equals(type)) sb.insert(0, "- ");
        return sb.toString();
    }

    public static String excerpt(String body) {
        if (body == null) return "";
        String s = body.replaceAll("(?s)```.*?```", "[code]")
                .replaceAll("\\{code[^}]*}.*?\\{code}", "[code]")
                .replaceAll("\\s+", " ").strip();
        return s.length() <= 200 ? s : s.substring(0, 199) + "…";
    }

    public static Object parse(String json) throws IOException {
        try { return Json.parse(json); }
        catch (IllegalArgumentException e) { throw new IOException(e.getMessage(), e); }
    }
}
