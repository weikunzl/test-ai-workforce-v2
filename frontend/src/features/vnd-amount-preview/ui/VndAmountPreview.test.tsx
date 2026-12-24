import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { VndAmountPreview } from "./VndAmountPreview";

const TITLE = "Xem trước định dạng số tiền VND";
const INPUT_LABEL = "Số tiền (VND)";
const EMPTY_PREVIEW = "Nhập số tiền để xem trước định dạng.";
const NEUTRAL_PREVIEW = "—";
const NEGATIVE_MESSAGE = "Số tiền không được là số âm. Vui lòng nhập số nguyên không âm.";
const DECIMAL_MESSAGE =
  "Chỉ hỗ trợ số nguyên VND. Vui lòng không nhập dấu thập phân hoặc dấu phân cách.";
const ILLEGAL_MESSAGE = "Chỉ được nhập chữ số 0-9. Vui lòng xóa các ký tự không hợp lệ.";
const COPY_SUCCESS = "Đã sao chép";
const COPY_FAILURE = "Không thể sao chép. Vui lòng chọn và sao chép thủ công.";

const input = () => screen.getByLabelText(INPUT_LABEL) as HTMLInputElement;
const preview = () => screen.getByTestId("vnd-amount-preview");
const clearButton = () => screen.getByRole("button", { name: "Xóa" });
const copyButton = () => screen.getByRole("button", { name: "Sao chép" });
const feedback = () => screen.getByTestId("vnd-amount-copy-feedback");

function typeAmount(value: string) {
  fireEvent.change(input(), { target: { value } });
}

function installClipboard(writeText: (text: string) => Promise<void>) {
  Object.defineProperty(navigator, "clipboard", {
    configurable: true,
    value: { writeText },
  });
}

function removeClipboard() {
  Object.defineProperty(navigator, "clipboard", {
    configurable: true,
    value: undefined,
  });
}

afterEach(() => {
  vi.useRealTimers();
  removeClipboard();
  vi.restoreAllMocks();
});

