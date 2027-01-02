// Licensed under GPL-3.0-only with the WebView2 linking exception in NOTICE.md.
using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Reflection;
using System.Text;
using System.Threading.Tasks;
using System.Windows.Forms;
using System.Text.RegularExpressions;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

[assembly: AssemblyTitle("Simple Backlog")]
[assembly: AssemblyProduct("Simple Backlog")]
[assembly: AssemblyDescription("Catálogo pessoal de jogos para Windows")]
[assembly: AssemblyCompany("Cubo Mágiko")]

internal static class Program
{
    internal static string WindowTitle(string version, bool demo)
    {
        return "Simple Backlog" + (String.IsNullOrWhiteSpace(version) ? "" : " v" + version)
            + (demo ? " - ambiente de teste" : "");
    }

    [STAThread]
    private static int Main(string[] args)
    {
        bool selfTest = Array.IndexOf(args, "--self-test") >= 0;
        bool demo = Array.IndexOf(args, "--demo") >= 0;
        string root = AppDomain.CurrentDomain.BaseDirectory;
        string runtime = Path.Combine(root, "runtime", "node.exe");
        string script = Path.Combine(root, "backend", selfTest ? "self-test.cjs" : "launch.cjs");
        try
        {
            if (!File.Exists(runtime) || !File.Exists(script))
                throw new FileNotFoundException("Extraia o pacote completo antes de abrir o Simple Backlog.");
            // This also verifies that the native loader and installed runtime are available.
            if (!WebView2Dependency.Ensure(
                () => CoreWebView2Environment.GetAvailableBrowserVersionString(null, WebView2Dependency.CreateOptions()),
                selfTest, WebView2Dependency.ConfirmDownload, WebView2Dependency.OpenDownload, WebView2Dependency.ShowManualLink))
                return 1;
            if (selfTest)
            {
                using (Process p = Process.Start(CreateStartInfo(root, runtime, script, "")))
                {
                    // Read both streams asynchronously, so a full pipe cannot deadlock.
                    p.BeginOutputReadLine(); p.BeginErrorReadLine(); p.WaitForExit();
                    return p.ExitCode;
                }
            }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            using (BacklogWindow window = new BacklogWindow(root, runtime, script, demo))
            {
                Application.Run(window);
                return window.ExitCode;
            }
        }
        catch (Exception e)
        {
            if (!selfTest) MessageBox.Show("Não foi possível abrir o Simple Backlog.\n\n" + e.Message,
                "Simple Backlog", MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        }
    }

    internal static ProcessStartInfo CreateStartInfo(string root, string runtime, string script, string extra)
    {
        var info = new ProcessStartInfo
        {
            FileName = runtime, Arguments = "\"" + script + "\"" + extra,
            WorkingDirectory = root, UseShellExecute = false, CreateNoWindow = true,
            RedirectStandardInput = true, RedirectStandardOutput = true, RedirectStandardError = true,
            StandardOutputEncoding = Encoding.UTF8, StandardErrorEncoding = Encoding.UTF8
        };
        info.EnvironmentVariables.Remove("NODE_OPTIONS");
        info.EnvironmentVariables.Remove("NODE_PATH");
        return info;
    }
}

internal static class WebView2Dependency
{
    internal const string OfficialUrl = "https://developer.microsoft.com/microsoft-edge/webview2/";
    private static bool Portuguese { get { return System.Globalization.CultureInfo.CurrentUICulture.TwoLetterISOLanguageName == "pt"; } }

    internal static CoreWebView2EnvironmentOptions CreateOptions()
    {
        return new CoreWebView2EnvironmentOptions
        {
            AllowSingleSignOnUsingOSPrimaryAccount = false,
            ReleaseChannels = CoreWebView2ReleaseChannels.Stable
        };
    }

    internal static bool Ensure(Func<string> probe, bool selfTest, Func<bool> confirm, Action open, Action manualLink)
    {
        try { if (!String.IsNullOrWhiteSpace(probe())) return true; }
        catch (WebView2RuntimeNotFoundException) { }
        if (!selfTest && confirm())
        {
            try { open(); }
            catch (Exception) { manualLink(); }
        }
        return false;
    }

    internal static bool ConfirmDownload()
    {
        string message = Portuguese
            ? "O Microsoft WebView2 Runtime é necessário para abrir o Simple Backlog e ainda não está instalado neste computador.\n\nDeseja abrir a página oficial da Microsoft para baixá-lo? Depois de instalar o componente, abra o aplicativo novamente."
            : "Microsoft WebView2 Runtime is required to open Simple Backlog and is not installed on this computer.\n\nWould you like to open the official Microsoft download page? After installing the component, open the app again.";
        return MessageBox.Show(message, "Simple Backlog", MessageBoxButtons.YesNo,
            MessageBoxIcon.Information, MessageBoxDefaultButton.Button2) == DialogResult.Yes;
    }

