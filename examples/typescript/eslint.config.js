// Type-aware lint: what the compiler does not check, the build still does.
import js from '@eslint/js';
import prettier from 'eslint-config-prettier';
import tseslint from 'typescript-eslint';

const clockOnly = 'Time comes from the injected Clock (PRAC-003).';

export default tseslint.config(
  { ignores: ['node_modules/', 'coverage/'] },
  js.configs.recommended,
  ...tseslint.configs.strictTypeChecked,
  {
    languageOptions: { parserOptions: { projectService: true, tsconfigRootDir: import.meta.dirname } },
    rules: {
      '@typescript-eslint/switch-exhaustiveness-check': [
        'error',
        { allowDefaultCaseForExhaustiveSwitch: false, requireDefaultForNonUnion: true },
      ],
      '@typescript-eslint/consistent-type-imports': 'error',
      'no-restricted-properties': [
        'error',
        { object: 'Temporal', property: 'Now', message: clockOnly },
        { object: 'Date', property: 'now', message: clockOnly },
      ],
      'no-restricted-syntax': ['error', { selector: "NewExpression[callee.name='Date']", message: clockOnly }],
    },
  },
  { files: ['src/domain/clock.ts'], rules: { 'no-restricted-properties': 'off' } },
  { files: ['*.js'], ...tseslint.configs.disableTypeChecked },
  prettier,
);
