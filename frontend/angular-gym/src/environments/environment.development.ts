// The dev-server proxy (proxy.conf.json) forwards /api to the backend at /v1.
export const environment = {
  production: false,
  apiBaseUrl: '/api',
  auth: {
    issuer: 'http://localhost:8180/realms/gym',
    clientId: 'gym-app',
  },
};