    internal static void OpenDownload()
    {
        Process.Start(new ProcessStartInfo(OfficialUrl) { UseShellExecute = true });
    }

    internal static void ShowManualLink()
    {
        MessageBox.Show((Portuguese ? "Não foi possível abrir o navegador. Copie o endereço abaixo e acesse-o manualmente:" :
            "Could not open the browser. Copy the address below and open it manually:") + "\n\n" + OfficialUrl,
            "Simple Backlog", MessageBoxButtons.OK, MessageBoxIcon.Information);
    }
}

internal sealed class BacklogWindow : Form
{
    private readonly string root, runtime, script;
    private readonly bool demo;
    private readonly WebView2 view = new WebView2();
    private readonly Label status = new Label();
    private readonly TaskCompletionSource<Uri> ready = new TaskCompletionSource<Uri>();
    private readonly StringBuilder messages = new StringBuilder();
    private readonly object messageLock = new object();
    private Process service;
    private bool closing, closed, serviceStarted, nativeReady;
    internal int ExitCode { get; private set; }

    internal BacklogWindow(string root, string runtime, string script, bool demo)
    {
        this.root = root; this.runtime = runtime; this.script = script; this.demo = demo;
        var version = (AssemblyInformationalVersionAttribute)Attribute.GetCustomAttribute(
            Assembly.GetExecutingAssembly(), typeof(AssemblyInformationalVersionAttribute));
        Text = Program.WindowTitle(version == null ? null : version.InformationalVersion, demo);
        Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
        StartPosition = FormStartPosition.CenterScreen;
        ClientSize = new Size(1320, 860);
        MinimumSize = new Size(850, 560);
        BackColor = Color.FromArgb(20, 26, 42);
        status.Text = "Iniciando Simple Backlog…";
        status.ForeColor = Color.White;
        status.Font = new Font("Segoe UI", 12);
        status.TextAlign = ContentAlignment.MiddleCenter;
        status.Dock = DockStyle.Fill;
        view.Dock = DockStyle.Fill;
        view.Visible = false;
        Controls.Add(view);
        Controls.Add(status);
        Shown += Start;
        FormClosing += CloseGracefully;
    }

    private void Record(string message)
    {
        if (String.IsNullOrEmpty(message)) return;
        lock (messageLock)
        {
            if (messages.Length > 10000) messages.Remove(0, messages.Length - 8000);
            messages.AppendLine(message);
        }
    }

    private void ServiceOutput(object sender, DataReceivedEventArgs e)
    {
        if (e.Data == null) return;
        const string prefix = "SLB_READY ";
        if (!e.Data.StartsWith(prefix, StringComparison.Ordinal)) { Record(e.Data); return; }
        // The session credential never enters the displayed error output.
        Uri uri;
        if (Uri.TryCreate(e.Data.Substring(prefix.Length), UriKind.Absolute, out uri) &&
            uri.Scheme == "http" && uri.Host == "127.0.0.1" && uri.Port > 0 &&
            uri.AbsolutePath == "/" && String.IsNullOrEmpty(uri.Query) &&
            String.IsNullOrEmpty(uri.UserInfo) && Regex.IsMatch(uri.Fragment, "^#session=[a-f0-9]{64}$"))
            ready.TrySetResult(uri);
        else
            ready.TrySetException(new InvalidOperationException("Endereço local inválido."));
    }

