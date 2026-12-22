import tseslint from 'typescript-eslint';

/** Everything on `Math` that IEEE 754 does not define to the last bit. */
const INEXACT_MATH = [
  'sin', 'cos', 'tan', 'asin', 'acos', 'atan', 'atan2', 'sinh', 'cosh', 'tanh', 'asinh', 'acosh', 'atanh',
  'exp', 'expm1', 'log', 'log1p', 'log2', 'log10', 'pow', 'cbrt', 'hypot',
];

export default tseslint.config(
  { ignores: ['dist/**', 'node_modules/**', 'coverage/**'] },
  ...tseslint.configs.recommended,
  {
    files: ['src/**/*.ts'],
    rules: {
      'no-restricted-properties': ['error', ...INEXACT_MATH.map((property) => ({
        object: 'Math',
        property,
        message: 'Engines and languages round this differently. Use src/utils/math.ts.',
      }))],
      'no-restricted-syntax': ['error', {
        selector: ":matches(BinaryExpression[operator='**'], AssignmentExpression[operator='**='])",
        message: 'Engines and languages round ** differently. Write the product out.',
      }],
    },
  },
);
