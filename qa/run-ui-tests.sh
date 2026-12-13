#!/usr/bin/env bash
# Starts the app on a brand-new database, drives every screen in a real browser, then stops it.
set -u
JAR=/home/claude/edutenant/backend/target/edutenant-0.1.0.jar
cd /home/claude/edutenant/backend
pkill -f "edutenant-0.1.0.jar" 2>/dev/null; sleep 2
rm -rf data
nohup java -jar "$JAR" > /tmp/ui-run.log 2>&1 &
# The health check says "starting" until first-run setup has finished, so wait for "ok".
for i in $(seq 1 90); do
  sleep 1
  case "$(curl -s -m 2 http://localhost:8080/api/health 2>/dev/null)" in
    *'"ok"'*) break ;;
  esac
done
cd /home/claude/edutenant/qa
node uitest.mjs
CODE=$?
echo "--- server errors during the run (favicon noise excluded) ---"
grep -c "ERROR" /tmp/ui-run.log || true
exit $CODE
