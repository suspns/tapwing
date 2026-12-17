package dev.tapwing;
import org.json.*;
import org.vosk.*;
import java.util.Arrays;

/** All decoders live on the audio thread. Only the wake recognizer may arm a turn. */
final class WakeEngine implements AutoCloseable {
    interface Events {
        void listening(boolean awake);
        void heard(String input);
        default void missed(){}
    }
    static final int RATE=16000;
    private static final String MEDIA="[\"hey tap wing\",\"open youtube and search mister beast and play a video\","
        +"\"search for mr beast\",\"open spotify and play a random song\",\"[unk]\"]";
    private final Model model;
    private final Events events;
    private final Recognizer wake;
    private Recognizer speech,media;
    private final short[] history=new short[2*RATE];
    private int used,elapsed,cooldown;
    private double earliest;
    private String hints="";
    WakeEngine(Model model,Events events) throws Exception {
        this.model=model;this.events=events;
        wake=new Recognizer(model,RATE,"[\"hey tap wing\", \"[unk]\"]");
    }
    private static String field(String json,String key)throws Exception{
        return new JSONObject(json).optString(key,"").trim();
    }
    void feed(short[] samples,int n) throws Exception {
        if(cooldown>0){cooldown-=n;return;}
        if(speech==null){
            int keep=Math.min(history.length-n,used);
            System.arraycopy(history,used-keep,history,0,keep);
            System.arraycopy(samples,0,history,keep,n);used=keep+n;
            boolean end=wake.acceptWaveForm(samples,n);
            String part=end?field(wake.getResult(),"text"):field(wake.getPartialResult(),"partial");
            if(!part.matches("(?:\\[unk\\] )*hey tap wing(?: .*|$)")){
                if(end){used=0;Arrays.fill(history,(short)0);}
                return;
            }
            events.listening(true);
            speech=new Recognizer(model,RATE);speech.setWords(true);
            media=new Recognizer(model,RATE,MEDIA);
            elapsed=0;hints="";
            // Keep a small overlap for commands begun before the wake partial arrived.
            earliest=Math.max(0,used/(double)RATE-0.55);
            for(int i=0;i<used;i+=1600){
                int count=Math.min(used-i,1600);
                short[] frame=Arrays.copyOfRange(history,i,i+count);
                if(media.acceptWaveForm(frame,count))media.getResult();
                if(speech.acceptWaveForm(frame,count))speech.getResult();
            }
            Arrays.fill(history,(short)0); used=0;
            return;
        }
        elapsed+=n;
        if(media.acceptWaveForm(samples,n))hints+=" "+field(media.getResult(),"text");
        if(speech.acceptWaveForm(samples,n))decode(speech.getResult());
        if(speech!=null&&elapsed>=RATE*10){
            decode(speech.getFinalResult());
            if(speech!=null){reset();events.missed();}
        }
    }
    private void decode(String result)throws Exception{
        JSONArray words=new JSONObject(result).optJSONArray("result");
        if(words==null)return;
        StringBuilder after=new StringBuilder();
        for(int i=0;i<words.length();i++){
            JSONObject w=words.getJSONObject(i);
            if(w.optDouble("start",0)>=earliest)after.append(w.optString("word","")).append(' ');
        }
        String tail=after.toString().trim();
        if(tail.isEmpty())return;
        String suggestion=hints+" "+field(media.getPartialResult(),"partial");
        String clean=HandsFree.afterWake(tail,suggestion.trim());
        if(clean.isEmpty())return;
        reset();events.heard(clean);
    }
    private void reset(){
        if(speech!=null)speech.close();
        if(media!=null)media.close();
        speech=media=null;wake.reset();elapsed=used=0;hints="";cooldown=RATE/2;
        Arrays.fill(history,(short)0); events.listening(false);
    }
    public void close(){
        if(speech!=null)speech.close();
        if(media!=null)media.close();
        wake.close();Arrays.fill(history,(short)0);
    }
}
