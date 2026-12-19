/** The PAR-Q+ questions, in the order and with the ids the backend expects. */
export const PAR_Q_QUESTIONS: { id: string; text: string }[] = [
  {
    id: 'q1_heart_condition',
    text: 'Has a doctor ever said you have a heart condition, or that you should only do physical activity a doctor recommends?',
  },
  {
    id: 'q2_chest_pain_activity',
    text: 'Do you feel pain in your chest when you do physical activity?',
  },
  {
    id: 'q3_chest_pain_rest',
    text: 'In the past month, have you had chest pain when you were not doing physical activity?',
  },
  {
    id: 'q4_dizziness',
    text: 'Do you lose your balance because of dizziness, or do you ever lose consciousness?',
  },
  {
    id: 'q5_bone_joint',
    text: 'Do you have a bone or joint problem that could get worse with more physical activity?',
  },
  {
    id: 'q6_blood_pressure_drug',
    text: 'Is a doctor currently prescribing medication for your blood pressure or a heart condition?',
  },
  {
    id: 'q7_other_reason',
    text: 'Do you know of any other reason why you should not do physical activity?',
  },
];

/** The moment a signature date means: midday UTC of that day, never later than now. */
export function signatureInstant(date: string, now: Date = new Date()): string {
  const noon = new Date(`${date}T12:00:00Z`);
  return (noon.getTime() > now.getTime() ? now : noon).toISOString();
}