    private async void Start(object sender, EventArgs e)
    {
        try
        {
            service = new Process();
            service.StartInfo = Program.CreateStartInfo(root, runtime, script, " --hosted " + (demo ? "--demo" : "--real"));
            service.EnableRaisingEvents = true;
            service.OutputDataReceived += ServiceOutput;
            service.ErrorDataReceived += delegate(object s, DataReceivedEventArgs a) { Record(a.Data); };
            service.Exited += delegate
            {
                if (!ready.Task.IsCompleted) ready.TrySetException(new InvalidOperationException("O serviço local foi encerrado."));
                else if (!IsDisposed && IsHandleCreated)
                {
                    try { BeginInvoke((Action)delegate
                    {
                        if (!closing)
                        {
                            ExitCode = 1;
                            MessageBox.Show(this, "O serviço local foi encerrado inesperadamente.\n" + Details(),
                                Text, MessageBoxButtons.OK, MessageBoxIcon.Error);
                            Close();
                        }
                    }); } catch (InvalidOperationException) { }
                }
            };
            if (!service.Start()) throw new InvalidOperationException("Não foi possível iniciar o serviço local.");
            serviceStarted = true;
            service.BeginOutputReadLine(); service.BeginErrorReadLine();

            Task winner = await Task.WhenAny(ready.Task, Task.Delay(30000));
            if (closing) return;
            if (winner != ready.Task) throw new TimeoutException("O serviço local não respondeu.");
            Uri address = await ready.Task;

            string profile = Path.Combine(Environment.GetEnvironmentVariable("LOCALAPPDATA") ?? Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "Simple Backlog", demo ? "demo" : "library", "webview2-profile");
            Directory.CreateDirectory(profile);
            var options = WebView2Dependency.CreateOptions();
            var environment = await CoreWebView2Environment.CreateAsync(null, profile, options);
            if (closing) return;
            await view.EnsureCoreWebView2Async(environment);
            if (closing) return;
            CoreWebView2 core = view.CoreWebView2;
            core.Settings.AreDevToolsEnabled = false;
            core.Settings.AreDefaultContextMenusEnabled = false;
            core.Settings.AreBrowserAcceleratorKeysEnabled = false;
            core.Settings.IsWebMessageEnabled = false;
            core.Settings.IsPasswordAutosaveEnabled = false;
            core.Settings.IsGeneralAutofillEnabled = false;
            core.PermissionRequested += delegate(object s, CoreWebView2PermissionRequestedEventArgs a)
            { a.State = CoreWebView2PermissionState.Deny; };
            core.NavigationStarting += delegate(object s, CoreWebView2NavigationStartingEventArgs a)
            {
                Uri destination;
                if (!Uri.TryCreate(a.Uri, UriKind.Absolute, out destination) ||
                    destination.Scheme != address.Scheme || destination.Host != address.Host ||
                    destination.Port != address.Port) a.Cancel = true;
            };
            core.NewWindowRequested += delegate(object s, CoreWebView2NewWindowRequestedEventArgs a)
            {
                a.Handled = true;
                Uri link;
                // Only intentional clicks on supported official websites open a browser.
                if (a.IsUserInitiated && Uri.TryCreate(a.Uri, UriKind.Absolute, out link) &&
                    link.Scheme == "https" && (link.Host == "www.igdb.com" || link.Host == "dev.twitch.tv" || ((link.Host == "www.microsoft.com" || link.Host == "microsoft.com") && (link.AbsolutePath == "/devicelogin" || link.AbsolutePath == "/link")) || (link.Host == "entra.microsoft.com" && link.AbsolutePath == "/")))
                {
                    try { Process.Start(new ProcessStartInfo(link.AbsoluteUri) { UseShellExecute = true }); }
                    catch (Exception ex) { MessageBox.Show(this, ex.Message, Text); }
                }
            };
            core.NavigationCompleted += delegate(object s, CoreWebView2NavigationCompletedEventArgs a)
            {
                nativeReady = a.IsSuccess;
                if (!a.IsSuccess && !closing)
                {
                    status.Text = "Não foi possível carregar a interface local.\n" + a.WebErrorStatus;
                    view.Visible = false; status.Visible = true; status.BringToFront();
                }
            };
            core.Navigate(address.AbsoluteUri);
            status.Visible = false; view.Visible = true; view.BringToFront();
        }
        catch (Exception ex)
        {
            if (!closing)
            {
                ExitCode = 1;
                if (ex is WebView2RuntimeNotFoundException)
                    WebView2Dependency.Ensure(() => { throw ex; }, false, WebView2Dependency.ConfirmDownload,
                        WebView2Dependency.OpenDownload, WebView2Dependency.ShowManualLink);
                else
                    MessageBox.Show(this, ex.Message + "\n\n" + Details(), Text, MessageBoxButtons.OK, MessageBoxIcon.Error);
                Close();
            }
        }
    }

    private string Details() { lock (messageLock) { return messages.ToString().Trim(); } }

    private async void CloseGracefully(object sender, FormClosingEventArgs e)
    {
        if (closed) return;
        e.Cancel = true;
        if (closing) return;
        closing = true;
        // Wait until the interface has finished queued autosaves and backup operations.
        if (nativeReady && serviceStarted && !service.HasExited)
        {
            try
            {
                bool canClose = false;
                for (int i = 0; i < 12; i++)
                {
                    string result = await view.CoreWebView2.ExecuteScriptAsync(
                        "typeof window.SimpleBacklogCanClose !== 'function' || window.SimpleBacklogCanClose()");
                    if (result == "true") { canClose = true; break; }
                    await Task.Delay(250);
                }
                if (!canClose)
                {
                    closing = false;
                    MessageBox.Show(this, "Aguarde a conclusão do salvamento ou da operação atual antes de fechar.",
                        Text, MessageBoxButtons.OK, MessageBoxIcon.Information);
                    return;
                }
            }
            catch { /* If the renderer has exited, finish the service safely. */ }
        }
        view.Visible = false;
        status.Text = "Salvando e encerrando…";
        status.Visible = true; status.BringToFront();
        // Closing the pipe asks Node to finish any ongoing backup and release SQLite.
        if (service != null && serviceStarted)
        {
            try { service.StandardInput.Close(); } catch { }
            try
            {
                await Task.Run(() => service.WaitForExit());
                if (service.ExitCode != 0) ExitCode = 1;
            }
            catch { ExitCode = 1; }
        }
        if (service != null) service.Dispose();
        view.Dispose();
        closed = true;
        Close();
    }
}
