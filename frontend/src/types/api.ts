// Kiểu dữ liệu khớp với DTO của backend (com.travelplanner.*.dto)

export type PlaceCategory = 'STAY' | 'FOOD' | 'CAFE' | 'SPOT' | 'SERVICE';
export type BudgetLevel = 'TIET_KIEM' | 'TRUNG_BINH' | 'CAO_CAP';
export type TravelStyle = 'NGHI_DUONG' | 'KHAM_PHA' | 'AM_THUC' | 'SAN_MAY';
export type FoodGroup = 'DAC_SAN' | 'DIA_PHUONG' | 'CAFE_VIEW';
export type CacheStatus = 'HIT' | 'MISS' | 'STALE';
export type WeatherDataSource = 'FORECAST' | 'HISTORICAL_AVG' | 'UNAVAILABLE';
export type Slot = 'MORNING' | 'NOON' | 'AFTERNOON' | 'EVENING';
export type CostBasis = 'PER_PERSON' | 'PER_GROUP' | 'PER_NIGHT';
export type ItemType = 'STAY' | 'FOOD' | 'SPOT' | 'SERVICE' | 'CUSTOM';
export type ItemStatus = 'OPTION' | 'CONFIRMED' | 'DONE' | 'SKIPPED';
export type BookingStatus = 'UNBOOKED' | 'DEPOSITED' | 'BOOKED';

export interface PlaceDto {
  id: string;
  name: string;
  category: PlaceCategory;
  subCategory?: string;
  lat: number;
  lon: number;
  address?: string;
  distanceToCenterKm: number;
  openingHours?: string;
  website?: string;
  phone?: string;
  cuisine?: string;
  facilities: string[];
  wikidata?: string;
  source: 'geoapify' | 'demo' | string;
}

export interface PriceRange {
  min: number;
  max: number;
  unit: string;
  source: 'rule' | 'ai' | string;
}

export interface PlaceCard {
  place: PlaceDto;
  priceRange?: PriceRange;
  bookingUrl?: string;
  foodGroup?: FoodGroup;
  mustTryDish?: string;
  tip?: string;
  aiGenerated: boolean;
}

export interface CoverImage {
  url: string;
  author: string;
  authorUrl: string;
  source: string;
  version?: number;
}

export interface DestinationSummary {
  key: string;
  displayName: string;
  lat: number;
  lon: number;
  cover?: CoverImage;
  counts: Partial<Record<PlaceCategory, number>>;
  demo: boolean;
  cacheStatus: CacheStatus;
  cachedAt?: string;
  warnings: string[];
}

export interface WeatherDay {
  date: string;
  weatherCode: number;
  description: string;
  tempMin?: number;
  tempMax?: number;
  rainChance?: number;
  sunrise?: string;
  sunset?: string;
  precipitationMm?: number;
  dataSource?: WeatherDataSource;
  historicalYears?: number;
}

export interface GoldenHour {
  date: string;
  morningStart: string;
  morningEnd: string;
  eveningStart: string;
  eveningEnd: string;
  estimated: boolean;
}

export interface ServiceTip {
  kind: string;
  note: string;
  priceRange?: PriceRange;
  searchUrl: string;
}

export interface SuggestRequest {
  checkIn: string;
  checkOut: string;
  people: number;
  budgetLevel: BudgetLevel;
  styles: TravelStyle[];
}

export interface SuggestResponse {
  destination: DestinationSummary;
  request: SuggestRequest;
  weather: WeatherDay[];
  goldenHours: GoldenHour[];
  stays: PlaceCard[];
  services: PlaceCard[];
  serviceTips: ServiceTip[];
  foods: Partial<Record<FoodGroup, PlaceCard[]>>;
  spots: PlaceCard[];
  links: { booking: string; agoda: string; googleHotels: string };
  warnings: string[];
}

export interface ItineraryItem {
  placeId?: string;
  placeName?: string;
  category?: PlaceCategory;
  lat?: number;
  lon?: number;
  activity: string;
  reason?: string;
  tip?: string;
  estCostVnd?: number;
  costBasis?: CostBasis;
  source: 'ai' | 'rule' | string;
}

export interface ItineraryDay {
  dayIndex: number;
  date: string;
  title: string;
  weatherNote?: string;
  goldenHour?: GoldenHour;
  slots: { slot: Slot; items: ItineraryItem[] }[];
}

export interface Itinerary {
  summary: string;
  days: ItineraryDay[];
  tips: string[];
  aiGenerated: boolean;
}

export interface FoodNote {
  placeId: string;
  mustTryDish?: string;
  pricePerPersonMin?: number;
  pricePerPersonMax?: number;
  group?: FoodGroup;
}

export interface CostSummary {
  lines: { key: string; label: string; amount: number; note: string }[];
  total: number;
  perPerson: number;
  people: number;
  nights: number;
  source: string;
}

export interface ItineraryResponse {
  itinerary: Itinerary;
  costSummary: CostSummary;
  foodNotes: FoodNote[];
  aiGenerated: boolean;
  cached: boolean;
  warnings: string[];
}

export interface ItineraryRequest extends SuggestRequest {
  regenerate: boolean;
  /** Tóm tắt gu du lịch người dùng đã trả lời (tùy chọn). */
  taste?: string;
}

// ---------- Gu du lịch ----------

export interface TasteTurn {
  question: string;
  answer: string;
}

