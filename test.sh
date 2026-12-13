#!/usr/bin/env bash
# Runs every automated test, including the ones that prove one school
# can never see another school's data.
set -e
cd "$(dirname "$0")/backend"
./mvnw -B test || mvn -B test
