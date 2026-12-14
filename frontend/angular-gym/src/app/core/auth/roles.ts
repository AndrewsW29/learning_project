/** Role names as they appear in the access token (same as the backend). */
export const Roles = {
  PlatformAdmin: 'platform_admin',
  GymAdmin: 'gym_admin',
  Trainer: 'trainer',
  Nutritionist: 'nutritionist',
  Client: 'client',
} as const;

export const STAFF_ROLES: string[] = [Roles.PlatformAdmin, Roles.GymAdmin, Roles.Trainer, Roles.Nutritionist];
