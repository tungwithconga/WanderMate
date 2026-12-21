import type {
  AddItemRequest,
  AppConfig,
  ChecklistSuggestion,
  ExpenseType,
  GroupView,
  TasteChatResponse,
  TasteTurn,
  TikTokResolveResponse,
  CreateTripRequest,
  CreateTripResponse,
  DestinationSummary,
  IndoorAlternative,
  ItineraryRequest,
  ItineraryResponse,
  SuggestRequest,
  SuggestResponse,
  TransitInfo,
  TripView,
  UpdateItemRequest,
  WeatherDay,
} from '@/types/api';
import { API_BASE, http } from './http';

export type WithCache<T> = { data: T; cache?: string };

const code = (editCode?: string) => (editCode ? { 'X-Edit-Code': editCode } : {});

export const api = {
  health: () => http.get('/api/health', { timeout: 4_000 }).then(() => true),

  config: () => http.get<AppConfig>('/api/config').then((r) => r.data),

  searchDestination: (q: string): Promise<WithCache<DestinationSummary>> =>
    http.get<DestinationSummary>('/api/destinations/search', { params: { q } })
      .then((r) => ({ data: r.data, cache: r.headers['x-cache'] as string | undefined })),

  suggest: (key: string, body: SuggestRequest): Promise<WithCache<SuggestResponse>> =>
    http.post<SuggestResponse>(`/api/destinations/${encodeURIComponent(key)}/suggest`, body)
      .then((r) => ({ data: r.data, cache: r.headers['x-cache'] as string | undefined })),

  itinerary: (key: string, body: ItineraryRequest) =>
    http.post<ItineraryResponse>(`/api/destinations/${encodeURIComponent(key)}/itinerary`, body).then((r) => r.data),

  createTrip: (body: CreateTripRequest) => http.post<CreateTripResponse>('/api/trips', body).then((r) => r.data),

  getTrip: (token: string, editCode?: string) =>
    http.get<TripView>(`/api/trips/${token}`, { headers: code(editCode) }).then((r) => r.data),

  verifyCode: (token: string, editCode: string) =>
    http.post(`/api/trips/${token}/verify`, null, { headers: code(editCode) }).then(() => true),

  renameTrip: (
    token: string,
    editCode: string,
    body: {
      name?: string;
      people?: number;
      transit?: TransitInfo;
      clearTransit?: boolean;
      albumUrl?: string;
      expectedVersion?: number;
    },
  ) =>
    http.patch<TripView>(`/api/trips/${token}`, body, { headers: code(editCode) }).then((r) => r.data),

  cloneTrip: (token: string, body?: { name?: string; startDate?: string }) =>
    http.post<CreateTripResponse>(`/api/trips/${token}/clone`, body ?? {}).then((r) => r.data),

  tripWeather: (token: string) =>
    http.get<WeatherDay[]>(`/api/trips/${token}/weather`).then((r) => r.data),

  indoorAlternatives: (token: string, lat: number, lon: number, excludePlaceId?: string) =>
    http
      .get<IndoorAlternative[]>(`/api/trips/${token}/indoor-alternatives`, {
        params: { lat, lon, ...(excludePlaceId ? { excludePlaceId } : {}) },
      })
      .then((r) => r.data),

  deleteTrip: (token: string, editCode: string) =>
    http.delete(`/api/trips/${token}`, { headers: code(editCode) }).then(() => true),

  addItem: (token: string, editCode: string, body: AddItemRequest) =>
    http.post<TripView>(`/api/trips/${token}/items`, body, { headers: code(editCode) }).then((r) => r.data),

  updateItem: (token: string, editCode: string, itemId: string, body: UpdateItemRequest) =>
    http.patch<TripView>(`/api/trips/${token}/items/${itemId}`, body, { headers: code(editCode) }).then((r) => r.data),

  deleteItem: (token: string, editCode: string, itemId: string) =>
    http.delete<TripView>(`/api/trips/${token}/items/${itemId}`, { headers: code(editCode) }).then((r) => r.data),

  applyItinerary: (token: string, editCode: string, body: { items: AddItemRequest[]; replaceScheduled: boolean; plan?: unknown; expectedVersion?: number }) =>
    http.post<TripView>(`/api/trips/${token}/apply-itinerary`, body, { headers: code(editCode) }).then((r) => r.data),

  tasteChat: (answers: TasteTurn[]) =>
    http.post<TasteChatResponse>('/api/taste/chat', { answers }).then((r) => r.data),

  tiktokResolve: (body: { url: string; destinationKey: string; names?: string[] }) =>
    http.post<TikTokResolveResponse>('/api/tiktok/resolve', body).then((r) => r.data),

  getGroup: (token: string) => http.get<GroupView>(`/api/trips/${token}/group`).then((r) => r.data),

  addMember: (token: string, editCode: string, name: string) =>
    http.post<GroupView>(`/api/trips/${token}/group/members`, { name }, { headers: code(editCode) }).then((r) => r.data),

  removeMember: (token: string, editCode: string, id: string) =>
    http.delete<GroupView>(`/api/trips/${token}/group/members/${id}`, { headers: code(editCode) }).then((r) => r.data),

  addExpense: (
    token: string,
    editCode: string,
    body: {
      title: string;
      amountVnd: number;
      paidBy: string;
      splitAmong: string[];
      expenseType?: ExpenseType;
      tripItemId?: string;
    },
  ) =>
    http.post<GroupView>(`/api/trips/${token}/group/expenses`, body, { headers: code(editCode) }).then((r) => r.data),

  removeExpense: (token: string, editCode: string, id: string) =>
    http.delete<GroupView>(`/api/trips/${token}/group/expenses/${id}`, { headers: code(editCode) }).then((r) => r.data),

  toggleVote: (token: string, editCode: string, itemId: string, voter: string) =>
    http.post<GroupView>(`/api/trips/${token}/group/votes/${itemId}`, { voter }, { headers: code(editCode) }).then((r) => r.data),

  addChecklist: (token: string, editCode: string, body: { text: string; assignee?: string }) =>
    http.post<GroupView>(`/api/trips/${token}/group/checklist`, body, { headers: code(editCode) }).then((r) => r.data),

  updateChecklist: (token: string, editCode: string, id: string, body: { done?: boolean; assignee?: string }) =>
    http.patch<GroupView>(`/api/trips/${token}/group/checklist/${id}`, body, { headers: code(editCode) }).then((r) => r.data),

  removeChecklist: (token: string, editCode: string, id: string) =>
    http.delete<GroupView>(`/api/trips/${token}/group/checklist/${id}`, { headers: code(editCode) }).then((r) => r.data),

  suggestChecklist: (token: string, editCode: string) =>
    http.post<ChecklistSuggestion>(`/api/trips/${token}/group/checklist/suggest`, null, { headers: code(editCode) }).then((r) => r.data),

  icsUrl: (token: string) => `${API_BASE}/api/trips/${token}/export.ics`,
  csvUrl: (token: string) => `${API_BASE}/api/trips/${token}/export.csv`,
  /** Link chia sẻ qua backend để có thẻ Open Graph khi gửi Zalo/Messenger. */
  shareUrl: (token: string) => (API_BASE ? `${API_BASE}/s/${token}` : `${window.location.origin}/t/${token}`),
};
