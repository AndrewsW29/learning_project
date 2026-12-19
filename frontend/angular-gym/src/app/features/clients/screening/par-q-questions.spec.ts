import { PAR_Q_QUESTIONS, signatureInstant } from './par-q-questions';

describe('PAR-Q+ questions', () => {
  it('has the seven ids the backend expects', () => {
    expect(PAR_Q_QUESTIONS.map((q) => q.id)).toEqual([
      'q1_heart_condition',
      'q2_chest_pain_activity',
      'q3_chest_pain_rest',
      'q4_dizziness',
      'q5_bone_joint',
      'q6_blood_pressure_drug',
      'q7_other_reason',
    ]);
  });

  it('signs a past day at midday UTC', () => {
    expect(signatureInstant('2026-12-01', new Date('2026-12-19T10:00:00Z'))).toBe(
      '2026-12-01T12:00:00.000Z',
    );
  });

  it('never signs in the future, so today before midday uses now', () => {
    const now = new Date('2026-12-19T10:00:00Z');
    expect(signatureInstant('2026-12-19', now)).toBe(now.toISOString());
  });
});
