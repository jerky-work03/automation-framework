#!/usr/bin/env sh
# Test Runner UI (macOS / Linux): ./start-ui.sh   then open http://localhost:8080   (Ctrl+C to stop)
# Other port: ./start-ui.sh --port=8081
set -e
cd "$(dirname "$0")"
command -v java >/dev/null 2>&1 || { echo "Java 17+ not found"; exit 1; }
command -v mvn  >/dev/null 2>&1 || { echo "Maven not found"; exit 1; }
echo "Building Test Runner UI..."
mvn -q -B -f runner-ui/pom.xml package -DskipTests
exec java -jar runner-ui/target/runner-ui.jar --open "$@"
