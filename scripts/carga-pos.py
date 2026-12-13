"""Mede a venda POS em paralelo e confere que a conta bate no fim.

Cada posto abre a sua sessão e vende sem pausas. Cenários (docs/CARGA_POSTGRES_SPEC.md):
  mesmo       todos disputam o mesmo artigo e a mesma série de facturas (pior caso, CG-01..03)
  varios      cada venda leva 3 artigos diferentes, por ordem aleatória (CG-12)
  relatorios  vendas do cenário "mesmo" com gestores a abrir relatórios ao mesmo tempo (CG-13)
  webhooks    vendas do cenário "mesmo" numa loja com webhook invoice.issued (CG-14)
Um posto real faz muito menos vendas por minuto do que este guião.

    python scripts/carga-pos.py 18099 5,10,20,40 30 mesmo,varios   # porta, postos, segundos, cenários

Escreve na base de dados. Usar só numa instância descartável, nunca contra produção.
"""
import http.client
import json
import os
import random
import statistics
import sys
import threading
import time
from decimal import Decimal
import re


def _pom_version():
    """Versão do pom.xml: a mesma que o programa envia (X-Client-Version), para o servidor não a recusar."""
    import pathlib
    pom = (pathlib.Path(__file__).resolve().parent.parent / "pom.xml").read_text(encoding="utf-8")
    return re.search(r"<artifactId>multicore-parent</artifactId><version>([^<]+)</version>", pom).group(1)


CLIENT_VERSION = _pom_version()

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 18099
ROUNDS = [int(n) for n in (sys.argv[2] if len(sys.argv) > 2 else "5,10,20,40").split(",")]
SECONDS = int(sys.argv[3]) if len(sys.argv) > 3 else 30
SCENARIOS = (sys.argv[4] if len(sys.argv) > 4 else "mesmo").split(",")
WEBHOOK_URL = os.environ.get("CARGA_WEBHOOK_URL", "https://recetor.carga.test/webhook")
BASKET_SIZE = 3
POOL_SIZE = 12
MAX_REPORT_P95_MS = 15000
REPORT_THINK_SECONDS = 3  # um gestor lê o relatório antes de abrir o seguinte
COMPANY, WAREHOUSE, PRODUCT = 1, 1, 1
OPENING_STOCK = 10_000_000
METHODS = ["CASH", "CARD", "BANK_TRANSFER", "MPESA", "EMOLA"]
MAX_P95_MS = 2000
IDLE_RECONNECT_SECONDS = 15


class Client:
    def __init__(self, token=None):
        self.token = token
        self.connection = http.client.HTTPConnection("127.0.0.1", PORT, timeout=60)
        self.last_used = time.time()

    def call(self, path, method="GET", body=None):
        headers = {"Content-Type": "application/json", "X-Client-Version": CLIENT_VERSION}
        if self.token:
            headers |= {"Authorization": "Bearer " + self.token, "X-Company-Id": str(COMPANY)}
        payload = json.dumps(body) if body is not None else None
        if time.time() - self.last_used > IDLE_RECONNECT_SECONDS:
            # Em prod o servidor fecha ligações paradas ao fim de 20 s (server.tomcat.connection-timeout),
            # e a do administrador fica parada durante cada ronda. Reutilizá-la no Windows dá o erro
            # 10053 a meio do pedido, sem se saber se o servidor o recebeu; religar antes evita a dúvida.
            self.connection.close()
            self.connection = http.client.HTTPConnection("127.0.0.1", PORT, timeout=60)
        self.connection.request(method, path, payload, headers)
        response = self.connection.getresponse()
        self.last_used = time.time()
        raw = response.read().decode("utf-8", "replace")
        try:
            return response.status, json.loads(raw) if raw.strip() else None
        except ValueError:
            return response.status, raw


def stock(client, product_ids):
    """Soma do stock destes artigos no armazém da carga."""
    rows = client.call(f"/api/inventory/stocks?companyId={COMPANY}")[1]
    return sum((Decimal(str(r["quantity"])) for r in rows
                if r["productId"] in product_ids and r["warehouseId"] == WAREHOUSE), Decimal(0))


def gross_price(product):
    """Preço com IVA, sem arredondar: o servidor soma as linhas assim e só arredonda o total."""
    return Decimal(str(product["unitPrice"])) * (1 + Decimal(str(product.get("taxRate") or 0)))


def sale_body(operator, account, products, sequence):
    method = METHODS[sequence % len(METHODS)]
    amount = float(sum(gross_price(p) for p in products).quantize(Decimal("0.01")))
    payment = {"method": method, "amount": amount}
    if method != "CASH":
        payment |= {"treasuryAccountId": account, "reference": f"{operator}-{sequence}"}
    return {"operator": operator, "companyId": COMPANY, "walkInName": "Cliente Carga",
            "warehouseId": WAREHOUSE, "payments": [payment],
            "lines": [{"productId": p["id"], "quantity": 1, "discountPercentage": 0} for p in products]}


