import { HttpErrorResponse } from '@angular/common/http';

const MANILA = 'Asia/Manila';

export function formatWhen(iso: string | null | undefined): string {
  if (!iso) {
    return '—';
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return '—';
  }
  return new Intl.DateTimeFormat('en-PH', {
    timeZone: MANILA,
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  }).format(date);
}

export function errorMessage(err: unknown, fallback: string): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { message?: string } | null;
    if (body && typeof body === 'object' && body.message) {
      return body.message;
    }
  }
  return fallback;
}

export function categoryLabel(category: string): string {
  switch (category) {
    case 'COMPUTER':
      return 'Computer';
    case 'MONITOR':
      return 'Monitor';
    case 'MOUSE':
      return 'Mouse';
    case 'KEYBOARD':
      return 'Keyboard';
    case 'AVR':
      return 'AVR';
    case 'PRINTER':
      return 'Printer';
    case 'SPEAKER':
      return 'Speaker';
    case 'SCANNER':
      return 'Scanner';
    case 'OTHER':
      return 'Other';
    default:
      return category;
  }
}

export function formatDate(value: string | null | undefined): string {
  if (!value) {
    return '—';
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  if (!match) {
    return value;
  }
  const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return new Intl.DateTimeFormat('en-PH', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  }).format(date);
}

export function formFactorLabel(value: string): string {
  switch (value) {
    case 'DESKTOP':
      return 'Desktop system unit';
    case 'AIO':
      return 'All-in-one';
    case 'LAPTOP':
      return 'Laptop';
    default:
      return value;
  }
}

export function statusLabel(status: string): string {
  switch (status) {
    case 'IN_SERVICE':
      return 'In service';
    case 'IN_STORAGE':
      return 'In storage';
    case 'RETIRED':
      return 'Retired';
    case 'DRAFT':
      return 'Draft';
    case 'ISSUED':
      return 'Issued';
    default:
      return status;
  }
}

export const ASSET_CATEGORIES = [
  'COMPUTER',
  'MONITOR',
  'MOUSE',
  'KEYBOARD',
  'AVR',
  'PRINTER',
  'SPEAKER',
  'SCANNER',
  'OTHER',
] as const;
