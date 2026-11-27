package org.example.notes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.example.notes.model.Note;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class JsonTest {

    private final Json json = new Json();

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private NoteRequest parse(String text) {
        return json.parseNoteRequest(bytes(text));
    }

    @Test
    void validRequestIsParsed() {
        NoteRequest request = parse("{\"title\":\"a\",\"description\":\"b\"}");

        assertEquals("a", request.title());
        assertEquals("b", request.description());
    }

    @Test
    void whitespaceAndEscapesAreHandled() {
        NoteRequest request = parse(" {\n \"title\" : \"a\\n\\\"q\\\"\\\\\" , \"description\":\"\\u00e9\\uD83D\\uDE00\" }\n");

        assertEquals("a\n\"q\"\\", request.title());
        assertEquals("\u00e9\uD83D\uDE00", request.description());
    }

    @Test
    void missingFieldsAreReportedAsNullForTheValidator() {
        NoteRequest noTitle = parse("{\"description\":\"b\"}");
        NoteRequest noDescription = parse("{\"title\":\"a\"}");
        NoteRequest empty = parse("{}");

        assertNull(noTitle.title());
        assertEquals("b", noTitle.description());
        assertNull(noDescription.description());
        assertNull(empty.title());
        assertNull(empty.description());
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "{\"title\":{\"x\":\"y\"},\"description\":\"b\"}",
            "{\"title\":[\"a\"],\"description\":\"b\"}",
            "{\"title\":1,\"description\":\"b\"}",
            "{\"title\":1.5,\"description\":\"b\"}",
            "{\"title\":true,\"description\":\"b\"}",
            "{\"title\":null,\"description\":\"b\"}",
            "{\"title\":\"a\",\"title\":\"c\",\"description\":\"b\"}",
            "{\"title\":\"a\",\"description\":\"b\",\"extra\":\"x\"}",
            "{\"title\":\"a\",\"description\":\"b\"} {\"title\":\"a\",\"description\":\"b\"}",
            "{\"title\":\"a\",\"description\":\"b\"}x",
            "{\"title\":\"a\",\"description\":\"b\"}}",
            "",
            "   ",
            "[]",
            "[{\"title\":\"a\",\"description\":\"b\"}]",
            "\"text\"",
            "42",
            "null",
            "\uFEFF{\"title\":\"a\",\"description\":\"b\"}",
            "{\"title\":\"\\uD800\",\"description\":\"b\"}",
            "{\"title\":\"\\uDC00\",\"description\":\"b\"}",
            "{\"title\":\"\\u0000\",\"description\":\"b\"}",
            "{\"title\":\"a\\qb\",\"description\":\"b\"}",
            "{\"title\":\"abc,\"description\":\"b\"}",
            "{\"title\":\"a\",\"description\":\"b\"",
            "{\"title\":\"a\",",
            "{'title':'a','description':'b'}",
            "{title:\"a\",description:\"b\"}",
            "{\"title\":\"a\",\"description\":\"b\",}",
    })
    void malformedOrNonStrictBodiesAreRejected(String body) {
        assertThrows(MalformedRequestException.class, () -> parse(body));
    }

    @Test
    void invalidUtf8IsRejected() {
        byte[] invalid = {'{', '"', 't', '"', ':', '"', (byte) 0xC3, (byte) 0x28, '"', '}'};

        assertThrows(MalformedRequestException.class, () -> json.parseNoteRequest(invalid));
    }

    @Test
    void largeStringUpToTheCapIsHandled() {
        String big = "x".repeat(32 * 1024 - 40);

        NoteRequest request = parse("{\"title\":\"a\",\"description\":\"" + big + "\"}");

        assertEquals(big, request.description());
    }

    @Test
    void deeplyNestedInputIsRejectedWithoutHangOrStackOverflow() {
        String arrays = "[".repeat(10_000);
        String objects = "{\"title\":" + "{\"a\":".repeat(5_000);
        String nestedValue = "{\"title\":" + "[".repeat(10_000);

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertThrows(MalformedRequestException.class, () -> parse(arrays));
            assertThrows(MalformedRequestException.class, () -> parse(objects));
            assertThrows(MalformedRequestException.class, () -> parse(nestedValue));
        });
    }

    @Test
    void noteSerialisationEscapesAndRoundTrips() {
        String nasty = "q\" b\\ c\n\t\u0001 <script>alert(1)</script> \uD83D\uDE00";
        Note note = new Note(7, nasty, nasty, Instant.parse("2026-11-25T10:15:30.123Z"),
                Instant.parse("2026-11-25T10:15:30Z"));

        String text = json.toJson(note);

        assertEquals("{\"id\":7,\"title\":" + quoted(nasty) + ",\"description\":" + quoted(nasty)
                + ",\"createdAt\":\"2026-11-25T10:15:30.123Z\",\"updatedAt\":\"2026-11-25T10:15:30.000Z\"}", text);
        NoteRequest back = parse("{\"title\":" + quoted(nasty) + ",\"description\":" + quoted(nasty) + "}");
        assertEquals(nasty, back.title());
        assertEquals(nasty, back.description());
    }

    @Test
    void listAndEmptyListSerialisation() {
        Note note = new Note(1, "t", "d", Instant.parse("2026-11-25T10:15:30.123Z"),
                Instant.parse("2026-11-25T10:15:30.123Z"));

        assertEquals("[]", json.toJson(List.<Note>of()));
        assertEquals("[" + json.toJson(note) + "," + json.toJson(note) + "]", json.toJson(List.of(note, note)));
    }

    @Test
    void errorEnvelopeWithAndWithoutFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("title", "Title is required.");

        assertEquals("{\"error\":{\"code\":\"X\",\"message\":\"m\"}}", json.errorJson("X", "m", null));
        assertEquals("{\"error\":{\"code\":\"X\",\"message\":\"m\",\"fields\":{\"title\":\"Title is required.\"}}}",
                json.errorJson("X", "m", fields));
    }

    /** Independent minimal quoting for the characters used in {@link #noteSerialisationEscapesAndRoundTrips}. */
    private static String quoted(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }
}
