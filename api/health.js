module.exports = function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");
  return res.status(200).json({
    ok: true,
    service: "bau-flutuante-api",
    status: "online",
    integration: "not_configured"
  });
};
