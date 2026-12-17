package dev.tapwing;

import java.util.*;

/** Limit result selection to a single labeled media item in the requested app. */
final class MediaRules {
    static boolean matches(boolean youtube,String query,String label,String nearby){
        String title=Command.key(label),context=Command.key(nearby);
        if(title.isEmpty()||title.length()>700||query.isEmpty())return false;
        String all=" "+title+" "+context+" ";
        if(all.matches(".*\\b(ad|ads|sponsored|advertisement|sign in|log in|subscribe|install|premium|trial|purchase|buy|checkout|download|payment|allow|delete|share|comment|join|promoted|rent|confirm|skip ad|add to queue|more options|save to)\\b.*"))return false;
        if(title.matches("(?:search|play all|share|back|home|cancel|more|show all|see all|search for .*|search results for .*|go to .*|.* subscribers)"))return false;
        String q=Command.key(query);
        boolean relevant=title.replace(" ","").contains(q.replace(" ",""));
        if(!relevant){
            Set<String> words=new HashSet<>(Arrays.asList(title.split(" ")));
            int count=0,hits=0;
            for(String word:q.split(" "))if(word.length()>1&&!word.matches("the|and|by|from|song|video|of|for")){
                count++;if(words.contains(word))hits++;
            }
            relevant=count>0&&hits>=Math.max(1,(count+1)/2);
        }
        if(!relevant)return false;
        if(youtube){
            return all.matches(".*\\b(views?|minutes?|seconds?|hours?|watching|video title|video renderer)\\b.*")
                || (label+" "+nearby).matches("(?s).*\\b\\d{1,2}:\\d\\d(?:[:]\\d\\d)?\\b.*");
        }
        return !all.matches(".*\\b(playlist|album|artist radio|podcast|episode|audiobook)\\b.*")
            && all.matches(".*\\b(song|track|track row|track title|track name|music track)\\b.*");
    }
}
