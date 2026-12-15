package cn.shutong.tvreader;

import org.json.JSONArray;
import org.json.JSONObject;

public final class MiMoSpeechTest {
    interface Attempt {void run() throws Exception;}
    static void check(boolean valid){if(!valid)throw new AssertionError();}
    static void rejects(Attempt attempt) throws Exception {
        boolean rejected=false;try{attempt.run();}catch(Exception expected){rejected=true;}
        check(rejected);
    }
    public static void main(String[] args) throws Exception {
        String text="她问：\"真的吗？\"\n不要遗漏原文😀。";
        JSONObject request=MiMoSpeech.request(MiMoSpeech.MODEL,MiMoSpeech.VOICE,"自然朗读",text);
        check(request.getString("model").equals("mimo-v2.5-tts"));
        check(!request.getBoolean("stream"));
        check(!request.has("input")&&!request.has("speed")&&!request.has("response_format"));
        JSONArray messages=request.getJSONArray("messages");
        check(messages.length()==2&&messages.getJSONObject(0).getString("role").equals("user"));
        check(messages.getJSONObject(1).getString("role").equals("assistant"));
        check(messages.getJSONObject(1).getString("content").equals(text));
        check(request.getJSONObject("audio").getString("format").equals("wav"));
        check(request.getJSONObject("audio").getString("voice").equals("茉莉"));
        check(MiMoSpeech.request("m","v","  ",text).getJSONArray("messages").length()==1);
        String response="{\"choices\":[{\"message\":{\"audio\":{\"data\":\"UklGRg==\"}}}]}";
        check(MiMoSpeech.audioData(response).equals("UklGRg=="));
        rejects(()->MiMoSpeech.audioData("{\"error\":{\"message\":\"quota\"}}"));
        rejects(()->MiMoSpeech.audioData("{\"choices\":[]}"));
        rejects(()->MiMoSpeech.audioData("{\"choices\":[{\"message\":{\"content\":\"text only\"}}]}"));
        rejects(()->MiMoSpeech.audioData(response.replace("UklGRg==","")));
        rejects(()->MiMoSpeech.audioData("not JSON"));
        byte[] wav=new byte[44];wav[0]='R';wav[1]='I';wav[2]='F';wav[3]='F';wav[8]='W';wav[9]='A';wav[10]='V';wav[11]='E';
        check(MiMoSpeech.isWave(wav));wav[8]='X';check(!MiMoSpeech.isWave(wav));
        check(!MiMoSpeech.isWave(new byte[12]));
        System.out.println("MiMoSpeech: official request contract, verbatim text, base64 extraction, malformed/error responses and WAV header checks OK");
    }
}
