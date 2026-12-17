package dev.tapwing;

import java.util.Locale;
import java.util.regex.*;

/** The model can rank labels. Only this grammar and a user's taps can request actions. */
final class Command {
    enum Kind { OPEN, TAP, FIND, TYPE, DOWN, UP, BACK, HOME, STOP, UNKNOWN }
    final Kind kind;
    final String arg;
    Command(Kind k, String s) { kind=k; arg=s; }
    static String key(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}\\p{M}]+"," ").trim();
    }
    static Command parse(String input) {
        String s=input.trim().replaceFirst("(?i)^please\\s+", "");
        String k=key(s);
        if(k.matches("stop|stop session|band karo")) return new Command(Kind.STOP,"");
        if(k.matches("(go )?back|wapas")) return new Command(Kind.BACK,"");
        if(k.matches("(go )?home|home screen")) return new Command(Kind.HOME,"");
        if(k.matches("scroll down|neeche|niche")) return new Command(Kind.DOWN,"");
        if(k.matches("scroll up|upar")) return new Command(Kind.UP,"");
        Matcher m=Pattern.compile("(?i)^(open|launch|tap|press|click|find|show me|type|write)\\s+(.+)$").matcher(s);
        if(m.matches()) {
            String verb=m.group(1).toLowerCase(Locale.ROOT);
            return new Command(verb.matches("open|launch")?Kind.OPEN:
                verb.matches("tap|press|click")?Kind.TAP:verb.matches("type|write")?Kind.TYPE:Kind.FIND,m.group(2));
        }
        if(k.endsWith(" kholo")) return new Command(Kind.OPEN,k.substring(0,k.length()-6));
        return new Command(k.isEmpty()?Kind.UNKNOWN:Kind.FIND,s);
    }
}
