package cn.shutong.tvreader;

/** Bounded paragraphs retain original offsets without a network request at every sentence. */
final class SpeechText {
    static int skipSpace(String text, int start) {
        int p = Math.max(0, Math.min(start, text.length()));
        while (p < text.length() && (Character.isWhitespace(text.charAt(p)) || text.charAt(p) == '\u3000')) p++;
        return p;
    }

    static int end(String text, int start, int limit) {
        if (limit < 2) throw new IllegalArgumentException("limit");
        int cap = start + Math.min(limit, text.length() - start);
        if (cap < text.length() && Character.isLowSurrogate(text.charAt(cap)) && Character.isHighSurrogate(text.charAt(cap - 1))) cap--;
        if (cap == text.length()) return cap;
        int minimum=start+Math.min(160,Math.max(1,limit*3/4));
        for (int i = cap - 1; i >= minimum; i--) {
            if ("。！？!?；;\n".indexOf(text.charAt(i)) >= 0) {
                int split=i+1;
                while(split<cap&&"”’\"」』".indexOf(text.charAt(split))>=0)split++;
                return split;
            }
        }
        for (int i = cap - 1; i >= minimum; i--) {
            if ("，、；：,;: ".indexOf(text.charAt(i)) >= 0) return i + 1;
        }
        return cap;
    }

    /** Main-thread single-slot handoff, shared by initial synthesis and one-paragraph prefetch. */
    static final class Prefetch<T> {
        private int version,start=-1,end;
        private boolean pending;
        private T value;
        private String error;
        int begin(int from,int to){
            if(start!=-1||to<=from)throw new IllegalStateException("occupied prefetch slot");
            start=from;end=to;pending=true;return version;
        }
        boolean complete(int ticket,int from,int to,T result,String failure){
            if(ticket!=version||!pending||start!=from||end!=to)return false;
            pending=false;value=result;error=failure;return true;
        }
        boolean matches(int from){return start==from;}
        boolean pending(){return pending;}
        int end(){return end;}
        String error(){return error;}
        T take(int from){
            if(start!=from||pending||value==null)throw new IllegalStateException("prefetch not ready");
            T result=value;clear();return result;
        }
        T cancel(){version++;T result=value;clear();return result;}
        private void clear(){start=-1;end=0;pending=false;value=null;error=null;}
    }
}
