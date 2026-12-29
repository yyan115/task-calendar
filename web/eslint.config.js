// The rules that the project's standards ask of TypeScript and React, each of them an error.
import js from '@eslint/js'
import reactHooks from 'eslint-plugin-react-hooks'
import { defineConfig, globalIgnores } from 'eslint/config'
import tseslint from 'typescript-eslint'

const MAX_FILE_LINES = 300
const MAX_FUNCTION_LINES = 60
const MAX_COMPLEXITY = 10
const MAX_DEPTH = 4
const MAX_PARAMETERS = 5

export default defineConfig(
  globalIgnores(['dist', 'node_modules', 'coverage', 'screens', 'test-results', 'playwright-report']),
  js.configs.recommended,
  tseslint.configs.strictTypeChecked,
  tseslint.configs.stylisticTypeChecked,
  reactHooks.configs.flat['recommended-latest'],
  {
    files: ['**/*.{ts,tsx}'],
    languageOptions: {
      parserOptions: { projectService: true, tsconfigRootDir: import.meta.dirname },
    },
    rules: {
      // NASA Power of Ten: bounded loops and short functions. Recursion: lint/check-recursion.js.
      'no-restricted-syntax': [
        'error',
        { selector: 'WhileStatement', message: 'Use a loop with a fixed upper bound.' },
        { selector: 'DoWhileStatement', message: 'Use a loop with a fixed upper bound.' },
      ],
      'max-lines': ['error', { max: MAX_FILE_LINES }],
      'max-lines-per-function': ['error', { max: MAX_FUNCTION_LINES }],
      complexity: ['error', MAX_COMPLEXITY],
      'max-depth': ['error', MAX_DEPTH],
      'max-params': ['error', MAX_PARAMETERS],
      '@typescript-eslint/restrict-template-expressions': ['error', { allowNumber: true }],
      '@typescript-eslint/no-confusing-void-expression': ['error', { ignoreArrowShorthand: true }],
      // Every return value is used or visibly discarded.
      '@typescript-eslint/no-floating-promises': ['error', { ignoreVoid: true }],
      // A missing case of a closed set fails.
      '@typescript-eslint/switch-exhaustiveness-check': 'error',
      // Named constants instead of unexplained values.
      '@typescript-eslint/no-magic-numbers': [
        'error',
        {
          ignore: [-1, 0, 1, 2],
          ignoreArrayIndexes: true,
          ignoreEnums: true,
          ignoreReadonlyClassProperties: true,
          ignoreTypeIndexes: true,
        },
      ],
    },
  },
  {
    files: ['**/*.js'],
    extends: [tseslint.configs.disableTypeChecked],
  },
  {
    // Served as it is, and run by the browser.
    files: ['public/**/*.js'],
    languageOptions: { globals: { window: 'readonly', document: 'readonly' } },
  },
)
