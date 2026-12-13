/*
 * Loja online (LOJA_ONLINE_SPEC §3.2–3.3).
 * - Sem bibliotecas externas; a CSP só permite 'self'.
 * - O carrinho vive no localStorage do browser, só com SKUs e quantidades (nunca preços, nomes nem dados do cliente).
 * - Texto vindo da API entra sempre por textContent, nunca como HTML.
 * - Preços, stock e IVA são sempre os do sistema: o total do carrinho é só uma estimativa.
 */
(function () {
  "use strict";

  var el = function (id) { return document.getElementById(id); };

  // ---------- ícones (SVG próprios, traço 24x24; a CSP não deixa carregar bibliotecas) ----------

  var SVG_NS = "http://www.w3.org/2000/svg";
  var ICONS = {
    cart: ["M9 22a1 1 0 1 0 0-2 1 1 0 0 0 0 2z", "M20 22a1 1 0 1 0 0-2 1 1 0 0 0 0 2z", "M1 1h4l2.7 13.4a2 2 0 0 0 2 1.6h9.7a2 2 0 0 0 2-1.6L23 6H6"],
    phone: ["M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"],
    store: ["M4 10v10h16V10", "M2 7l2-4h16l2 4v1a3 3 0 0 1-5 2.2A3 3 0 0 1 12 10a3 3 0 0 1-5 .2A3 3 0 0 1 2 8z", "M9 20v-5h6v5"],
    truck: ["M1 3h15v13H1z", "M16 8h4l3 3v5h-7z", "M5.5 21a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z", "M18.5 21a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z"],
    wallet: ["M3 7a2 2 0 0 1 2-2h13v4", "M3 7v12a2 2 0 0 0 2 2h16V9H5a2 2 0 0 1-2-2z", "M17 15h.01"],
    search: ["M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M21 21l-4.3-4.3"],
    tag: ["M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L2 12V2h10l8.6 8.6a2 2 0 0 1 0 2.8z", "M7 7h.01"],
    info: ["M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z", "M12 16v-4", "M12 8h.01"],
    send: ["M22 2L11 13", "M22 2l-7 20-4-9-9-4z"],
    user: ["M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2", "M12 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z"],
    id: ["M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M9 12a2 2 0 1 0 0-4 2 2 0 0 0 0 4z", "M6 16a3 3 0 0 1 6 0", "M15 9h3", "M15 13h3"],
    map: ["M1 6v16l7-4 8 4 7-4V2l-7 4-8-4z", "M8 2v16", "M16 6v16"],
    pin: ["M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0z", "M12 13a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"],
    receipt: ["M6 2h12v20l-3-2-3 2-3-2-3 2z", "M9 7h6", "M9 11h6", "M9 15h4"],
    check: ["M20 6L9 17l-5-5"],
    plus: ["M12 5v14", "M5 12h14"],
    minus: ["M5 12h14"],
    trash: ["M3 6h18", "M8 6V4h8v2", "M19 6l-1 14H6L5 6"]
  };

  function icon(name) {
    var svg = document.createElementNS(SVG_NS, "svg");
    svg.setAttribute("class", "icon");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("fill", "none");
    svg.setAttribute("stroke", "currentColor");
    svg.setAttribute("stroke-width", "2");
    svg.setAttribute("stroke-linecap", "round");
    svg.setAttribute("stroke-linejoin", "round");
    svg.setAttribute("aria-hidden", "true");
    svg.setAttribute("focusable", "false");
    (ICONS[name] || []).forEach(function (d) {
      var path = document.createElementNS(SVG_NS, "path");
      path.setAttribute("d", d);
      svg.appendChild(path);
    });
    return svg;
  }

  function hydrateIcons() {
    document.querySelectorAll("[data-icon]").forEach(function (holder) {
      holder.textContent = "";
      holder.appendChild(icon(holder.getAttribute("data-icon")));
    });
  }

  // Cor estável por categoria, para o monograma do artigo (não há fotografias no catálogo).
  function toneFor(text) {
    var hash = 0;
    var value = String(text || "");
    for (var i = 0; i < value.length; i++) hash = (hash * 31 + value.charCodeAt(i)) % 9973;
    return "tone-" + (hash % 8);
  }

  var codeMatch = /^\/loja\/([a-z0-9-]+)\/?$/.exec(window.location.pathname);
  var code = codeMatch ? codeMatch[1] : "";
  var base = "/api/shop/" + encodeURIComponent(code);

  var products = [];
  var productsBySku = {};
  var inCartLabels = {}; // SKU -> etiqueta "No carrinho" do cartão do artigo
  var cart = loadCart();

  // ---------- carrinho (só SKU + quantidade) ----------

  function cartKey() {
    return "multicore.loja." + code + ".cart";
  }

  function loadCart() {
    var result = {};
    try {
      var raw = window.localStorage.getItem(cartKey());
      var lines = raw ? JSON.parse(raw) : [];
      if (!Array.isArray(lines)) return result;
      lines.forEach(function (line) {
        if (line && typeof line.sku === "string" && line.sku.length <= 60
            && typeof line.quantity === "number" && isFinite(line.quantity) && line.quantity > 0) {
          result[line.sku] = Math.min(Math.floor(line.quantity), 999);
        }
      });
    } catch (e) {
      // Carrinho ilegível ou armazenamento bloqueado: começa vazio.
    }
    return result;
  }

  function cartLines() {
    return Object.keys(cart).map(function (sku) { return { sku: sku, quantity: cart[sku] }; });
  }

  function saveCart() {
    try {
      window.localStorage.setItem(cartKey(), JSON.stringify(cartLines()));
    } catch (e) {
      // Sem armazenamento: o carrinho dura até fechar a página.
    }
  }

  function clearCart() {
    cart = {};
    try {
      window.localStorage.removeItem(cartKey());
    } catch (e) {
      // nada a limpar
    }
  }

  function setQuantity(sku, quantity) {
    if (quantity > 0) {
      cart[sku] = Math.min(quantity, 999);
    } else {
      delete cart[sku];
    }
    saveCart();
    renderCart();
  }

  // ---------- formatos (como o sistema: 1.460,00 MT) ----------

  function groupThousands(digits) {
    return digits.replace(/\B(?=(\d{3})+(?!\d))/g, ".");
  }

  function formatMoney(value) {
    var number = Number(value || 0);
    var negative = number < 0;
    var parts = Math.abs(number).toFixed(2).split(".");
    return (negative ? "-" : "") + groupThousands(parts[0]) + "," + parts[1] + " MT";
  }

  function formatQty(value) {
    var number = Number(value || 0);
    var negative = number < 0;
    var fixed = Math.abs(number).toFixed(3).replace(/0+$/, "").replace(/\.$/, "");
    var parts = fixed.split(".");
    return (negative ? "-" : "") + groupThousands(parts[0]) + (parts[1] ? "," + parts[1] : "");
  }

  // ---------- API ----------

  function api(method, path, body) {
    var headers = { "Accept": "application/json" };
    if (body !== undefined) headers["Content-Type"] = "application/json";
    return fetch(base + path, {
      method: method,
      headers: headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      credentials: "omit",
      cache: "no-store"
    }).then(function (response) {
      return response.text().then(function (text) {
        var data = null;
        try { data = text ? JSON.parse(text) : null; } catch (e) { data = null; }
        if (!response.ok) {
          throw new Error((data && data.message) || "Não foi possível falar com a loja. Tente de novo.");
        }
        return data;
      });
    });
  }

  // ---------- mensagens e elementos ----------

  function showMessage(text, ok) {
    var box = el("message");
    box.textContent = text || "";
    box.classList.toggle("ok", !!ok);
    box.hidden = !text;
    if (text) box.scrollIntoView({ block: "nearest" });
  }

  function node(tag, className, text) {
    var item = document.createElement(tag);
    if (className) item.className = className;
    if (text !== undefined && text !== null) item.textContent = String(text);
    return item;
  }

  function option(value, label) {
    var item = document.createElement("option");
    item.value = value;
    item.textContent = label;
    return item;
  }

  function clear(target) {
    while (target.firstChild) target.removeChild(target.firstChild);
  }

  // ---------- montra ----------

  function renderCategories() {
    var select = el("category");
    var names = [];
    products.forEach(function (product) {
      if (product.category && names.indexOf(product.category) < 0) names.push(product.category);
    });
    names.sort();
    clear(select);
    select.appendChild(option("", "Todas as categorias"));
    names.forEach(function (name) { select.appendChild(option(name, name)); });

    var chips = el("category-chips");
    clear(chips);
    if (names.length < 2) return;
    [""].concat(names).forEach(function (name) {
      var chip = node("button", "chip", name || "Todas");
      chip.type = "button";
      chip.setAttribute("data-category", name);
      chip.addEventListener("click", function () {
        el("category").value = name;
        renderProducts();
      });
      chips.appendChild(chip);
    });
  }

  function syncChips() {
    var current = el("category").value;
    el("category-chips").querySelectorAll(".chip").forEach(function (chip) {
      chip.setAttribute("aria-pressed", chip.getAttribute("data-category") === current ? "true" : "false");
    });
  }

  function renderProducts() {
    var list = el("products");
    var term = el("search").value.trim().toLowerCase();
    var category = el("category").value;
    clear(list);
    var shown = products.filter(function (product) {
      var matchesTerm = !term || String(product.name || "").toLowerCase().indexOf(term) >= 0
          || String(product.sku || "").toLowerCase().indexOf(term) >= 0;
      return matchesTerm && (!category || product.category === category);
    });
    inCartLabels = {};
    shown.forEach(function (product) {
      var card = node("li", "product" + (product.available ? "" : " sold-out"));
      var media = node("div", "product-media " + toneFor(product.category || product.name),
          String(product.name || "?").trim().charAt(0).toUpperCase());
      media.setAttribute("aria-hidden", "true");
      media.appendChild(node("span", "badge " + (product.available ? "available" : "sold-out"),
          product.available ? "Disponível" : "Esgotado"));
      card.appendChild(media);

      var body = node("div", "product-body");
      body.appendChild(node("span", "product-name", product.name));
      if (product.category) body.appendChild(node("span", "product-category", product.category));
      var inCart = node("span", "in-cart");
      inCartLabels[product.sku] = inCart;
      body.appendChild(inCart);
      body.appendChild(node("span", "product-price", formatMoney(product.priceWithVat)));
      var add = node("button");
      add.type = "button";
      add.appendChild(icon(product.available ? "plus" : "cart"));
      add.appendChild(document.createTextNode(product.available ? "Adicionar" : "Esgotado"));
      add.disabled = !product.available;
      add.addEventListener("click", function () {
        setQuantity(product.sku, (cart[product.sku] || 0) + 1);
        showMessage(product.name + " adicionado ao carrinho.", true);
      });
      body.appendChild(add);
      card.appendChild(body);
      list.appendChild(card);
    });
    el("products-empty").hidden = shown.length > 0;
    el("result-count").textContent = shown.length === 1 ? "1 artigo" : formatQty(shown.length) + " artigos";
    syncChips();
    updateInCartLabels();
  }

  function updateInCartLabels() {
    Object.keys(inCartLabels).forEach(function (sku) {
      inCartLabels[sku].textContent = cart[sku] ? "No carrinho: " + formatQty(cart[sku]) : "";
    });
  }

  function renderCart() {
    var list = el("cart-lines");
    var total = 0;
    var count = 0;
    clear(list);
    cartLines().forEach(function (line) {
      var product = productsBySku[line.sku];
      var item = node("li");
      var row = node("div", "row");
      var label = node("span", null, product ? product.name : line.sku);
      if (!product) {
        label.appendChild(node("span", "sub", "Já não está à venda"));
      } else if (!product.available) {
        label.appendChild(node("span", "sub", "Esgotado"));
      }
      row.appendChild(label);

      var qty = node("span", "qty");
      var minus = node("button", "secondary small");
      minus.type = "button";
      minus.appendChild(icon(line.quantity > 1 ? "minus" : "trash"));
      minus.setAttribute("aria-label", line.quantity > 1 ? "Menos um" : "Tirar do carrinho");
      minus.addEventListener("click", function () { setQuantity(line.sku, line.quantity - 1); });
      var plus = node("button", "secondary small");
      plus.type = "button";
      plus.appendChild(icon("plus"));
      plus.setAttribute("aria-label", "Mais um");
      plus.disabled = !product || !product.available;
      plus.addEventListener("click", function () { setQuantity(line.sku, line.quantity + 1); });
      qty.appendChild(minus);
      qty.appendChild(node("span", null, formatQty(line.quantity)));
      qty.appendChild(plus);
      row.appendChild(qty);
      item.appendChild(row);
      list.appendChild(item);

      count += line.quantity;
      if (product) total += Number(product.priceWithVat || 0) * line.quantity;
    });
    if (!list.firstChild) {
      var empty = node("li", "empty");
      empty.appendChild(icon("cart"));
      empty.appendChild(node("span", null, "O carrinho está vazio."));
      list.appendChild(empty);
    }
    el("cart-total").textContent = count > 0 ? "Total estimado: " + formatMoney(total) : "";
    el("cart-count").textContent = formatQty(count);
    el("cart-bar").hidden = count === 0 || el("shop-view").hidden;
    el("cart-bar-count").textContent = count === 1 ? "1 artigo" : formatQty(count) + " artigos";
    el("cart-bar-total").textContent = "Total estimado: " + formatMoney(total);
    updateInCartLabels();
  }

  // ---------- loja e checkout ----------

  function renderStorefront(shop) {
    el("shop-name").textContent = shop.name || "Loja online";
    document.title = (shop.name || "Loja") + " · Loja online";
    el("shop-contact").textContent = shop.contactPhone ? "Contacto: " + shop.contactPhone : "";
    el("shop-contact-box").hidden = !shop.contactPhone;

    var pickup = el("pickup");
    clear(pickup);
    (shop.pickupStores || []).forEach(function (store) {
      pickup.appendChild(option(String(store.id), store.name));
    });

    var zones = el("zone");
    clear(zones);
    (shop.deliveryZones || []).forEach(function (zone) {
      zones.appendChild(option(zone.name, zone.name + " — " + formatMoney(zone.fee)));
    });

    var fulfilment = el("fulfilment");
    fulfilment.options[0].hidden = !pickup.options.length;
    fulfilment.options[1].hidden = !zones.options.length;
    if (!pickup.options.length && zones.options.length) fulfilment.value = "ENTREGA";
    toggleFulfilment();
  }

  function toggleFulfilment() {
    var delivery = el("fulfilment").value === "ENTREGA";
    el("pickup-fields").hidden = delivery;
    el("delivery-fields").hidden = !delivery;
  }

  function placeOrder(event) {
    event.preventDefault();
    if (!cartLines().length) {
      showMessage("O carrinho está vazio.");
      return;
    }
    var delivery = el("fulfilment").value === "ENTREGA";
    var submit = el("checkout-submit");
    submit.disabled = true;
    api("POST", "/orders", {
      customerName: el("customer-name").value,
      phone: el("phone").value,
      nuit: el("nuit").value || null,
      fulfilment: el("fulfilment").value,
      pickupWarehouseId: delivery ? null : Number(el("pickup").value) || null,
      deliveryZone: delivery ? el("zone").value : null,
      deliveryAddress: delivery ? el("address").value : null,
      notes: el("notes").value || null,
      lines: cartLines(),
      website: el("website").value
    }).then(function (order) {
      clearCart();
      renderCart();
      renderOrder(order);
      el("lookup-number").value = order.number || "";
      el("lookup-phone").value = el("phone").value;
      showMessage("Encomenda " + order.number + " registada. Paga ao levantar ou receber.", true);
    }).catch(function (error) {
      showMessage(error.message);
      loadProducts();
    }).then(function () {
      submit.disabled = false;
    });
  }

  function lookupOrder(event) {
    event.preventDefault();
    var submit = el("lookup-submit");
    submit.disabled = true;
    api("POST", "/orders/lookup", {
      number: el("lookup-number").value.trim(),
      phone: el("lookup-phone").value.trim()
    }).then(function (order) {
      showMessage("");
      renderOrder(order);
    }).catch(function (error) {
      el("order-view").hidden = true;
      showMessage(error.message);
    }).then(function () {
      submit.disabled = false;
    });
  }

  function renderOrder(order) {
    el("order-number").textContent = order.number || "";
    el("order-status").textContent = order.statusLabel ? "Estado: " + order.statusLabel : "";
    var list = el("order-lines");
    clear(list);
    (order.lines || []).forEach(function (line) {
      var row = node("div", "row");
      row.appendChild(node("span", null, line.name || line.sku));
      row.appendChild(node("span", null, formatQty(line.quantity)));
      var item = node("li");
      item.appendChild(row);
      list.appendChild(item);
    });
    el("order-total").textContent = "Total: " + formatMoney(order.totalAmount);
    el("order-view").hidden = false;
    el("order-view").scrollIntoView({ block: "nearest" });
  }

  // ---------- arranque ----------

  function loadProducts() {
    return api("GET", "/products").then(function (list) {
      products = (list || []).slice().sort(function (a, b) {
        var byCategory = String(a.category || "").localeCompare(String(b.category || ""));
        return byCategory || String(a.name || "").localeCompare(String(b.name || ""));
      });
      productsBySku = {};
      products.forEach(function (product) { productsBySku[product.sku] = product; });
      var selected = el("category").value;
      renderCategories();
      el("category").value = selected;
      renderProducts();
      renderCart();
    });
  }

  function start() {
    hydrateIcons();
    el("search").addEventListener("input", renderProducts);
    el("category").addEventListener("change", renderProducts);
    el("fulfilment").addEventListener("change", toggleFulfilment);
    el("checkout-form").addEventListener("submit", placeOrder);
    el("lookup-form").addEventListener("submit", lookupOrder);

    if (!code) {
      showMessage("Loja indisponível.");
      return;
    }
    api("GET", "").then(function (shop) {
      renderStorefront(shop);
      el("shop-view").hidden = false;
      return loadProducts();
    }).catch(function (error) {
      showMessage(error.message);
    });
  }

  start();
})();
