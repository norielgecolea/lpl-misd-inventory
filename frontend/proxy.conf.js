const backendUrl = process.env.BACKEND_URL || 'http://localhost:8086';

module.exports = {
  '/asset-inventory': {
    target: backendUrl,
    secure: false,
    changeOrigin: true,
  },
};
