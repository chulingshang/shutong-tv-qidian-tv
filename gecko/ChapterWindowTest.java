package cn.shutong.tvreader;

import java.util.Arrays;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Dependency-free tests for ChapterWindow. Run with the JDK launcher:
 * java -cp <out-dir> cn.shutong.tvreader.ChapterWindowTest
 */
public final class ChapterWindowTest {
 private static int assertions = 0;

 private static void check(boolean ok, String message) {
  assertions++;
  if (!ok) {
   throw new AssertionError(message);
  }
 }

 private static void equal(Object actual, Object expected, String message) {
  assertions++;
  if (actual == null ? expected != null : !actual.equals(expected)) {
   throw new AssertionError(message + " expected=<" + expected + "> actual=<" + actual + ">");
  }
 }

 private static void equal(long actual, long expected, String message) {
  assertions++;
  if (actual != expected) {
   throw new AssertionError(message + " expected=<" + expected + "> actual=<" + actual + ">");
  }
 }

 private static void arrayEq(int[] actual, int[] expected, String message) {
  assertions++;
  if (!Arrays.equals(actual, expected)) {
   throw new AssertionError(message + " expected=" + Arrays.toString(expected)
       + " actual=" + (actual == null ? "null" : Arrays.toString(actual)));
  }
 }

 private static void expectIAE(Runnable action, String message) {
  assertions++;
  try {
   action.run();
  } catch (IllegalArgumentException expected) {
   return;
  }
  throw new AssertionError("expected IllegalArgumentException: " + message);
 }

 private static boolean hasText(String text) {
  if (text == null || text.length() == 0) {
   return false;
  }
  for (int i = 0; i < text.length(); i++) {
   if (!Character.isWhitespace(text.charAt(i))) {
    return true;
   }
  }
  return false;
 }

 /** Checks structural invariants without calling get(), so hit/miss counts stay exact. */
 private static void checkState(ChapterWindow w, String book, int current, Integer total, String label) {
  check(w.size() <= ChapterWindow.CAPACITY, label + ": size <= CAPACITY");
  int[] idx = w.indices();
  equal(w.size(), idx.length, label + ": indices length equals size");
  if (book == null) {
   equal(w.bookId(), null, label + ": inactive bookId");
   equal(w.current(), -1, label + ": inactive current");
   equal(w.size(), 0, label + ": inactive size");
   equal(idx.length, 0, label + ": inactive indices");
   arrayEq(w.prefetchTargets(), new int[0], label + ": inactive prefetch targets");
   return;
  }
  equal(w.bookId(), book, label + ": bookId");
  equal(w.current(), current, label + ": current");
  check(current >= 0, label + ": current is nonnegative");
  int last = total == null ? Integer.MAX_VALUE : total.intValue() - 1;
  check(last >= 0, label + ": total is positive");
  int previousIndex = -1;
  for (int i = 0; i < idx.length; i++) {
   int value = idx[i];
   check(value >= 0 && value <= last, label + ": cached index in range: " + value);
   check((long) value - (long) current >= -1L && (long) value - (long) current <= 1L,
       label + ": cached index is current or immediate neighbour: " + value);
   check(value > previousIndex, label + ": indices strictly ascending");
   check(w.contains(value), label + ": contains cached index " + value);
   previousIndex = value;
  }
  if (current >= 2) {
   check(!w.contains(current - 2), label + ": chapter two behind current is absent");
  }
  if (current <= last - 2) {
   check(!w.contains(current + 2), label + ": chapter two ahead of current is absent");
  }
  int[] expected = new int[2];
  int n = 0;
  if (current != Integer.MAX_VALUE) {
   int next = current + 1;
   if (next <= last && !w.contains(next)) {
    expected[n++] = next;
   }
  }
  if (current > 0) {
   int prev = current - 1;
   if (!w.contains(prev)) {
    expected[n++] = prev;
   }
  }
  int[] targets = w.prefetchTargets();
  arrayEq(targets, Arrays.copyOf(expected, n), label + ": exact next-then-prev prefetch targets");
  for (int i = 0; i < targets.length; i++) {
   check(targets[i] != current, label + ": current is never a prefetch target");
  }
 }

 private static final class Oracle {
  String book;
  int current = -1;
  Integer total;
  final TreeMap<Integer, String> pages = new TreeMap<Integer, String>();
  long hits;
  long misses;
  long evictions;
  long rejected;

  boolean inWindow(int index) {
   if (index < 0) {
    return false;
   }
   long limit = total == null ? (long) Integer.MAX_VALUE + 1L : (long) total.intValue();
   long delta = (long) index - (long) current;
   return (long) index < limit && delta >= -1L && delta <= 1L;
  }

  void enter(String newBook, int newCurrent, String body, Integer newTotal) {
   if (book == null || !book.equals(newBook)) {
    evictions += pages.size();
    pages.clear();
    book = newBook;
   }
   total = newTotal;
   current = newCurrent;
   Iterator<Map.Entry<Integer, String>> it = pages.entrySet().iterator();
   while (it.hasNext()) {
    if (!inWindow(it.next().getKey().intValue())) {
     it.remove();
     evictions++;
    }
   }
   Integer key = Integer.valueOf(newCurrent);
   if (hasText(body)) {
    pages.put(key, body);
   } else if (pages.remove(key) != null) {
    evictions++;
   }
  }

  void retain(String candidateBook, int index, String body) {
   if (book == null || candidateBook == null || !book.equals(candidateBook) || !hasText(body)
       || !inWindow(index)) {
    rejected++;
    return;
   }
   pages.put(Integer.valueOf(index), body);
  }

  String get(int index) {
   String body = index < 0 ? null : pages.get(Integer.valueOf(index));
   if (body == null) {
    misses++;
   } else {
    hits++;
   }
   return body;
  }

  void clear() {
   evictions += pages.size();
   pages.clear();
   book = null;
   current = -1;
   total = null;
  }
 }

 private static void checkAgainst(ChapterWindow w, Oracle oracle, String label) {
  checkState(w, oracle.book, oracle.current, oracle.total, label);
  int[] expected = new int[oracle.pages.size()];
  int n = 0;
  for (Integer key : oracle.pages.keySet()) {
   expected[n++] = key.intValue();
  }
  arrayEq(w.indices(), expected, label + ": cached index set");
  equal(w.size(), oracle.pages.size(), label + ": cached count");
  for (Map.Entry<Integer, String> entry : oracle.pages.entrySet()) {
   oracle.hits++;
   equal(w.get(entry.getKey().intValue()), entry.getValue(), label + ": body at " + entry.getKey());
  }
  for (int i = -4; i <= 84; i++) {
   check(w.contains(i) == oracle.pages.containsKey(Integer.valueOf(i)), label + ": contains " + i);
  }
  equal(w.hits(), oracle.hits, label + ": hits");
  equal(w.misses(), oracle.misses, label + ": misses");
  equal(w.evictions(), oracle.evictions, label + ": evictions");
  equal(w.rejectedRetains(), oracle.rejected, label + ": rejectedRetains");
 }

