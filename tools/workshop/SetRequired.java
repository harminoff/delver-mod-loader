import java.lang.foreign.AddressLayout;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes one Workshop item require another ("Required items" on its page), or says what an item requires now.
 *
 * Steam's own call for it, ISteamUGC::AddDependency, is not in the Steam library Delver ships, so this is given the path of
 * a newer steam_api64.dll, one that came with another game, and calls it directly (Java 22 or later). The DLL is only used
 * from where it is: never copied. Steam must be running and signed in to the account that owns the item. It is started from
 * a folder with the game's steam_appid.txt by tools\set-required.ps1.
 *
 *   --dll FILE      a steam_api64.dll that has the call
 *   --item ID       the item that needs something
 *   --needs ID      what it needs
 *   --remove        no longer needs it
 *   --list          change nothing: say what the item requires now
 *   --plan          change nothing and ask Steam nothing: say what would be done, and whether the DLL can do it
 */
public final class SetRequired {
    private static final ValueLayout.OfInt INT = ValueLayout.JAVA_INT;
    private static final ValueLayout.OfLong LONG = ValueLayout.JAVA_LONG;
    private static final ValueLayout.OfBoolean BOOL = ValueLayout.JAVA_BOOLEAN;
    private static final AddressLayout PTR = ValueLayout.ADDRESS;
    /** The numbers of Steam's answers, from isteamugc.h, and their sizes. */
    private static final int QUERIED = 3401, ADDED = 3412, REMOVED = 3413, QUERIED_SIZE = 280, CHANGED_SIZE = 24;
    /** Where things are in SteamUGCDetails_t. */
    private static final int DETAILS_RESULT = 8, DETAILS_TITLE = 24, DETAILS_OWNER = 8160, DETAILS_CHILDREN = 9768;

    private static final class Item {
        long id, owner;
        String title;
        final List<Long> needs = new ArrayList<Long>();
    }

    private final Arena arena = Arena.global();
    private final Linker linker = Linker.nativeLinker();
    private final SymbolLookup steam;
    private MemorySegment ugc, utils;

    private SetRequired(Path dll) {
        steam = SymbolLookup.libraryLookup(dll, arena);
    }

    public static void main(String[] args) {
        int code;
        try {
            code = run(args);
        } catch (IllegalArgumentException | IllegalStateException problem) {
            System.out.println("FAILED: " + problem.getMessage());
            code = 1;
        } catch (Throwable problem) {
            problem.printStackTrace(System.out);
            System.out.println("FAILED: " + problem);
            code = 1;
        }
        System.exit(code);
    }

    private static int run(String[] args) throws Throwable {
        String dllName = null;
        long item = 0, needs = 0;
        boolean list = false, plan = false, remove = false;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--list")) list = true;
            else if (arg.equals("--plan")) plan = true;
            else if (arg.equals("--remove")) remove = true;
            else if (!arg.equals("--dll") && !arg.equals("--item") && !arg.equals("--needs")) throw new IllegalArgumentException("unknown: " + arg);
            else if (i + 1 >= args.length) throw new IllegalArgumentException(arg + " needs a value");
            else if (arg.equals("--dll")) dllName = args[++i];
            else if (arg.equals("--item")) item = id(args[++i]);
            else needs = id(args[++i]);
        }
        if (dllName == null) throw new IllegalArgumentException("--dll is needed: the path of a newer steam_api64.dll");
        Path dll = Path.of(dllName).toAbsolutePath();
        if (!Files.isRegularFile(dll)) throw new IllegalArgumentException("there is no " + dll);
        if (item == 0) throw new IllegalArgumentException("--item is needed: the id of the item that needs something");
        if (!list && needs == 0) throw new IllegalArgumentException("--needs is needed: the id of the item it needs");
        if (item == needs) throw new IllegalArgumentException("an item can't need itself");

