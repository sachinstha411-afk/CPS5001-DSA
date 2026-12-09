package app;

import gui.Dashboard;

public class Main {
    public static void main(String[] args) {
        String mode = "gui";
        if (args.length > 0) {
            mode = args[0].toLowerCase();
        }
        if (mode.equals("console")) {
            ConsoleDemo.main(args);
        } else if (mode.equals("test")) {
            Tests.main(args);
        } else if (mode.equals("benchmark")) {
            Benchmark.main(args);
        } else {
            Dashboard.launch();
        }
    }
}