export interface TasteQuestion {
  text: string;
  options: string[];
  multi: boolean;
}

export interface TasteProfile {
  summary: string;
  styles: TravelStyle[];
  budgetHint?: BudgetLevel | null;
  pace?: string | null;
  likes: string[];
  avoid: string[];
}

export interface TasteChatResponse {
  done: boolean;
  next?: TasteQuestion | null;
  profile?: TasteProfile | null;
  aiUsed: boolean;
  warning?: string | null;
}

// ---------- Tính năng nhóm ----------

export type ExpenseType = 'EXPENSE' | 'FUND_CONTRIBUTION' | 'FUND_EXPENSE';

export interface GroupMember {
  id: string;
  name: string;
}

export interface GroupExpense {
  id: string;
  title: string;
  amountVnd: number;
  paidBy: string;
  splitAmong: string[];
  expenseType?: ExpenseType;
  tripItemId?: string | null;
  createdAt: string;
}

export interface FundSummary {
  collected: number;
  spent: number;
  balance: number;
}

export interface GroupBalance {
  name: string;
  paid: number;
  owed: number;
  net: number;
}

export interface GroupTransfer {
  from: string;
  to: string;
  amount: number;
}

export interface ChecklistEntry {
  id: string;
  text: string;
  assignee?: string | null;
  done: boolean;
}

export interface GroupView {
  members: GroupMember[];
  expenses: GroupExpense[];
  totalSpent: number;
  fund?: FundSummary;
  balances: GroupBalance[];
  transfers: GroupTransfer[];
  /** itemId -> tên người đã thích */
  votes: Record<string, string[]>;
  checklist: ChecklistEntry[];
}

export interface ChecklistSuggestion {
  items: string[];
  aiUsed: boolean;
  warning?: string | null;
}

// ---------- TikTok ----------

export interface TikTokCandidate {
  name: string;
  match?: PlaceDto | null;
  mapsUrl: string;
}

export interface TikTokResolveResponse {
  caption: string;
  author?: string | null;
  thumbnailUrl?: string | null;
  candidates: TikTokCandidate[];
  aiUsed: boolean;
  warning?: string | null;
}

// ---------- Chuyến đi nhóm ----------

export interface TripItemView {
  id: string;
  itemType: ItemType;
  placeId?: string;
  name: string;
  lat?: number;
  lon?: number;
  dayIndex?: number;
  slot?: Slot;
  estCostVnd?: number;
  costBasis: CostBasis;
  quantity: number;
  lineTotal?: number;
  note?: string;
  snapshot?: unknown;
  addedBy?: string;
  status?: ItemStatus;
  phone?: string;
  bookingStatus?: BookingStatus;
  bookingCode?: string;
  ticketUrl?: string;
  participantNames?: string[];
  createdAt: string;
}

export interface CostBreakdown {
  lines: { key: string; label: string; amount: number; itemCount: number }[];
  total: number;
  perPerson: number;
  remainder: number;
  people: number;
  missingPrice: number;
  optionCount?: number;
  skippedCount?: number;
}

export interface TransitInfo {
  mode?: string;
  carrierOrCode?: string;
  meetTime?: string;
  pickupPoint?: string;
  note?: string;
}

export interface TripPlanMeta {
  transit?: TransitInfo;
  albumUrl?: string;
  [key: string]: unknown;
}

export interface IndoorAlternative {
  place: PlaceDto;
  distanceKm: number;
}

export interface TripView {
  shareToken: string;
  name: string;
  destinationKey: string;
  destinationName: string;
  startDate: string;
  nights: number;
  people: number;
  budgetLevel: BudgetLevel;
  styles: TravelStyle[];
  version: number;
  canEdit: boolean;
  items: TripItemView[];
  cost: CostBreakdown;
  plan?: unknown;
  updatedAt: string;
}

export interface CreateTripRequest {
  name?: string;
  destinationKey: string;
  destinationName: string;
  startDate: string;
  nights: number;
  people: number;
  budgetLevel: BudgetLevel;
  styles: TravelStyle[];
}

export interface CreateTripResponse {
  shareToken: string;
  editCode: string;
  trip: TripView;
}

export interface AddItemRequest {
  itemType: ItemType;
  placeId?: string;
  name: string;
  lat?: number;
  lon?: number;
  dayIndex?: number;
  slot?: Slot;
  estCostVnd?: number;
  costBasis?: CostBasis;
  quantity?: number;
  note?: string;
  snapshot?: unknown;
  addedBy?: string;
  status?: ItemStatus;
  phone?: string;
  bookingStatus?: BookingStatus;
  bookingCode?: string;
  ticketUrl?: string;
  participantNames?: string[];
}

export interface UpdateItemRequest {
  dayIndex?: number;
  slot?: Slot;
  unschedule?: boolean;
  estCostVnd?: number;
  clearCost?: boolean;
  costBasis?: CostBasis;
  quantity?: number;
  note?: string;
  status?: ItemStatus;
  phone?: string;
  bookingStatus?: BookingStatus;
  clearBookingStatus?: boolean;
  bookingCode?: string;
  ticketUrl?: string;
  participantNames?: string[];
  expectedVersion?: number;
}

export interface AppConfig {
  demo: boolean;
  ai: boolean;
  coverImages: boolean;
  geoapifyCreditsUsedToday: number;
}
