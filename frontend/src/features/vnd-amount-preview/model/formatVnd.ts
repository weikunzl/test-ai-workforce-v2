export type AmountInputKind = "empty" | "negative" | "decimal" | "illegal" | "valid";

const DIGITS_AND_SEPARATORS = /^[0-9.,]+$/;
const HAS_SEPARATOR = /[.,]/;
const HAS_NON_DIGIT = /[^0-9]/;
const LEADING_ZEROS = /^0+(?=\d)/;
const GROUP_BOUNDARY = /\B(?=(\d{3})+(?!\d))/g;

export function classifyAmountInput(raw: string): AmountInputKind {
  if (raw.length === 0) return "empty";

  const firstCharacter = raw.charAt(0);
  if (firstCharacter === "-" || firstCharacter === "\u2212") return "negative";

  if (DIGITS_AND_SEPARATORS.test(raw) && HAS_SEPARATOR.test(raw)) return "decimal";

  if (HAS_NON_DIGIT.test(raw)) return "illegal";

  return "valid";
}

export function formatVnd(rawDigits: string): string {
  const normalized = rawDigits.replace(LEADING_ZEROS, "");
  const grouped = normalized.replace(GROUP_BOUNDARY, ".");
  return `${grouped}\u0020\u20ab`;
}
