using System.Windows;
using System.Windows.Input;

namespace FrikiMusic;

public partial class PromptWindow : Window
{
    public string? ResultText { get; private set; }

    public PromptWindow(string title, string placeholder = "")
    {
        InitializeComponent();
        PromptTitleText.Text = title;
        InputBox.Text = placeholder;
        Loaded += (_, _) =>
        {
            InputBox.Focus();
            InputBox.SelectAll();
        };
    }

    private void InputBox_KeyDown(object sender, KeyEventArgs e)
    {
        if (e.Key == Key.Enter)
            Ok_Click(sender, new RoutedEventArgs());
        else if (e.Key == Key.Escape)
            Cancel_Click(sender, new RoutedEventArgs());
    }

    private void Ok_Click(object sender, RoutedEventArgs e)
    {
        ResultText = InputBox.Text?.Trim();
        DialogResult = true;
    }

    private void Cancel_Click(object sender, RoutedEventArgs e)
    {
        DialogResult = false;
    }

     
    public static string? Ask(Window owner, string title, string placeholder = "")
    {
        var window = new PromptWindow(title, placeholder) { Owner = owner };
        return window.ShowDialog() == true ? window.ResultText : null;
    }
}
