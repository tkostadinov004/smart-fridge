const moneyFormat = new Intl.NumberFormat("en-GB", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const numberFormat = new Intl.NumberFormat("en-GB", { maximumFractionDigits: 3 });
const dayFormat = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "long" });
const dateTimeFormat = new Intl.DateTimeFormat("en-GB", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });
const monthFormat = new Intl.DateTimeFormat("en-GB", { month: "long" });

export const money = (value: number) => `${moneyFormat.format(value)}\u00a0€`;
export const amount = (value: number, unit: string) => `${numberFormat.format(value)}\u00a0${unit}`;
export const dateTime = (iso: string) => dateTimeFormat.format(new Date(iso));
export const monthName = (yearMonth: string) => monthFormat.format(new Date(`${yearMonth}-15T12:00:00`));

const localDay = (isoDate: string) => new Date(`${isoDate}T00:00:00`);

export const day = (isoDate: string) => dayFormat.format(localDay(isoDate));

export function daysUntil(isoDate: string): number {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return Math.round((localDay(isoDate).getTime() - today.getTime()) / 86_400_000);
}

export function today(): string {
  const now = new Date();
  return [now.getFullYear(), String(now.getMonth() + 1).padStart(2, "0"), String(now.getDate()).padStart(2, "0")].join("-");
}

export function timeLeft(iso: string): string {
  const minutes = Math.ceil((new Date(iso).getTime() - Date.now()) / 60_000);
  if (minutes <= 0) return "in seconds";
  if (minutes < 60) return `in ${minutes} min`;
  const hours = Math.floor(minutes / 60);
  return minutes % 60 === 0 ? `in ${hours} h` : `in ${hours} h ${minutes % 60} min`;
}

/** The short code under which an order is shown: the last 8 characters of its id. */
export const orderCode = (id: string) => id.slice(-8).toUpperCase();

export const count = (value: number, one: string, many: string) => `${value} ${value === 1 ? one : many}`;

export function parseNumber(text: string): number {
  const normalized = text.trim().replace(/\s/g, "").replace(",", ".");
  return /^\d+(\.\d+)?$/.test(normalized) ? Number(normalized) : Number.NaN;
}

export const toInput = (value: number | null | undefined) => (value == null ? "" : String(value));

export const stepFor = (unit: string) => (unit === "pcs" ? 1 : unit === "l" ? 0.5 : 0.25);
