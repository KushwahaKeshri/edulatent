#!/usr/bin/env bash
# ---------------------------------------------------------------
# Builds EduTenant: the screens first, then the application that
# serves them. The result is one file: backend/target/edutenant-0.1.0.jar
# ---------------------------------------------------------------
set -e
cd "$(dirname "$0")"

echo "1/2  Building the screens…"
cd frontend
npm install
npm run build
cd ..

echo
echo "2/2  Building the application…"
cd backend
./mvnw -B -DskipTests package || mvn -B -DskipTests package
cd ..

echo
echo "Done. Start it with ./start.command"
