package dev.tapwing;
import java.nio.file.*;
import java.util.*;
import static dev.tapwing.Command.Kind.*;
class Checks {
    static void check(boolean pass) { if(!pass) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        check(Command.parse("YouTube kholo").kind==OPEN);
        check(Command.parse("Please open Maps").arg.equals("Maps"));
        check(Command.parse("Type Send €20!").arg.equals("Send €20!"));
        check(Command.parse("Type Stop").kind==TYPE);
        check(Command.parse("stop").kind==STOP);
        check(Command.parse("go home").kind==HOME);
        check(Command.parse("upar").kind==UP);
        check(Command.parse("Tap Settings").kind==TAP);
        check(Command.parse("scroll down").kind==DOWN);
        check(Command.parse("help me do something").kind==FIND);
        check(Command.parse("send my email").kind==FIND);
        check(Command.parse("").kind==UNKNOWN);
        System.out.println("12 command checks passed.");
        Path assets=Paths.get("app/src/main/assets");
        try(MatcherAI ai=new MatcherAI(Files.newInputStream(assets.resolve("vocab.txt")),Files.readAllBytes(assets.resolve("model_quantized.onnx")))) {
            List<String> options=Arrays.asList("Edit profile photo","Notifications","Save draft","Delete note","Language");
            String[] goals={"change my picture","manage alerts","keep this for later","remove my note","switch to another language"};
            for(int i=0;i<goals.length;i++){
                int index=ai.rank(goals[i],options).get(0);
                System.out.println(goals[i]+" -> "+options.get(index));
                check(index==i);
            }
        }
    }
}
