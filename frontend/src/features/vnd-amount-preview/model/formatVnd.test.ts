import { describe, expect, it, vi } from "vitest";
import { classifyAmountInput, formatVnd } from "./formatVnd";

describe("formatVnd", () => {
  it("test_formatsExampleAndGroupBoundaries", () => {
    const intlSpy = vi.spyOn(Intl, "NumberFormat");

    expect(formatVnd("1234567")).toBe("1.234.567\u0020\u20ab");
    expect(formatVnd("0")).toBe("0 \u20ab");
    expect(formatVnd("999")).toBe("999 \u20ab");
    expect(formatVnd("1000")).toBe("1.000 \u20ab");
    expect(formatVnd("123456")).toBe("123.456 \u20ab");
    expect(formatVnd("12345678")).toBe("12.345.678 \u20ab");

    expect(intlSpy).not.toHaveBeenCalled();
    intlSpy.mockRestore();
  });

  it("test_normalizesLeadingZeros", () => {
    expect(formatVnd("000123")).toBe("123 \u20ab");
    expect(formatVnd("000")).toBe("0 \u20ab");
    expect(formatVnd("0001000")).toBe("1.000 \u20ab");
  });

  it("test_keepsPrecisionForVeryLongDigits", () => {
    expect(formatVnd("123456789012345678901234567890")).toBe(
      "123.456.789.012.345.678.901.234.567.890 \u20ab",
    );
    expect(formatVnd("9007199254740993")).toBe("9.007.199.254.740.993 \u20ab");
  });
});

describe("classifyAmountInput", () => {
  it("test_classifiesEmptyAndValid", () => {
    expect(classifyAmountInput("")).toBe("empty");
    expect(classifyAmountInput("0")).toBe("valid");
    expect(classifyAmountInput("000123")).toBe("valid");
    expect(classifyAmountInput("123456789012345678901234567890")).toBe("valid");
  });

  it("test_classifiesNegativeInputs", () => {
    expect(classifyAmountInput("-123")).toBe("negative");
    expect(classifyAmountInput("-0")).toBe("negative");
    expect(classifyAmountInput("\u2212100")).toBe("negative");
  });

  it("test_classifiesDecimalAndSeparatorInputs", () => {
    for (const value of ["12,5", "0,5", "1.234", "12."]) {
      expect(classifyAmountInput(value)).toBe("decimal");
    }
  });

  it("test_classifiesIllegalCharacters", () => {
    for (const value of ["12a", "1 000", "100\u20ab", "\uff11\uff12\uff13", "+100", " 123"]) {
      expect(classifyAmountInput(value)).toBe("illegal");
    }
  });

  it("test_appliesPriorityToMixedInputs", () => {
    expect(classifyAmountInput("-12,5")).toBe("negative");
    expect(classifyAmountInput("--1")).toBe("negative");
    expect(classifyAmountInput("1.2a")).toBe("illegal");
  });
});
