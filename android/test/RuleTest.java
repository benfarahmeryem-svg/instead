package app.instead.focus;
public class RuleTest {
    static void eq(Object a, Object b, String m) { if (!a.equals(b)) throw new AssertionError(m + ": " + a + " != " + b); }
    public static void main(String[] x) {
        long t = 1_000_000_000L, d = 100;
        Rule r = new Rule(30);
        eq(r.set(60, t, d, false), false, "loosening waits"); eq(r.value(d), 30, "same today"); eq(r.value(d + 1), 60, "tomorrow");
        r = new Rule(30); eq(r.set(60, t, d, true), true, "free setup"); eq(r.value(d), 60, "free value");
        r = new Rule(30); eq(r.set(5, t, d, false), true, "tighten"); eq(r.set(30, t + 1000, d, false), true, "undo in grace"); eq(r.value(d), 30, "undone");
        r = new Rule(30); r.set(5, t, d, false); eq(r.set(60, t + 1000, d, false), false, "no exploit via grace"); eq(r.value(d), 5, "still 5");
        r = new Rule(30); r.set(5, t, d, false); eq(r.set(30, t + Rule.GRACE, d, false), false, "grace over");
        r = new Rule(30); r.set(60, t, d, false); r.set(15, t, d, false); eq(r.value(d + 1), 15, "tightening cancels pending");
        r = Rule.parse(r.toString(), 1); eq(r.value(d), 15, "round trip");
        java.util.Random rnd = new java.util.Random(1);
        for (int i = 0; i < 60000; i++) {
            Puzzle z = Puzzle.make(i, i / 3 % 12, rnd);
            if (!z.answer.matches("[1-9]\\d{0,9}")) throw new AssertionError(z.question + " -> " + z.answer);
            if (i % 3 == 0) { String[] q = z.question.split(" "); int v = Integer.parseInt(q[0]) * Integer.parseInt(q[2]), c = Integer.parseInt(q[4]);
                eq(String.valueOf(q[3].equals("+") ? v + c : v - c), z.answer, z.question); }
            if (i < 9) System.out.println("  " + z.question + " -> " + z.answer);
        }
        System.out.println("Rule and puzzle tests passed");
    }
}
