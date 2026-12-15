import cn.shutong.tvreader.SpeechTiming;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Standalone test: compile together with SpeechTiming.java; no Android or JUnit required. */
public final class SpeechTimingTest {
    private static int checks;

    public static void main(String[] args) {
        expectSentences("你好。Hello world! 混合 English？末句", "你好。", "Hello world!",
                "混合 English？", "末句");
        expectSentences("他说：“你好！”她说：‘再见。’\"Done?\"", "他说：“你好！”",
                "她说：‘再见。’", "\"Done?\"");
        expectSentences("'Don't stop.'\"Go!\"", "'Don't stop.'", "\"Go!\"");
        expectSentences("\"One. Two.\" 'Three. Four.'", "\"One.", "Two.\"", "'Three.", "Four.'");
        expectSentences("\"One\nTwo.\"", "\"One", "Two.\"");
        expectSentences("他说：“你好！” 她说：‘再见。’ \"Done?\"", "他说：“你好！”",
                "她说：‘再见。’", "\"Done?\"");
        expectSentences("First... Really?! “当然。”（好了！）", "First...", "Really?!",
                "“当然。”", "（好了！）");
        expectSentences("\r\n\n 首行\r\n\r\n第二行\n Third\u2028Fourth\u2029最后\n",
                "首行", "第二行", "Third", "Fourth", "最后");
        expectSentences("\t  末尾空白。  \n\t\u00a0\u3000", "末尾空白。");
        expectSentences("短", "短");
        expectSentences("A!", "A!");
        expectSentences("这是一段没有句末标点的长文字以及English words 和逗号，这里保持完整而不强行切断，直到文本结束",
                "这是一段没有句末标点的长文字以及English words 和逗号，这里保持完整而不强行切断，直到文本结束");
        expectSentences("Price 3.14 dollars. 温度2.5度。", "Price 3.14 dollars.", "温度2.5度。");
        expectSentences("😀你好！ 𠀀与emoji🚀。Last🧑‍🚀", "😀你好！", "𠀀与emoji🚀。", "Last🧑‍🚀");
        expectSentences("！？\n\n好！", "！？", "好！");

        for (String empty : new String[] { null, "", " \r\n\t\u00a0\u3000" }) {
            for (int duration : new int[] { -1, 0, 1, 1000 }) {
                SpeechTiming timing = SpeechTiming.create(empty, duration);
                for (int position : new int[] { Integer.MIN_VALUE, -1, 0, 1, Integer.MAX_VALUE }) {
                    equal(0, timing.startAt(position), "empty start");
                    equal(0, timing.endAt(position), "empty end");
                }
            }
        }

        for (int duration : new int[] { Integer.MIN_VALUE, -50, 0 }) {
            SpeechTiming timing = SpeechTiming.create(" 一。 二。 ", duration);
            for (int position : new int[] { Integer.MIN_VALUE, -1, 0, 1, Integer.MAX_VALUE }) {
                equal(1, timing.startAt(position), "nonpositive duration selects first start");
                equal(3, timing.endAt(position), "nonpositive duration selects first end");
            }
        }

        SpeechTiming weighted = SpeechTiming.create("甲。乙乙乙。", 640);
        equal(0, weighted.startAt(219), "weighted first sentence");
        equal(2, weighted.startAt(220), "exact boundary belongs to next sentence");
        equal(6, weighted.endAt(640), "duration endpoint includes whole last sentence");
        equal(0, weighted.startAt(Integer.MIN_VALUE), "negative position clamps");
        equal(2, weighted.startAt(Integer.MAX_VALUE), "overshoot clamps");

        // With equal code point counts, the comma pause makes the first range last longer.
        SpeechTiming paused = SpeechTiming.create("甲，乙。丙丁。", 1000);
        equal(0, paused.startAt(530), "comma adds pause weight");
        equal(4, paused.startAt(550), "next sentence after comma-weighted interval");

        String many = "😀。a!𠀀？终句🧑‍🚀 ";
        for (int duration : new int[] { 1, 2, 3, 7, 100, 1000, Integer.MAX_VALUE }) {
            verifyMonotonic(many, duration);
        }
        System.out.println("SpeechTimingTest passed: " + checks + " checks");
    }

    private static void expectSentences(String text, String... expected) {
        SpeechTiming timing = SpeechTiming.create(text, 10000);
        List<String> actual = new ArrayList<String>();
        int previousStart = -1;
        for (int position = 0; position <= 10000; position++) {
            int start = timing.startAt(position);
            int end = timing.endAt(position);
            check(start <= end && end <= text.length(), "valid range");
            check(!splitsPair(text, start) && !splitsPair(text, end), "UTF-16 boundary");
            if (start != previousStart) {
                actual.add(text.substring(start, end));
                previousStart = start;
            }
        }
        check(actual.equals(Arrays.asList(expected)), "sentences: expected "
                + Arrays.toString(expected) + ", actual " + actual);
        verifyMonotonic(text, 10000);
    }

    private static void verifyMonotonic(String text, int duration) {
        SpeechTiming timing = SpeechTiming.create(text, duration);
        int previousStart = -1;
        int previousEnd = -1;
        for (int i = 0; i <= 2000; i++) {
            int position = (int) ((long) duration * i / 2000);
            int start = timing.startAt(position);
            int end = timing.endAt(position);
            check(start >= previousStart && end >= previousEnd, "monotonic boundaries");
            check(start < end && end <= text.length(), "nonempty bounded sentence");
            check(!splitsPair(text, start) && !splitsPair(text, end), "surrogate pair preserved");
            previousStart = start;
            previousEnd = end;
        }
        int meaningfulEnd = text.length();
        while (meaningfulEnd > 0) {
            int cp = text.codePointBefore(meaningfulEnd);
            if (!Character.isWhitespace(cp) && !Character.isSpaceChar(cp)) {
                break;
            }
            meaningfulEnd -= Character.charCount(cp);
        }
        equal(meaningfulEnd, timing.endAt(duration), "last sentence complete");
        equal(timing.startAt(0), timing.startAt(Integer.MIN_VALUE), "left clamp");
        equal(timing.endAt(duration), timing.endAt(Integer.MAX_VALUE), "right clamp");
    }

    private static boolean splitsPair(String text, int offset) {
        return offset > 0 && offset < text.length()
                && Character.isHighSurrogate(text.charAt(offset - 1))
                && Character.isLowSurrogate(text.charAt(offset));
    }

    private static void equal(int expected, int actual, String message) {
        check(expected == actual, message + ": expected " + expected + ", actual " + actual);
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
