import { code128Svg, code128Values } from './barcode';

describe('code128', () => {
  it('encodes an asset tag with start, checksum, and stop', () => {
    const values = code128Values('26-0170');
    expect(values[0]).toBe(104);
    expect(values.at(-1)).toBe(106);
    expect(values.length).toBe(10);
  });

  it('renders an SVG barcode for the asset tag', () => {
    const svg = code128Svg('SRV-VERIFY-1');
    expect(svg).toContain('<svg');
    expect(svg).toContain('SRV-VERIFY-1');
  });
});
