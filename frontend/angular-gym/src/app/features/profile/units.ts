export type UnitSystem = 'metric' | 'imperial';

const KG_PER_LB = 0.45359237;
const CM_PER_INCH = 2.54;
const INCHES_PER_FOOT = 12;
const DECIMALS = 10;

const round1 = (value: number): number => Math.round(value * DECIMALS) / DECIMALS;

/** Stored values stay metric; these only change what a person sees and types. */
export const kgToLb = (kg: number): number => round1(kg / KG_PER_LB);
export const lbToKg = (lb: number): number => round1(lb * KG_PER_LB);
export const cmToInches = (cm: number): number => round1(cm / CM_PER_INCH);
export const inchesToCm = (inches: number): number => round1(inches * CM_PER_INCH);

export function formatWeight(kg: number, units: UnitSystem): string {
  return units === 'imperial' ? `${kgToLb(kg)} lb` : `${kg} kg`;
}

export function formatHeight(cm: number, units: UnitSystem): string {
  if (units === 'metric') return `${cm} cm`;
  const total = Math.round(cm / CM_PER_INCH);
  return `${Math.floor(total / INCHES_PER_FOOT)} ft ${total % INCHES_PER_FOOT} in`;
}
