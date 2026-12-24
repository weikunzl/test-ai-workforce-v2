import type { AmountInputKind } from "./formatVnd";

export const EMPTY_PREVIEW_TEXT = "Nhập số tiền để xem trước định dạng.";
export const NEUTRAL_PREVIEW_TEXT = "—";
export const COPY_SUCCESS_MESSAGE = "Đã sao chép";
export const COPY_FAILURE_MESSAGE =
  "Không thể sao chép. Vui lòng chọn và sao chép thủ công.";

const ERROR_MESSAGES: Partial<Record<AmountInputKind, string>> = {
  negative: "Số tiền không được là số âm. Vui lòng nhập số nguyên không âm.",
  decimal:
    "Chỉ hỗ trợ số nguyên VND. Vui lòng không nhập dấu thập phân hoặc dấu phân cách.",
  illegal: "Chỉ được nhập chữ số 0-9. Vui lòng xóa các ký tự không hợp lệ.",
};

export function errorMessageFor(kind: AmountInputKind): string | null {
  return ERROR_MESSAGES[kind] ?? null;
}
