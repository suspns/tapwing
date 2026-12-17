package dev.tapwing;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import org.vosk.*;
class VoiceCheck {
    public static void main(String[] args)throws Exception{
        String[] expected={"SPOTIFY:","YOUTUBE:mrbeast","SPOTIFY:","SPOTIFY:blinding lights","OPEN:youtube",
            "","STOP:","SPOTIFY:shape of you","SPOTIFY:","YOUTUBE:mrbeast","PAUSE:","TIMEOUT","TIMEOUT"};
        int i=0;
        try(Model model=new Model("out/vosk-model-small-en-us-0.15")){
            for(int[] sequence:new int[][]{{0,5},{1},{2},{3},{4},{5},{6},{0,7},{8},{9},{10},{0,-1},{0,-1,5}}) {
                List<String> heard=new ArrayList<>();
                try(WakeEngine engine=new WakeEngine(model,new WakeEngine.Events(){
                    public void listening(boolean b){}
                    public void missed(){heard.add("TIMEOUT");}
                    public void heard(String s){
                        HandsFree a=HandsFree.parse(s);
                        heard.add(a.op+":"+a.query);
                        if((a.op==HandsFree.Op.SPOTIFY||a.op==HandsFree.Op.YOUTUBE)&&!a.play)throw new AssertionError("Playback not requested");
                    }
                })){
                    for(int j:sequence){
                        if(j<0){
                            for(int k=0;k<120;k++)engine.feed(new short[1600],1600);
                            continue;
                        }
                        ShortBuffer b=ByteBuffer.wrap(Files.readAllBytes(Paths.get("tests/audio/speech"+j+".raw")))
                            .order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
                        short[] frame=new short[1600];
                        while(b.hasRemaining()){
                            int n=Math.min(frame.length,b.remaining());b.get(frame,0,n);engine.feed(frame,n);
                        }
                        for(int k=0;k<10;k++)engine.feed(new short[1600],1600);
                    }
                }
                System.out.println(Arrays.toString(sequence)+" -> "+heard);
                if(!String.join(",",heard).equals(expected[i++]))throw new AssertionError("unexpected utterance");
            }
        }
    }
}
