/** Local calendar date as yyyy-MM-dd (the API's query format), without UTC shifting. */
export function isoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function addDays(date: Date, days: number): Date {
  const copy = new Date(date);
  copy.setDate(copy.getDate() + days);
  return copy;
}

/** Monday of the week that contains `date`. */
export function startOfWeek(date: Date): Date {
  const copy = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const offset = (copy.getDay() + 6) % 7;
  return addDays(copy, -offset);
}

/** Combines a yyyy-MM-dd date and HH:mm time typed in the browser into an ISO instant. */
export function toInstant(day: string, time: string): string {
  return new Date(`${day}T${time}:00`).toISOString();
}
