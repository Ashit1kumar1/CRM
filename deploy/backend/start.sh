#!/bin/sh
# Run from this folder: it reads ./config and keeps the H2 database in ./data.
cd "$(dirname "$0")"
exec java -Xms256m -Xmx512m -jar otp-account-service.jar "$@"