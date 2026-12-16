package cn.shutong.tvreader;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Android-free, in-memory three-chapter cache window for one reader.
 *
 * <p>The active window is always {current - 1, current, current + 1}, clipped
 * to valid chapter indices. Only the active book is represented. All public
 * methods are synchronized so prefetch completions may be delivered from any
 * thread. No content is persisted.</p>
 */
public final class ChapterWindow {
 public static final int CAPACITY = 3;
 /** Pass as totalChapters when the book length is not known yet. */
 public static final int UNKNOWN_TOTAL = -1;

 private final Map<Integer, String> pages = new HashMap<Integer, String>(4);
 private String bookId;
 private int current = -1;
 private int totalChapters = UNKNOWN_TOTAL;
 private boolean active;
 private long hits;
 private long misses;
 private long evictions;
 private long rejectedRetains;

 public ChapterWindow() {}

 /**
  * Enters a chapter without a known book length. Equivalent to calling
  * {@link #enter(String, int, String, int)} with {@link #UNKNOWN_TOTAL}.
  * A null, empty, or whitespace-only body leaves current uncached.
  */
 public synchronized void enter(String bookId, int current, String body) {
  enter(bookId, current, body, UNKNOWN_TOTAL);
 }

 /**
  * Makes bookId/current the active reading position. A different book clears
  * every old entry. Within the same book, cached chapters that remain inside
  * the new window are kept and all others are evicted. The current chapter's
  * old body is replaced by body, or removed if body has no non-whitespace
  * text. Re-entering the same chapter with the same body is idempotent.
  *
  * @param totalChapters {@link #UNKNOWN_TOTAL}, or the positive number of
  *        chapters in the book (current must then be less than totalChapters)
  * @throws IllegalArgumentException for a null/blank bookId, negative current,
  *         or an invalid totalChapters/current pair; state is not changed
  */
 public synchronized void enter(String bookId, int current, String body, int totalChapters) {
  if (!hasText(bookId)) {
   throw new IllegalArgumentException("bookId must be non-blank");
  }
  if (current < 0) {
   throw new IllegalArgumentException("current must be >= 0: " + current);
  }
  if (totalChapters != UNKNOWN_TOTAL && totalChapters <= 0) {
   throw new IllegalArgumentException("totalChapters must be UNKNOWN_TOTAL or positive: " + totalChapters);
  }
  if (totalChapters != UNKNOWN_TOTAL && current >= totalChapters) {
   throw new IllegalArgumentException("current out of range: " + current + " >= " + totalChapters);
  }
  if (!active || !this.bookId.equals(bookId)) {
   evictions += pages.size();
   pages.clear();
   this.bookId = bookId;
   active = true;
  }
  this.totalChapters = totalChapters;
  this.current = current;

  Iterator<Map.Entry<Integer, String>> it = pages.entrySet().iterator();
  while (it.hasNext()) {
   Map.Entry<Integer, String> entry = it.next();
   if (!inWindow(entry.getKey().intValue(), current, totalChapters)) {
    it.remove();
    evictions++;
   }
  }

  Integer key = Integer.valueOf(current);
  if (hasText(body)) {
   pages.put(key, body);
  } else if (pages.remove(key) != null) {
   evictions++;
  }
 }

 /**
  * Returns the cached body, or null on a miss. Counts one hit or miss per
  * call, including negative and out-of-window lookups.
  */
 public synchronized String get(int index) {
  String body = index < 0 ? null : pages.get(Integer.valueOf(index));
  if (body == null) {
   misses++;
  } else {
   hits++;
  }
  return body;
 }

 public synchronized boolean contains(int index) {
  return index >= 0 && pages.containsKey(Integer.valueOf(index));
 }

 /**
  * Returns uncached immediate neighbours in priority order: next first, then
  * previous. Forward reading is the common path, so the next chapter gets the
  * first background fetch. Current itself is never a target, even when its
  * body was empty. Out-of-range neighbours and cached chapters are omitted.
  * The returned array is a fresh copy.
  */
 public synchronized int[] prefetchTargets() {
  if (!active) {
   return new int[0];
  }
  int[] targets = new int[2];
  int count = 0;
  int last = lastIndex();
  if (current != Integer.MAX_VALUE) {
   int next = current + 1;
   if (next <= last && !pages.containsKey(Integer.valueOf(next))) {
    targets[count++] = next;
   }
  }
  if (current > 0) {
   int prev = current - 1;
   if (!pages.containsKey(Integer.valueOf(prev))) {
    targets[count++] = prev;
   }
  }
  return Arrays.copyOf(targets, count);
 }

 /**
  * Accepts a background fetch only if it belongs to the active book, has
  * non-whitespace text, and its index is inside the current window (and below
  * the known total). A rejected response is ignored. An accepted response
  * fills or refreshes an in-window entry; it never moves the window or
  * resurrects an evicted chapter. Latest accepted body for an index wins.
  *
  * <p>This method never returns null. Its result lists indices evicted by
  * this call; it is empty for both acceptance and rejection because window
  * changes happen only in enter/clear.</p>
  */
 public synchronized int[] retain(String bookId, int index, String body) {
  if (!active || bookId == null || !this.bookId.equals(bookId) || !hasText(body)
      || !inWindow(index, current, totalChapters)) {
   rejectedRetains++;
   return new int[0];
  }
  pages.put(Integer.valueOf(index), body);
  return new int[0];
 }

 public synchronized int size() {
  return pages.size();
 }

 /** Cached chapter indices in ascending order. */
 public synchronized int[] indices() {
  int[] result = new int[pages.size()];
  int n = 0;
  for (Integer key : pages.keySet()) {
   result[n++] = key.intValue();
  }
  Arrays.sort(result);
  return result;
 }

 /** Active book id, or null when no reading session is active. */
 public synchronized String bookId() {
  return bookId;
 }

 /** Active chapter index, or -1 when no reading session is active. */
 public synchronized int current() {
  return current;
 }

 /**
  * Leaves reading: drops all cached bodies and the active book/position.
  * Counters are cumulative for this object's lifetime and are not reset.
  */
 public synchronized void clear() {
  evictions += pages.size();
  pages.clear();
  bookId = null;
  current = -1;
  totalChapters = UNKNOWN_TOTAL;
  active = false;
 }

 /** Number of get calls that returned a cached body. */
 public synchronized long hits() {
  return hits;
 }

 /** Number of get calls that returned null. */
 public synchronized long misses() {
  return misses;
 }

 /**
  * Number of cached bodies discarded by window pruning, a book switch,
  * clear, or an empty enter replacing the cached current chapter.
  * Non-empty replacements/refreshes are not evictions.
  */
 public synchronized long evictions() {
  return evictions;
 }

 /** Number of retain calls refused for any reason. */
 public synchronized long rejectedRetains() {
  return rejectedRetains;
 }

 private int lastIndex() {
  return totalChapters == UNKNOWN_TOTAL ? Integer.MAX_VALUE : totalChapters - 1;
 }

 private static boolean inWindow(int index, int current, int totalChapters) {
  if (index < 0) {
   return false;
  }
  long limit = totalChapters == UNKNOWN_TOTAL ? (long) Integer.MAX_VALUE + 1L : (long) totalChapters;
  long delta = (long) index - (long) current;
  return (long) index < limit && delta >= -1L && delta <= 1L;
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
}
