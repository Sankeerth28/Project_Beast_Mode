const IST_TZ = 'Asia/Kolkata';

const dateFormatter = new Intl.DateTimeFormat('en-CA', {
  timeZone: IST_TZ,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
});

const prettyFormatter = new Intl.DateTimeFormat('en-IN', {
  timeZone: IST_TZ,
  weekday: 'short',
  day: 'numeric',
  month: 'short',
});

const monthFormatter = new Intl.DateTimeFormat('en-IN', {
  timeZone: IST_TZ,
  month: 'long',
  year: 'numeric',
});

const timeFormatter = new Intl.DateTimeFormat('en-IN', {
  timeZone: IST_TZ,
  hour: '2-digit',
  minute: '2-digit',
  hour12: true,
});

export function todayIso(now: Date = new Date()): string {
  return dateFormatter.format(now);
}

export function formatPrettyDate(isoDate: string): string {
  if (!isoDate) return '';
  const d = parseIsoDate(isoDate);
  if (!d) return isoDate;
  return prettyFormatter.format(d);
}

export function formatMonthYear(isoDate: string): string {
  const d = parseIsoDate(isoDate) ?? new Date();
  return monthFormatter.format(d);
}

export function formatTime(timestamp: number): string {
  return timeFormatter.format(new Date(timestamp));
}

export function parseIsoDate(isoDate: string): Date | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(isoDate);
  if (!match) return null;
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  return new Date(Date.UTC(year, month - 1, day, 12, 0, 0));
}

export function addDaysIso(isoDate: string, days: number): string {
  const d = parseIsoDate(isoDate) ?? new Date();
  d.setUTCDate(d.getUTCDate() + days);
  return dateFormatter.format(d);
}

export function daysBetweenIso(startIso: string, endIso: string): number {
  const a = parseIsoDate(startIso);
  const b = parseIsoDate(endIso);
  if (!a || !b) return 0;
  return Math.round((b.getTime() - a.getTime()) / (1000 * 60 * 60 * 24));
}

export function getLastNDates(n: number, endIso: string = todayIso()): string[] {
  const out: string[] = [];
  for (let i = n - 1; i >= 0; i--) {
    out.push(addDaysIso(endIso, -i));
  }
  return out;
}

export function getCurrentWeekDates(endIso: string = todayIso()): string[] {
  const d = parseIsoDate(endIso) ?? new Date();
  const day = d.getUTCDay(); // 0=Sun..6=Sat
  const diffToMonday = day === 0 ? -6 : 1 - day;
  const monday = addDaysIso(endIso, diffToMonday);
  return Array.from({ length: 7 }, (_, i) => addDaysIso(monday, i));
}

export function currentHourIst(now: Date = new Date()): number {
  const parts = new Intl.DateTimeFormat('en-GB', {
    timeZone: IST_TZ,
    hour: '2-digit',
    hour12: false,
  }).formatToParts(now);
  return Number(parts.find((p) => p.type === 'hour')?.value ?? '12');
}

export function getWeekdayName(isoDate: string = todayIso()): string {
  const d = parseIsoDate(isoDate) ?? new Date();
  return new Intl.DateTimeFormat('en-US', { timeZone: IST_TZ, weekday: 'short' }).format(d);
}

export function currentMonthPrefix(isoDate: string = todayIso()): string {
  return isoDate.slice(0, 7);
}
