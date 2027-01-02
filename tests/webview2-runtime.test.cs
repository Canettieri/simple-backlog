using System;
using Microsoft.Web.WebView2.Core;

internal static class WebView2RuntimeTests
{
    private static void Check(bool condition, string message)
    {
        if (!condition) throw new Exception(message);
    }

    private static void Scenario(string name, Func<string> probe, bool selfTest, bool consent,
        bool openFails, bool available, int expectedConfirm, int expectedOpen, int expectedManual)
    {
        int confirms = 0, opens = 0, manual = 0;
        bool result = WebView2Dependency.Ensure(probe, selfTest,
            () => { confirms++; return consent; },
            () => { opens++; if (openFails) throw new InvalidOperationException(); },
            () => { manual++; });
        Check(result == available && confirms == expectedConfirm && opens == expectedOpen && manual == expectedManual, name);
    }

    private static int Main()
    {
        Check(Program.WindowTitle("0.2.1-preview", false) == "Simple Backlog v0.2.1-preview", "Window title includes full version");
        Check(Program.WindowTitle("0.2.1-preview", true) == "Simple Backlog v0.2.1-preview - ambiente de teste", "Demo title includes full version");
        Check(Program.WindowTitle(null, false) == "Simple Backlog", "Window title fallback");
        Scenario("Installed", () => "123.0.0.0", false, true, false, true, 0, 0, 0);
        Scenario("Declined", () => null, false, false, false, false, 1, 0, 0);
        Scenario("Accepted", () => "", false, true, false, false, 1, 1, 0);
        Scenario("Missing runtime exception", () => { throw new WebView2RuntimeNotFoundException(); }, false, true, false, false, 1, 1, 0);
        Scenario("Silent self-test", () => { throw new WebView2RuntimeNotFoundException(); }, true, true, false, false, 0, 0, 0);
        Scenario("Browser launch fails", () => " ", false, true, true, false, 1, 1, 1);
        bool propagated = false;
        try { WebView2Dependency.Ensure(() => { throw new InvalidOperationException(); }, false, () => false, () => {}, () => {}); }
        catch (InvalidOperationException) { propagated = true; }
        Check(propagated, "Unexpected errors must not be mistaken for a missing runtime");
        Check(WebView2Dependency.CreateOptions().ReleaseChannels == CoreWebView2ReleaseChannels.Stable, "Stable runtime only");
        Console.WriteLine("WebView2 dependency tests: OK");
        return 0;
    }
}
