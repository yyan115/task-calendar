#!/usr/bin/env bash
end=$((SECONDS + 3000))
i=0
while [ "$SECONDS" -lt "$end" ]; do
  i=$((i + 1))
  if ./gradlew :android:testStandaloneDebugUnitTest --rerun :android:testSyncDebugUnitTest --rerun > run.log 2>&1; then
    echo "$i passed"
  else
    echo "$i failed: $(grep -E 'FAILED|Test.java|Test.kt' run.log | head -4)"
    mkdir -p "out/failure-$i"
    cp android/build/test-results/*/*.xml "out/failure-$i/"
    break
  fi
done
