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

export function statusTone(status: string): string {
  switch (status) {
    case 'IN_SERVICE':
    case 'COMPLETED':
    case 'APPROVED':
    case 'ISSUED':
      return 'ok';
    case 'IN_STOCK':
    case 'REQUESTED':
    case 'OPEN':
    case 'IN_PROGRESS':
      return 'info';
    case 'IN_REPAIR':
    case 'PENDING_DISPOSAL':
      return 'warn';
    case 'DISPOSED':
    case 'LOST':
    case 'REJECTED':
      return 'bad';
    default:
      return 'info';
  }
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
    case 'HEADSET':
      return 'Headset';
    case 'WEBCAM':
      return 'Webcam';
    case 'DOCK':
      return 'Docking station';
    case 'COPIER':
      return 'Copier';
    case 'SWITCH':
      return 'Network switch';
    case 'ROUTER':
      return 'Router';
    case 'ACCESS_POINT':
      return 'Access point';
    case 'FIREWALL':
      return 'Firewall';
    case 'MODEM':
      return 'Modem';
    case 'SERVER':
      return 'Server';
    case 'NAS':
      return 'Network storage';
    case 'UPS':
      return 'UPS';
    case 'PDU':
      return 'PDU';
    case 'TABLET':
      return 'Tablet';
    case 'PHONE':
      return 'Phone';
    case 'PROJECTOR':
      return 'Projector';
    case 'DISPLAY':
      return 'Display';
    case 'CCTV':
      return 'CCTV camera';
    case 'NVR':
      return 'NVR';
    case 'OTHER':
      return 'Other';
    default:
      return category;
  }
}

export function groupLabel(group: string): string {
  switch (group) {
    case 'END_USER':
      return 'End-user computing';
    case 'PERIPHERAL':
      return 'Peripheral';
    case 'PRINT':
      return 'Print';
    case 'NETWORK':
      return 'Network';
    case 'INFRASTRUCTURE':
      return 'Infrastructure';
    case 'MOBILE':
      return 'Mobile';
    case 'AV':
      return 'AV';
    case 'SECURITY':
      return 'Security';
    case 'OTHER':
      return 'Other';
    default:
      return group;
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
    case 'IN_STOCK':
    case 'IN_STORAGE':
      return 'In stock';
    case 'IN_REPAIR':
      return 'In repair';
    case 'PENDING_DISPOSAL':
      return 'Pending disposal';
    case 'DISPOSED':
    case 'RETIRED':
      return 'Disposed';
    case 'LOST':
      return 'Lost';
    case 'DRAFT':
      return 'Draft';
    case 'ISSUED':
      return 'Issued';
    case 'OPEN':
      return 'Open';
    case 'IN_PROGRESS':
      return 'In progress';
    case 'COMPLETED':
      return 'Completed';
    case 'REQUESTED':
      return 'Requested';
    case 'APPROVED':
      return 'Approved';
    case 'REJECTED':
      return 'Rejected';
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
  'HEADSET',
  'WEBCAM',
  'DOCK',
  'COPIER',
  'SWITCH',
  'ROUTER',
  'ACCESS_POINT',
  'FIREWALL',
  'MODEM',
  'SERVER',
  'NAS',
  'UPS',
  'PDU',
  'TABLET',
  'PHONE',
  'PROJECTOR',
  'DISPLAY',
  'CCTV',
  'NVR',
  'OTHER',
] as const;

export const ASSET_GROUPS = [
  'END_USER',
  'PERIPHERAL',
  'PRINT',
  'NETWORK',
  'INFRASTRUCTURE',
  'MOBILE',
  'AV',
  'SECURITY',
  'OTHER',
] as const;
