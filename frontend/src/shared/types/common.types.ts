export interface ApiError {
  code: string;
  details: Record<string, unknown>;
}

export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
  error: ApiError | null;
}

export interface WebSocketEvent<T = unknown> {
  eventId: string;
  roomId: string;
  eventType: string;
  sequenceNumber: number;
  serverTimestamp: number;
  payload: T;
}

export interface SessionIdentity {
  token: string;
  userId: string;
  displayName: string;
  globalRole: 'USER' | 'ADMIN';
}

export type ToastVariant = 'success' | 'error' | 'info' | 'warning';

export interface ToastMessage {
  id: string;
  title: string;
  description?: string;
  variant: ToastVariant;
}