describe("VndAmountPreview", () => {
  it("test_rendersTitleLabelPreviewAndActions_whenEmpty", () => {
    render(<VndAmountPreview />);

    expect(screen.getByRole("heading", { name: TITLE, level: 2 })).toBeInTheDocument();
    expect(input()).toHaveValue("");
    expect(input()).toHaveAccessibleName(INPUT_LABEL);
    expect(input()).toHaveAttribute("inputmode", "numeric");
    expect(input()).toHaveAttribute("autocomplete", "off");
    expect(input()).toHaveAttribute("spellcheck", "false");
    expect(preview()).toHaveTextContent(EMPTY_PREVIEW);
    expect(preview().textContent).not.toContain("₫");
    expect(clearButton()).toBeDisabled();
    expect(copyButton()).toBeDisabled();
  });

  it("test_updatesPreviewImmediately_whenInputChanges", () => {
    render(<VndAmountPreview />);

    typeAmount("1234567");
    expect(preview()).toHaveTextContent("1.234.567 ₫");
    expect(clearButton()).toBeEnabled();
    expect(copyButton()).toBeEnabled();

    typeAmount("12345678");
    expect(preview()).toHaveTextContent("12.345.678 ₫");

    typeAmount("123456");
    expect(preview()).toHaveTextContent("123.456 ₫");
  });

  it("test_normalizesLeadingZerosInPreview", () => {
    render(<VndAmountPreview />);

    for (const [raw, formatted] of [
      ["000123", "123 ₫"],
      ["000", "0 ₫"],
      ["0001000", "1.000 ₫"],
    ] as const) {
      typeAmount(raw);
      expect(input()).toHaveValue(raw);
      expect(preview()).toHaveTextContent(formatted);
    }
  });

  it("test_keepsVeryLongAmountFullyVisibleInPreview", () => {
    render(<VndAmountPreview />);

    const longDigits = "123456789012345678901234567890";
    typeAmount(longDigits);

    expect(input()).toHaveValue(longDigits);
    expect(preview().textContent).toBe("123.456.789.012.345.678.901.234.567.890 ₫");
    expect(preview().className).toContain("break-all");
    expect(preview().className).toContain("tabular-nums");
  });

  it("test_restoresEmptyState_whenInputDeletedToEmpty", () => {
    render(<VndAmountPreview />);

    typeAmount("123");
    expect(preview()).toHaveTextContent("123 ₫");
    typeAmount("12");
    expect(preview()).toHaveTextContent("12 ₫");
    typeAmount("");
    expect(preview()).toHaveTextContent(EMPTY_PREVIEW);
    expect(preview().textContent).not.toContain("₫");
    expect(copyButton()).toBeDisabled();
  });

  it("test_clearsInputPreviewAndFeedback_andFocusesInput_whenClearClicked", async () => {
    installClipboard(vi.fn().mockResolvedValue(undefined));
    render(<VndAmountPreview />);

    typeAmount("1234567");
    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });
    await waitFor(() => expect(feedback()).toHaveTextContent(COPY_SUCCESS));

    fireEvent.click(clearButton());

    expect(input()).toHaveValue("");
    expect(preview()).toHaveTextContent(EMPTY_PREVIEW);
    expect(feedback()).toHaveTextContent("");
    expect(clearButton()).toBeDisabled();
    expect(copyButton()).toBeDisabled();
    expect(input()).toHaveFocus();
  });

  it("test_clearsErrorStateAndFocusesInput_whenClearClickedInErrorState", () => {
    render(<VndAmountPreview />);

    typeAmount("-12");
    expect(screen.getByRole("alert")).toHaveTextContent(NEGATIVE_MESSAGE);
    expect(clearButton()).toBeEnabled();

    fireEvent.click(clearButton());

    expect(input()).toHaveValue("");
    expect(preview()).toHaveTextContent(EMPTY_PREVIEW);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(feedback()).toHaveTextContent("");
    expect(clearButton()).toBeDisabled();
    expect(copyButton()).toBeDisabled();
    expect(input()).toHaveFocus();
  });

  it("test_disablesClearAndCopy_whenEmpty", () => {
    render(<VndAmountPreview />);
    expect(clearButton()).toBeDisabled();
    expect(copyButton()).toBeDisabled();

    typeAmount("1000");
    expect(clearButton()).toBeEnabled();
    expect(copyButton()).toBeEnabled();

    typeAmount("");
    expect(clearButton()).toBeDisabled();
    expect(copyButton()).toBeDisabled();
  });

  it("test_writesExactPreviewTextAndShowsTemporarySuccessFeedback", async () => {
    vi.useFakeTimers();
    const writeText = vi.fn().mockResolvedValue(undefined);
    installClipboard(writeText);
    render(<VndAmountPreview />);

    typeAmount("1234567");
    const previewText = preview().textContent;
    expect(previewText).toBe("1.234.567\u0020\u20ab");

    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });

    expect(writeText).toHaveBeenCalledTimes(1);
    expect(writeText).toHaveBeenCalledWith(previewText);
    expect(feedback()).toHaveTextContent(COPY_SUCCESS);
    expect(input()).toHaveValue("1234567");
    expect(preview()).toHaveTextContent("1.234.567 ₫");

    act(() => {
      vi.advanceTimersByTime(1999);
    });
    expect(feedback()).toHaveTextContent(COPY_SUCCESS);

    act(() => {
      vi.advanceTimersByTime(1);
    });
    expect(feedback()).toHaveTextContent("");
  });

  it("test_clearsCopyFeedbackEarly_whenInputChangesOrCleared", async () => {
    vi.useFakeTimers();
    installClipboard(vi.fn().mockResolvedValue(undefined));
    render(<VndAmountPreview />);

    typeAmount("1234567");
    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });
    expect(feedback()).toHaveTextContent(COPY_SUCCESS);

    typeAmount("12345678");
    expect(feedback()).toHaveTextContent("");
    act(() => {
      vi.advanceTimersByTime(2000);
    });
    expect(feedback()).toHaveTextContent("");

    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });
    expect(feedback()).toHaveTextContent(COPY_SUCCESS);

    fireEvent.click(clearButton());
    expect(feedback()).toHaveTextContent("");
    act(() => {
      vi.advanceTimersByTime(2000);
    });
    expect(feedback()).toHaveTextContent("");
  });

  it("test_disablesCopyAndSkipsClipboard_whenErrorState", () => {
    const writeText = vi.fn().mockResolvedValue(undefined);
    installClipboard(writeText);
    render(<VndAmountPreview />);

    expect(copyButton()).toBeDisabled();

    for (const [value, message] of [
      ["-1", NEGATIVE_MESSAGE],
      ["1,5", DECIMAL_MESSAGE],
      ["12a", ILLEGAL_MESSAGE],
    ] as const) {
      typeAmount(value);
      expect(copyButton()).toBeDisabled();
      expect(screen.getByRole("alert")).toHaveTextContent(message);
      fireEvent.click(copyButton());
    }

    expect(writeText).not.toHaveBeenCalled();
  });

  it("test_showsFriendlyFailure_whenClipboardWriteRejects", async () => {
    const writeText = vi.fn().mockRejectedValue(new Error("denied"));
    installClipboard(writeText);
    render(<VndAmountPreview />);

    typeAmount("1234567");
    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });

    expect(feedback()).toHaveTextContent(COPY_FAILURE);
    expect(feedback()).toHaveAttribute("aria-live", "polite");
    expect(preview()).toHaveTextContent("1.234.567 ₫");
    expect(input()).toHaveValue("1234567");
    expect(copyButton()).toBeEnabled();
    expect(preview().className).toContain("select-all");
  });

  it("test_showsFriendlyFailure_whenClipboardUnavailable", async () => {
    removeClipboard();
    render(<VndAmountPreview />);

    typeAmount("1234567");
    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });

    expect(feedback()).toHaveTextContent(COPY_FAILURE);
    expect(preview()).toHaveTextContent("1.234.567 ₫");
    expect(input()).toHaveValue("1234567");
  });

  it("test_showsNegativeMessage_whenInputIsNegative", () => {
    render(<VndAmountPreview />);

    for (const value of ["-123", "-0", "\u2212100"]) {
      typeAmount(value);
      expect(screen.getByRole("alert")).toHaveTextContent(NEGATIVE_MESSAGE);
      expect(preview()).toHaveTextContent(NEUTRAL_PREVIEW);
      expect(preview().textContent).not.toContain("₫");
      expect(copyButton()).toBeDisabled();
      expect(input()).toHaveValue(value);
    }
  });

  it("test_showsDecimalMessage_whenInputHasDecimalOrSeparator", () => {
    render(<VndAmountPreview />);

    for (const value of ["12,5", "0,5", "1.234", "12."]) {
      typeAmount(value);
      expect(screen.getByRole("alert")).toHaveTextContent(DECIMAL_MESSAGE);
      expect(preview()).toHaveTextContent(NEUTRAL_PREVIEW);
      expect(preview().textContent).not.toContain("₫");
      expect(copyButton()).toBeDisabled();
      expect(input()).toHaveValue(value);
    }
  });

  it("test_showsIllegalMessage_whenInputHasIllegalCharacters", () => {
    render(<VndAmountPreview />);

    for (const value of ["12a", "1 000", "100₫", "１２３", "+100", " 123"]) {
      typeAmount(value);
      expect(screen.getByRole("alert")).toHaveTextContent(ILLEGAL_MESSAGE);
      expect(preview()).toHaveTextContent(NEUTRAL_PREVIEW);
      expect(preview().textContent).not.toContain("₫");
      expect(copyButton()).toBeDisabled();
      expect(input()).toHaveValue(value);
    }
  });

  it("test_showsOnlyHighestPriorityMessage_whenInputIsMixed", () => {
    render(<VndAmountPreview />);

    typeAmount("-12,5");
    expect(screen.getAllByRole("alert")).toHaveLength(1);
    expect(screen.getByRole("alert")).toHaveTextContent(NEGATIVE_MESSAGE);

    typeAmount("1.2a");
    expect(screen.getAllByRole("alert")).toHaveLength(1);
    expect(screen.getByRole("alert")).toHaveTextContent(ILLEGAL_MESSAGE);

    typeAmount("--1");
    expect(screen.getAllByRole("alert")).toHaveLength(1);
    expect(screen.getByRole("alert")).toHaveTextContent(NEGATIVE_MESSAGE);
  });

  it("test_hidesPreviousResultAndRecoversImmediately_whenInputFixed", () => {
    render(<VndAmountPreview />);

    typeAmount("123");
    expect(preview()).toHaveTextContent("123 ₫");
    expect(copyButton()).toBeEnabled();

    typeAmount("123a");
    expect(preview().textContent).not.toContain("123 ₫");
    expect(preview()).toHaveTextContent(NEUTRAL_PREVIEW);
    expect(screen.getByRole("alert")).toHaveTextContent(ILLEGAL_MESSAGE);
    expect(copyButton()).toBeDisabled();

    typeAmount("1234");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(preview()).toHaveTextContent("1.234 ₫");
    expect(copyButton()).toBeEnabled();
  });

  it("test_associatesErrorWithInputForScreenReaders", () => {
    render(<VndAmountPreview />);

    expect(input()).toHaveAttribute("aria-invalid", "false");
    expect(input()).toHaveAttribute("aria-describedby", "vnd-amount-help");
    expect(document.getElementById("vnd-amount-help")).toBeInTheDocument();
    expect(feedback()).toHaveAttribute("aria-live", "polite");

    typeAmount("12a");
    expect(input()).toHaveAttribute("aria-invalid", "true");
    expect(input()).toHaveAttribute(
      "aria-describedby",
      "vnd-amount-error vnd-amount-help",
    );
    expect(screen.getByRole("alert")).toHaveAttribute("id", "vnd-amount-error");

    typeAmount("123");
    expect(input()).toHaveAttribute("aria-invalid", "false");
    expect(input()).toHaveAttribute("aria-describedby", "vnd-amount-help");
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("test_keepsKeyboardOrderAndLiveFeedbackSemantics", async () => {
    installClipboard(vi.fn().mockResolvedValue(undefined));
    render(<VndAmountPreview />);

    const inputElement = input();
    const clearElement = clearButton();
    const copyElement = copyButton();
    expect(
      inputElement.compareDocumentPosition(clearElement) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
    expect(
      clearElement.compareDocumentPosition(copyElement) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
    expect(inputElement.labels).toHaveLength(1);
    expect(inputElement.className).toContain("focus-visible:ring");
    expect(clearElement.className).toContain("focus-visible:ring");
    expect(copyElement.className).toContain("focus-visible:ring");
    expect(clearElement).toHaveAttribute("disabled");
    expect(copyElement).toHaveAttribute("disabled");

    typeAmount("1234567");
    await act(async () => {
      fireEvent.click(copyElement);
      await Promise.resolve();
    });
    expect(feedback()).toHaveAttribute("aria-live", "polite");
    expect(feedback()).toHaveTextContent(COPY_SUCCESS);

    fireEvent.click(clearElement);
    expect(inputElement).toHaveFocus();
  });

  it("test_appliesResponsiveTouchAndWrapClasses_whenRendered", () => {
    render(<VndAmountPreview />);

    const section = screen.getByRole("region", { name: TITLE });
    expect(section.className).toContain("rounded-lg");
    expect(section.className).toContain("border-slate-200");
    expect(section.className).toContain("bg-white");
    expect(input().className).toContain("min-h-11");
    expect(clearButton().className).toContain("min-h-11");
    expect(clearButton().className).toContain("min-w-11");
    expect(copyButton().className).toContain("min-h-11");
    expect(copyButton().className).toContain("min-w-11");
    expect(preview().className).toContain("break-all");
    expect(preview().className).toContain("tabular-nums");
  });

  it("test_doesNotTouchNetworkOrStorage_duringInteractions", async () => {
    installClipboard(vi.fn().mockResolvedValue(undefined));
    const fetchSpy = vi.spyOn(globalThis, "fetch");
    const xhrOpenSpy = vi.spyOn(XMLHttpRequest.prototype, "open");
    const websocketSpy =
      typeof globalThis.WebSocket === "function" ? vi.spyOn(globalThis, "WebSocket") : null;
    const setItemSpy = vi.spyOn(Storage.prototype, "setItem");
    const getItemSpy = vi.spyOn(Storage.prototype, "getItem");
    const removeItemSpy = vi.spyOn(Storage.prototype, "removeItem");
    const clearStorageSpy = vi.spyOn(Storage.prototype, "clear");
    const cookieSetSpy = vi.spyOn(Document.prototype, "cookie", "set");
    const indexedDbOpenSpy =
      typeof globalThis.indexedDB === "object" && globalThis.indexedDB
        ? vi.spyOn(globalThis.indexedDB, "open")
        : null;

    const initialCookie = document.cookie;
    render(<VndAmountPreview />);

    typeAmount("1234567");
    await act(async () => {
      fireEvent.click(copyButton());
      await Promise.resolve();
    });
    typeAmount("123a");
    typeAmount("1234");
    fireEvent.click(clearButton());
    typeAmount("999");

    expect(fetchSpy).not.toHaveBeenCalled();
    expect(xhrOpenSpy).not.toHaveBeenCalled();
    if (websocketSpy) expect(websocketSpy).not.toHaveBeenCalled();
    expect(setItemSpy).not.toHaveBeenCalled();
    expect(getItemSpy).not.toHaveBeenCalled();
    expect(removeItemSpy).not.toHaveBeenCalled();
    expect(clearStorageSpy).not.toHaveBeenCalled();
    expect(cookieSetSpy).not.toHaveBeenCalled();
    if (indexedDbOpenSpy) expect(indexedDbOpenSpy).not.toHaveBeenCalled();
    expect(document.cookie).toBe(initialCookie);
    expect(window.localStorage.length).toBe(0);
    expect(window.sessionStorage.length).toBe(0);
  });

  it("test_resetsToEmpty_whenRemounted", () => {
    const first = render(<VndAmountPreview />);
    typeAmount("1234567");
    expect(preview()).toHaveTextContent("1.234.567 ₫");

    first.unmount();
    render(<VndAmountPreview />);

    expect(input()).toHaveValue("");
    expect(preview()).toHaveTextContent(EMPTY_PREVIEW);
    expect(copyButton()).toBeDisabled();
  });
});
