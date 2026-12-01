Option Explicit

Dim shell, files, folder, java, jar, result
Set shell = CreateObject("WScript.Shell")
Set files = CreateObject("Scripting.FileSystemObject")
folder = files.GetParentFolderName(WScript.ScriptFullName)
shell.CurrentDirectory = folder
java = files.BuildPath(folder, "runtime\bin\javaw.exe")
jar = files.BuildPath(folder, "mariana.jar")

If Not files.FileExists(java) Or Not files.FileExists(jar) Then
    MsgBox "Extract the full Mariana ZIP before opening the game.", vbExclamation, "Mariana"
    WScript.Quit 1
End If

On Error Resume Next
result = shell.Run(Chr(34) & java & Chr(34) & " -Xmx3G -jar " & Chr(34) & jar & Chr(34), 1, True)
If Err.Number <> 0 Or result <> 0 Then
    MsgBox "Mariana stopped with an error. Open play.bat to see the diagnostic output.", vbExclamation, "Mariana"
    WScript.Quit 1
End If
