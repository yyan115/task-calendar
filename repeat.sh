#!/usr/bin/env bash
for i in $(seq 40); do
  if ./gradlew :android:testStandaloneDebugUnitTest --tests 'app.taskcalendar.DialogCasesTest' --rerun -q > run.log 2>&1; then
    echo "$i passed"
  else
    echo "$i failed"
    cp android/build/test-results/testStandaloneDebugUnitTest/*DialogCasesTest.xml "out/failure-$i.xml"
  fi
done
