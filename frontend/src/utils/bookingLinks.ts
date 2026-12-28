export interface BookingLinkParams {
  placeName?: string;
  destinationName?: string;
  checkIn?: string;
  checkOut?: string;
  guests?: number;
}

export interface StayBookingLinks {
  booking: string;
  agoda: string;
  googleHotels: string;
  rooms: number;
  nights: number | null;
}

const YMD_RE = /^(\d{4})-(\d{2})-(\d{2})$/;

function parseValidYmd(value?: string): Date | null {
  if (!value) return null;
  const trimmed = value.trim();
  const match = YMD_RE.exec(trimmed);
  if (!match) return null;
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const date = new Date(Date.UTC(year, month - 1, day));
  if (
    date.getUTCFullYear() !== year ||
    date.getUTCMonth() !== month - 1 ||
    date.getUTCDate() !== day
  ) {
    return null;
  }
  return date;
}

function normalizeGuests(guests?: number): number {
  if (typeof guests !== 'number' || !Number.isFinite(guests) || guests < 1) return 2;
  return Math.max(1, Math.floor(guests));
}

export function calcRooms(guests?: number): number {
  return Math.max(1, Math.ceil(normalizeGuests(guests) / 2));
}

export function calcNights(checkIn?: string, checkOut?: string): number | null {
  const start = parseValidYmd(checkIn);
  const end = parseValidYmd(checkOut);
  if (!start || !end) return null;
  const diff = Math.round((end.getTime() - start.getTime()) / 86_400_000);
  return diff >= 1 ? diff : null;
}

function buildSearchKeyword(placeName?: string, destinationName?: string): string {
  const place = placeName?.trim() ?? '';
  const dest = destinationName?.trim() ?? '';
  if (place && dest) {
    if (place.toLowerCase().includes(dest.toLowerCase())) return place;
    return `${place} ${dest}`;
  }
  return place || dest || 'Việt Nam';
}

export function buildBookingUrl(params: BookingLinkParams): string {
  const keyword = buildSearchKeyword(params.placeName, params.destinationName);
  const guests = normalizeGuests(params.guests);
  const rooms = calcRooms(guests);
  const nights = calcNights(params.checkIn, params.checkOut);

  const query = [`ss=${encodeURIComponent(keyword)}`];
  if (nights !== null && params.checkIn && params.checkOut) {
    query.push(`checkin=${encodeURIComponent(params.checkIn.trim())}`);
    query.push(`checkout=${encodeURIComponent(params.checkOut.trim())}`);
  }
  query.push(`group_adults=${encodeURIComponent(String(guests))}`);
  query.push(`no_rooms=${encodeURIComponent(String(rooms))}`);
  return `https://www.booking.com/searchresults.vi.html?${query.join('&')}`;
}

export function buildAgodaUrl(params: BookingLinkParams): string {
  const keyword = buildSearchKeyword(params.placeName, params.destinationName);
  const guests = normalizeGuests(params.guests);
  const rooms = calcRooms(guests);
  const nights = calcNights(params.checkIn, params.checkOut);

  const query = [`textToSearch=${encodeURIComponent(keyword)}`];
  if (nights !== null && params.checkIn) {
    query.push(`checkIn=${encodeURIComponent(params.checkIn.trim())}`);
    query.push(`los=${encodeURIComponent(String(nights))}`);
  }
  query.push(`adults=${encodeURIComponent(String(guests))}`);
  query.push(`rooms=${encodeURIComponent(String(rooms))}`);
  return `https://www.agoda.com/vi-vn/search?${query.join('&')}`;
}

export function buildGoogleHotelsUrl(params: BookingLinkParams): string {
  const keyword = buildSearchKeyword(params.placeName, params.destinationName);
  const nights = calcNights(params.checkIn, params.checkOut);

  const query = [`q=${encodeURIComponent(keyword)}`];
  if (nights !== null && params.checkIn && params.checkOut) {
    query.push(`checkin=${encodeURIComponent(params.checkIn.trim())}`);
    query.push(`checkout=${encodeURIComponent(params.checkOut.trim())}`);
  }
  return `https://www.google.com/travel/hotels?${query.join('&')}`;
}

export function buildStayBookingLinks(params: BookingLinkParams): StayBookingLinks {
  const guests = normalizeGuests(params.guests);
  return {
    booking: buildBookingUrl(params),
    agoda: buildAgodaUrl(params),
    googleHotels: buildGoogleHotelsUrl(params),
    rooms: calcRooms(guests),
    nights: calcNights(params.checkIn, params.checkOut),
  };
}
