package org.reignos.launcher;

import java.text.Collator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Pure-Java index. Multiple launcher activities of one package remain distinct. */
final class AppIndex {
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    static final class Entry {
        final String id;
        final String label;
        final String packageName;
        private final String terms;
        private final boolean game;

        Entry(String id, String packageName, String label) {
            this(id, packageName, label, false);
        }

        Entry(String id, String packageName, String label, boolean game) {
            this.game = game;
            this.id = id;
            this.packageName = packageName;
            this.label = label;
            this.terms = fold(label + " " + packageName);
        }

        boolean inLibrary(Set<String> overrides) {
            return game != overrides.contains(id);
        }
    }

    private final List<Entry> entries;

    AppIndex(Collection<Entry> input, Locale locale) {
        entries = new ArrayList<>(input);
        Collator collator = Collator.getInstance(locale);
        entries.sort((a, b) -> {
            int order = collator.compare(a.label, b.label);
            return order == 0 ? a.id.compareTo(b.id) : order;
        });
    }

    private static String fold(String text) {
        String decomposed = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return MARKS.matcher(decomposed).replaceAll("");
    }

    List<Entry> find(String query, Set<String> pinned) {
        return find(query, pinned, false, Collections.emptySet());
    }

    List<Entry> find(String query, Set<String> pinned, boolean gamesOnly, Set<String> overrides) {
        String[] words = SPACES.split(fold(query.trim()));
        List<Entry> favorites = new ArrayList<>();
        List<Entry> rest = new ArrayList<>();
        outer: for (Entry entry : entries) {
            if (gamesOnly && !entry.inLibrary(overrides)) continue;
            for (String word : words) {
                if (!entry.terms.contains(word)) continue outer;
            }
            (pinned.contains(entry.id) ? favorites : rest).add(entry);
        }
        favorites.addAll(rest);
        return Collections.unmodifiableList(favorites);
    }
}
