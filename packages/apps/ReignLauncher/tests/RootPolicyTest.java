package org.reignos.monitor;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

/** Shared host suite for both APKs. Credential and framework integration require an AVD. */
public final class RootPolicyTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Failure #" + (checks + 1));
        checks++;
    }

    private static RootPolicy.Change request(boolean block) {
        return new RootPolicy.Change("org.reignos.test", block, 100);
    }

    public static void main(String[] args) {
        RootPolicy policy = new RootPolicy(Collections.emptySet(), "");
        check(policy.blocked().isEmpty());
        check(policy.history().isEmpty());
        check(!policy.apply(null, true, true, true, 101, 200));
        RootPolicy.Change canceled = request(true);
        check(!policy.apply(canceled, false, true, true, 101, 200));
        check(!policy.apply(canceled, true, true, true, 102, 200));
        check(!policy.apply(request(true), true, false, true, 101, 200));
        check(!policy.apply(request(true), true, true, false, 101, 200));
        check(!policy.apply(request(true), true, true, true, 99, 200));
        check(!policy.apply(request(true), true, true, true, 60100, 200));
        check(!policy.apply(request(false), true, true, true, 101, 200));
        check(policy.blocked().isEmpty() && policy.history().isEmpty());
        RootPolicy.Change first = request(true);
        check(policy.apply(first, true, true, true, 60099, 201));
        check(!policy.apply(request(true), true, true, true, 101, 202));
        check(policy.blocked().contains("org.reignos.test"));
        check(policy.history().equals(Collections.singletonList("201 + org.reignos.test")));
        check(policy.apply(request(false), true, true, true, 101, 203));
        check(policy.blocked().isEmpty());
        check(!policy.apply(first, true, true, true, 60099, 204));
        check(policy.history().equals(Arrays.asList("203 - org.reignos.test", "201 + org.reignos.test")));
        boolean rejected = false;
        try {
            new RootPolicy.Change("pkg\n123 + app", true, 101);
        } catch (IllegalArgumentException e) {
            rejected = true;
        }
        check(rejected);
        for (int i = 0; i < 35; i++)
            if (!policy.apply(request(i % 2 == 0), true, true, true, 101, 300 + i))
                throw new AssertionError("Failed to record event");
        check(policy.history().size() == RootPolicy.LIMIT);
        check(policy.history().get(0).equals("334 + org.reignos.test"));
        check(policy.history().get(29).equals("305 - org.reignos.test"));
        HashSet<String> saved = new HashSet<>(policy.blocked());
        RootPolicy copy = new RootPolicy(saved, String.join("\n", policy.history()));
        saved.clear();
        check(copy.blocked().equals(policy.blocked()));
        check(copy.history().equals(policy.history()));
        RootPolicy malformed = new RootPolicy(Collections.emptySet(),
                "not a timestamp + test\n101 + xyz\n99999999999999999999 + invalid");
        check(malformed.history().equals(Collections.singletonList("101 + xyz")));
        System.out.println("Reign Root • " + checks + " checks passed");
    }
}
