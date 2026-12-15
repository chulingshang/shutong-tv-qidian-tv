package cn.shutong.tvreader;

import java.util.ArrayList;
import java.util.List;

/**
 * Estimates sentence highlight ranges from text and the duration of an entire audio segment.
 * This is a text-length/punctuation estimate, not forced alignment or server timestamps.
 * Ranges use UTF-16 offsets into the original segment, with an exclusive end. Surrounding
 * whitespace is excluded; closing quotation marks remain with the preceding sentence.
 * Instances are immutable and require no Android APIs (compatible with Android API 22).
 */
public final class SpeechTiming {
    private final int durationMs;
    private final int[] starts;
    private final int[] ends;
    private final long[] cumulativeWeights;

    private SpeechTiming(int durationMs, List<Sentence> sentences) {
        this.durationMs = Math.max(0, durationMs);
        int count = sentences.size();
        starts = new int[count];
        ends = new int[count];
        cumulativeWeights = new long[count];
        long total = 0;
        for (int i = 0; i < count; i++) {
            Sentence sentence = sentences.get(i);
            starts[i] = sentence.start;
            ends[i] = sentence.end;
            total += sentence.weight;
            cumulativeWeights[i] = total;
        }
    }

    /**
     * Splits at sentence-final punctuation or line breaks and apportions the duration by
     * Unicode code point length plus punctuation pauses. Decimal points stay in numbers.
     * A long passage without sentence punctuation is deliberately kept as one sentence.
     * Null, empty and whitespace-only text produce the empty range [0, 0).
     * A nonpositive duration selects the first sentence at every position.
     */
    public static SpeechTiming create(String segment, int durationMs) {
        String text = segment == null ? "" : segment;
        List<Sentence> sentences = new ArrayList<Sentence>();
        int start = 0;
        int offset = 0;
        while (offset < text.length()) {
            int cp = text.codePointAt(offset);
            int next = offset + Character.charCount(cp);
            if (isLineBreak(cp)) {
                addSentence(text, start, offset, 12, sentences);
                if (cp == '\r' && next < text.length() && text.charAt(next) == '\n') {
                    next++;
                }
                start = next;
            } else if (isTerminal(cp) && !isDecimalPoint(text, offset, cp)) {
                // Keep repeated punctuation, ellipses and immediately following closing quotes.
                while (next < text.length()) {
                    int following = text.codePointAt(next);
                    if (!isTerminal(following) && !isClosingAt(text, next)) {
                        break;
                    }
                    next += Character.charCount(following);
                }
                addSentence(text, start, next, 0, sentences);
                start = next;
            }
            offset = next;
        }
        addSentence(text, start, text.length(), 0, sentences);
        return new SpeechTiming(durationMs, sentences);
    }

    /** Returns the inclusive UTF-16 start offset of the estimated current sentence. */
    public int startAt(int positionMs) {
        return starts.length == 0 ? 0 : starts[indexAt(positionMs)];
    }

    /** Returns the exclusive UTF-16 end offset of the estimated current sentence. */
    public int endAt(int positionMs) {
        return ends.length == 0 ? 0 : ends[indexAt(positionMs)];
    }

    private int indexAt(int positionMs) {
        if (durationMs == 0 || positionMs <= 0) {
            return 0;
        }
        if (positionMs >= durationMs) {
            return starts.length - 1;
        }
        // Divide first to avoid overflowing a long for very large text/duration values.
        double target = ((double) positionMs / durationMs)
                * cumulativeWeights[cumulativeWeights.length - 1];
        int low = 0;
        int high = cumulativeWeights.length - 1;
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (target < cumulativeWeights[middle]) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return low;
    }

    private static void addSentence(String text, int start, int end, int pause,
                                    List<Sentence> sentences) {
        while (start < end) {
            int cp = text.codePointAt(start);
            if (!isWhitespace(cp)) {
                break;
            }
            start += Character.charCount(cp);
        }
        while (end > start) {
            int cp = text.codePointBefore(end);
            if (!isWhitespace(cp)) {
                break;
            }
            end -= Character.charCount(cp);
        }
        if (start == end) {
            return;
        }
        long weight = pause;
        for (int offset = start; offset < end; ) {
            int cp = text.codePointAt(offset);
            if (isTerminal(cp)) {
                weight += 12;
            } else if (cp == ',' || cp == '，' || cp == '、') {
                weight += 6;
            } else if (cp == ':' || cp == '：' || cp == ';' || cp == '；') {
                weight += 8;
            } else if (isWhitespace(cp)) {
                weight += 2;
            } else if (!isClosingMark(cp)) {
                weight += 10;
            }
            offset += Character.charCount(cp);
        }
        sentences.add(new Sentence(start, end, Math.max(1L, weight)));
    }

    private static boolean isWhitespace(int cp) {
        return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
    }

    private static boolean isLineBreak(int cp) {
        return cp == '\n' || cp == '\r' || cp == 0x2028 || cp == 0x2029;
    }

    private static boolean isTerminal(int cp) {
        return cp == '.' || cp == '!' || cp == '?' || cp == '。' || cp == '！'
                || cp == '？' || cp == '…' || cp == '｡';
    }

    private static boolean isClosingMark(int cp) {
        return cp == '"' || cp == '\'' || cp == '”' || cp == '’' || cp == '»'
                || cp == ')' || cp == '）' || cp == ']' || cp == '】'
                || cp == '》' || cp == '〉' || cp == '」' || cp == '』';
    }

    private static boolean isDecimalPoint(String text, int offset, int cp) {
        return cp == '.' && offset > 0 && offset + 1 < text.length()
                && Character.isDigit(text.codePointBefore(offset))
                && Character.isDigit(text.codePointAt(offset + 1));
    }

    private static boolean isClosingAt(String text, int offset) {
        int cp = text.codePointAt(offset);
        if (cp != '\'' && cp != '"') {
            return isClosingMark(cp);
        }
        // Straight quotes can open the next sentence immediately after a curly closer.
        // Only consume them here when an earlier corresponding opener is still unmatched.
        // Search the segment prefix because a quotation can span several sentences.
        int count = 0;
        for (int i = 0; i < offset; i++) {
            if (text.charAt(i) == cp) {
                boolean contraction = cp == '\'' && i > 0 && i + 1 < text.length()
                        && Character.isLetterOrDigit(text.codePointBefore(i))
                        && Character.isLetterOrDigit(text.codePointAt(i + 1));
                if (!contraction) {
                    count++;
                }
            }
        }
        return (count & 1) != 0;
    }

    private static final class Sentence {
        final int start;
        final int end;
        final long weight;

        Sentence(int start, int end, long weight) {
            this.start = start;
            this.end = end;
            this.weight = weight;
        }
    }
}
