#!/usr/bin/env bash
cd web && npx playwright test security.spec.ts --project=tablet --grep 'text is escaped' --repeat-each=700 --max-failures=2 --trace=retain-on-failure
