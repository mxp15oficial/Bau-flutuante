// acionar-resgate-bau.js
(function () {
  var ultimoCandidatoBau = null;

  function ehElementoInterativoVisivel(el) {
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
    var tamanhoOk = rect.width > 0 && rect.height > 0 && rect.height < 280;

    return visivel && !desabilitado && tamanhoOk;
  }

  function localizarBauOuTreasure(filtroExtra) {
    var extra = filtroExtra ? String(filtroExtra).toLowerCase().trim() : "";
    var nos = Array.prototype.slice.call(
      document.querySelectorAll("button, [role='button'], a, div, img")
    );

    var encontrados = nos.filter(function (el) {
      var texto = (
        el.getAttribute("aria-label") ||
        el.getAttribute("title") ||
        el.getAttribute("alt") ||
        el.innerText ||
        ""
      ).toLowerCase();

      var temPalavraAlvo =
        texto.includes("baú") ||
        texto.includes("bau") ||
        texto.includes("treasure") ||
        texto.includes("open");

      if (!temPalavraAlvo) return false;
      if (extra && !texto.includes(extra)) return false;

      return ehElementoInterativoVisivel(el);
    });

    ultimoCandidatoBau = encontrados[0] || null;

    return {
      total: encontrados.length,
      alvoPronto: Boolean(ultimoCandidatoBau),
      resumoAlvo: ultimoCandidatoBau
        ? (
            ultimoCandidatoBau.innerText ||
            ultimoCandidatoBau.getAttribute("aria-label") ||
            ultimoCandidatoBau.getAttribute("alt") ||
            ultimoCandidatoBau.tagName
          )
            .trim()
            .slice(0, 120)
        : null
    };
  }

  // Exige confirmar === true para realmente disparar o clique
  function acionarResgateBau(confirmar, filtroExtra) {
    var busca = localizarBauOuTreasure(filtroExtra);

    if (!ultimoCandidatoBau) {
      return {
        acionado: false,
        motivo: "Nenhum elemento de baú/treasure visível e habilitado encontrado",
        busca: busca
      };
    }

    if (confirmar !== true) {
      return {
        acionado: false,
        motivo: "Confirmação não enviada. Passe (true) para abrir o alvo encontrado.",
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
      motivo: "Clique de abertura disparado no alvo confirmado",
      alvo: busca.resumoAlvo
    };
  }

  window.bauResgate = {
    localizar: localizarBauOuTreasure,
    acionar: acionarResgateBau
  };
})();