 private static void initialAndBoundaries() {
  ChapterWindow w = new ChapterWindow();
  checkState(w, null, -1, null, "new window");
  arrayEq(w.indices(), new int[0], "new window indices");
  equal(w.bookId(), null, "new window bookId");
  equal(w.current(), -1, "new window current");
  equal(w.size(), 0, "new window size");
  equal(w.get(0), null, "get on empty window misses");
  equal(w.get(-5), null, "negative get misses");
  check(!w.contains(0), "empty window contains nothing");
  equal(w.hits(), 0L, "new window hits");
  equal(w.misses(), 2L, "new window misses");

  w.enter("A", 5, "five");
  checkState(w, "A", 5, null, "enter A5");
  arrayEq(w.indices(), new int[] {5}, "only current cached");
  equal(w.get(5), "five", "current body hit");
  check(w.contains(5), "contains current");
  check(!w.contains(4) && !w.contains(6), "neighbours not cached yet");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "initial targets are next then prev");
  equal(w.get(4), null, "prev miss");
  equal(w.get(6), null, "next miss");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "reads do not fill cache");
  equal(w.hits(), 1L, "one hit");
  equal(w.misses(), 4L, "four misses");
  equal(w.evictions(), 0L, "no eviction yet");

  w.enter("A", 0, "zero");
  checkState(w, "A", 0, null, "same book first chapter");
  arrayEq(w.indices(), new int[] {0}, "old current evicted on same-book move");
  arrayEq(w.prefetchTargets(), new int[] {1}, "first chapter has no prev target");
  equal(w.evictions(), 1L, "old chapter evicted");

  w.enter("B", 2, "two");
  checkState(w, "B", 2, null, "new book");
  arrayEq(w.indices(), new int[] {2}, "new book only current cached");
  arrayEq(w.prefetchTargets(), new int[] {3, 1}, "new book initial targets");
  equal(w.evictions(), 2L, "old book entry evicted");
  equal(w.get(0), null, "old book body gone");

  ChapterWindow t = new ChapterWindow();
  t.enter("book", 1, "one", 3);
  checkState(t, "book", 1, 3, "known total 3 middle");
  arrayEq(t.prefetchTargets(), new int[] {2, 0}, "known total initial targets");
  arrayEq(t.retain("book", 0, "zero"), new int[0], "retain prev");
  arrayEq(t.prefetchTargets(), new int[] {2}, "next still missing");
  arrayEq(t.retain("book", 2, "two"), new int[0], "retain next");
  arrayEq(t.prefetchTargets(), new int[0], "both neighbours cached");
  checkState(t, "book", 1, 3, "full known-total window");

  ChapterWindow last = new ChapterWindow();
  last.enter("book", 2, "two", 3);
  checkState(last, "book", 2, 3, "last known chapter");
  arrayEq(last.prefetchTargets(), new int[] {1}, "no next past known total");
  long rej = last.rejectedRetains();
  arrayEq(last.retain("book", 3, "three"), new int[0], "retain beyond total returns empty");
  equal(last.rejectedRetains(), rej + 1L, "retain beyond total rejected");
  check(!last.contains(3), "retain cannot grow beyond total");
  equal(last.get(3), null, "out-of-range body absent");
  checkState(last, "book", 2, 3, "still bounded");

  ChapterWindow only = new ChapterWindow();
  only.enter("only", 0, "only body", 1);
  checkState(only, "only", 0, 1, "single chapter book");
  arrayEq(only.prefetchTargets(), new int[0], "single chapter has no targets");
  rej = only.rejectedRetains();
  only.retain("only", 1, "bad");
  only.retain("only", -1, "bad");
  equal(only.rejectedRetains(), rej + 2L, "out-of-range retains rejected in single chapter book");
  equal(only.size(), 1, "single chapter size");

  final ChapterWindow g = new ChapterWindow();
  g.enter("A", 5, "five");
  expectIAE(() -> g.enter(null, 1, "x"), "null book");
  expectIAE(() -> g.enter("", 1, "x"), "empty book");
  expectIAE(() -> g.enter("   ", 1, "x"), "blank book");
  expectIAE(() -> g.enter("\u3000", 1, "x"), "unicode-space book");
  expectIAE(() -> g.enter("A", -1, "x"), "negative current");
  expectIAE(() -> g.enter("A", Integer.MIN_VALUE, "x"), "minimum current");
  expectIAE(() -> g.enter("A", 5, "x", 0), "zero total");
  expectIAE(() -> g.enter("A", 5, "x", -2), "negative total other than UNKNOWN_TOTAL");
  expectIAE(() -> g.enter("A", 5, "x", Integer.MIN_VALUE), "minimum total");
  expectIAE(() -> g.enter("A", 3, "x", 3), "current equal to total");
  expectIAE(() -> g.enter("A", 4, "x", 3), "current above total");
  checkState(g, "A", 5, null, "rejected enter leaves state");
  equal(g.get(5), "five", "rejected enter leaves body");
  equal(g.evictions(), 0L, "rejected enter does not evict");
  g.enter("A", 5, "five", 10);
  checkState(g, "A", 5, 10, "same chapter gains known bound");
  expectIAE(() -> g.enter("B", 10, "x", 10), "invalid new-book current is atomic");
  expectIAE(() -> g.enter("B", 0, "x", -2), "invalid new-book total is atomic");
  checkState(g, "A", 5, 10, "invalid new-book enter does not clear old book");
  equal(g.bookId(), "A", "old book intact after invalid switch");
  equal(g.get(5), "five", "old body intact after invalid switch");

  ChapterWindow max = new ChapterWindow();
  max.enter("A", Integer.MAX_VALUE, "max");
  checkState(max, "A", Integer.MAX_VALUE, null, "maximum int current");
  arrayEq(max.prefetchTargets(), new int[] {Integer.MAX_VALUE - 1},
      "maximum int current has only prev target");
  arrayEq(max.retain("A", Integer.MAX_VALUE - 1, "max-prev"), new int[0], "retain prev at max int");
  arrayEq(max.indices(), new int[] {Integer.MAX_VALUE - 1, Integer.MAX_VALUE},
      "max int window cached without overflow");
  arrayEq(max.prefetchTargets(), new int[0], "max int full window targets");
  max.enter("A", Integer.MAX_VALUE - 1, "max-prev-current");
  checkState(max, "A", Integer.MAX_VALUE - 1, null, "move from max int");
  arrayEq(max.indices(), new int[] {Integer.MAX_VALUE - 1, Integer.MAX_VALUE},
      "max int kept when moving one back");
  arrayEq(max.prefetchTargets(), new int[] {Integer.MAX_VALUE - 2}, "prev missing at max-1");
  max.enter("A", Integer.MAX_VALUE - 2, "max-prev2");
  checkState(max, "A", Integer.MAX_VALUE - 2, null, "move to max-2");
  arrayEq(max.indices(), new int[] {Integer.MAX_VALUE - 2, Integer.MAX_VALUE - 1},
      "max int evicted at max-2");
  arrayEq(max.prefetchTargets(), new int[] {Integer.MAX_VALUE - 3}, "only prev target at max-2");

  ChapterWindow km = new ChapterWindow();
  km.enter("A", Integer.MAX_VALUE - 1, "last", Integer.MAX_VALUE);
  checkState(km, "A", Integer.MAX_VALUE - 1, Integer.MAX_VALUE, "max known total last chapter");
  arrayEq(km.prefetchTargets(), new int[] {Integer.MAX_VALUE - 2}, "max known total has no next");
  rej = km.rejectedRetains();
  arrayEq(km.retain("A", Integer.MAX_VALUE, "overflow"), new int[0],
      "retain max index beyond known total returns empty");
  equal(km.rejectedRetains(), rej + 1L, "overflow retain rejected");
  check(!km.contains(Integer.MAX_VALUE), "no overflow entry cached");
  km.retain("A", Integer.MAX_VALUE - 2, "prev");
  checkState(km, "A", Integer.MAX_VALUE - 1, Integer.MAX_VALUE, "max known total full");
  arrayEq(km.prefetchTargets(), new int[0], "max known total full targets");
 }

 private static void prefetchHitsMissesAndRetainValidation() {
  ChapterWindow w = new ChapterWindow();
  equal(w.get(0), null, "cold miss");
  w.enter("A", 5, "five");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "initial targets");
  equal(w.get(5), "five", "hit current");
  equal(w.get(4), null, "miss prev before fill");
  equal(w.hits(), 1L, "hits after current");
  equal(w.misses(), 2L, "misses cold plus prev");
  arrayEq(w.retain("A", 4, "four"), new int[0], "fill prev");
  equal(w.get(4), "four", "hit prev");
  arrayEq(w.prefetchTargets(), new int[] {6}, "prev filled next remains");
  arrayEq(w.retain("A", 6, "six"), new int[0], "fill next");
  arrayEq(w.prefetchTargets(), new int[0], "all neighbours filled");
  equal(w.size(), 3, "three cached");
  equal(w.evictions(), 0L, "no eviction from retains");
  equal(w.rejectedRetains(), 0L, "no rejection from valid retains");
  equal(w.get(4), "four", "hit prev again");
  equal(w.get(5), "five", "hit current again");
  equal(w.get(6), "six", "hit next");
  equal(w.get(7), null, "out-of-window miss");
  equal(w.get(-1), null, "negative miss");
  equal(w.hits(), 5L, "five hits total");
  equal(w.misses(), 4L, "four misses total");
  checkState(w, "A", 5, null, "all neighbours cached");

  arrayEq(w.retain("A", 5, "five"), new int[0], "duplicate current retain");
  arrayEq(w.retain("A", 6, "six"), new int[0], "duplicate neighbour retain");
  equal(w.size(), 3, "duplicates do not grow cache");
  equal(w.get(6), "six", "duplicate keeps body");
  equal(w.evictions(), 0L, "duplicates do not evict");
  arrayEq(w.retain("A", 6, "six-revised"), new int[0], "refresh in-window body");
  equal(w.get(6), "six-revised", "latest accepted in-window body wins");
  arrayEq(w.indices(), new int[] {4, 5, 6}, "refresh keeps indices");
  equal(w.evictions(), 0L, "refresh is not eviction");
  equal(w.size(), 3, "refresh keeps size");

  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 6, null), new int[0], "null body retain rejected");
  arrayEq(w.retain("A", 6, ""), new int[0], "empty body retain rejected");
  arrayEq(w.retain("A", 6, " \t\n\u3000"), new int[0], "whitespace body retain rejected");
  equal(w.rejectedRetains(), rej + 3L, "three blank retains rejected");
  equal(w.get(6), "six-revised", "blank retain cannot erase cached body");
  equal(w.size(), 3, "blank retain keeps size");

  rej = w.rejectedRetains();
  long h = w.hits();
  long m = w.misses();
  arrayEq(w.retain(null, 5, "x"), new int[0], "null book retain rejected");
  arrayEq(w.retain("", 5, "x"), new int[0], "empty book retain rejected");
  arrayEq(w.retain("B", 5, "x"), new int[0], "wrong book retain rejected");
  arrayEq(w.retain("A", -1, "x"), new int[0], "negative index retain rejected");
  arrayEq(w.retain("A", 3, "x"), new int[0], "current-2 retain rejected");
  arrayEq(w.retain("A", 7, "x"), new int[0], "current+2 retain rejected");
  arrayEq(w.retain("A", 100, "x"), new int[0], "far index retain rejected");
  equal(w.rejectedRetains(), rej + 7L, "seven invalid retains rejected");
  equal(w.hits(), h, "rejected retains do not count hits");
  equal(w.misses(), m, "rejected retains do not count misses");
  equal(w.size(), 3, "rejected retains do not change size");
  equal(w.get(5), "five", "current intact after invalid retains");
  equal(w.get(4), "four", "prev intact after invalid retains");
  equal(w.get(6), "six-revised", "next intact after invalid retains");
  checkState(w, "A", 5, null, "state intact after invalid retains");
 }

 private static void forwardEvictsUpperChapterAndPrefetchesNextNext() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 5, "five");
  w.retain("A", 4, "four");
  w.retain("A", 6, "six");
  checkState(w, "A", 5, null, "forward start full");
  long ev = w.evictions();
  equal(ev, 0L, "forward start no evictions");

  w.enter("A", 6, "six");
  checkState(w, "A", 6, null, "advance 5 to 6");
  arrayEq(w.indices(), new int[] {5, 6}, "advance keeps prev and current, evicts old prev");
  equal(w.evictions(), ev + 1L, "advance evicts exactly one chapter");
  equal(w.get(4), null, "jump back to evicted chapter misses");
  equal(w.get(5), "five", "previous chapter retained on advance");
  equal(w.get(6), "six", "current body retained on advance");
  arrayEq(w.prefetchTargets(), new int[] {7}, "advance prefetches new next chapter");

  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 4, "four-stale"), new int[0], "stale upper chapter retain returns empty");
  equal(w.rejectedRetains(), rej + 1L, "stale upper chapter retain rejected");
  check(!w.contains(4), "stale retain cannot resurrect evicted chapter");
  equal(w.size(), 2, "stale retain does not grow size");
  arrayEq(w.prefetchTargets(), new int[] {7}, "stale retain does not change targets");
  equal(w.get(4), null, "stale retain left chapter missing");

  w.retain("A", 7, "seven");
  checkState(w, "A", 6, null, "forward prefetched next");
  arrayEq(w.indices(), new int[] {5, 6, 7}, "forward window filled");
  arrayEq(w.prefetchTargets(), new int[0], "forward targets satisfied");
  equal(w.get(7), "seven", "forward prefetched body hit");
  equal(w.evictions(), ev + 1L, "retain causes no eviction");

  w.enter("A", 7, "seven");
  checkState(w, "A", 7, null, "advance 6 to 7");
  arrayEq(w.indices(), new int[] {6, 7}, "second advance evicts chapter 5");
  equal(w.evictions(), ev + 2L, "second advance evicts one more");
  arrayEq(w.prefetchTargets(), new int[] {8}, "second advance targets chapter 8");
  equal(w.get(5), null, "chapter 5 now misses");
  equal(w.get(6), "six", "chapter 6 retained");
  equal(w.get(7), "seven", "chapter 7 current");

  w.enter("A", 7, "seven");
  checkState(w, "A", 7, null, "duplicate enter same chapter");
  arrayEq(w.indices(), new int[] {6, 7}, "duplicate enter keeps cache");
  equal(w.evictions(), ev + 2L, "duplicate enter does not evict");
  arrayEq(w.prefetchTargets(), new int[] {8}, "duplicate enter keeps targets");

  w.enter("A", 8, "");
  checkState(w, "A", 8, null, "advance with empty current body");
  arrayEq(w.indices(), new int[] {7}, "empty current not cached; chapter 6 evicted");
  equal(w.evictions(), ev + 3L, "empty advance evicts chapter 6");
  equal(w.get(8), null, "empty current body is a miss");
  arrayEq(w.prefetchTargets(), new int[] {9}, "next-next still targeted when current empty");
  w.retain("A", 8, "eight");
  arrayEq(w.indices(), new int[] {7, 8}, "retain fills empty current");
  arrayEq(w.prefetchTargets(), new int[] {9}, "next target remains after current fill");
  equal(w.get(8), "eight", "filled current body hit");
  w.retain("A", 9, "nine");
  checkState(w, "A", 8, null, "window after empty-current recovery");
  arrayEq(w.indices(), new int[] {7, 8, 9}, "recovered window full");
  arrayEq(w.prefetchTargets(), new int[0], "recovered window targets satisfied");
  equal(w.get(9), "nine", "prefetched chapter 9 body");

  w.enter("A", 9, "nine-updated");
  checkState(w, "A", 9, null, "advance 8 to 9");
  arrayEq(w.indices(), new int[] {8, 9}, "advance evicts chapter 7");
  equal(w.evictions(), ev + 4L, "third non-empty advance evicts one chapter");
  arrayEq(w.prefetchTargets(), new int[] {10}, "advance targets chapter 10");
  equal(w.get(7), null, "chapter 7 evicted on later advance");
  equal(w.get(8), "eight", "chapter 8 retained");
  equal(w.get(9), "nine-updated", "current body updated on enter");
  rej = w.rejectedRetains();
  arrayEq(w.retain("A", 7, "seven-late"), new int[0], "late chapter 7 rejected");
  equal(w.rejectedRetains(), rej + 1L, "late chapter 7 counts as rejected");
  check(!w.contains(7), "late chapter 7 stays evicted");
 }

 private static void backwardEvictsSymmetricFarChapter() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 5, "five");
  w.retain("A", 4, "four");
  w.retain("A", 6, "six");
  checkState(w, "A", 5, null, "backward start full");
  long ev = w.evictions();

  w.enter("A", 4, "four");
  checkState(w, "A", 4, null, "move back 5 to 4");
  arrayEq(w.indices(), new int[] {4, 5}, "backward keeps current and old current, evicts next");
  equal(w.evictions(), ev + 1L, "backward evicts exactly one chapter");
  equal(w.get(6), null, "chapter 6 evicted on backward move");
  equal(w.get(4), "four", "backward current body");
  equal(w.get(5), "five", "old current retained");
  arrayEq(w.prefetchTargets(), new int[] {3}, "backward targets new previous chapter");

  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 6, "six-stale"), new int[0], "stale next chapter retain returns empty");
  equal(w.rejectedRetains(), rej + 1L, "stale next chapter retain rejected");
  check(!w.contains(6), "stale retain cannot revive chapter 6");
  equal(w.size(), 2, "stale backward retain does not grow size");
  arrayEq(w.prefetchTargets(), new int[] {3}, "stale backward retain does not alter targets");

  w.retain("A", 3, "three");
  checkState(w, "A", 4, null, "backward prefetched previous");
  arrayEq(w.indices(), new int[] {3, 4, 5}, "backward window filled");
  arrayEq(w.prefetchTargets(), new int[0], "backward targets satisfied");
  equal(w.get(3), "three", "backward prefetched body hit");
  equal(w.evictions(), ev + 1L, "backward retain causes no eviction");

  w.enter("A", 3, "three");
  checkState(w, "A", 3, null, "move back 4 to 3");
  arrayEq(w.indices(), new int[] {3, 4}, "second backward move evicts chapter 5");
  equal(w.evictions(), ev + 2L, "second backward move evicts one more");
  arrayEq(w.prefetchTargets(), new int[] {2}, "second backward move targets chapter 2");
  equal(w.get(5), null, "chapter 5 now misses");
  equal(w.get(4), "four", "chapter 4 retained");
  equal(w.get(3), "three", "chapter 3 current");

  w.enter("A", 2, "two");
  checkState(w, "A", 2, null, "move back 3 to 2");
  arrayEq(w.indices(), new int[] {2, 3}, "third backward move evicts chapter 4");
  equal(w.evictions(), ev + 3L, "third backward move evicts one more");
  arrayEq(w.prefetchTargets(), new int[] {1}, "backward next target chapter 1");
  equal(w.get(4), null, "chapter 4 evicted later");
  equal(w.get(3), "three", "chapter 3 retained");
  equal(w.get(2), "two", "chapter 2 current");
  rej = w.rejectedRetains();
  arrayEq(w.retain("A", 4, "four-late"), new int[0], "late chapter 4 rejected");
  equal(w.rejectedRetains(), rej + 1L, "late chapter 4 rejected count");
  w.retain("A", 1, "one");
  checkState(w, "A", 2, null, "backward window refilled");
  arrayEq(w.indices(), new int[] {1, 2, 3}, "backward refilled indices");
  arrayEq(w.prefetchTargets(), new int[0], "backward refilled targets");
 }

 private static void multiChapterJumps() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 5, "five");
  w.retain("A", 4, "four");
  w.retain("A", 6, "six");
  checkState(w, "A", 5, null, "jump start full");
  long ev = w.evictions();

  w.enter("A", 9, "nine");
  checkState(w, "A", 9, null, "jump forward 5 to 9");
  arrayEq(w.indices(), new int[] {9}, "jump forward evicts entire old window");
  equal(w.evictions(), ev + 3L, "jump forward counts three evictions");
  equal(w.get(4), null, "old prev miss after jump");
  equal(w.get(5), null, "old current miss after jump");
  equal(w.get(6), null, "old next miss after jump");
  equal(w.get(9), "nine", "jump destination body hit");
  arrayEq(w.prefetchTargets(), new int[] {10, 8}, "jump forward targets next then prev");
  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 6, "six-stale"), new int[0], "jump stale chapter 6 rejected");
  equal(w.rejectedRetains(), rej + 1L, "jump stale rejection counted");
  check(!w.contains(6), "jump stale cannot revive chapter 6");
  w.retain("A", 8, "eight");
  arrayEq(w.indices(), new int[] {8, 9}, "jump prev prefetch accepted");
  arrayEq(w.prefetchTargets(), new int[] {10}, "jump next remains missing");
  w.retain("A", 10, "ten");
  checkState(w, "A", 9, null, "jump forward window full");
  arrayEq(w.indices(), new int[] {8, 9, 10}, "jump forward full window");
  arrayEq(w.prefetchTargets(), new int[0], "jump forward targets satisfied");
  equal(w.get(8), "eight", "jump prev body");
  equal(w.get(10), "ten", "jump next body");

  w.enter("A", 0, "zero");
  checkState(w, "A", 0, null, "jump backward 9 to 0");
  arrayEq(w.indices(), new int[] {0}, "jump to zero evicts old window");
  equal(w.evictions(), ev + 6L, "jump backward counts three more evictions");
  equal(w.get(9), null, "chapter 9 miss after jumping to zero");
  arrayEq(w.prefetchTargets(), new int[] {1}, "chapter zero targets only next");
  rej = w.rejectedRetains();
  arrayEq(w.retain("A", 8, "eight-late"), new int[0], "jump backward stale chapter rejected");
  equal(w.rejectedRetains(), rej + 1L, "jump backward stale counted");
  w.retain("A", 1, "one");
  checkState(w, "A", 0, null, "zero and one cached");
  arrayEq(w.indices(), new int[] {0, 1}, "zero window filled");
  arrayEq(w.prefetchTargets(), new int[0], "zero window has no further targets");

  w.enter("A", 3, null);
  checkState(w, "A", 3, null, "jump forward with null current body");
  equal(w.evictions(), ev + 8L, "jump evicts two old entries, null current not cached");
  equal(w.size(), 0, "null current leaves cache empty");
  equal(w.get(3), null, "null current miss");
  arrayEq(w.prefetchTargets(), new int[] {4, 2}, "empty current excluded from targets; next then prev");
  w.retain("A", 4, "four");
  arrayEq(w.indices(), new int[] {4}, "retain next after null current");
  arrayEq(w.prefetchTargets(), new int[] {2}, "only prev remains after next fill");
  w.retain("A", 2, "two");
  checkState(w, "A", 3, null, "neighbours cached while current still empty");
  arrayEq(w.indices(), new int[] {2, 4}, "current gap allowed while empty");
  equal(w.size(), 2, "current gap size");
  arrayEq(w.prefetchTargets(), new int[0], "neighbours cached, current never targeted");
  equal(w.get(3), null, "current still missing until delivered");
  w.retain("A", 3, "three");
  checkState(w, "A", 3, null, "in-window current retain fills gap");
  arrayEq(w.indices(), new int[] {2, 3, 4}, "gap filled to full window");
  arrayEq(w.prefetchTargets(), new int[0], "gap-filled targets satisfied");
  equal(w.get(2), "two", "gap prev body");
  equal(w.get(3), "three", "gap current body");
  equal(w.get(4), "four", "gap next body");
  w.enter("A", 3, "three");
  equal(w.evictions(), ev + 8L, "duplicate enter after gap fill is idempotent");
  checkState(w, "A", 3, null, "duplicate enter after gap fill");

  w.enter("A", 20, "twenty");
  checkState(w, "A", 20, null, "jump far forward from full window");
  arrayEq(w.indices(), new int[] {20}, "far jump evicts three");
  equal(w.evictions(), ev + 11L, "far jump eviction count");
  arrayEq(w.prefetchTargets(), new int[] {21, 19}, "far jump targets both neighbours");
 }

 private static void switchBookClearsAndClearLeavesReading() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 5, "A5");
  w.retain("A", 4, "A4");
  w.retain("A", 6, "A6");
  checkState(w, "A", 5, null, "book A full");
  equal(w.evictions(), 0L, "book A no evictions");

  w.enter("B", 5, "B5");
  checkState(w, "B", 5, null, "switch A to B at same index");
  arrayEq(w.indices(), new int[] {5}, "new book only its current cached");
  equal(w.size(), 1, "new book size");
  equal(w.bookId(), "B", "book B active");
  equal(w.current(), 5, "book B current");
  equal(w.evictions(), 3L, "switch evicts all old book entries");
  equal(w.get(4), null, "old A4 gone");
  equal(w.get(5), "B5", "new B5 body");
  equal(w.get(6), null, "old A6 gone");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "new book initial targets");

  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 6, "A6-late"), new int[0], "late A next rejected in book B");
  arrayEq(w.retain("A", 4, "A4-late"), new int[0], "late A prev rejected in book B");
  arrayEq(w.retain("A", 5, "A5-late"), new int[0], "late A current-index rejected in book B");
  equal(w.rejectedRetains(), rej + 3L, "three old-book responses rejected");
  equal(w.size(), 1, "old-book responses do not grow cache");
  arrayEq(w.indices(), new int[] {5}, "old-book responses do not add indices");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "old-book responses do not alter targets");
  check(!w.contains(4) && !w.contains(6), "old-book responses cannot resurrect A");
  equal(w.get(4), null, "A4 still absent after stale responses");
  equal(w.get(6), null, "A6 still absent after stale responses");
  equal(w.get(5), "B5", "B5 untouched by old-book responses");
  equal(w.evictions(), 3L, "stale responses do not evict");

  w.retain("B", 6, "B6");
  w.retain("B", 4, "B4");
  checkState(w, "B", 5, null, "book B full");
  equal(w.get(4), "B4", "B4 body");
  equal(w.get(5), "B5", "B5 body");
  equal(w.get(6), "B6", "B6 body");
  arrayEq(w.prefetchTargets(), new int[0], "book B targets satisfied");

  w.enter("B", 6, "B6");
  checkState(w, "B", 6, null, "advance within book B");
  arrayEq(w.indices(), new int[] {5, 6}, "book B advance evicts 4");
  equal(w.evictions(), 4L, "book B advance eviction");
  arrayEq(w.prefetchTargets(), new int[] {7}, "book B advance target");
  equal(w.get(4), null, "B4 evicted");
  equal(w.get(5), "B5", "B5 retained");

  w.enter("A", 5, "A5-again");
  checkState(w, "A", 5, null, "switch back to book A");
  arrayEq(w.indices(), new int[] {5}, "book B entries cleared when returning to A");
  equal(w.evictions(), 6L, "switch back evicts two B entries");
  equal(w.get(5), "A5-again", "new A5 body");
  equal(w.get(6), null, "old B6 absent");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "A initial targets after return");
  w.retain("A", 6, "A6-new");
  w.retain("A", 4, "A4-new");
  checkState(w, "A", 5, null, "book A full again");
  equal(w.evictions(), 6L, "fills after return do not evict");

  long hitsBefore = w.hits();
  long missesBefore = w.misses();
  w.clear();
  checkState(w, null, -1, null, "after clear");
  equal(w.bookId(), null, "clear bookId");
  equal(w.current(), -1, "clear current");
  equal(w.size(), 0, "clear size");
  equal(w.evictions(), 9L, "clear evicts three cached bodies");
  arrayEq(w.indices(), new int[0], "clear indices");
  arrayEq(w.prefetchTargets(), new int[0], "clear targets");
  check(!w.contains(5), "clear contains false");
  equal(w.get(5), null, "get after clear misses");
  equal(w.get(4), null, "get after clear misses again");
  equal(w.get(6), null, "get after clear misses third time");
  equal(w.hits(), hitsBefore, "clear does not reset hits");
  equal(w.misses(), missesBefore + 3L, "lookups after clear count misses");
  long rej2 = w.rejectedRetains();
  arrayEq(w.retain("A", 5, "late"), new int[0], "retain after clear rejected");
  arrayEq(w.retain("A", 4, "late"), new int[0], "second retain after clear rejected");
  equal(w.rejectedRetains(), rej2 + 2L, "retains after clear counted");
  equal(w.size(), 0, "stale retains after clear keep empty");
  equal(w.evictions(), 9L, "stale retains after clear do not evict");
  checkState(w, null, -1, null, "stale retains cannot revive cleared state");
  w.clear();
  equal(w.evictions(), 9L, "clear on empty window adds no eviction");

  w.enter("C", 0, "C0");
  checkState(w, "C", 0, null, "reuse after clear");
  arrayEq(w.indices(), new int[] {0}, "new session index");
  equal(w.size(), 1, "new session size");
  arrayEq(w.prefetchTargets(), new int[] {1}, "new session targets");
  equal(w.get(0), "C0", "new session body");
  equal(w.evictions(), 9L, "new session enter adds no eviction");
  equal(w.bookId(), "C", "new session bookId");
 }

 private static void staleAsyncResponsesCannotResurrectOrExpand() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 10, "ten");
  arrayEq(w.prefetchTargets(), new int[] {11, 9}, "requests issued for both neighbours");
  w.enter("A", 11, "eleven");
  checkState(w, "A", 11, null, "advanced before responses arrive");
  arrayEq(w.indices(), new int[] {10, 11}, "old current retained, next not yet cached");
  arrayEq(w.prefetchTargets(), new int[] {12}, "new prefetch target is next-next");
  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 9, "nine-late"), new int[0], "late old-prev response refused");
  equal(w.rejectedRetains(), rej + 1L, "late old-prev counted");
  check(!w.contains(9), "late old-prev not cached");
  equal(w.size(), 2, "late old-prev does not grow size");
  arrayEq(w.indices(), new int[] {10, 11}, "late old-prev does not change indices");
  arrayEq(w.prefetchTargets(), new int[] {12}, "stale response does not widen targets");
  equal(w.get(9), null, "late old-prev did not resurrect chapter");
  equal(w.evictions(), 0L, "stale response does not evict");

  arrayEq(w.retain("A", 11, "eleven"), new int[0], "late response for still-current chapter accepted");
  arrayEq(w.indices(), new int[] {10, 11}, "idempotent late current keeps indices");
  equal(w.size(), 2, "idempotent late current keeps size");
  equal(w.get(11), "eleven", "late current body intact");
  equal(w.rejectedRetains(), rej + 1L, "late current is not rejected");
  arrayEq(w.prefetchTargets(), new int[] {12}, "late current keeps target");

  arrayEq(w.retain("A", 12, "twelve"), new int[0], "new target response accepted");
  checkState(w, "A", 11, null, "full after delayed next response");
  arrayEq(w.indices(), new int[] {10, 11, 12}, "delayed next completes window");
  arrayEq(w.prefetchTargets(), new int[0], "window targets satisfied");
  equal(w.get(12), "twelve", "delayed next body hit");

  w.enter("A", 10, "ten-updated");
  checkState(w, "A", 10, null, "move back after delayed responses");
  arrayEq(w.indices(), new int[] {10, 11}, "moving back evicts chapter 12");
  equal(w.evictions(), 1L, "moving back evicts one chapter");
  arrayEq(w.prefetchTargets(), new int[] {9}, "new backward target is chapter 9");
  arrayEq(w.retain("A", 12, "twelve-late"), new int[0], "late far-next response refused after moving back");
  check(!w.contains(12), "late far-next cannot resurrect chapter 12");
  equal(w.size(), 2, "late far-next does not grow size");
  arrayEq(w.prefetchTargets(), new int[] {9}, "late far-next cannot expand target window");
  equal(w.rejectedRetains(), rej + 2L, "late far-next counted as rejected");
  equal(w.get(12), null, "late far-next miss");

  arrayEq(w.retain("A", 9, "nine"), new int[0], "new backward response accepted");
  checkState(w, "A", 10, null, "backward window refilled");
  arrayEq(w.indices(), new int[] {9, 10, 11}, "backward refill indices");
  arrayEq(w.prefetchTargets(), new int[0], "backward refill targets satisfied");
  equal(w.get(9), "nine", "new prev body");
  equal(w.get(10), "ten-updated", "updated current body");
  equal(w.get(11), "eleven", "retained next body");
 }

 private static void duplicateAndOutOfOrderRetains() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 5, "five");
  arrayEq(w.prefetchTargets(), new int[] {6, 4}, "both neighbours requested");
  arrayEq(w.retain("A", 4, "four"), new int[0], "prev arrives first");
  arrayEq(w.indices(), new int[] {4, 5}, "prev cached first");
  arrayEq(w.prefetchTargets(), new int[] {6}, "next still requested");
  arrayEq(w.retain("A", 6, "six"), new int[0], "next arrives second");
  checkState(w, "A", 5, null, "out-of-order prev-then-next accepted");
  arrayEq(w.indices(), new int[] {4, 5, 6}, "full window after out-of-order");
  equal(w.size(), 3, "out-of-order size");
  arrayEq(w.prefetchTargets(), new int[0], "out-of-order targets satisfied");
  equal(w.evictions(), 0L, "out-of-order causes no eviction");
  equal(w.rejectedRetains(), 0L, "out-of-order has no rejections");
  equal(w.get(4), "four", "out-of-order prev body");
  equal(w.get(5), "five", "out-of-order current body");
  equal(w.get(6), "six", "out-of-order next body");

  w.retain("A", 6, "six");
  w.retain("A", 4, "four");
  w.retain("A", 5, "five");
  checkState(w, "A", 5, null, "duplicate responses after full window");
  equal(w.size(), 3, "duplicates keep size");
  arrayEq(w.indices(), new int[] {4, 5, 6}, "duplicates keep indices");
  equal(w.evictions(), 0L, "duplicates cause no eviction");
  equal(w.rejectedRetains(), 0L, "duplicates are accepted");

  ChapterWindow u = new ChapterWindow();
  u.enter("A", 5, "five");
  u.retain("A", 6, "six");
  arrayEq(u.indices(), new int[] {5, 6}, "next-first cached");
  arrayEq(u.prefetchTargets(), new int[] {4}, "prev remains missing");
  u.retain("A", 4, "four");
  checkState(u, "A", 5, null, "out-of-order next-then-prev accepted");
  arrayEq(u.indices(), new int[] {4, 5, 6}, "next-first window filled");
  arrayEq(u.prefetchTargets(), new int[0], "next-first targets satisfied");
  equal(u.evictions(), 0L, "next-first causes no eviction");
  equal(u.rejectedRetains(), 0L, "next-first has no rejections");
  equal(u.get(4), "four", "next-first prev body");
  equal(u.get(5), "five", "next-first current body");
  equal(u.get(6), "six", "next-first next body");
 }

 private static void enterSemanticsAndEmptyBodies() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 5, "five");
  w.retain("A", 4, "four");
  w.retain("A", 6, "six");
  checkState(w, "A", 5, null, "semantics start full");
  long ev = w.evictions();
  w.enter("A", 5, "five");
  w.enter("A", 5, "five");
  checkState(w, "A", 5, null, "idempotent re-enter");
  arrayEq(w.indices(), new int[] {4, 5, 6}, "idempotent re-enter keeps indices");
  equal(w.size(), 3, "idempotent re-enter keeps size");
  equal(w.evictions(), ev, "idempotent re-enter does not evict");
  equal(w.get(5), "five", "idempotent current body");
  equal(w.get(4), "four", "idempotent prev body");
  equal(w.get(6), "six", "idempotent next body");
  equal(w.rejectedRetains(), 0L, "idempotent enters cause no rejection");

  w.enter("A", 5, "FIVE-2");
  checkState(w, "A", 5, null, "same-chapter body update");
  arrayEq(w.indices(), new int[] {4, 5, 6}, "same-chapter update keeps neighbours");
  equal(w.evictions(), ev, "same-chapter update is not eviction");
  equal(w.get(5), "FIVE-2", "same-chapter updated body");
  equal(w.get(4), "four", "update keeps prev body");
  equal(w.get(6), "six", "update keeps next body");

  w.enter("A", 5, null);
  checkState(w, "A", 5, null, "null enter drops cached current body");
  arrayEq(w.indices(), new int[] {4, 6}, "empty current leaves neighbour gap");
  equal(w.size(), 2, "empty current size");
  equal(w.evictions(), ev + 1L, "dropping cached current counts one eviction");
  check(!w.contains(5), "empty current not cached");
  equal(w.get(5), null, "empty current miss");
  arrayEq(w.prefetchTargets(), new int[0], "current never prefetched; neighbours cached");

  w.enter("A", 5, " \t\n\u3000 ");
  checkState(w, "A", 5, null, "whitespace-only enter");
  arrayEq(w.indices(), new int[] {4, 6}, "whitespace-only current not cached");
  equal(w.size(), 2, "whitespace-only size");
  equal(w.evictions(), ev + 1L, "removing already absent current adds no eviction");
  equal(w.get(5), null, "whitespace-only current miss");
  arrayEq(w.prefetchTargets(), new int[0], "whitespace-only targets unchanged");

  w.retain("A", 5, "five-restored");
  checkState(w, "A", 5, null, "in-window retain restores current");
  arrayEq(w.indices(), new int[] {4, 5, 6}, "restored full window");
  equal(w.evictions(), ev + 1L, "restore causes no eviction");
  equal(w.get(5), "five-restored", "restored current body");
  arrayEq(w.prefetchTargets(), new int[0], "restored targets satisfied");

  ChapterWindow e = new ChapterWindow();
  e.enter("A", 2, null);
  checkState(e, "A", 2, null, "enter with null body on fresh window");
  equal(e.size(), 0, "null body caches nothing");
  arrayEq(e.indices(), new int[0], "null body no indices");
  arrayEq(e.prefetchTargets(), new int[] {3, 1}, "neighbours targeted even when current uncached");
  equal(e.get(2), null, "null current miss");
  equal(e.evictions(), 0L, "null enter on fresh window no eviction");
  e.enter("A", 2, "");
  checkState(e, "A", 2, null, "empty re-enter on fresh window");
  equal(e.size(), 0, "empty re-enter keeps cache empty");
  equal(e.evictions(), 0L, "empty re-enter no eviction");
  e.retain("A", 2, "two");
  checkState(e, "A", 2, null, "retain fills null current");
  arrayEq(e.indices(), new int[] {2}, "filled current only");
  equal(e.get(2), "two", "filled current body");
  arrayEq(e.prefetchTargets(), new int[] {3, 1}, "filled current still targets both neighbours");
  e.retain("A", 1, "one");
  e.retain("A", 3, "three");
  checkState(e, "A", 2, null, "fresh window refilled");
  equal(e.evictions(), 0L, "fills cause no eviction");
  e.enter("B", 0, "");
  checkState(e, "B", 0, null, "new book with empty body");
  equal(e.size(), 0, "new book empty body caches nothing");
  equal(e.evictions(), 3L, "new book empty enter clears all old entries");
  arrayEq(e.indices(), new int[0], "new book empty indices");
  arrayEq(e.prefetchTargets(), new int[] {1}, "new book empty targets next only");
  equal(e.get(2), null, "old book body gone after empty switch");
  equal(e.get(0), null, "new empty current miss");
 }

 private static void knownTotalTransitions() {
  ChapterWindow w = new ChapterWindow();
  w.enter("A", 2, "two", 5);
  w.retain("A", 1, "one");
  w.retain("A", 3, "three");
  checkState(w, "A", 2, 5, "known total full window");
  arrayEq(w.indices(), new int[] {1, 2, 3}, "known total indices");
  arrayEq(w.prefetchTargets(), new int[0], "known total neighbours cached");
  equal(w.evictions(), 0L, "known total no evictions");

  w.enter("A", 1, "one", 2);
  checkState(w, "A", 1, 2, "total shrunk to two chapters");
  arrayEq(w.indices(), new int[] {1}, "shrink prunes now out-of-range chapters");
  equal(w.evictions(), 2L, "shrink evicts two cached chapters");
  arrayEq(w.prefetchTargets(), new int[] {0}, "shrunk window targets chapter zero");
  equal(w.get(2), null, "chapter 2 removed by shrink");
  equal(w.get(3), null, "chapter 3 removed by shrink");
  long rej = w.rejectedRetains();
  arrayEq(w.retain("A", 2, "two"), new int[0], "chapter removed by shrink rejected");
  equal(w.rejectedRetains(), rej + 1L, "post-shrink rejected count");
  check(!w.contains(2), "post-shrink retain cannot revive chapter 2");
  w.retain("A", 0, "zero");
  checkState(w, "A", 1, 2, "both chapters of shrunk book cached");
  arrayEq(w.indices(), new int[] {0, 1}, "shrunk full indices");
  arrayEq(w.prefetchTargets(), new int[0], "shrunk full targets");

  w.enter("A", 1, "one", 4);
  checkState(w, "A", 1, 4, "total grown to four chapters");
  arrayEq(w.indices(), new int[] {0, 1}, "grow keeps cached chapters");
  equal(w.evictions(), 2L, "grow causes no eviction");
  arrayEq(w.prefetchTargets(), new int[] {2}, "grown total targets newly valid next chapter");
  w.retain("A", 2, "two");
  checkState(w, "A", 1, 4, "grown total new chapter cached");
  arrayEq(w.indices(), new int[] {0, 1, 2}, "grown full indices");
  arrayEq(w.prefetchTargets(), new int[0], "grown full targets");
  equal(w.evictions(), 2L, "retain after grow causes no eviction");

  w.enter("A", 0, "zero", 1);
  checkState(w, "A", 0, 1, "total shrunk to single chapter");
  arrayEq(w.indices(), new int[] {0}, "single chapter shrink keeps only current");
  equal(w.evictions(), 4L, "single chapter shrink evicts chapters 1 and 2");
  arrayEq(w.prefetchTargets(), new int[0], "single chapter shrink no targets");
  equal(w.get(1), null, "chapter 1 gone after final shrink");
  equal(w.get(2), null, "chapter 2 gone after final shrink");
  rej = w.rejectedRetains();
  w.retain("A", 1, "bad");
  equal(w.rejectedRetains(), rej + 1L, "retain after single chapter shrink rejected");
 }

 private static void slidingProperty() {
  ChapterWindow w = new ChapterWindow();
  w.enter("slide", 0, "body-0");
  for (int c = 0; c <= 40; c++) {
   if (c > 0) {
    w.enter("slide", c, "body-" + c);
   }
   checkState(w, "slide", c, null, "forward slide " + c);
   check(w.size() <= ChapterWindow.CAPACITY, "forward size <= 3 at " + c);
   equal(w.get(c), "body-" + c, "forward current body at " + c);
   if (c > 0) {
    equal(w.get(c - 1), "body-" + (c - 1), "forward previous body at " + c);
   }
   if (c >= 2) {
    check(!w.contains(c - 2), "forward chapter two behind evicted at " + c);
   }
   arrayEq(w.prefetchTargets(), new int[] {c + 1}, "forward next target at " + c);
   w.retain("slide", c + 1, "body-" + (c + 1));
   equal(w.get(c + 1), "body-" + (c + 1), "forward prefetched body at " + c);
   checkState(w, "slide", c, null, "after forward prefetch " + c);
   check(w.size() <= ChapterWindow.CAPACITY, "forward size after prefetch at " + c);
   arrayEq(w.prefetchTargets(), new int[0], "forward targets satisfied at " + c);
  }
  for (int c = 39; c >= 0; c--) {
   w.enter("slide", c, "body-" + c);
   checkState(w, "slide", c, null, "backward slide " + c);
   check(w.size() <= ChapterWindow.CAPACITY, "backward size <= 3 at " + c);
   equal(w.get(c), "body-" + c, "backward current body at " + c);
   equal(w.get(c + 1), "body-" + (c + 1), "backward previous current body at " + c);
   check(!w.contains(c + 2), "backward chapter two ahead evicted at " + c);
   if (c > 0) {
    arrayEq(w.prefetchTargets(), new int[] {c - 1}, "backward prev target at " + c);
    w.retain("slide", c - 1, "body-" + (c - 1));
    equal(w.get(c - 1), "body-" + (c - 1), "backward prefetched body at " + c);
    checkState(w, "slide", c, null, "after backward prefetch " + c);
    check(w.size() <= ChapterWindow.CAPACITY, "backward size after prefetch at " + c);
    arrayEq(w.prefetchTargets(), new int[0], "backward targets satisfied at " + c);
   } else {
    arrayEq(w.prefetchTargets(), new int[0], "first chapter backward has no targets");
   }
  }
 }

 private static void randomizedStateMachine() {
  Random rnd = new Random(0x5EEDC0DEL);
  ChapterWindow w = new ChapterWindow();
  Oracle oracle = new Oracle();
  String[] books = {"book-1", "book-2", "book-3"};
  String[] blanks = {null, "", "   ", "\t\n", "\u3000"};
  for (int round = 0; round < 3000; round++) {
   int action = rnd.nextInt(100);
   if (action < 27) {
    String book = books[rnd.nextInt(books.length)];
    Integer total = null;
    int current;
    if (rnd.nextInt(3) == 0) {
     total = Integer.valueOf(1 + rnd.nextInt(60));
     current = rnd.nextInt(total.intValue());
    } else {
     current = rnd.nextInt(65);
    }
    String body;
    int kind = rnd.nextInt(10);
    if (kind < 2) {
     body = null;
    } else if (kind < 4) {
     body = blanks[rnd.nextInt(blanks.length)];
    } else {
     body = "body-" + round + "-" + book + "-" + current + "-" + kind;
    }
    oracle.enter(book, current, body, total);
    if (total == null) {
     w.enter(book, current, body);
    } else {
     w.enter(book, current, body, total.intValue());
    }
   } else if (action < 58) {
    String book;
    int pick = rnd.nextInt(10);
    if (oracle.book == null) {
     book = pick < 7 ? "book-1" : null;
    } else if (pick < 6) {
     book = oracle.book;
    } else if (pick < 8) {
     book = books[rnd.nextInt(books.length)];
    } else if (pick == 8) {
     book = null;
    } else {
     book = "";
    }
    int index;
    if (oracle.book != null && rnd.nextBoolean()) {
     index = oracle.current + (rnd.nextInt(7) - 3);
    } else {
     index = rnd.nextInt(90) - 10;
    }
    String body;
    int kind = rnd.nextInt(10);
    if (kind < 2) {
     body = null;
    } else if (kind < 4) {
     body = blanks[rnd.nextInt(blanks.length)];
    } else {
     body = "late-" + round + "-" + index + "-" + kind;
    }
    oracle.retain(book, index, body);
    int[] evicted = w.retain(book, index, body);
    arrayEq(evicted, new int[0], "retain never evicts directly (round " + round + ")");
   } else if (action < 79) {
    int index = rnd.nextInt(92) - 10;
    String expected = oracle.get(index);
    equal(w.get(index), expected, "random get at " + index + " round " + round);
   } else if (action < 83) {
    oracle.clear();
    w.clear();
   } else {
    w.prefetchTargets();
    w.indices();
    w.contains(rnd.nextInt(90) - 5);
   }
   checkAgainst(w, oracle, "random round " + round + " action " + action);
  }
  check(w.size() <= ChapterWindow.CAPACITY, "random final size <= 3");
 }

 private static void concurrentSmoke() throws Exception {
  final ChapterWindow w = new ChapterWindow();
  final AtomicInteger failures = new AtomicInteger();
  Thread writer = new Thread(new Runnable() {
   public void run() {
    for (int i = 0; i < 1500; i++) {
     int c = i % 50;
     w.enter("book", c, "body-" + c);
     int[] targets = w.prefetchTargets();
     for (int k = 0; k < targets.length; k++) {
      w.retain("book", targets[k], "body-" + targets[k]);
     }
    }
   }
  });
  Thread[] readers = new Thread[3];
  for (int r = 0; r < readers.length; r++) {
   readers[r] = new Thread(new Runnable() {
    public void run() {
     for (int i = 0; i < 2500; i++) {
      int c = w.current();
      if (c >= 0) {
       String body = w.get(c);
       if (body != null && !body.equals("body-" + c)) {
        failures.incrementAndGet();
       }
      }
      int[] idx = w.indices();
      if (idx.length > ChapterWindow.CAPACITY) {
       failures.incrementAndGet();
      }
      for (int j = 1; j < idx.length; j++) {
       if (idx[j - 1] >= idx[j]) {
        failures.incrementAndGet();
       }
      }
      int[] targets = w.prefetchTargets();
      if (targets.length > 2) {
        failures.incrementAndGet();
      }
      for (int j = 0; j < targets.length; j++) {
       if (targets[j] < 0) {
        failures.incrementAndGet();
       }
      }
      w.get(Integer.MAX_VALUE);
      w.retain("wrong-book", c, "bad");
     }
    }
   });
  }
  writer.start();
  for (int r = 0; r < readers.length; r++) {
   readers[r].start();
  }
  writer.join();
  for (int r = 0; r < readers.length; r++) {
   readers[r].join();
  }
  equal(failures.get(), 0, "concurrent readers observe no inconsistent snapshot");
  checkState(w, "book", 49, null, "after concurrent smoke");
  arrayEq(w.indices(), new int[] {48, 49, 50}, "concurrent final window");
  equal(w.get(49), "body-49", "concurrent final current body");
  equal(w.get(48), "body-48", "concurrent final prev body");
  equal(w.get(50), "body-50", "concurrent final next body");
 }

 public static void main(String[] args) throws Exception {
  initialAndBoundaries();
  prefetchHitsMissesAndRetainValidation();
  forwardEvictsUpperChapterAndPrefetchesNextNext();
  backwardEvictsSymmetricFarChapter();
  multiChapterJumps();
  switchBookClearsAndClearLeavesReading();
  staleAsyncResponsesCannotResurrectOrExpand();
  duplicateAndOutOfOrderRetains();
  enterSemanticsAndEmptyBodies();
  knownTotalTransitions();
  slidingProperty();
  randomizedStateMachine();
  concurrentSmoke();
  System.out.println("ChapterWindowTest: OK (" + assertions + " assertions)");
 }
}
