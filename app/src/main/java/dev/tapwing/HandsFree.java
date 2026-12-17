package dev.tapwing;

import java.util.*;
import java.util.regex.*;

/** A finite list of permitted shortcuts. No commands generated from screen text. */
final class HandsFree {
    enum Op { YOUTUBE, SPOTIFY, OPEN, PAUSE, RESUME, NEXT, PREVIOUS, STOP, HOME, BACK, UP, DOWN, NONE }
    final Op op;
    final String query;
    final boolean play;
    HandsFree(Op op,String query,boolean play){this.op=op;this.query=query;this.play=play;}
    private static HandsFree simple(Op op){return new HandsFree(op,"",false);}
    private static final String[] SONGS={"Blinding Lights The Weeknd","Shape of You Ed Sheeran","Kesariya Arijit Singh",
        "Levitating Dua Lipa","As It Was Harry Styles","Ilahi Arijit Singh","Until I Found You Stephen Sanchez",
        "Heeriye Jasleen Royal","Sunflower Post Malone","Night Changes One Direction","Husn Anuv Jain",
        "Golden Hour JVKE","Pasoori Ali Sethi","Counting Stars OneRepublic","Tum Se Hi Mohit Chauhan","Yellow Coldplay"};
    static String surprise(){return SONGS[new Random().nextInt(SONGS.length)];}
    static String stripWake(String raw) {
        return raw.trim().replaceFirst("(?i)^(?:hey|hay|hi|a)\\s+(?:(?:tap|top|tab)\\s*(?:wings?|when|win|one|wind)|tapping|tapwing|taping|topping)\\b[\\s,!.]*","").trim();
    }
    // Called only on audio from an armed turn. Ignore a residual syllable of the
    // wake phrase. Do not scan arbitrary sentences for an embedded action.
    static String afterWake(String tail,String suggestion){
        String t=stripWake(tail).replaceFirst("^(?:hey |hay |a )?(?:tap |tab |top )?(?:doubling|tapping|taping|wing|wings|win|when|wind|one)(?: |$)","").trim();
        if(t.isEmpty()||t.matches("(hey |hay )?(tap|tab|top|hey|hay)"))return "";
        // The small grammar is biased. Use it only for corroborated media requests.
        String h=stripWake(suggestion).replaceFirst("^wing ","").trim();
        HandsFree match=parse(h);
        String words=" "+Command.key(t).replace("you tube","youtube")+" ";
        if(words.matches(".*\\b(no|not|never|cancel|don t|dont|skip|without)\\b.*"))return "cancel command";
        if(!h.contains("[unk]")&&!words.contains(" stop ")){
            boolean videoApp=words.contains(" youtube ")||words.contains(" open your job ");
            boolean creator=words.matches(".*\\b(mrbeast|(?:mr|mister) (?:beast|east|least|wished|beasts|feast|beastie))\\b.*");
            if(match.op==Op.YOUTUBE&&match.query.equals("mrbeast")&&videoApp&&creator
                &&!words.contains(" spotify ")&&words.matches(".*\\b(search|find|play)\\b.*")
                &&(!match.play||words.contains(" play ")))return h;
            if(match.op==Op.SPOTIFY&&match.play&&match.query.isEmpty()&&words.contains(" spotify ")
                &&!words.contains(" youtube ")&&words.contains(" random ")&&words.matches(".*\\b(play|player)\\b.*"))return h;
        }
        if(parse(t).op!=Op.NONE)return t;
        // Wait for the next utterance if the general model only heard wake sounds.
        if(t.split(" ").length<=3&&!t.matches(".*\\b(open|play|search|youtube|spotify|launch|scroll|go)\\b.*"))return "";
        return t;
    }
    static HandsFree parse(String raw){
        String k=Command.key(stripWake(raw)).replaceFirst("^please ","")
           .replaceAll("\\byou tube\\b","youtube").replaceAll("\\bspot (?:if i|ify|a fi|a fly)\\b","spotify")
           .replaceAll("\\b(?:mister|mr) beast\\b","mrbeast").replaceAll("\\bplayer random\\b","play a random")
           .replaceAll("\\bplayer song\\b","play a song").replaceAll("\\brandom som\\b","random song")
           .replaceAll("\\bblinding light\\b","blinding lights").trim();
        if(k.length()>200||k.isEmpty()||k.matches("^(?:do not|don t|dont|never|cancel|no) .*"))return simple(Op.NONE);
        if(k.matches("stop( listening| session)?|turn off tapwing|band karo"))return simple(Op.STOP);
        if(k.matches("pause( video| music| playback| song| it)?|stop (music|playback)"))return simple(Op.PAUSE);
        if(k.matches("resume( video| music| song| playback)?|play|continue playing"))return simple(Op.RESUME);
        if(k.matches("(play )?next( song| track| video)?"))return simple(Op.NEXT);
        if(k.matches("(play )?previous( song| track| video)?"))return simple(Op.PREVIOUS);
        if(k.matches("go home|home|home screen"))return simple(Op.HOME);
        if(k.matches("go back|back|wapas"))return simple(Op.BACK);
        if(k.matches("scroll down|niche|neeche"))return simple(Op.DOWN);
        if(k.matches("scroll up|upar"))return simple(Op.UP);
        boolean yt=k.matches(".*\\byoutube\\b.*"),sp=k.matches(".*\\bspotify\\b.*");
        if(yt&&sp)return simple(Op.NONE);
        if(yt||sp){
            String app=yt?"youtube":"spotify";
            if(k.matches("(?:open |launch |start )?"+app+"(?: kholo)?"))return new HandsFree(Op.OPEN,app,false);
            String q=k.replaceFirst("^(?:open |launch |start )?"+app+"(?: kholo)?(?: and then | and | then | )","")
                .replaceFirst(" (?:on |in |using )"+app+"$","");
            boolean search=q.matches("^(?:search|find|look up) .*");
            boolean play=q.matches("^(?:play|listen to|put on) .*")||
                q.matches(".*\\bplay(?: it| video| a video| the first video| a song| the first one| the first result)?$");
            if(!search&&!play)return simple(Op.NONE);
            q=q.replaceFirst("^(?:search(?: for)?|find|look up|play|listen to|put on) ","")
                .replaceFirst(" (?:and then |and |then )?play(?: it| video| a video| the first video| a song| the first one| the first result)?$","")
                .replaceFirst("^(?:a video (?:by|from|of)|a song by|the song) ","")
                .replaceFirst(" (?:on |in )"+app+"$","").trim();
            if(yt)q=q.replaceFirst(" (?:videos?|ka video)(?: chalao)?$","");
            if(sp&&q.matches("(?:a |some |any |one )?(?:random )?(?:song|songs|music|track|something|song please)|something random|random|anything"))q="";
            if((q.isEmpty()&&(yt||!play))||q.length()>120)return simple(Op.NONE);
            return new HandsFree(yt?Op.YOUTUBE:Op.SPOTIFY,q,play);
        }
        if(k.matches("(?:open |launch ).+|.+ kholo")){
            String name=k.replaceFirst("^(?:open |launch )","").replaceFirst(" kholo$","");
            if(name.length()<=55&&!name.contains(" and "))return new HandsFree(Op.OPEN,name,false);
        }
        return simple(Op.NONE);
    }
}
