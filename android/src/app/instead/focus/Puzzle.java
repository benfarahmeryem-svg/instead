package app.instead.focus;

import java.util.Random;

/** Thinking tasks with whole-number answers. No Android imports, so it runs on a plain JVM. */
final class Puzzle {
    static final int KINDS = 3;
    final String title, question, answer;
    final int showSeconds;   // above 0: hide the question after this long

    private Puzzle(String t, String q, String a, int s) { title = t; question = q; answer = a; showSeconds = s; }

    /** level 0 is the first unlock of the day; numbers grow with it. */
    static Puzzle make(int kind, int level, Random r) {
        int l = Math.min(level, 6);
        switch (kind % KINDS) {
            case 0: {
                int a = 13 + r.nextInt(30 + 10 * l), b = 6 + r.nextInt(4 + l), c = 17 + r.nextInt(70);
                boolean plus = r.nextBoolean() || a * b <= c;
                return new Puzzle("Work it out in your head", a + " × " + b + (plus ? " + " : " − ") + c, String.valueOf(plus ? a * b + c : a * b - c), 0);
            }
            case 1: {
                StringBuilder s = new StringBuilder();
                int n = 6 + l / 2;
                while (s.length() < n) {
                    char c = (char) ('1' + r.nextInt(9));
                    if (s.length() == 0 || s.charAt(s.length() - 1) != c) s.append(c);
                }
                return new Puzzle("Remember these digits, then type them backwards", s.toString(), new StringBuilder(s).reverse().toString(), 6);
            }
            default: {
                int start = 2 + r.nextInt(9), step = 2 + r.nextInt(4 + l), v = start;
                StringBuilder q = new StringBuilder();
                boolean twice = r.nextBoolean();
                for (int i = 0; i < 5; i++) {
                    q.append(v).append(", ");
                    v = twice ? v * 2 + step : v + step * (i + 1);
                }
                return new Puzzle("What number comes next?", q + "?", String.valueOf(v), 0);
            }
        }
    }
}
