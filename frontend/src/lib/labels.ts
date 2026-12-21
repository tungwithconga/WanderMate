import type { BookingStatus, BudgetLevel, CostBasis, FoodGroup, ItemStatus, ItemType, PlaceCategory, Slot, TravelStyle } from '@/types/api';

export const BUDGET_LABEL: Record<BudgetLevel, string> = {
  TIET_KIEM: 'Tiết kiệm',
  TRUNG_BINH: 'Trung bình',
  CAO_CAP: 'Cao cấp',
};

export const STYLE_LABEL: Record<TravelStyle, string> = {
  NGHI_DUONG: 'Nghỉ dưỡng',
  KHAM_PHA: 'Khám phá',
  AM_THUC: 'Ẩm thực',
  SAN_MAY: 'Săn mây',
};

export const FOOD_GROUP_LABEL: Record<FoodGroup, string> = {
  DAC_SAN: 'Đặc sản phải thử',
  DIA_PHUONG: 'Quán ăn địa phương',
  CAFE_VIEW: 'Quán cafe',
};

export const SLOT_LABEL: Record<Slot, string> = {
  MORNING: 'Sáng',
  NOON: 'Trưa',
  AFTERNOON: 'Chiều',
  EVENING: 'Tối',
};

export const SLOTS: Slot[] = ['MORNING', 'NOON', 'AFTERNOON', 'EVENING'];

export const ITEM_TYPE_LABEL: Record<ItemType, string> = {
  STAY: 'Chỗ ở',
  FOOD: 'Ăn uống',
  SPOT: 'Check-in',
  SERVICE: 'Dịch vụ',
  CUSTOM: 'Khác',
};

export const COST_BASIS_LABEL: Record<CostBasis, string> = {
  PER_PERSON: 'mỗi người',
  PER_GROUP: 'cả nhóm',
  PER_NIGHT: 'mỗi đêm',
};

export const ITEM_STATUS_LABEL: Record<ItemStatus, string> = {
  OPTION: 'Đang cân nhắc',
  CONFIRMED: 'Đã chốt',
  DONE: 'Đã đi',
  SKIPPED: 'Bỏ qua',
};

export const ITEM_STATUSES: ItemStatus[] = ['OPTION', 'CONFIRMED', 'DONE', 'SKIPPED'];

export const BOOKING_STATUS_LABEL: Record<BookingStatus, string> = {
  UNBOOKED: 'Chưa đặt',
  DEPOSITED: 'Đã cọc',
  BOOKED: 'Đã đặt',
};

export const BOOKING_STATUSES: BookingStatus[] = ['UNBOOKED', 'DEPOSITED', 'BOOKED'];

export const CATEGORY_TO_ITEM: Record<PlaceCategory, ItemType> = {
  STAY: 'STAY',
  FOOD: 'FOOD',
  CAFE: 'FOOD',
  SPOT: 'SPOT',
  SERVICE: 'SERVICE',
};

const SUB_LABEL: Record<string, string> = {
  'accommodation.hotel': 'Khách sạn',
  'accommodation.guest_house': 'Nhà nghỉ, homestay',
  'accommodation.hostel': 'Hostel',
  'accommodation.apartment': 'Căn hộ',
  'accommodation.motel': 'Nhà nghỉ',
  'catering.restaurant': 'Quán ăn',
  'catering.cafe': 'Cafe',
  'tourism.attraction': 'Điểm tham quan',
  'tourism.sights': 'Thắng cảnh',
};

export const subLabel = (s?: string) => {
  if (!s) return undefined;
  if (SUB_LABEL[s]) return SUB_LABEL[s];
  if (s.startsWith('rental')) return 'Cho thuê';
  if (s.startsWith('tourism.sights')) return 'Thắng cảnh';
  return undefined;
};

export const FACILITY_LABEL: Record<string, string> = {
  wifi: 'Wifi',
  wheelchair: 'Lối xe lăn',
  air_conditioning: 'Điều hòa',
  outdoor_seating: 'Chỗ ngồi ngoài trời',
  parking: 'Chỗ đậu xe',
};
