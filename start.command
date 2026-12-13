#!/usr/bin/env bash
# ---------------------------------------------------------------
# Starts EduTenant on this Mac. Double-click this file to run it.
# Stop it by closing the window, or pressing Control-C.
# ---------------------------------------------------------------
cd "$(dirname "$0")" || exit 1

# The built application. Normally it sits in backend/target after ./build.sh,
# but it also works if the jar is simply dropped next to this file.
if [ -f "backend/target/edutenant-0.1.0.jar" ]; then
  JAR="backend/target/edutenant-0.1.0.jar"
elif [ -f "edutenant-0.1.0.jar" ]; then
  JAR="edutenant-0.1.0.jar"
else
  JAR="backend/target/edutenant-0.1.0.jar"
fi

echo "EduTenant"
echo "---------"

if ! command -v java >/dev/null 2>&1; then
  echo
  echo "Java is not installed on this Mac, and EduTenant needs it to run."
  echo "Install it with:   brew install openjdk@21"
  echo "Then run this file again."
  echo
  read -r -p "Press return to close. " _
  exit 1
fi

if [ ! -f "$JAR" ]; then
  echo
  echo "The built application is missing: $JAR"
  echo "Run ./build.sh first to build it."
  echo
  read -r -p "Press return to close. " _
  exit 1
fi

# The address other devices on the same wifi can use.
IP=$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null || echo "")

echo
echo "Starting. This takes about ten seconds."
echo
echo "  On this Mac:            http://localhost:8080"
[ -n "$IP" ] && echo "  On a phone, same wifi:  http://$IP:8080"
echo
echo "Sign in with:"
echo "  School office   admin@sunrise.test        Test@12345"
echo "  Teacher         teacher@sunrise.test      Test@12345"
echo "  Parent          parent.aarav@sunrise.test Test@12345"
echo "  You (owner)     owner@edutenant.in        Owner@12345"
echo
echo "Press Control-C to stop."
echo

exec java -jar "$JAR"
