module.exports = function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");

  if (req.method !== "GET") {
    res.setHeader("Allow", "GET");
    return res.status(405).json({ ok: false, error: "method_not_allowed" });
  }

  return res.status(200).json({
    ok: true,
    service: "bau-flutuante-api",
    treasureBox: {
      connected: false,
      status: "waiting_for_official_api_access",
      message: "A integração com a plataforma ainda não está configurada. Nenhuma recompensa foi solicitada ou creditada."
    }
  });
};
