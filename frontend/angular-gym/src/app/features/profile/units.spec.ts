import { cmToInches, formatHeight, formatWeight, inchesToCm, kgToLb, lbToKg } from './units';

describe('units', () => {
  it('converts kilograms and pounds both ways', () => {
    expect(kgToLb(84.7)).toBe(186.7);
    expect(lbToKg(186.7)).toBe(84.7);
  });

  it('converts centimetres and inches both ways', () => {
    expect(cmToInches(178)).toBe(70.1);
    expect(inchesToCm(70)).toBe(177.8);
  });

  it('shows weight in the chosen system', () => {
    expect(formatWeight(84.7, 'metric')).toBe('84.7 kg');
    expect(formatWeight(84.7, 'imperial')).toBe('186.7 lb');
  });

  it('shows height as feet and inches when imperial', () => {
    expect(formatHeight(178, 'metric')).toBe('178 cm');
    expect(formatHeight(178, 'imperial')).toBe('5 ft 10 in');
  });
});
