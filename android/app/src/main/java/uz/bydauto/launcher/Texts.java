package uz.bydauto.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The launcher's texts in the language chosen in its settings. The code and the resources stay in
 * Uzbek; what Android itself draws (the bar over Android Auto, toasts, the notification) goes
 * through the same dictionaries the page uses, {@code launcher/i18n/<lang>.js} in the assets.
 */
final class Texts {
    static final String DEFAULT = "uz";
    static final Set<String> LANGUAGES = Set.of("uz", "ru", "en", "tr", "kk", "ky");
    private static final String PREFS = "language";
    private static final String KEY = "code";
    private static final String LETTER = "[\\p{L}\\p{M}‘’ʻʼ]";

    /** One language: whole texts, and a pattern that finds the known pieces inside a longer one. */
    record Table(Map<String, String> words, Pattern pieces) {}

    private static String loadedLanguage;
    private static Table loaded;

    private Texts() {}

    static String language(Context context) {
        String code = prefs(context).getString(KEY, DEFAULT);
        return LANGUAGES.contains(code) ? code : DEFAULT;
    }

    static void setLanguage(Context context, String code) {
        prefs(context).edit().putString(KEY, LANGUAGES.contains(code) ? code : DEFAULT).apply();
    }

    static String of(Context context, int resource) {
        return tr(context, context.getString(resource));
    }

    static String tr(Context context, String text) {
        String code = language(context);
        if (DEFAULT.equals(code) || text == null || text.isEmpty()) return text;
        return translate(table(context, code), text);
    }

    private static synchronized Table table(Context context, String code) {
        if (code.equals(loadedLanguage)) return loaded;
        Map<String, String> words = new HashMap<>();
        try (InputStream in = context.getAssets().open("launcher/i18n/" + code + ".js")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[16_384];
            for (int read = in.read(chunk); read > 0; read = in.read(chunk)) bytes.write(chunk, 0, read);
            words = parse(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException missing) {
            // Uzbek is shown until the dictionary is there.
        }
        loaded = compile(words);
        loadedLanguage = code;
        return loaded;
    }

    /** The object literal a dictionary file assigns last: from its opening brace to the file's last one. */
    static Map<String, String> parse(String script) {
        Map<String, String> words = new HashMap<>();
        int assigned = script.lastIndexOf(" = {");
        int from = assigned + 3;
        int to = script.lastIndexOf('}');
        if (assigned < 0 || to <= from) return words;
        try {
            JSONObject object = new JSONObject(script.substring(from, to + 1));
            for (Iterator<String> keys = object.keys(); keys.hasNext(); ) {
                String key = keys.next();
                words.put(key, object.getString(key));
            }
        } catch (JSONException broken) {
            words.clear();
        }
        return words;
    }

    static Table compile(Map<String, String> words) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, String> entry : words.entrySet()) {
            if (entry.getKey().length() >= 3 && !entry.getKey().equals(entry.getValue())) keys.add(entry.getKey());
        }
        // Longest first, so "Old chap" is taken before "Old".
        keys.sort((a, b) -> b.length() != a.length() ? b.length() - a.length() : a.compareTo(b));
        Pattern edge = Pattern.compile(LETTER);
        StringBuilder pattern = new StringBuilder();
        for (String key : keys) {
            if (pattern.length() > 0) pattern.append('|');
            if (edge.matcher(key.substring(0, 1)).matches()) pattern.append("(?<!").append(LETTER).append(')');
            pattern.append(Pattern.quote(key));
            if (edge.matcher(key.substring(key.length() - 1)).matches()) pattern.append("(?!").append(LETTER).append(')');
        }
        return new Table(words, pattern.length() == 0 ? null : Pattern.compile(pattern.toString()));
    }

    static String translate(Table table, String original) {
        // Numbers and units are kept together with no-break spaces; the dictionaries use plain ones.
        String text = original.replace('\u00a0', ' ');
        String core = text.trim();
        if (core.isEmpty()) return original;
        String whole = table.words().get(core);
        if (whole != null) return text.replace(core, whole);
        if (table.pieces() == null) return original;
        Matcher matcher = table.pieces().matcher(text);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(result, Matcher.quoteReplacement(table.words().get(matcher.group())));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
