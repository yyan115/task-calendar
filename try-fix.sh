#!/usr/bin/env bash
set -euxo pipefail
git config user.name check
git config user.email check@example.invalid
test=core/src/test/kotlin/app/taskcalendar/core/TieTest.kt
header='package app.taskcalendar.core

import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
'
if [[ $1 == proven ]]; then
  sed -i 's/incomingUpdatedAt > storedUpdatedAt/incomingUpdatedAt >= storedUpdatedAt/' core/src/main/kotlin/app/taskcalendar/core/Sync.kt
  git commit -qam bug
  base=$(git rev-parse HEAD)
  git revert --no-edit HEAD >/dev/null
  printf '%s\nclass TieTest {\n    @Test\n    fun aTieKeepsTheStoredVersion() = assertFalse(incomingWins(5, 5))\n}\n' "$header" > $test
else
  base=$(git rev-parse HEAD)
  printf '%s\nclass TieTest {\n    @Test\n    fun aLaterChangeWins() = assertTrue(incomingWins(6, 5))\n}\n' "$header" > $test
fi
git add -A core
git commit -qm change
BASE_SHA=$base python3 scripts/check-fix.py
