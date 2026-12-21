$ErrorActionPreference = 'Stop'
function Resolve-PlayLinkDirectory([string]$value) {
    $path = $value.Trim().Trim([char]34)
    if ($path -and [IO.Directory]::Exists($path)) {
        return [IO.Path]::GetFullPath($path)
    }
}

Add-Type -AssemblyName System.Windows.Forms
[Console]::OutputEncoding = New-Object Text.UTF8Encoding($false)
[Windows.Forms.Application]::EnableVisualStyles()
$form = New-Object Windows.Forms.Form
$form.Text = 'PlayLink Patcher'
$form.TopMost = $true
$form.Add_Shown({
    $form.Activate()
    [void]$box.Focus()
    if ($form.Visible) {
        [Console]::WriteLine('READY')
        [Console]::Out.Flush()
    }
})
$form.StartPosition = 'CenterScreen'
$form.FormBorderStyle = 'FixedDialog'
$form.MaximizeBox = $false
$form.MinimizeBox = $false
$form.ClientSize = New-Object Drawing.Size(610, 148)
$form.Font = New-Object Drawing.Font('Segoe UI', 10)
$label = New-Object Windows.Forms.Label
$label.SetBounds(16, 12, 578, 24)
$label.Text = 'Paste your APK folder path (Ctrl+V) or click Browse.'
$box = New-Object Windows.Forms.TextBox
$box.SetBounds(16, 41, 454, 28)
$box.TabIndex = 0
$browse = New-Object Windows.Forms.Button
$browse.SetBounds(478, 39, 116, 31)
$browse.Text = 'Browse...'
$browse.Add_Click({
    $picker = New-Object Windows.Forms.FolderBrowserDialog
    $picker.Description = 'Select the folder containing your PlayLink APK files'
    $picker.ShowNewFolderButton = $false
    try {
        $current = Resolve-PlayLinkDirectory $box.Text
        if ($current) { $picker.SelectedPath = $current }
        if ($picker.ShowDialog($form) -eq 'OK') { $box.Text = $picker.SelectedPath }
    } finally { $picker.Dispose() }
    $form.ActiveControl = $box
})
$ok = New-Object Windows.Forms.Button
$ok.SetBounds(352, 100, 116, 32)
$ok.Text = 'Select'
$ok.Add_Click({
    $path = Resolve-PlayLinkDirectory $box.Text
    if (!$path) {
        $warning.Text = 'Folder not found. Check the path and folder permissions.'
        $form.ActiveControl = $box
        $box.SelectAll()
        return
    }
    $form.Tag = $path
    $form.DialogResult = 'OK'
})
$warning = New-Object Windows.Forms.Label
$warning.SetBounds(16, 72, 578, 24)
$warning.ForeColor = [Drawing.Color]::Firebrick
$box.Add_TextChanged({ $warning.Text = '' })
$cancel = New-Object Windows.Forms.Button
$cancel.SetBounds(478, 100, 116, 32)
$cancel.Text = 'Cancel'
$cancel.DialogResult = 'Cancel'
$form.Controls.AddRange(@($label, $box, $browse, $warning, $ok, $cancel))
$form.AcceptButton = $ok
$form.CancelButton = $cancel
$form.ActiveControl = $box
try {
    if ($form.ShowDialog() -eq 'OK') { [Console]::WriteLine($form.Tag) }
} finally { $form.Dispose() }
