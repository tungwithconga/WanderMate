// localStorage có thể không dùng được (chế độ riêng tư, iframe): mọi thao tác đều bọc try/catch.
import type { GroupView, TasteProfile, TripView } from '@/types/api';

export interface SavedTripRef {
  token: string;
  name: string;
  destinationName: string;
  startDate: string;
  editCode?: string;
  savedAt: number;
}

export interface TripSnapshot {
  trip?: TripView;
  group?: GroupView;
  lastSyncedAt: number;
}

export interface LocalBankAccount {
  bankCode: string;
  accountNumber: string;
}

const TRIPS = 'wandermate.trips.v1';
const NAME = 'wandermate.displayName.v1';
const ACTIVE = 'wandermate.activeTrip.v1';
const TASTE = 'wandermate.taste.v1';
const BANKS = 'wandermate.bankAccounts.v1';
const SNAP_INDEX = 'wandermate.snapshots.index.v1';
const SNAP_PREFIX = 'wandermate.snapshot.v1.';
const MAX_SNAPSHOTS = 10;

function read<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

function write(key: string, value: unknown) {
  try {
    if (value === undefined) localStorage.removeItem(key);
    else localStorage.setItem(key, JSON.stringify(value));
  } catch {
    /* bỏ qua */
  }
}

export const storage = {
  trips: (): SavedTripRef[] => read<SavedTripRef[]>(TRIPS, []),
  upsertTrip(ref: Omit<SavedTripRef, 'savedAt'> & { savedAt?: number }) {
    const list = storage.trips().filter((t) => t.token !== ref.token);
    const prev = storage.trips().find((t) => t.token === ref.token);
    list.unshift({ ...prev, ...ref, editCode: ref.editCode ?? prev?.editCode, savedAt: ref.savedAt ?? Date.now() });
    write(TRIPS, list.slice(0, 30));
  },
  removeTrip(token: string) {
    write(TRIPS, storage.trips().filter((t) => t.token !== token));
    if (storage.activeTrip() === token) write(ACTIVE, undefined);
    storage.removeSnapshot(token);
  },
  getSnapshot(token: string): TripSnapshot | null {
    return read<TripSnapshot | null>(SNAP_PREFIX + token, null);
  },
  hasTripSnapshot(token: string): boolean {
    return !!storage.getSnapshot(token)?.trip;
  },
  saveTripSnapshot(token: string, trip: TripView) {
    const prev = storage.getSnapshot(token);
    write(SNAP_PREFIX + token, { ...prev, trip, lastSyncedAt: Date.now() } satisfies TripSnapshot);
    const idx = read<string[]>(SNAP_INDEX, []).filter((t) => t !== token);
    idx.unshift(token);
    for (const old of idx.slice(MAX_SNAPSHOTS)) write(SNAP_PREFIX + old, undefined);
    write(SNAP_INDEX, idx.slice(0, MAX_SNAPSHOTS));
  },
  saveGroupSnapshot(token: string, group: GroupView) {
    const prev = storage.getSnapshot(token);
    write(SNAP_PREFIX + token, { ...prev, group, lastSyncedAt: prev?.lastSyncedAt ?? Date.now() } satisfies TripSnapshot);
  },
  removeSnapshot(token: string) {
    write(SNAP_PREFIX + token, undefined);
    write(SNAP_INDEX, read<string[]>(SNAP_INDEX, []).filter((t) => t !== token));
  },
  editCode: (token: string) => storage.trips().find((t) => t.token === token)?.editCode,
  setEditCode(token: string, code: string | undefined) {
    write(TRIPS, storage.trips().map((t) => (t.token === token ? { ...t, editCode: code } : t)));
  },
  displayName: () => read<string>(NAME, ''),
  setDisplayName: (n: string) => write(NAME, n),
  /** Hồ sơ gu du lịch đã trả lời (chỉ lưu trên trình duyệt này). */
  taste: () => read<TasteProfile | null>(TASTE, null),
  setTaste: (p: TasteProfile | null) => write(TASTE, p ?? undefined),
  activeTrip: () => read<string | null>(ACTIVE, null),
  setActiveTrip: (token: string | null) => write(ACTIVE, token ?? undefined),
  /** Thông tin ngân hàng + STK chỉ lưu cục bộ trong localStorage của máy đang thao tác. */
  bankAccount(recipientName: string): LocalBankAccount | undefined {
    const map = read<Record<string, LocalBankAccount>>(BANKS, {});
    return map[recipientName.trim().toLowerCase()];
  },
  saveBankAccount(recipientName: string, account: LocalBankAccount) {
    const key = recipientName.trim().toLowerCase();
    if (!key) return;
    const map = read<Record<string, LocalBankAccount>>(BANKS, {});
    map[key] = account;
    write(BANKS, map);
  },
  removeBankAccount(recipientName: string) {
    const key = recipientName.trim().toLowerCase();
    const map = read<Record<string, LocalBankAccount>>(BANKS, {});
    delete map[key];
    write(BANKS, map);
  },
};
