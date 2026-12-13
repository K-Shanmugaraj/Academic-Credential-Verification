param(
    [string]$BackupDir = ".\backups",
    [string]$DbHost = "localhost",
    [int]$DbPort = 3306,
    [string]$DbName = "acvs_db",
    [string]$DbUser = "acvs_user"
)

New-Item -ItemType Directory -Force -Path $BackupDir | Out-Null
$timestamp = Get-Date -Format "yyyyMMdd_HHmmss"
$outputFile = Join-Path $BackupDir "${DbName}_${timestamp}.sql"

Write-Host "Creating MySQL backup at $outputFile ..."
mysqldump -h $DbHost -P $DbPort -u $DbUser -p --single-transaction --routines --triggers $DbName > $outputFile

if ($LASTEXITCODE -eq 0) {
    Write-Host "Backup completed successfully: $outputFile"
} else {
    Write-Error "Backup failed with exit code $LASTEXITCODE"
}
