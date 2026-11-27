package org.example.notes.web;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.example.notes.model.Note;

/**
 * Strict JSON adapter over Gson. Only this class imports Gson.
 *
 * <p>Requests are read token by token with a strict {@link JsonReader}; Gson's reflective binding is
 * never used, so its lenient defaults (unknown fields ignored, duplicate keys last-wins, numbers
 * coerced) do not apply.
 */
public class Json {

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    /**
     * Parses a note request body.
     *
     * @param body raw request bytes
     * @return the request; absent fields are null
     * @throws MalformedRequestException for anything that is not exactly one JSON object whose values
     *                                   are strings and whose keys are only title and description
     */
    public NoteRequest parseNoteRequest(byte[] body) {
        String text = decode(body);
        if (!text.isEmpty() && text.charAt(0) == '﻿') {
            throw new MalformedRequestException("Byte order mark is not allowed.");
        }
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            reader.setStrictness(Strictness.STRICT);
            String title = null;
            String description = null;
            Set<String> seen = new HashSet<>();
            reader.beginObject();
            while (reader.hasNext()) {
                String name = reader.nextName();
                if (!seen.add(name)) {
                    throw new MalformedRequestException("Duplicate field.");
                }
                if (!"title".equals(name) && !"description".equals(name)) {
                    throw new MalformedRequestException("Unknown field.");
                }
                if (reader.peek() != JsonToken.STRING) {
                    throw new MalformedRequestException("Field values must be strings.");
                }
                String value = reader.nextString();
                checkText(value);
                if ("title".equals(name)) {
                    title = value;
                } else {
                    description = value;
                }
            }
            reader.endObject();
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw new MalformedRequestException("Unexpected data after the JSON object.");
            }
            return new NoteRequest(title, description);
        } catch (MalformedRequestException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new MalformedRequestException("Request body is not valid JSON.", e);
        }
    }

    private static String decode(byte[] body) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(body))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new MalformedRequestException("Request body is not valid UTF-8.", e);
        }
    }

    private static void checkText(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\u0000') {
                throw new MalformedRequestException("NUL character is not allowed.");
            }
            if (Character.isHighSurrogate(c)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
                    throw new MalformedRequestException("Unpaired surrogate.");
                }
                i++;
            } else if (Character.isLowSurrogate(c)) {
                throw new MalformedRequestException("Unpaired surrogate.");
            }
        }
    }

    public String toJson(Note note) {
        StringWriter out = new StringWriter();
        try (JsonWriter writer = new JsonWriter(out)) {
            writeNote(writer, note);
        } catch (IOException e) {
            throw new IllegalStateException("JSON serialisation failed", e);
        }
        return out.toString();
    }

    public String toJson(List<Note> notes) {
        StringWriter out = new StringWriter();
        try (JsonWriter writer = new JsonWriter(out)) {
            writer.beginArray();
            for (Note note : notes) {
                writeNote(writer, note);
            }
            writer.endArray();
        } catch (IOException e) {
            throw new IllegalStateException("JSON serialisation failed", e);
        }
        return out.toString();
    }

    /**
     * Error envelope.
     *
     * @param fields per-field messages, or null when the error is not a validation error
     */
    public String errorJson(String code, String message, Map<String, String> fields) {
        StringWriter out = new StringWriter();
        try (JsonWriter writer = new JsonWriter(out)) {
            writer.beginObject().name("error").beginObject();
            writer.name("code").value(code);
            writer.name("message").value(message);
            if (fields != null) {
                writer.name("fields").beginObject();
                for (Map.Entry<String, String> field : fields.entrySet()) {
                    writer.name(field.getKey()).value(field.getValue());
                }
                writer.endObject();
            }
            writer.endObject().endObject();
        } catch (IOException e) {
            throw new IllegalStateException("JSON serialisation failed", e);
        }
        return out.toString();
    }

    private static void writeNote(JsonWriter writer, Note note) throws IOException {
        writer.beginObject();
        writer.name("id").value(note.id());
        writer.name("title").value(note.title());
        writer.name("description").value(note.description());
        writer.name("createdAt").value(format(note.createdAt()));
        writer.name("updatedAt").value(format(note.updatedAt()));
        writer.endObject();
    }

    private static String format(Instant instant) {
        return TIMESTAMP.format(instant);
    }
}
