package cn.shutong.tvreader;

public class SpeechTextTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    static void roundtrip(String text){
        int p=0;StringBuilder joined=new StringBuilder();
        while(p<text.length()){
            int end=SpeechText.end(text,p,220);
            check(end>p&&end-p<=220);
            check(end==text.length()||!Character.isLowSurrogate(text.charAt(end)));
            joined.append(text,p,end);p=end;
        }
        check(text.equals(joined.toString()));
    }
    public static void main(String[] args){
        check(SpeechText.skipSpace("\n　 甲",0)==3);
        check(SpeechText.skipSpace("甲",999)==1);
        String preview="夜色渐渐笼罩海面。她轻轻推开木门，微笑着说：“你终于回来了。”远处的灯塔亮了，像一个温柔的回答。";
        check(SpeechText.end(preview,0,220)==preview.length());
        String quoted="她说：“你好！”然后走了。";check(SpeechText.end(quoted,0,220)==quoted.length());
        check(SpeechText.end("abc",0,240)==3);
        StringBuilder longText=new StringBuilder();for(int i=0;i<400;i++)longText.append("夜色😀缓缓落下，海风里有潮声。");
        roundtrip(longText.toString());
        roundtrip(new String(new char[239]).replace('\0','甲')+"😀后文");
        roundtrip(new String(new char[1000]).replace('\0','甲'));
        String before=new String(new char[170]).replace('\0','甲');String rest=new String(new char[300]).replace('\0','乙');
        check(SpeechText.end(before+"。”"+rest,0,220)==172);
        check(SpeechText.end(before+"，"+rest,0,220)==171);
        check(SpeechText.end("前句。"+before+"！"+rest,0,220)=="前句。".length()+before.length()+1);
        String sentences="每句都很短。";StringBuilder many=new StringBuilder();for(int i=0;i<500;i++)many.append(sentences);
        int requests=0;for(int p=0;p<many.length();requests++)p=SpeechText.end(many.toString(),p,220);
        check(requests<20);roundtrip(many.toString());
        System.out.println("SpeechText: "+checks+" checks OK; 500 short sentences aggregate into "+requests+" bounded requests, preview uses one request");
    }
}
