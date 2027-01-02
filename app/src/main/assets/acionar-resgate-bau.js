// app/src/main/assets/acionar-resgate-bau.js
(function () {
  var ultimoCandidatoBau = null;

  function estaVisivelEHabilitado(el) {
    if (!el || !el.getBoundingClientRect) return false;

    var estilo = window.getComputedStyle(el);
    var visivel =
      estilo.display !== "none" &&
      estilo.visibility !== "hidden" &&
      parseFloat(estilo.opacity || "1") > 0 &&
      estilo.pointerEvents !== "none";

    var desabilitado =
      el.hasAttribute("disabled") ||
      el.getAttribute("aria-disabled") === "true";

    var rect = el.getBoundingClientRect();
    var tamanhoOk = rect.width > 12 && rect.height > 12 && rect.height < 320;

    return visivel && !desabilitado && tamanhoOk;
  }

  function pareceBloqueado(el) {
    if (!el) return true;
    var marcador = (
      (el.className || "") + " " +
      (el.id || "") + " " +
      (el.getAttribute("aria-label") || "") + " " +
      (el.getAttribute("alt") || "") + " " +
      (el.getAttribute("src") || "")
    ).toLowerCase();

    return (
      marcador.includes("lock") ||
      marcador.includes("locked") ||
      marcador.includes("cadeado") ||
      marcador.includes("disabled") ||
      marcador.includes("bloque")
    );
  }

  function localizarBauOuTreasure(filtroExtra) {
    var termo = filtroExtra ? String(filtroExtra).toLowerCase().trim() : "";
    var cards = Array.prototype.slice.call(
      document.querySelectorAll("div, li, a, button, [role='button']")
    );

    var alvosHabilitados = [];

    for (var i = 0; i < cards.length; i++) {
      var card = cards[i];
      if (!estaVisivelEHabilitado(card)) continue;

      var textoCard = (card.innerText || "").toLowerCase();
      var temReferenciaAlvo =
        textoCard.includes("baú") ||
        textoCard.includes("bau") ||
        textoCard.includes("treasure") ||
        textoCard.includes("1 pessoa");

      if (!temReferenciaAlvo) continue;
      if (termo && !textoCard.includes(termo)) continue;

      var rectCard = card.getBoundingClientRect();
      if (rectCard.width > window.innerWidth * 0.85 || rectCard.height > 260) {
        continue;
      }

      var clicavelInterno = card.querySelector(
        "button, [role='button'], img, a, [class*='chest'], [class*='treasure'], [class*='bau']"
      );
      var alvo = clicavelInterno || card;

      if (!estaVisivelEHabilitado(alvo)) continue;
      if (pareceBloqueado(alvo) || pareceBloqueado(card)) continue;

      alvosHabilitados.push({
        elemento: alvo,
        resumo: (card.innerText || alvo.getAttribute("alt") || "Baú")
          .replace(/\s+/g, " ")
          .trim()
          .slice(0, 100)
      });
    }

    var unicos = [];
    for (var j = 0; j < alvosHabilitados.length; j++) {
      var jaExiste = unicos.some(function (item) {
        return item.elemento === alvosHabilitados[j].elemento;
      });
      if (!jaExiste) {
        unicos.push(alvosHabilitados[j]);
      }
    }

    ultimoCandidatoBau = unicos.length === 1 ? unicos[0].elemento : null;

    return {
      total: unicos.length,
      alvoPronto: Boolean(ultimoCandidatoBau),
      resumoAlvo: unicos[0] ? unicos[0].resumo : null
    };
  }

  function acionarResgateBau(confirmar, filtroExtra) {
    var busca = localizarBauOuTreasure(filtroExtra);

    if (!ultimoCandidatoBau) {
      return {
        acionado: false,
        motivo: busca.total === 0
          ? "Nenhum baú habilitado e desbloqueado encontrado"
          : "Mais de um candidato encontrado; clique bloqueado por segurança",
        busca: busca
      };
    }

    if (confirmar !== true) {
      return {
        acionado: false,
        motivo: "Confirmação não enviada (confirmar !== true)",
        alvo: busca.resumoAlvo
      };
    }

    ultimoCandidatoBau.dispatchEvent(
      new MouseEvent("click", {
        bubbles: true,
        cancelable: true,
        view: window
      })
    );

    return {
      acionado: true,
      motivo: "Clique disparado no alvo confirmado",
      alvo: busca.resumoAlvo
    };
  }

  window.bauResgate = {
    localizar: localizarBauOuTreasure,
    acionar: acionarResgateBau
  };
})();
