// acionar-resgate-bau.js
// Integração segura: identifica os controles visíveis do Treasure Box.
// A abertura continua sendo feita pelo toque manual do usuário na plataforma.
// Este arquivo não fabrica elegibilidade, não chama endpoints e não dispara cliques.

(function () {
  "use strict";

  function texto(el) {
    return String(
      (el && (el.innerText || el.textContent || el.getAttribute("aria-label") ||
        el.getAttribute("alt"))) || ""
    ).replace(/\s+/g, " ").trim().slice(0, 90);
  }

  function visivel(el) {
    if (!el || !el.getBoundingClientRect) return false;
    var s = window.getComputedStyle(el);
    var r = el.getBoundingClientRect();
    return s.display !== "none" &&
      s.visibility !== "hidden" &&
      Number(s.opacity || 1) > 0 &&
      s.pointerEvents !== "none" &&
      r.width > 12 && r.height > 12 &&
      r.bottom > 0 && r.right > 0 &&
      r.top < window.innerHeight && r.left < window.innerWidth;
  }

  function bloqueado(el) {
    if (!el) return true;
    var s = [
      el.className && (el.className.baseVal || el.className),
      el.id,
      el.getAttribute("aria-label"),
      el.getAttribute("aria-disabled"),
      el.getAttribute("disabled"),
      el.getAttribute("src")
    ].join(" ").toLowerCase();

    return el.hasAttribute("disabled") ||
      el.getAttribute("aria-disabled") === "true" ||
      /locked|lock-icon|cadeado|bloqueado|disabled/.test(s);
  }

  function clicavel(el) {
    if (!el) return false;
    var role = el.getAttribute("role");
    var tag = String(el.tagName || "").toLowerCase();
    return tag === "button" || tag === "a" ||
      role === "button" || typeof el.onclick === "function" ||
      /(^|\s)(van-cell|van-button|button|clickable)(\s|$)/i.test(
        String(el.className && (el.className.baseVal || el.className) || "")
      );
  }

  function localizar(filtro) {
    var termo = String(filtro || "").toLowerCase().trim();
    var nodes = Array.prototype.slice.call(document.querySelectorAll(
      "[class*='chest'],[class*='treasure'],[class*='bao'],[class*='bau']," +
      "[data-type*='treasure'],[data-name*='treasure'],button,a,[role='button']"
    ));
    var found = [];
    var seen = [];

    nodes.forEach(function (node) {
      if (!visivel(node)) return;
      var description = texto(node);
      var marker = String(
        (node.className && (node.className.baseVal || node.className)) || ""
      ) + " " + (node.getAttribute("src") || "") + " " +
        (node.getAttribute("data-type") || "") + " " +
        (node.getAttribute("data-name") || "");
      var match = /ba[uú]|treasure|chest|cofre/i.test(description + " " + marker);
      if (!match || (termo && !(description + " " + marker).toLowerCase().includes(termo))) return;

      var target = node;
      var parent = node;
      for (var i = 0; i < 5 && parent && !clicavel(target); i++) {
        if (clicavel(parent)) target = parent;
        parent = parent.parentElement;
      }
      if (!target || seen.indexOf(target) !== -1) return;
      seen.push(target);

      var rect = target.getBoundingClientRect();
      found.push({
        elemento: target,
        resumo: description || texto(target) || "Baú",
        habilitado: !bloqueado(target),
        area: {
          x: Math.round(rect.x), y: Math.round(rect.y),
          largura: Math.round(rect.width), altura: Math.round(rect.height)
        }
      });
    });

    var usable = found.filter(function (x) { return x.habilitado; });
    return {
      total: found.length,
      habilitados: usable.length,
      unico: usable.length === 1,
      candidatos: found.slice(0, 5).map(function (x) {
        return {
          resumo: x.resumo,
          habilitado: x.habilitado,
          area: x.area
        };
      }),
      instrucao: usable.length === 1
        ? "Baú identificado. Toque nele manualmente na página."
        : "Não há um único baú habilitado identificado com segurança."
    };
  }

  window.bauResgate = {
    localizar: localizar,
    estado: function () {
      return {
        pagina: location.pathname,
        atividade: new URL(location.href).searchParams.get("activityId") ||
          new URL(location.href).searchParams.get("ai") || null,
        busca: localizar("")
      };
    },
    acionar: function () {
      return {
        acionado: false,
        motivo: "A abertura exige toque manual no controle oficial da plataforma."
      };
    }
  };

  // Sinaliza ao Android que a instalação terminou corretamente.
  return true;
})();