def basket_for(pool):
    """Cesto de cada venda: um artigo fixo, ou vários diferentes por ordem aleatória (cruza os bloqueios)."""
    if len(pool) == 1:
        return lambda: pool
    return lambda: random.sample(pool, BASKET_SIZE)


def seller(token, operator, account, basket, deadline, results, lock):
    client = Client(token)
    latencies, errors, sequence, units = [], {}, 0, 0
    while time.time() < deadline:
        started = time.perf_counter()
        products = basket()
        try:
            status, body = client.call("/api/pos/checkout", "POST", sale_body(operator, account, products, sequence))
        except (OSError, http.client.HTTPException) as error:
            status, body = 0, str(error)
            client = Client(token)
        latencies.append((time.perf_counter() - started) * 1000)
        sequence += 1
        if status != 200:
            key = f"{status}: {str(body)[:140]}"
            errors[key] = errors.get(key, 0) + 1
        else:
            units += len(products)
    with lock:
        results["units"] += units
        results["latencies"] += latencies
        results["ok"] += len(latencies) - sum(errors.values())
        for key, count in errors.items():
            results["errors"][key] = results["errors"].get(key, 0) + count


def percentile(values, share):
    return sorted(values)[min(len(values) - 1, int(len(values) * share))]


def report_paths():
    """O que um gestor abre enquanto a loja vende: painéis, listagens, IVA e SAF-T do mês."""
    today = time.strftime("%Y-%m-%d")
    first = time.strftime("%Y-%m-01")
    year, month = time.strftime("%Y"), str(int(time.strftime("%m")))
    return [
        f"/api/reports/store-dashboard?companyId={COMPANY}",
        f"/api/reports/daily-store?companyId={COMPANY}",
        "/api/dashboard/operational-pulse",
        f"/api/comercial/invoices/page?companyId={COMPANY}&page=0&size=50",
        f"/api/comercial/pos-sales/summary?companyId={COMPANY}&from={today}&to={today}",
        f"/api/fiscal/iva-summary?companyId={COMPANY}&year={year}&month={month}",
        "/api/comercial/receivables/aging",
        "/api/finance/forecast",
        f"/api/fiscal/saft?companyId={COMPANY}&from={first}&to={today}",
    ]


def report_reader(token, deadline, results, lock):
    client = Client(token)
    paths = report_paths()
    timings, errors = {}, {}
    while time.time() < deadline:
        path = random.choice(paths)
        started = time.perf_counter()
        try:
            status, body = client.call(path)
        except (OSError, http.client.HTTPException) as error:
            status, body = 0, str(error)
            client = Client(token)
        name = path.split("?")[0]
        timings.setdefault(name, []).append((time.perf_counter() - started) * 1000)
        if status != 200:
            message = body.get("message") if isinstance(body, dict) else body
            key = f"{name} {status}: {str(message)[:120]}"
            errors[key] = errors.get(key, 0) + 1
        time.sleep(REPORT_THINK_SECONDS)
    with lock:
        for name, values in timings.items():
            results["reports"].setdefault(name, []).extend(values)
        for key, count in errors.items():
            results["report_errors"][key] = results["report_errors"].get(key, 0) + count


def prepare(admin):
    """Licença aceite, conta de tesouraria e o stock de todos os artigos da carga."""
    # Desde 2026-12-03 a API da empresa exige a licença aceite (403 sem ela). Numa base nova ninguém a
    # aceitou: o administrador aceita-a, como faria no desktop.
    terms = admin.call("/api/license/current")[1]
    if not terms.get("accepted"):
        code, body = admin.call("/api/license/accept", "POST", {
            "version": terms["version"], "sha256": terms["sha256"], "authorizedRepresentative": True,
            "declaration": "Aceite pelo administrador da base descartável do teste de carga."})
        if code not in (200, 201):
            sys.exit(f"Aceitar a licença falhou: {body}")

    account = admin.call(f"/api/finance/accounts?companyId={COMPANY}")[1][0]["id"]
    products = admin.call(f"/api/comercial/products?companyId={COMPANY}")[1]
    sellable = [p for p in products if p.get("stockTracked") and Decimal(str(p.get("unitPrice") or 0)) > 0]
    main_product = next(p for p in products if p["id"] == PRODUCT)
    pool = [main_product] + [p for p in sellable if p["id"] != PRODUCT][:POOL_SIZE - 1]
    if len(pool) < BASKET_SIZE + 1:
        sys.exit(f"Só há {len(pool)} artigos com stock para a carga; são precisos pelo menos {BASKET_SIZE + 1}.")
    for product in pool:
        code, body = admin.call("/api/inventory/adjustments", "POST",
                                {"companyId": COMPANY, "productId": product["id"], "warehouseId": WAREHOUSE,
                                 "countedQuantity": OPENING_STOCK, "reason": "Preparar teste de carga"})
        if code != 200:
            sys.exit(f"Ajuste de {product['name']} falhou: {body}")
    return account, main_product, pool


