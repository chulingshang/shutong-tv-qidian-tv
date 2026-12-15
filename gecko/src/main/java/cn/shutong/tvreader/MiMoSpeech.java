package cn.shutong.tvreader;

import java.io.IOException;
import org.json.JSONArray;
import org.json.JSONObject;

/** MiMo uses chat-completions JSON with base64 WAV, not audio/speech binary. */
final class MiMoSpeech {
    static final int PROTOCOL=3;
    static final String ENDPOINT="https://api.xiaomimimo.com/v1/chat/completions";
    static final String MODEL="mimo-v2.5-tts";
    static final String DESIGN_MODEL="mimo-v2.5-tts-voicedesign";
    static final String CLONE_MODEL="mimo-v2.5-tts-voiceclone";
    static final String VOICE="茉莉";
    static final String[] VOICES={"冰糖","茉莉","苏打","白桦","Mia","Chloe","Milo","Dean"};
    static JSONObject request(String model,String voice,String instruction,String text) throws Exception {
        JSONArray messages=new JSONArray();
        if(!instruction.trim().isEmpty())messages.put(new JSONObject().put("role","user").put("content",instruction));
        messages.put(new JSONObject().put("role","assistant").put("content",text));
        return new JSONObject().put("model",model).put("messages",messages).put("stream",false)
            .put("audio",new JSONObject().put("format","wav").put("voice",voice));
    }
    static JSONObject designRequest(MiMoVoices.Profile profile) throws Exception {
        JSONObject body=request(DESIGN_MODEL,"",profile.description,profile.sample);
        body.getJSONObject("audio").remove("voice");
        return body;
    }
    static String audioData(String response) throws Exception {
        JSONObject body=new JSONObject(response);
        if(body.has("error"))throw new IOException("MiMo returned an error");
        String data=body.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getJSONObject("audio").getString("data");
        if(data.isEmpty()||data.length()>17*1024*1024)throw new IOException("Invalid MiMo audio size");
        return data;
    }
    static boolean isWave(byte[] bytes) {
        return bytes.length>=44&&bytes[0]=='R'&&bytes[1]=='I'&&bytes[2]=='F'&&bytes[3]=='F'
            &&bytes[8]=='W'&&bytes[9]=='A'&&bytes[10]=='V'&&bytes[11]=='E';
    }
}
