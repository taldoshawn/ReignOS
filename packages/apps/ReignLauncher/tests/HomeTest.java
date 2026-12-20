package org.reignos.launcher;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class HomeTest {
    private static int checks;

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
        checks++;
    }

    private static void match(AppIndex index, String terms, Set<String> pins, String... expected) {
        List<String> actual = new ArrayList<>();
        for (AppIndex.Entry e : index.find(terms, pins)) actual.add(e.id);
        check(actual.equals(Arrays.asList(expected)), terms + " -> " + actual);
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        List<AppIndex.Entry> entries = Arrays.asList(
                new AppIndex.Entry("c", "org.photos", "Fotos"),
                new AppIndex.Entry("a", "org.clock", "Relógio"),
                new AppIndex.Entry("d", "org.clock", "Cronômetro"),
                new AppIndex.Entry("b", "org.gallery", "Fotos"));
        AppIndex index = new AppIndex(entries, Locale.forLanguageTag("pt-BR"));
        Set<String> none = Collections.emptySet();
        match(index, "", none, "d", "b", "c", "a");
        match(index, "  ", Collections.singleton("removed"), "d", "b", "c", "a");
        match(index, "  RELOGIO  ", none, "a");
        match(index, "relo\u0301gio", none, "a");
        match(index, "org.clock", none, "d", "a");
        match(index, "clock   CRONÔ", none, "d");
        match(index, "FoT", Collections.singleton("c"), "c", "b");
        match(index, "", Collections.singleton("a"), "a", "d", "b", "c");
        match(index, "fotos", Collections.singleton("d"), "b", "c");
        match(index, ".*", none);
        match(new AppIndex(Collections.emptyList(), Locale.US), "a", none);
        check(HomeLayout.columns(360, 1f, false, false) == 4, "regular");
        check(HomeLayout.columns(360, 1f, false, true) == 5, "compact");
        check(HomeLayout.columns(360, 2f, false, false) == 2, "large type");
        check(HomeLayout.columns(1000, 1f, true, true) == 1, "list");
        check(HomeLayout.columns(40, 2f, false, false) == 1, "narrow");
        check(HomeLayout.columns(1400, 1f, false, false) == 9, "wide");
        check(!HomeLayout.clockFits(390, 1f), "landscape");
        check(!HomeLayout.clockFits(720, 2f), "clock at large type");
        check(HomeLayout.clockFits(720, 1f), "portrait");
        AppIndex.Entry auto = new AppIndex.Entry("game", "org.runner", "Corrida", true);
        AppIndex games = new AppIndex(Arrays.asList(auto, entries.get(0)), Locale.US);
        check(games.find("", none, true, none).equals(Collections.singletonList(auto)), "auto");
        check(games.find("", none, true, Collections.singleton("game")).isEmpty(), "remove");
        check(games.find("FÓT", none, true, Collections.singleton("c")).size() == 1, "manual");
        check(games.find("", Collections.singleton("c"), true, Collections.singleton("c"))
                .get(0).id.equals("c"), "pinned game");
        check(games.find("runner", none, true, none).size() == 1, "package game");
        check(games.find("", none, false, Collections.singleton("game")).size() == 2, "all");
        check(HomeLayout.dock(entries,none).isEmpty(),"few apps keep grid");
        List<AppIndex.Entry> full = new ArrayList<>(entries);
        for (String pkg : Arrays.asList("com.android.contacts","com.android.messaging","com.android.dialer",
                "com.android.camera2","com.android.documentsui"))
            full.add(new AppIndex.Entry(pkg,pkg,pkg));
        List<AppIndex.Entry> dock=HomeLayout.dock(full, Collections.singleton("b"));
        check(dock.size()==4,"dock limit");
        check(dock.get(0).id.equals("b") && dock.get(1).id.equals("com.android.dialer"),"dock order");
        check(new java.util.HashSet<>(dock).size()==dock.size(),"no duplicates");
        check(full.size()==9,"all items remain searchable");
        System.out.println("ReignLauncher: " + checks + " checks passed");
    }
}
