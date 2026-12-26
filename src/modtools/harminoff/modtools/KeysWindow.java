package harminoff.modtools;

/** Letters to choose from, for typing in a field with a controller. */
final class KeysWindow extends ToolWindow {
    private static final String[] SMALL = {"1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm,.-"};
    private static final String[] LARGE = {"1234567890", "QWERTYUIOP", "ASDFGHJKL\"", "ZXCVBNM!?_"};
    private static final String[] SIGNS = {"1234567890", "/\\:()[]{}~", "+&%$#@^*`_", ",.-'\"!?\u00e9\u00fc\u00f1"};
    private static final String[][] SETS = {SMALL, LARGE, SIGNS};
    private static final String[] NAMES = {"abc", "ABC", "Signs"};

    private final FieldRow into;
    private final int most;
    private String text;
    private int set;
    private LineRow shown;

    KeysWindow(FieldRow into, String title) {
        super(title);
        this.into = into;
        most = into.field.getMaxLength();
        text = into.text();
    }

    @Override
    protected void build() {
        about("A chooses a letter, B goes back and changes nothing. Done keeps what is written.");
        shown = text(line());
        for (String keys : SETS[set]) {
            ButtonsRow row = buttons();
            for (final char c : keys.toCharArray()) {
                row.add(String.valueOf(c), new Runnable() {
                    @Override
                    public void run() {
                        put(String.valueOf(c));
                    }
                });
            }
            row.even();
        }
        buttons().add(NAMES[(set + 1) % SETS.length], new Runnable() {
            @Override
            public void run() {
                set = (set + 1) % SETS.length;
                rebuild();
            }
        }).add("Space", new Runnable() {
            @Override
            public void run() {
                put(" ");
            }
        }).add("Delete", new Runnable() {
            @Override
            public void run() {
                if (!text.isEmpty()) text = text.substring(0, text.length() - 1);
                shown.set(line());
            }
        }).add("Clear", new Runnable() {
            @Override
            public void run() {
                text = "";
                shown.set(line());
            }
        });
        footButton("Done", new Runnable() {
            @Override
            public void run() {
                close();
                into.typed(text);
            }
        });
    }

    private String line() {
        return text + "_";
    }

    private void put(String letter) {
        if (most <= 0 || text.length() < most) text += letter;
        shown.set(line());
    }

    @Override
    String backText() {
        return "Cancel";
    }
}
