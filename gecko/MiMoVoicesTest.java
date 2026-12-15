package cn.shutong.tvreader;

import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;
import org.json.JSONObject;

public final class MiMoVoicesTest {
    interface Attempt {void run() throws Exception;}
    static int checks;
    static void check(boolean valid){checks++;if(!valid)throw new AssertionError("check "+checks);}
    static void rejects(Attempt attempt) throws Exception {
        boolean rejected=false;try{attempt.run();}catch(IOException expected){rejected=true;}check(rejected);
    }
    static void put(byte[] b,int at,long n,int count){for(int i=0;i<count;i++)b[at+i]=(byte)(n>>(8*i));}
    static void tag(byte[] b,int at,String s){for(int i=0;i<s.length();i++)b[at+i]=(byte)s.charAt(i);}
    static byte[] wave(int seconds){
        int hz=16000;byte[] b=new byte[44+hz*2*seconds];tag(b,0,"RIFF");put(b,4,b.length-8,4);tag(b,8,"WAVE");tag(b,12,"fmt ");put(b,16,16,4);put(b,20,1,2);put(b,22,1,2);put(b,24,hz,4);put(b,28,hz*2,4);put(b,32,2,2);put(b,34,16,2);tag(b,36,"data");put(b,40,b.length-44,4);return b;
    }
    static void clean(File path){if(path.isDirectory())for(File child:path.listFiles())clean(child);if(!path.delete())throw new AssertionError("test cleanup failed");}
    public static void main(String[] args) throws Exception {
        check(MiMoVoices.ALL.length==5);check(MiMoVoices.find("../bad")==null);
        if(args.length>0)MiMoVoices.validate(Files.readAllBytes(new File(args[0]).toPath()));
        MiMoVoices.Profile child=MiMoVoices.find("zhengtai-v5");
        check(child!=null&&child.name.equals("正太音")&&child.fileName.equals("zhengtai-v5.wav"));
        check(MiMoVoices.find("child-boy-age7-v4")==null);
        check(MiMoVoices.find("child-boy-v3")==null);
        check(child.description.isEmpty()&&child.defaultInstruction().isEmpty());
        check(MiMoVoices.find("young-woman-v1").name.equals("少女音"));
        check(MiMoVoices.find("mature-woman-v1").name.equals("御姐音"));
        check(MiMoVoices.find("young-man-v1").name.equals("青叔音"));
        JSONObject plainClone=MiMoSpeech.request(MiMoSpeech.CLONE_MODEL,"data:audio/wav;base64,UklGRg==",child.defaultInstruction(),"测试正文");
        check(plainClone.getJSONArray("messages").length()==1);
        check(plainClone.getJSONArray("messages").getJSONObject(0).getString("role").equals("assistant"));
        check(MiMoVoices.find("child-hero-v2")==null);
        check(MiMoVoices.find("youth-story-v2")!=null);
        for(MiMoVoices.Profile p:MiMoVoices.ALL){
            check(MiMoVoices.find(p.id)==p);check(p.fileName.endsWith(".wav"));
            int count=p.sample.replaceAll("[^\\u4e00-\\u9fff]","").length();
            check(count>=50&&count<=100);check(!p.sample.contains("[")&&!p.sample.contains("<"));
            check(p.sample.split("[。！？]").length>=2&&p.sample.split("[。！？]").length<=4);
            JSONObject body=MiMoSpeech.designRequest(p);
            check(body.getString("model").equals("mimo-v2.5-tts-voicedesign"));
            check(body.getJSONObject("audio").length()==1&&!body.getJSONObject("audio").has("voice"));
            int messageCount=p.description.isEmpty()?1:2;
            check(body.getJSONArray("messages").length()==messageCount);
            if(!p.description.isEmpty())check(body.getJSONArray("messages").getJSONObject(0).getString("content").equals(p.description));
            check(body.getJSONArray("messages").getJSONObject(messageCount-1).getString("content").equals(p.sample));
            System.out.println(p.id+": "+count+" Chinese characters, entire story in one design request");
        }
        String text="保留标点、换行\n和引号\"。";String data="data:audio/wav;base64,UklGRg==";
        JSONObject clone=MiMoSpeech.request(MiMoSpeech.CLONE_MODEL,data,"清楚自然",text);
        check(clone.getString("model").equals("mimo-v2.5-tts-voiceclone"));
        check(clone.getJSONObject("audio").getString("voice").equals(data));
        check(clone.getJSONArray("messages").getJSONObject(1).getString("content").equals(text));
        byte[] valid=wave(20);MiMoVoices.validate(valid);check(MiMoVoices.readWave(new ByteArrayInputStream(valid)).length==valid.length);
        rejects(()->MiMoVoices.validate(new byte[44]));
        rejects(()->MiMoVoices.validate(wave(1)));
        rejects(()->MiMoVoices.validate(wave(61)));
        rejects(()->MiMoVoices.validate(Arrays.copyOf(valid,valid.length-2)));
        byte[] malformed=valid.clone();put(malformed,40,Integer.MAX_VALUE,4);rejects(()->MiMoVoices.validate(malformed));
        byte[] badFormat=valid.clone();put(badFormat,20,3,2);rejects(()->MiMoVoices.validate(badFormat));
        byte[] badRate=valid.clone();put(badRate,28,1,4);rejects(()->MiMoVoices.validate(badRate));
        rejects(()->MiMoVoices.readWave(new ByteArrayInputStream(new byte[MiMoVoices.MAX_BYTES+1])));
        File dir=Files.createTempDirectory("mimo-voices-test-").toFile();
        try{
            MiMoVoices.Profile first=MiMoVoices.ALL[0],second=MiMoVoices.ALL[1];
            MiMoVoices.Assets absent=name->{throw new FileNotFoundException();};
            check(!MiMoVoices.available(dir,absent,first));
            final int[] assetReads={0};
            MiMoVoices.Assets bundled=name->{assetReads[0]++;check(name.equals("voices/"+first.fileName));return new ByteArrayInputStream(valid);};
            check(MiMoVoices.available(dir,bundled,first));check(assetReads[0]==1);
            MiMoVoices.save(dir,first,valid);MiMoVoices.save(dir,second,wave(15));
            check(new File(new File(dir,"voices"),first.fileName).isFile());
            check(MiMoVoices.read(dir,bundled,first).length==valid.length);check(assetReads[0]==1);
            check(MiMoVoices.read(dir,absent,second).length==wave(15).length);
            rejects(()->MiMoVoices.save(dir,first,wave(22)));
            check(MiMoVoices.read(dir,absent,first).length==valid.length);
            Thread.currentThread().interrupt();rejects(()->MiMoVoices.save(dir,first,valid));Thread.interrupted();
            check(new File(dir,"voices").list().length==2);
            try(OutputStream out=new FileOutputStream(new File(new File(dir,"voices"),first.fileName))){out.write(new byte[44]);}
            check(MiMoVoices.read(dir,bundled,first).length==valid.length);check(assetReads[0]==2);
            rejects(()->MiMoVoices.read(dir,absent,first));
        }finally{Thread.interrupted();clean(dir);}
        System.out.println("MiMoVoices: "+checks+" checks OK (design/clone contract, samples, WAV limits, files-first asset fallback, atomic save, no overwrite, cancellation)");
    }
}
