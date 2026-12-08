param(
    [string]$JavaHome=$env:JAVA_HOME,
    [string]$AndroidJar,
    [string]$JsonJar
)
$ErrorActionPreference='Stop'
if(-not $AndroidJar -and $env:ANDROID_HOME){$AndroidJar=Join-Path $env:ANDROID_HOME 'platforms/android-35/android.jar'}
if(-not $JavaHome -or -not (Test-Path -LiteralPath $AndroidJar) -or -not (Test-Path -LiteralPath $JsonJar)){throw 'Provide -JavaHome, -AndroidJar and -JsonJar (org.json:json:20240303).'}
$taskRoot=Split-Path -Parent $PSScriptRoot
$taskClasses=Join-Path $PSScriptRoot 'build/classes'
New-Item -ItemType Directory -Force -Path $taskClasses | Out-Null
$taskCp=$JsonJar+[IO.Path]::PathSeparator+$AndroidJar
$taskSourceNames=@('Quote','QuoteSelector','ImageOrientation','EnglishSelection','EnglishCorpus','QuoteText','LibraryStore','ReviewSchedule','ReviewStore','BackupCodec')
$taskSources=@($taskSourceNames | ForEach-Object {Join-Path $taskRoot ('app/src/main/java/cn/dayline/app/'+$_+'.java')})
$taskSources+=@(Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*Test.java' | Select-Object -ExpandProperty FullName)
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -source 8 -target 8 -cp $taskCp -d $taskClasses @taskSources
if($LASTEXITCODE -ne 0){throw 'Test compilation failed.'}
foreach($taskTest in @('QuoteSelectorTest','JpegExifOrientationTest','EnglishSelectionTest','LibraryBackupTest')){
    & (Join-Path $JavaHome 'bin/java.exe') -cp ($taskClasses+[IO.Path]::PathSeparator+$taskCp) ('cn.dayline.app.'+$taskTest)
    if($LASTEXITCODE -ne 0){throw ($taskTest+' failed.')}
}
