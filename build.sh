#!/bin/sh
cd "$(dirname "$0")"
if [ ! -x gradle-8.8/bin/gradle ]; then
  curl -L -o g.zip https://services.gradle.org/distributions/gradle-8.8-bin.zip && unzip -q g.zip && rm g.zip
fi
gradle-8.8/bin/gradle "${1:-build}"
