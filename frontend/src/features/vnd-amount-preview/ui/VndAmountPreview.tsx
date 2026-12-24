import { useEffect, useRef, useState, type ChangeEvent } from "react";
import {
  COPY_FAILURE_MESSAGE,
  COPY_SUCCESS_MESSAGE,
  EMPTY_PREVIEW_TEXT,
  NEUTRAL_PREVIEW_TEXT,
  errorMessageFor,
} from "../model/amountMessages";
import { classifyAmountInput, formatVnd } from "../model/formatVnd";

const COPY_FEEDBACK_DURATION_MS = 2000;

type CopyFeedback = "idle" | "success" | "error";

export function VndAmountPreview() {
  const [rawInput, setRawInput] = useState("");
  const [copyFeedback, setCopyFeedback] = useState<CopyFeedback>("idle");
  const inputRef = useRef<HTMLInputElement>(null);
  const feedbackTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const kind = classifyAmountInput(rawInput);
  const errorMessage = errorMessageFor(kind);
  const hasError = errorMessage !== null;
  const hasInput = rawInput.length > 0;
  const previewText = kind === "valid" ? formatVnd(rawInput) : null;
  const canCopy = previewText !== null;

  useEffect(
    () => () => {
      if (feedbackTimerRef.current !== null) {
        clearTimeout(feedbackTimerRef.current);
        feedbackTimerRef.current = null;
      }
    },
    [],
  );

  function clearFeedbackTimer() {
    if (feedbackTimerRef.current !== null) {
      clearTimeout(feedbackTimerRef.current);
      feedbackTimerRef.current = null;
    }
  }

  function resetCopyFeedback() {
    clearFeedbackTimer();
    setCopyFeedback("idle");
  }

  function handleInputChange(event: ChangeEvent<HTMLInputElement>) {
    resetCopyFeedback();
    setRawInput(event.target.value);
  }

  function handleClear() {
    resetCopyFeedback();
    setRawInput("");
    inputRef.current?.focus();
  }

  async function handleCopy() {
    if (previewText === null) return;

    try {
      const clipboard = navigator.clipboard;
      if (!clipboard || typeof clipboard.writeText !== "function") {
        throw new Error("clipboard unavailable");
      }
      await clipboard.writeText(previewText);
      clearFeedbackTimer();
      setCopyFeedback("success");
      feedbackTimerRef.current = setTimeout(() => {
        feedbackTimerRef.current = null;
        setCopyFeedback("idle");
      }, COPY_FEEDBACK_DURATION_MS);
    } catch {
      clearFeedbackTimer();
      setCopyFeedback("error");
    }
  }

  const feedbackText =
    copyFeedback === "success"
      ? COPY_SUCCESS_MESSAGE
      : copyFeedback === "error"
        ? COPY_FAILURE_MESSAGE
        : "";
  const previewDisplay =
    kind === "empty"
      ? EMPTY_PREVIEW_TEXT
      : previewText !== null
        ? previewText
        : NEUTRAL_PREVIEW_TEXT;

  return (
    <section
      aria-labelledby="vnd-amount-preview-title"
      className="rounded-lg border border-slate-200 bg-white p-6 text-slate-600"
    >
      <h2
        id="vnd-amount-preview-title"
        className="text-base font-semibold text-slate-900"
      >
        Xem trước định dạng số tiền VND
      </h2>
      <div className="mt-4 flex flex-col gap-4">
        <div className="flex flex-col gap-2">
          <label
            htmlFor="vnd-amount-input"
            className="text-sm font-medium text-slate-700"
          >
            Số tiền (VND)
          </label>
          <input
            ref={inputRef}
            id="vnd-amount-input"
            type="text"
            value={rawInput}
            onChange={handleInputChange}
            inputMode="numeric"
            autoComplete="off"
            spellCheck={false}
            aria-invalid={hasError}
            aria-describedby={
              hasError ? "vnd-amount-error vnd-amount-help" : "vnd-amount-help"
            }
            className="min-h-11 w-full rounded-md border border-slate-300 bg-white px-3 text-base text-slate-900 outline-none focus-visible:border-[var(--accent)] focus-visible:ring-2 focus-visible:ring-[var(--accent)] focus-visible:ring-offset-2"
          />
          <p id="vnd-amount-help" className="text-sm text-slate-500">
            Chỉ nhập chữ số 0-9, không nhập dấu phân cách.
          </p>
          {errorMessage !== null && (
            <p
              id="vnd-amount-error"
              role="alert"
              className="text-sm font-medium text-red-600"
            >
              {errorMessage}
            </p>
          )}
        </div>
        <div className="flex flex-wrap gap-3">
          <button
            type="button"
            onClick={handleClear}
            disabled={!hasInput}
            className="min-h-11 min-w-11 rounded-md border border-slate-300 bg-white px-4 text-sm font-medium text-slate-700 hover:bg-slate-50 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--accent)] focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            Xóa
          </button>
          <button
            type="button"
            onClick={handleCopy}
            disabled={!canCopy}
            className="min-h-11 min-w-11 rounded-md bg-[var(--accent)] px-4 text-sm font-medium text-white hover:bg-blue-700 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--accent)] focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50"
          >
            Sao chép
          </button>
        </div>
        <div className="flex flex-col gap-2">
          <p className="text-sm font-medium text-slate-700">Kết quả hiển thị</p>
          <div className="rounded-md border border-slate-200 bg-slate-50 px-3 py-3">
            <p
              id="vnd-amount-preview"
              data-testid="vnd-amount-preview"
              className="min-h-7 break-all text-lg font-semibold text-slate-900 tabular-nums select-all"
            >
              {previewDisplay}
            </p>
          </div>
        </div>
        <p
          role="status"
          aria-live="polite"
          data-testid="vnd-amount-copy-feedback"
          className="min-h-5 text-sm text-slate-600"
        >
          {feedbackText}
        </p>
      </div>
    </section>
  );
}
