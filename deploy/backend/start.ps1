# Run from this folder: it reads ./config and keeps the H2 database in ./data.
Set-Location $PSScriptRoot
java -Xms256m -Xmx512m -jar otp-account-service.jar @args
