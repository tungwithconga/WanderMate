import axios, { AxiosError } from 'axios';

/** Backend ở VITE_API_URL khi deploy; dev để trống, Vite proxy /api sang localhost:8080. */
export const API_BASE = (import.meta.env.VITE_API_URL ?? '').replace(/\/+$/, '');

export const http = axios.create({
  baseURL: API_BASE,
  timeout: 90_000,
  headers: { 'Content-Type': 'application/json' },
});

interface Problem {
  detail?: string;
  errors?: Record<string, string>;
}

export class ApiError extends Error {
  constructor(
    message: string,
    public status?: number,
  ) {
    super(message);
  }
}

/** Đổi lỗi axios thành thông báo tiếng Việt đọc được. */
export function toApiError(e: unknown): ApiError {
  if (e instanceof ApiError) return e;
  if (axios.isAxiosError(e)) {
    const err = e as AxiosError<Problem>;
    const p = err.response?.data;
    const fields = p?.errors ? Object.values(p.errors).join('. ') : '';
    if (err.code === 'ECONNABORTED') return new ApiError('Máy chủ phản hồi quá lâu, thử lại sau ít phút.');
    if (!err.response) return new ApiError('Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.');
    return new ApiError(fields || p?.detail || `Lỗi máy chủ (${err.response.status})`, err.response.status);
  }
  return new ApiError(e instanceof Error ? e.message : 'Đã có lỗi xảy ra');
}

http.interceptors.response.use(
  (r) => r,
  (e) => Promise.reject(toApiError(e)),
);
