package meteorport.commands;

import java.util.List;
import meteorport.MeteorGame;

/**
 * One command the {@code Commands} dispatcher knows: a name, a usage line, one sentence, and what
 * it does. Meteor's commands are ported onto this shape; the dispatcher parses and calls, the
 * command reports through its context.
 */
public final class Command {

    /** What a command gets when it runs. */
    public interface Context {

        /** The arguments after the command's name, never null (possibly empty). */
        List<String> args();

        /** The game, or null before a world is joined. */
        MeteorGame game();

        /** Tells the player what happened (the dispatcher's feedback). */
        void info(String message);

        /** Tells the player the command couldn't do what was asked. */
        void error(String message);

        /** The module system, for commands that toggle modules or switch profiles. */
        incari.framework.ModuleSystem system();
    }

    private final String name;
    private final String usage;
    private final String description;
    private final java.util.function.Consumer<Context> run;

    public Command(String name, String usage, String description, java.util.function.Consumer<Context> run) {
        this.name = name;
        this.usage = usage;
        this.description = description;
        this.run = run;
    }

    /** The word after the prefix that calls it. */
    public String name() {
        return name;
    }

    /** How the command's arguments are written, shown in help. */
    public String usage() {
        return usage;
    }

    /** One sentence: what it does. */
    public String description() {
        return description;
    }

    /** Runs the command. */
    public void run(Context context) {
        run.accept(context);
    }
}
