const moneyFormat = new Intl.NumberFormat("bg-BG", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const numberFormat = new Intl.NumberFormat("bg-BG", { maximumFractionDigits: 3 });
const dayFormat = new Intl.DateTimeFormat("bg-BG", { day: "numeric", month: "long" });
const dateTimeFormat = new Intl.DateTimeFormat("bg-BG", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });
const monthFormat = new Intl.DateTimeFormat("bg-BG", { month: "long" });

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

/** „след 1 ч 43 мин“ */
export function timeLeft(iso: string): string {
  const minutes = Math.ceil((new Date(iso).getTime() - Date.now()) / 60_000);
  if (minutes <= 0) return "до секунди";
  if (minutes < 60) return `след ${minutes} мин`;
  const hours = Math.floor(minutes / 60);
  return minutes % 60 === 0 ? `след ${hours} ч` : `след ${hours} ч ${minutes % 60} мин`;
}

/** Бройна форма: count(2, "продукт", "продукта"). */
export const count = (value: number, one: string, many: string) => `${value} ${value === 1 ? one : many}`;

/** Приема и „0,5“, и „0.5“. Връща NaN за невалиден текст. */
export function parseNumber(text: string): number {
  const normalized = text.trim().replace(/\s/g, "").replace(",", ".");
  return /^\d+(\.\d+)?$/.test(normalized) ? Number(normalized) : Number.NaN;
}

export const toInput = (value: number | null | undefined) => (value == null ? "" : String(value).replace(".", ","));

/** Обичайната стъпка при вадене според мярката. */
export const stepFor = (unit: string) => (unit === "бр." ? 1 : unit === "л" ? 0.5 : 0.25);
