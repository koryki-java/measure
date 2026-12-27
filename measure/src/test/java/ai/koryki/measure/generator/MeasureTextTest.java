package ai.koryki.measure.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class MeasureTextTest {

    private static final String BUNDLE = "ai.koryki.measure.generator.messages";

    /** A new language is tested once it stands here. */
    private static final List<Locale> LANGUAGES = List.of(Locale.GERMAN);

    @Test
    void everyTextIsThereInEachLanguageWithTheSameValues() {
        ResourceBundle.Control only =
                ResourceBundle.Control.getNoFallbackControl(
                        ResourceBundle.Control.FORMAT_PROPERTIES);
        ResourceBundle english = ResourceBundle.getBundle(BUNDLE, Locale.ROOT, only);
        for (Locale l : LANGUAGES) {
            ResourceBundle own = ResourceBundle.getBundle(BUNDLE, l, only);
            assertEquals(l, own.getLocale());
            for (String key : english.keySet()) {
                assertEquals(
                        true,
                        own.containsKey(key) && !own.getString(key).equals(english.getString(key)),
                        key);
                assertEquals(values(english.getString(key)), values(own.getString(key)), key);
            }
            assertEquals(english.keySet(), own.keySet());
        }
    }

    private static TreeSet<String> values(String text) {
        TreeSet<String> found = new TreeSet<>();
        Pattern.compile("\\{\\d}").matcher(text).results().forEach(m -> found.add(m.group()));
        return found;
    }
}
