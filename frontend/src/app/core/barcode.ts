const CODE128_PATTERNS = [
  '11011001100', '11001101100', '11001100110', '10010011000', '10010001100', '10001001100',
  '10011001000', '10011000100', '10001100100', '11001001000', '11001000100', '11000100100',
  '10110011100', '10011011100', '10011001110', '10111001100', '10011101100', '10011100110',
  '11001110010', '11001011100', '11001001110', '11011100100', '11001110100', '11101101110',
  '11101001100', '11100101100', '11100100110', '11101100100', '11100110100', '11100110010',
  '11011011000', '11011000110', '11000110110', '10100011000', '10001011000', '10001000110',
  '10110001000', '10001101000', '10001100010', '11010001000', '11000101000', '11000100010',
  '10110111000', '10110001110', '10001101110', '10111011000', '10111000110', '10001110110',
  '11101110110', '11010001110', '11000101110', '11011101000', '11011100010', '11011101110',
  '11101011000', '11101000110', '11100010110', '11101101000', '11101100010', '11100011010',
  '11101111010', '11001000010', '11110001010', '10100110000', '10100001100', '10010110000',
  '10010000110', '10000101100', '10000100110', '10110010000', '10110000100', '10011010000',
  '10011000010', '10000110100', '10000110010', '11000010010', '11001010000', '11110111010',
  '11000010100', '10001111010', '10100111100', '10010111100', '10010011110', '10111100100',
  '10011110100', '10011110010', '11110100100', '11110010100', '11110010010', '11011011110',
  '11011110110', '11110110110', '10101111000', '10100011110', '10001011110', '10111101000',
  '10111100010', '11110101000', '11110100010', '10111011110', '10111101110', '11101011110',
  '11110101110', '11010000100', '11010010000', '11010011100', '1100011101011',
];

const START_B = 104;
const STOP = 106;

export function code128Values(text: string): number[] {
  const values = [START_B];
  for (const char of text) {
    const code = char.charCodeAt(0);
    if (code < 32 || code > 126) {
      throw new Error('Barcode text must use printable ASCII characters.');
    }
    values.push(code - 32);
  }
  let checksum = values[0];
  for (let i = 1; i < values.length; i++) {
    checksum += values[i] * i;
  }
  values.push(checksum % 103);
  values.push(STOP);
  return values;
}

export function code128Svg(text: string, options?: { height?: number; module?: number }): string {
  const height = options?.height ?? 56;
  const module = options?.module ?? 2;
  const values = code128Values(text);
  const bits = values.map((value) => CODE128_PATTERNS[value]).join('');
  const width = bits.length * module;
  let x = 0;
  let bars = '';
  for (const bit of bits) {
    if (bit === '1') {
      bars += `<rect x="${x}" y="0" width="${module}" height="${height}" />`;
    }
    x += module;
  }
  const label = escapeXml(text);
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${width} ${height + 18}" role="img" aria-label="${label}"><g fill="#111">${bars}</g><text x="${width / 2}" y="${height + 14}" text-anchor="middle" font-family="Segoe UI, Tahoma, Arial, sans-serif" font-size="12">${label}</text></svg>`;
}

export function printBarcodeLabels(
  labels: { assetTag: string; description: string; departmentName?: string }[],
): void {
  const cards = labels
    .map((label) => {
      const svg = code128Svg(label.assetTag, { height: 48, module: 2 });
      return `<article class="label"><div class="brand">LPU IT Inventory</div>${svg}<div class="desc">${escapeXml(label.description)}</div><div class="dept">${escapeXml(label.departmentName || '')}</div></article>`;
    })
    .join('');
  const popup = window.open('', '_blank', 'noopener,width=900,height=700');
  if (!popup) {
    throw new Error('Allow pop-ups to print barcode labels.');
  }
  popup.document.write(`<!doctype html><html><head><title>Asset barcode labels</title><style>
    body { margin: 16px; font-family: Segoe UI, Tahoma, Arial, sans-serif; color: #1c1c1c; }
    h1 { font-size: 16px; margin: 0 0 12px; }
    .sheet { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
    .label { border: 1px solid #222; padding: 10px 12px; break-inside: avoid; }
    .brand { color: #7a1f2b; font-size: 11px; font-weight: 700; margin-bottom: 6px; }
    .desc, .dept { font-size: 12px; margin-top: 4px; }
    svg { width: 100%; height: auto; }
    @media print { h1 { display: none; } body { margin: 8px; } }
  </style></head><body><h1>Asset barcode labels</h1><div class="sheet">${cards}</div></body></html>`);
  popup.document.close();
  popup.focus();
  popup.print();
}

function escapeXml(value: string): string {
  return value
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;');
}