        SetRequired set = new SetRequired(dll);
        String does = list ? "say what item " + item + " requires" : remove ? "make item " + item + " no longer require item " + needs
                : "make item " + item + " require item " + needs;
        if (plan) {
            set.find();
            System.out.println("Steam library: " + dll + " (" + set.version("SteamUGC", 14) + ") has the calls for it");
            System.out.println("Would " + does + ".");
            System.out.println("Planned only: Steam was not asked anything, and nothing was changed.");
            return 0;
        }
        set.start();
        try {
            return set.work(item, needs, list, remove);
        } finally {
            set.call("SteamAPI_Shutdown", FunctionDescriptor.ofVoid()).invoke();
        }
    }

    private static long id(String text) {
        if (!text.matches("\\d{6,20}")) throw new IllegalArgumentException("not a Workshop item's id: " + text);
        return Long.parseLong(text);
    }

    private int work(long id, long needs, boolean list, boolean remove) throws Throwable {
        MemorySegment user = interfaceOf("SteamUser", 17);
        long me = (long) call("SteamAPI_ISteamUser_GetSteamID", FunctionDescriptor.of(LONG, PTR)).invoke(user);
        Item item = ask(id);
        boolean mine = item.owner == me;
        System.out.println("Item " + id + ": \"" + item.title + "\", " + (mine ? "yours" : "NOT this Steam account's"));
        say(item);
        if (list) return 0;
        if (!mine) throw new IllegalStateException("the item belongs to another Steam account than the one signed in: only its owner can change it");
        boolean there = item.needs.contains(needs);
        if (there != remove) {
            System.out.println(remove ? "It does not require " + needs + ": nothing to change." : "It requires " + needs + " already: nothing to change.");
            return 0;
        }
        if (!remove) System.out.println("To require: " + needs + ", \"" + ask(needs).title + "\"");

        long call = (long) call(remove ? "SteamAPI_ISteamUGC_RemoveDependency" : "SteamAPI_ISteamUGC_AddDependency",
                FunctionDescriptor.of(LONG, PTR, LONG, LONG)).invoke(ugc, id, needs);
        MemorySegment answer = answer(call, remove ? REMOVED : ADDED, CHANGED_SIZE, "changing what the item requires");
        int result = answer.get(INT, 0);
        if (result != 1) throw new IllegalStateException("Steam did not change it: " + words(result));

        // Steam's own word for it, asked afresh. It can lag behind a little.
        for (int i = 0; i < 5; i++) {
            item = ask(id);
            if (item.needs.contains(needs) != remove) {
                say(item);
                System.out.println("DONE: item " + id + (remove ? " no longer requires " : " requires ") + needs + ".");
                return 0;
            }
            Thread.sleep(2000);
        }
        System.out.println("DONE, says Steam, but its list does not show it yet. Look again with --list (-List) in a few minutes.");
        return 0;
    }

    private void say(Item item) throws Throwable {
        if (item.needs.isEmpty()) System.out.println("It requires nothing.");
        for (long each : item.needs) {
            String title;
            try {
                title = "\"" + ask(each).title + "\"";
            } catch (IllegalStateException hidden) {
                title = "(Steam shows nothing of it: hidden or deleted)";
            }
            System.out.println("It requires " + each + ", " + title);
        }
    }

    // ---- Asking Steam ------------------------------------------------------------------------------------------

    /** An item as Steam has it now. */
    private Item ask(long id) throws Throwable {
        long query = (long) call("SteamAPI_ISteamUGC_CreateQueryUGCDetailsRequest", FunctionDescriptor.of(LONG, PTR, PTR, INT))
                .invoke(ugc, arena.allocateFrom(LONG, id), 1);
        try {
            call("SteamAPI_ISteamUGC_SetReturnChildren", FunctionDescriptor.of(BOOL, PTR, LONG, BOOL)).invoke(ugc, query, true);
            long call = (long) call("SteamAPI_ISteamUGC_SendQueryUGCRequest", FunctionDescriptor.of(LONG, PTR, LONG)).invoke(ugc, query);
            MemorySegment answer = answer(call, QUERIED, QUERIED_SIZE, "asking about item " + id);
            int result = answer.get(INT, 8);
            if (result != 1) throw new IllegalStateException("Steam did not say what item " + id + " is: " + words(result));
            MemorySegment details = arena.allocate(32768, 8);   // larger than any version's
            if (answer.get(INT, 12) < 1 || !(boolean) call("SteamAPI_ISteamUGC_GetQueryUGCResult", FunctionDescriptor.of(BOOL, PTR, LONG, INT, PTR))
                    .invoke(ugc, query, 0, details)) throw new IllegalStateException("Steam has no item " + id + " to show");
            result = details.get(INT, DETAILS_RESULT);
            if (result != 1 || details.get(LONG, 0) != id) throw new IllegalStateException("Steam has no item " + id + " to show: " + words(result));
            Item item = new Item();
            item.id = id;
            item.title = details.getString(DETAILS_TITLE, StandardCharsets.UTF_8);
            item.owner = details.get(LONG, DETAILS_OWNER);
            int count = details.get(INT, DETAILS_CHILDREN);
            if (count < 0 || count > 1000) throw new IllegalStateException("this steam_api64.dll lays an item's details out another way: try one from another game");
            if (count > 0) {
                MemorySegment children = arena.allocate(LONG, count);
                if (!(boolean) call("SteamAPI_ISteamUGC_GetQueryUGCChildren", FunctionDescriptor.of(BOOL, PTR, LONG, INT, PTR, INT))
                        .invoke(ugc, query, 0, children, count)) throw new IllegalStateException("Steam did not say what item " + id + " requires");
                for (int i = 0; i < count; i++) item.needs.add(children.getAtIndex(LONG, i));
            }
            return item;
        } finally {
            call("SteamAPI_ISteamUGC_ReleaseQueryUGCRequest", FunctionDescriptor.of(BOOL, PTR, LONG)).invoke(ugc, query);
        }
    }

    /** Waits for the answer to a call. */
    private MemorySegment answer(long call, int number, int size, String what) throws Throwable {
        if (call == 0) throw new IllegalStateException("Steam did not take the question, " + what);
        MethodHandle callbacks = call("SteamAPI_RunCallbacks", FunctionDescriptor.ofVoid());
        MethodHandle over = call("SteamAPI_ISteamUtils_IsAPICallCompleted", FunctionDescriptor.of(BOOL, PTR, LONG, PTR));
        MemorySegment failed = arena.allocate(1);
        long until = System.currentTimeMillis() + 30000;
        while (!(boolean) over.invoke(utils, call, failed)) {
            if (System.currentTimeMillis() > until) throw new IllegalStateException("no answer from Steam in half a minute, " + what);
            callbacks.invoke();
            Thread.sleep(50);
        }
        MemorySegment answer = arena.allocate(size, 8);
        boolean got = (boolean) call("SteamAPI_ISteamUtils_GetAPICallResult", FunctionDescriptor.of(BOOL, PTR, LONG, PTR, INT, INT, PTR))
                .invoke(utils, call, answer, size, number, failed);
        if (!got || failed.get(ValueLayout.JAVA_BYTE, 0) != 0) throw new IllegalStateException("Steam's answer could not be read, " + what);
        return answer;
    }

    // ---- The library -------------------------------------------------------------------------------------------

    /** Whether every call is there; nothing is called. */
    private void find() {
        for (String name : new String[]{"SteamAPI_Shutdown", "SteamAPI_RunCallbacks", "SteamAPI_ISteamUser_GetSteamID", "SteamAPI_ISteamUGC_AddDependency",
                "SteamAPI_ISteamUGC_RemoveDependency", "SteamAPI_ISteamUGC_CreateQueryUGCDetailsRequest", "SteamAPI_ISteamUGC_SetReturnChildren",
                "SteamAPI_ISteamUGC_SendQueryUGCRequest", "SteamAPI_ISteamUGC_GetQueryUGCResult", "SteamAPI_ISteamUGC_GetQueryUGCChildren",
                "SteamAPI_ISteamUGC_ReleaseQueryUGCRequest", "SteamAPI_ISteamUtils_IsAPICallCompleted", "SteamAPI_ISteamUtils_GetAPICallResult"}) {
            if (steam.find(name).isEmpty()) throw new IllegalStateException("this steam_api64.dll is too old, it has no " + name + ": give the path of a newer one");
        }
        version("SteamUGC", 14);
        version("SteamUtils", 9);
        version("SteamUser", 17);
    }

    private void start() throws Throwable {
        find();
        String why = "Is Steam running and signed in, and was this started by tools\\set-required.ps1?";
        if (steam.find("SteamAPI_Init").isPresent()) {
            if (!(boolean) call("SteamAPI_Init", FunctionDescriptor.of(BOOL)).invoke()) throw new IllegalStateException("Steam did not answer. " + why);
        } else {
            MemorySegment said = arena.allocate(1024);
            int result = (int) call("SteamAPI_InitFlat", FunctionDescriptor.of(INT, PTR)).invoke(said);
            if (result != 0) throw new IllegalStateException("Steam did not answer (" + said.getString(0) + "). " + why);
        }
        ugc = interfaceOf("SteamUGC", 14);
        utils = interfaceOf("SteamUtils", 9);
    }

    /** The name of the call that gives an interface: its version is in it, and differs from DLL to DLL. */
    private String version(String name, int from) {
        for (int i = 60; i >= from; i--) {
            String whole = "SteamAPI_" + name + "_v" + String.format("%03d", i);
            if (steam.find(whole).isPresent()) return whole;
        }
        throw new IllegalStateException("this steam_api64.dll is too old, it has no SteamAPI_" + name + "_v...: give the path of a newer one");
    }

    private MemorySegment interfaceOf(String name, int from) throws Throwable {
        MemorySegment found = (MemorySegment) call(version(name, from), FunctionDescriptor.of(PTR)).invoke();
        if (found.address() == 0L) throw new IllegalStateException("Steam gave no " + name);
        return found;
    }

    private MethodHandle call(String name, FunctionDescriptor shape) {
        return linker.downcallHandle(steam.find(name).orElseThrow(() -> new IllegalStateException("steam_api64.dll has no " + name)), shape);
    }

    /** Steam's result numbers (EResult), those that can come here. */
    private static String words(int result) {
        switch (result) {
            case 2: return "it failed, and Steam does not say why (2)";
            case 3: return "no connection to Steam (3)";
            case 8: return "it does not take these ids (8, InvalidParam)";
            case 9: return "there is no such item (9, FileNotFound)";
            case 10: return "Steam is busy: try again (10)";
            case 15: return "this account may not change that item, or may not see the other (15, AccessDenied)";
            case 16: return "Steam took too long: try again (16, Timeout)";
            case 17: return "the item is banned (17)";
            case 20: return "Steam's Workshop is not there just now: try again later (20)";
            case 21: return "Steam is not signed in (21, NotLoggedOn)";
            case 24: return "this account is limited and may not do that (24, InsufficientPrivilege)";
            case 25: return "too many already (25, LimitExceeded)";
            case 29: return "it is there already (29, DuplicateRequest)";
            case 84: return "asked too often: wait a few minutes (84, RateLimitExceeded)";
            default: return "Steam's result number " + result + " (EResult in Steam's documentation)";
        }
    }
}
