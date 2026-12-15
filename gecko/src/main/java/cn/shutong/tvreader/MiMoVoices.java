package cn.shutong.tvreader;

import java.io.*;

/** Original voice profiles; all storage methods must run on the speech worker. */
final class MiMoVoices {
    static final int MAX_BYTES=4*1024*1024;
    static final class Profile {
        final String id,name,description,sample,fileName;
        Profile(String id,String name,String description,String sample,String fileName) {
            this.id=id;this.name=name;this.description=description;this.sample=sample;this.fileName=fileName;
        }
        String defaultInstruction(){return id.equals("zhengtai-v5")?"":description+"忠实朗读正文，不增加内容。";}
    }
    static final Profile[] ALL={
        new Profile("zhengtai-v5","正太音",
            "",
            "今天放学后，我和小伙伴一起去放风筝。风筝飞得好高呀！我牵着线，沿着小路往前跑。妈妈在后面喊我慢一点，我回过头，笑着向她挥了挥手。",
            "zhengtai-v5.wav"),
        new Profile("youth-story-v2","清朗少年说书音",
            "用清朗温润的少年男性声音说标准普通话，声线明净舒展，叙述亲切有精神，咬字清楚，不过分播音。以自然中等偏快的节奏连贯说书，句间仅作短停顿，字尾干净，不要舒缓拖长，不拖腔。",
            "午后，阿川提着竹篮走到村口，见老树下的修伞人正在整理伞骨。他放下竹篮，帮着递线，又把散落的小木片一块块收好。等最后一针收紧，晚风正好掠过田野，两个人撑开修好的伞，迎着天边的亮光看了看，都笑了起来。",
            "youth-story-v2.wav"),
        new Profile("young-woman-v1","少女音",
            "用年轻成年女性的明亮少女声说标准普通话，清透轻盈，音高偏明亮但自然，不要夹嗓、幼童化或过度甜腻。表达亲切灵动、有好奇心，吐字清晰；使用轻快连贯的中快语速，句间短停，句尾收住，不拖腔。",
            "清晨的风吹过窗台，薄荷叶上还挂着小小的水珠。我把画册装进帆布包，沿着石板路去找那家新开的旧书店。门口的风铃轻轻一响，老板抬头笑着说，今天刚好收到一本你会喜欢的故事。",
            "young-woman-v1.wav"),
        new Profile("mature-woman-v1","御姐音",
            "用成熟知性的成年女性声音说标准普通话，中低音区，音色沉稳温暖、松弛有力量，避免尖亮、撒娇或刻意压低。语气从容自信又有亲和力，咬字清楚；节奏自然偏稳但连贯，停顿简短，不要播音腔或拖长字尾。",
            "雨停以后，林顾问合上手里的文件，抬眼看向会议室里的年轻人。她没有急着给出答案，而是把关键的几处数据重新排在白板上。等每个人都看清问题所在，她才从容地说，方案可以更简单，也可以做得更好。",
            "mature-woman-v1.wav"),
        new Profile("young-man-v1","青叔音",
            "用三十岁上下成年男性的青叔声说标准普通话，温润清朗的中低音，自然磁性但不故意压嗓，避免少年感过强或老年沙哑。表达沉着可靠、亲切有分寸，吐字清楚；节奏中等偏快、连贯叙述，短暂停顿，不要播音腔或拖腔。",
            "傍晚，周师傅把最后一盏路灯修好，街巷一下子亮了起来。邻居端来一壶热茶，问他这些年怎么总能耐心把小事做好。他笑了笑，说灯亮的时候，回家的人心里就踏实，这份辛苦也就值得了。",
            "young-man-v1.wav")
    };
    interface Assets {InputStream open(String name) throws IOException;}
    static final class InvalidReference extends IOException {
        InvalidReference(String message){super(message);}
    }
    static Profile find(String id) {
        for(Profile p:ALL)if(p.id.equals(id))return p;
        return null;
    }
    static byte[] read(File files,Assets assets,Profile profile) throws IOException {
        File local=new File(new File(files,"voices"),profile.fileName);
        IOException localError=null;
        if(local.exists())try(InputStream in=new FileInputStream(local)){return readWave(in);}
        catch(InterruptedIOException e){throw e;}
        catch(IOException e){localError=e instanceof InvalidReference?e:new InvalidReference("无法读取本机参考样音，原文件已保留");}
        try(InputStream in=assets.open("voices/"+profile.fileName)){return readWave(in);}
        catch(FileNotFoundException e){if(localError!=null)throw localError;throw e;}
    }
    static boolean available(File files,Assets assets,Profile profile) {
        try{read(files,assets,profile);return true;}catch(IOException e){return false;}
    }
    static byte[] readWave(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
        while((n=in.read(buffer))!=-1){
            interrupted();
            if(out.size()+n>MAX_BYTES)throw new InvalidReference("参考样音超过 4 MB，请重新创建");
            out.write(buffer,0,n);
        }
        byte[] bytes=out.toByteArray();validate(bytes);return bytes;
    }
    static long little(byte[] b,int at,int count) {
        long n=0;for(int i=0;i<count;i++)n|=(long)(b[at+i]&255)<<(8*i);return n;
    }
    static boolean tag(byte[] b,int at,String value) {
        for(int i=0;i<value.length();i++)if(b[at+i]!=value.charAt(i))return false;return true;
    }
    static void validate(byte[] b) throws IOException {
        if(b.length<44||b.length>MAX_BYTES||!tag(b,0,"RIFF")||!tag(b,8,"WAVE")||little(b,4,4)!=b.length-8)
            throw new InvalidReference("参考样音不是完整的 RIFF WAV 音频");
        boolean format=false,data=false;long byteRate=0,dataBytes=0;int blockAlign=0,pos=12;
        for(;pos+8<=b.length;){
            long size=little(b,pos+4,4);long end=pos+8L+size;
            if(end>b.length)throw new InvalidReference("参考样音 WAV 内容不完整");
            if(tag(b,pos,"fmt ")){
                if(format||size<16)throw new InvalidReference("参考样音格式块不完整或重复");
                int code=(int)little(b,pos+8,2),channels=(int)little(b,pos+10,2),bits=(int)little(b,pos+22,2);
                long hz=little(b,pos+12,4);byteRate=little(b,pos+16,4);blockAlign=(int)little(b,pos+20,2);
                if(code!=1||channels<1||channels>2||hz<8000||hz>96000||bits!=16||blockAlign!=channels*2||byteRate!=hz*blockAlign)
                    throw new InvalidReference("参考样音需为 16 位 PCM WAV 音频");
                format=true;
            }
            if(tag(b,pos,"data")){data=size>0;dataBytes+=size;}
            long next=end+(size&1);if(next>b.length)throw new InvalidReference("参考样音 WAV 对齐无效");pos=(int)next;
        }
        if(pos!=b.length||!format||!data||byteRate==0||dataBytes%blockAlign!=0||dataBytes<byteRate*3||dataBytes>byteRate*60)
            throw new InvalidReference("参考样音需包含 3 至 60 秒的有效声音");
    }
    static void interrupted() throws InterruptedIOException {
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("已取消音色创建");
    }
    static void save(File files,Profile profile,byte[] bytes) throws IOException {
        validate(bytes);interrupted();
        File dir=new File(files,"voices");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("无法建立音色目录");
        File target=new File(dir,profile.fileName),temp=File.createTempFile(profile.id+"-",".pending",dir);
        try {
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
            interrupted();
            // Rename within one directory is atomic; an existing voice is never replaced.
            if(target.exists())throw new IOException("音色参考已存在，未覆盖原有样音");
            if(!temp.renameTo(target))throw new IOException("无法保存音色参考");
        }finally{if(temp.exists())temp.delete();}
    }
}
