using System.Windows;
using System.Windows.Controls;

namespace FrikiMusic.Services;

 
 
 
 
 
 
 
 
 
public class ScrollViewerOffsetMediator : FrameworkElement
{
    public ScrollViewer? ScrollViewer { get; set; }

    public static readonly DependencyProperty VerticalOffsetProperty =
        DependencyProperty.Register(
            nameof(VerticalOffset),
            typeof(double),
            typeof(ScrollViewerOffsetMediator),
            new FrameworkPropertyMetadata(0.0, OnVerticalOffsetChanged));

    public double VerticalOffset
    {
        get => (double)GetValue(VerticalOffsetProperty);
        set => SetValue(VerticalOffsetProperty, value);
    }

    private static void OnVerticalOffsetChanged(DependencyObject d, DependencyPropertyChangedEventArgs e)
    {
        if (d is ScrollViewerOffsetMediator mediator && mediator.ScrollViewer is not null)
            mediator.ScrollViewer.ScrollToVerticalOffset((double)e.NewValue);
    }
}
