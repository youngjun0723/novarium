import js from '@eslint/js';
import prettier from 'eslint-config-prettier';
import globals from 'globals';
import tseslint from 'typescript-eslint';

export default tseslint.config(
  { ignores: ['dist/', 'node_modules/'] },
  js.configs.recommended,
  ...tseslint.configs.strict,
  {
    languageOptions: { globals: globals.browser },
    rules: {
      // pixelfx는 src/fx/ 에서만 쓴다 (CLAUDE.md 클라이언트 규칙)
      'no-restricted-imports': [
        'error',
        {
          patterns: [
            { group: ['pixelfx', 'pixelfx/*'], message: 'pixelfx는 src/fx/ 안에서만 import한다.' },
          ],
        },
      ],
    },
  },
  {
    files: ['src/fx/**/*.ts'],
    rules: { 'no-restricted-imports': 'off' },
  },
  prettier,
);
