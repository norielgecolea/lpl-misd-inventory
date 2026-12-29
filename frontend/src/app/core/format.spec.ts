import { categoryLabel } from './format';

describe('categoryLabel', () => {
  it('keeps the institutional category names readable', () => {
    expect(categoryLabel('AVR')).toBe('AVR');
    expect(categoryLabel('COMPUTER')).toBe('Computer');
    expect(categoryLabel('OTHER')).toBe('Other');
  });
});
