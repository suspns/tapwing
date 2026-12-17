package dev.tapwing;

import static dev.tapwing.HandsFree.Op.*;
final class Shortcuts {
    static int passed=0;
    static void check(boolean b,String reason){if(!b)throw new AssertionError(reason);passed++;}
    static void command(String text,HandsFree.Op expected,String query,boolean play){
        HandsFree got=HandsFree.parse(text);
        check(got.op==expected&&got.query.equals(query)&&got.play==play,
            text+" -> "+got.op+", "+got.query+", "+got.play);
    }
    public static void main(String[] args){
        command("Hey Tapwing, open YouTube, search MrBeast and play a video",YOUTUBE,"mrbeast",true);
        command("open youtube and search mr beast",YOUTUBE,"mrbeast",false);
        command("Play a video by Mr Beast on YouTube",YOUTUBE,"mrbeast",true);
        command("play music on spotify",SPOTIFY,"",true);
        command("Hey tapping open spot if i and player random song",SPOTIFY,"",true);
        command("Open Spotify and play a random song",SPOTIFY,"",true);
        command("open Spotify and play Shape of You",SPOTIFY,"shape of you",true);
        command("Play Blinding Lights on Spotify",SPOTIFY,"blinding lights",true);
        command("Hey Tap Wing play a random song on Spotify",SPOTIFY,"",true);
        command("Hey tapwing stop listening",STOP,"",false);
        command("open Camera",OPEN,"camera",false);
        command("Hey Tapwing scroll up",UP,"",false);
        command("go back",BACK,"",false);
        command("pause music",PAUSE,"",false);
        command("resume",RESUME,"",false);
        command("next song",NEXT,"",false);
        command("Tap Send",NONE,"",false);
        command("Pay 50 rupees",NONE,"",false);
        command("type hello",NONE,"",false);
        command("Hey Tapwing",NONE,"",false);
        command("open YouTube and Spotify",NONE,"",false);
        command("open mail and send this",NONE,"",false);
        command("stop the video and confirm purchase",NONE,"",false);
        String video="hey tap wing open youtube and search mister beast and play a video";
        command(HandsFree.afterWake("doubling open youtube and a to mr wished and play video",video),YOUTUBE,"mrbeast",true);
        command(HandsFree.afterWake("hey doubling open clock",""),OPEN,"clock",false);
        command(HandsFree.afterWake("open youtube and search mr robot and play a video",video),YOUTUBE,"mr robot",true);
        command(HandsFree.afterWake("open youtube and search mr beast",video),YOUTUBE,"mrbeast",false);
        command(HandsFree.afterWake("open youtube and search mr beast but don't play a video",video),NONE,"",false);
        command(HandsFree.afterWake("go back","hey tap wing"),BACK,"",false);
        command(HandsFree.afterWake("open spotify and play a random song",video),SPOTIFY,"",true);
        command(HandsFree.afterWake("hey doubling",video),NONE,"",false);
        command(HandsFree.afterWake("turn it off",video),NONE,"",false);
        command("open youtube and search mr beast and play video",YOUTUBE,"mrbeast",true);
        check(MediaRules.matches(true,"mrbeast","Beach adventure - MrBeast - 10M views - 20 minutes",""),"video");
        check(MediaRules.matches(true,"mrbeast","Mr Beast","11:02"),"duration");
        check(!MediaRules.matches(true,"mrbeast","Subscribe to MrBeast","10M views"),"subscribe");
        check(!MediaRules.matches(true,"mrbeast","MrBeast","Sponsored 500 views"),"ad");
        check(!MediaRules.matches(true,"mrbeast","MrBeast",""),"plain result");
        check(!MediaRules.matches(true,"mrbeast","Another creator - 5 views",""),"mismatch");
        check(MediaRules.matches(false,"shape of you","Shape of You","Song • Ed Sheeran"),"music");
        check(!MediaRules.matches(false,"shape of you","Shape of You","Playlist"),"playlist");
        check(!MediaRules.matches(false,"shape of you","Shape of You","Song • start a trial"),"trial");
        check(!MediaRules.matches(false,"shape of you","Shape of You","Song • delete"),"delete");
        check(!HandsFree.surprise().isEmpty(),"random");
        System.out.println(passed+" media, shortcut and exclusion checks passed");
    }
}
