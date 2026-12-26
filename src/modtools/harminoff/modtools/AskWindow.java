package harminoff.modtools;

/** A question before something is done. Cancel is where the keys and the controller start. */
final class AskWindow extends ToolWindow {
    private final ToolWindow asked;
    private final String question, yes;
    private final Runnable action;

    AskWindow(ToolWindow asked, String question, String yes, Runnable action) {
        super("Are you sure?");
        this.asked = asked;
        this.question = question;
        this.yes = yes;
        this.action = action;
    }

    @Override
    protected void build() {
        text(question);
        footButton(yes, new Runnable() {
            @Override
            public void run() {
                close();
                asked.safely(action);
            }
        });
    }

    @Override
    String backText() {
        return "Cancel";
    }
}