def subscribe_webhook(admin):
    code, body = admin.call("/api/integrations/webhooks", "POST",
                            {"url": WEBHOOK_URL, "events": ["invoice.issued"]})
    if code not in (200, 201):
        sys.exit(f"Criar o webhook falhou: {body}")
    print(f"Webhook {(body.get('subscription') or {}).get('id')} para {WEBHOOK_URL}")


def run_round(admin, token, scenario, round_number, posts, account, basket):
    operators = [f"{scenario[:3]}{round_number}x{i}" for i in range(posts)]
    for operator in operators:
        code, body = admin.call("/api/pos/sessions/open", "POST",
                                {"operator": operator, "openingBalance": 0, "companyId": COMPANY})
        if code != 200:
            sys.exit(f"Sessão de {operator} falhou: {body}")
    results = {"latencies": [], "ok": 0, "units": 0, "errors": {}, "reports": {}, "report_errors": {}}
    lock = threading.Lock()
    deadline = time.time() + SECONDS
    threads = [threading.Thread(target=seller, args=(token, o, account, basket, deadline, results, lock))
               for o in operators]
    if scenario == "relatorios":
        # Um gestor a abrir relatórios por cada 5 postos, no mínimo 2.
        threads += [threading.Thread(target=report_reader, args=(token, deadline, results, lock))
                    for _ in range(max(2, posts // 5))]
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join()
    return results


def print_round(posts, results):
    values = results["latencies"]
    failures = sum(results["errors"].values())
    p95 = percentile(values, 0.95)
    print(f"{posts:>6}  {results['ok']:>6}  {failures:>5}  {results['ok'] / SECONDS:>8.1f}  "
          f"{statistics.median(values):>6.0f}  {p95:>6.0f}  {percentile(values, 0.99):>6.0f}  {max(values):>6.0f}")
    for message, count in sorted(results["errors"].items(), key=lambda item: -item[1])[:4]:
        print(f"        {count}x {message}")
    healthy = failures == 0 and p95 <= MAX_P95_MS
    for name, timings in sorted(results["reports"].items()):
        report_p95 = percentile(timings, 0.95)
        print(f"        relatório {name}: {len(timings)} pedidos, p50 {statistics.median(timings):.0f} ms, "
              f"p95 {report_p95:.0f} ms, máx {max(timings):.0f} ms")
        healthy = healthy and report_p95 <= MAX_REPORT_P95_MS
    for message, count in sorted(results["report_errors"].items(), key=lambda item: -item[1])[:4]:
        print(f"        {count}x relatório {message}")
    return healthy and not results["report_errors"]


def main():
    unknown = [s for s in SCENARIOS if s not in ("mesmo", "varios", "relatorios", "webhooks")]
    if unknown:
        sys.exit(f"Cenário desconhecido: {', '.join(unknown)}")
    admin = Client()
    status, login = admin.call("/api/auth/login", "POST", {"username": "ana", "password": "password"})
    if status != 200:
        sys.exit(f"Login falhou: {login}")
    token = login["token"]
    admin = Client(token)
    account, main_product, pool = prepare(admin)
    pool_ids = {p["id"] for p in pool}

    healthy = True
    for scenario in SCENARIOS:
        if scenario == "webhooks":
            subscribe_webhook(admin)
        basket = basket_for(pool if scenario == "varios" else [main_product])
        print(f"\n== Cenário {scenario} ==")
        print("postos  vendas  erros  vendas/s  p50 ms  p95 ms  p99 ms  máx ms")
        before = stock(admin, pool_ids)
        total_ok, total_units = 0, 0
        for round_number, posts in enumerate(ROUNDS):
            results = run_round(admin, token, scenario, round_number, posts, account, basket)
            healthy = print_round(posts, results) and healthy
            total_ok += results["ok"]
            total_units += results["units"]
        after = stock(admin, pool_ids)
        print(f"Stock: {before} -> {after}; vendas aceites: {total_ok}; unidades: {total_units}; "
              f"diferença: {before - after}")
        if before - after != total_units:
            healthy = False
            print("FALHA: o stock não bate com as vendas aceites")
        # Lido pelo load-test.yml para conferir as entregas do webhook na base.
        print(f"VENDAS_{scenario.upper()}={total_ok}")
    print("RESULTADO:", "OK" if healthy else "FALHOU")
    sys.exit(0 if healthy else 1)


if __name__ == "__main__":
    main()
