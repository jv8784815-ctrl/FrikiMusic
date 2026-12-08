using System.IO;
using System.Windows;
using Microsoft.Win32;

namespace FrikiMusic;

public partial class PublishUpdateWindow : Window
{
    public string? ResultMessage { get; private set; }
    public string? ResultInstallerPath { get; private set; }

    public PublishUpdateWindow()
    {
        InitializeComponent();
        MessageTextBox.Text = "¡Salió una actualización de FrikiMusic!";
        Loaded += (_, _) =>
        {
            MessageTextBox.Focus();
            MessageTextBox.SelectAll();
        };
    }

    private void DropZone_DragEnter(object sender, DragEventArgs e)
    {
        e.Effects = IsSingleExeDrag(e) ? DragDropEffects.Copy : DragDropEffects.None;
        e.Handled = true;
    }

    private void DropZone_Drop(object sender, DragEventArgs e)
    {
        if (!IsSingleExeDrag(e))
            return;

        var files = (string[])e.Data.GetData(DataFormats.FileDrop)!;
        SetInstallerPath(files[0]);
    }

    private static bool IsSingleExeDrag(DragEventArgs e)
    {
        if (!e.Data.GetDataPresent(DataFormats.FileDrop))
            return false;

        var files = (string[])e.Data.GetData(DataFormats.FileDrop)!;
        return files.Length == 1 && Path.GetExtension(files[0]).Equals(".exe", StringComparison.OrdinalIgnoreCase);
    }

    private void BrowseButton_Click(object sender, RoutedEventArgs e)
    {
        var dialog = new OpenFileDialog { Filter = "Instalador (*.exe)|*.exe", Title = "Elegí el instalador a publicar" };
        if (dialog.ShowDialog(this) == true)
            SetInstallerPath(dialog.FileName);
    }

    private void SetInstallerPath(string path)
    {
        ResultInstallerPath = path;

        var info = new FileInfo(path);
        InstallerNameText.Text = info.Name;
        InstallerSizeText.Text = FormatSize(info.Length);

        DropPlaceholder.Visibility = Visibility.Collapsed;
        InstallerSelectedPanel.Visibility = Visibility.Visible;
    }

    private void RemoveInstaller_Click(object sender, RoutedEventArgs e)
    {
        ResultInstallerPath = null;
        DropPlaceholder.Visibility = Visibility.Visible;
        InstallerSelectedPanel.Visibility = Visibility.Collapsed;
    }

    private static string FormatSize(long bytes)
    {
        var mb = bytes / 1024.0 / 1024.0;
        return mb >= 1024 ? $"{mb / 1024.0:0.0} GB" : $"{mb:0.0} MB";
    }

    private void Ok_Click(object sender, RoutedEventArgs e)
    {
        ResultMessage = MessageTextBox.Text?.Trim();
        DialogResult = true;
    }

    private void Cancel_Click(object sender, RoutedEventArgs e)
    {
        DialogResult = false;
    }

     
     
     
     
    public static (string Message, string? InstallerPath)? Ask(Window owner)
    {
        var window = new PublishUpdateWindow { Owner = owner };
        if (window.ShowDialog() != true || string.IsNullOrWhiteSpace(window.ResultMessage))
            return null;

        return (window.ResultMessage!, window.ResultInstallerPath);
    }
}
