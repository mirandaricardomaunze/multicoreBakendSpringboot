"""Dados de uma loja moçambicana normal, para a galeria visual (docs/GALERIA_VISUAL_SPEC.md).

Corre depois de `scripts/empresa-exemplo.py --volume`, que já põe nomes longos, valores altos e muito volume.
Este junta o que falta para os ecrãs parecerem uma loja a trabalhar: artigos com nomes normais em várias
categorias e taxas, alguns abaixo do mínimo, clientes com nomes curtos e longos, fornecedores, encomendas a
fornecedor pendentes, colaboradores e vendas POS com dinheiro, cartão e M-Pesa.

    python -I scripts/galeria-dados.py 8091

Escreve na base de dados e pode repetir-se. Usar só numa base de revisão, nunca em produção.
"""
import json
import sys
import unicodedata
import urllib.error
import urllib.request
from decimal import ROUND_HALF_UP, Decimal
import re


def _pom_version():
    """Versão do pom.xml: a mesma que o programa envia (X-Client-Version), para o servidor não a recusar."""
    import pathlib
    pom = (pathlib.Path(__file__).resolve().parent.parent / "pom.xml").read_text(encoding="utf-8")
    return re.search(r"<artifactId>multicore-parent</artifactId><version>([^<]+)</version>", pom).group(1)


CLIENT_VERSION = _pom_version()

CENT = Decimal("0.01")
BASE = f"http://127.0.0.1:{sys.argv[1] if len(sys.argv) > 1 else '8091'}"
COMPANY = 2
FAILED = []

# (sku, nome, categoria, taxa, preço, custo, stock inicial, mínimo)
PRODUCTS = [
    ("LJ-0001", "Arroz Tio Lucas 5 kg", "ALIMENT", "IVAEXMT", 545.00, 430.00, 180, 40),
    ("LJ-0002", "Farinha de Milho 10 kg", "ALIMENT", "IVAEXMT", 620.00, 495.00, 95, 30),
    ("LJ-0003", "Açúcar Castanho 2 kg", "ALIMENT", "IVAEXMT", 190.00, 150.00, 12, 25),
    ("LJ-0004", "Óleo de Girassol 1 L", "ALIMENT", "IVA16", 165.00, 128.00, 240, 50),
    ("LJ-0005", "Feijão Manteiga 1 kg", "ALIMENT", "IVAEXMT", 180.00, 139.00, 70, 20),
    ("LJ-0006", "Massa Esparguete 500 g", "ALIMENT", "IVA5", 72.00, 50.00, 310, 60),
    ("LJ-0007", "Leite UHT Gordo 1 L", "ALIMENT", "IVA5", 95.00, 74.00, 8, 36),
    ("LJ-0008", "Atum em Óleo 120 g", "MERCEAR", "IVA16", 115.00, 82.00, 160, 30),
    ("LJ-0009", "Sal Iodado 1 kg", "MERCEAR", "IVAEXMT", 35.00, 22.00, 400, 50),
    ("LJ-0010", "Tomate Pelado Lata 400 g", "MERCEAR", "IVA16", 88.00, 61.00, 0, 24),
    ("LJ-0011", "Água Mineral 1,5 L", "BEBIDAS", "IVA16", 45.00, 29.00, 600, 120),
    ("LJ-0012", "Refrigerante de Laranja 2 L", "BEBIDAS", "IVA16", 120.00, 86.00, 144, 48),
    ("LJ-0013", "Sumo de Manga 1 L", "BEBIDAS", "IVA16", 135.00, 98.00, 18, 24),
    ("LJ-0014", "Cerveja Lager 330 ml (grade 24)", "BEBIDAS", "IVA16", 1680.00, 1290.00, 35, 10),
    ("LJ-0015", "Café Moído 250 g", "BEBIDAS", "IVA16", 310.00, 228.00, 46, 12),
    ("LJ-0016", "Sabonete Glicerina 125 g", "HIGIENE", "IVA16", 55.00, 34.00, 220, 40),
    ("LJ-0017", "Pasta de Dentes 100 ml", "HIGIENE", "IVA16", 98.00, 66.00, 130, 30),
    ("LJ-0018", "Papel Higiénico (pack 10)", "HIGIENE", "IVA16", 260.00, 190.00, 64, 20),
    ("LJ-0019", "Champô Anticaspa 400 ml", "HIGIENE", "IVA16", 285.00, 205.00, 5, 12),
    ("LJ-0020", "Fraldas Bebé Tamanho M (pack 40)", "HIGIENE", "IVA16", 890.00, 660.00, 28, 10),
    ("LJ-0021", "Detergente em Pó 2 kg", "LIMPEZA", "IVA16", 345.00, 251.00, 88, 20),
    ("LJ-0022", "Lixívia 1 L", "LIMPEZA", "IVA16", 70.00, 45.00, 150, 30),
    ("LJ-0023", "Esfregão de Aço (pack 3)", "LIMPEZA", "IVA16", 60.00, 38.00, 0, 15),
    ("LJ-0024", "Sabão em Barra 800 g", "LIMPEZA", "IVA16", 110.00, 79.00, 205, 40),
    ("LJ-0025", "Pão de Forma Integral 600 g", "PADARIA", "IVA5", 125.00, 88.00, 30, 15),
    ("LJ-0026", "Bolo de Arroz (unidade)", "PADARIA", "IVA16", 40.00, 22.00, 60, 20),
    ("LJ-0027", "Pilhas Alcalinas AA (pack 4)", "OUTROS", "IVA16", 230.00, 160.00, 75, 15),
    ("LJ-0028", "Vela de Iluminação (caixa 6)", "OUTROS", "IVA16", 150.00, 101.00, 9, 20),
    ("LJ-0029", "Carvão Vegetal Saco 5 kg", "OUTROS", "IVA16", 275.00, 190.00, 110, 25),
    ("LJ-0030", "Gás Butano Recarga 11 kg", "OUTROS", "IVA16", 1450.00, 1180.00, 22, 8),
]

# (nome, NUIT, email, morada, prazo, limite de crédito)
CLIENTS = [
    ("Mercearia Chissano", "400200101", "geral@merceariachissano.co.mz", "Bairro do Jardim, Maputo", 15, 50000),
    ("Restaurante Costa do Sol", "400200102", "compras@costadosol.co.mz", "Av. Marginal 2500, Maputo", 30, 250000),
    ("Escola Secundária da Matola", "400200103", "secretaria@esmatola.edu.mz", "Matola Rio, Matola", 30, 120000),
    ("Hotel Polana Serena — Compras e Aprovisionamento", "400200104", "procurement@polana.co.mz",
     "Av. Julius Nyerere 1380, Maputo", 45, 900000),
    ("Farmácia Nova Vida", "400200105", "farmacianovavida@gmail.com", "Av. Eduardo Mondlane 870, Maputo", 15, 40000),
    ("Construções Machava & Filhos, Lda", "400200106", "contabilidade@machavafilhos.co.mz",
     "Estrada Nacional 4, km 12, Machava", 60, 1500000),
    ("Padaria Estrela", "400200107", "padaria.estrela@gmail.com", "Mercado Xipamanine, Maputo", 7, 20000),
    ("ONG Mãos Unidas pela Educação Rural de Gaza", "400200108", "logistica@maosunidas.org.mz",
     "Rua da Resistência 45, Xai-Xai", 30, 300000),
    ("Supermercado Bom Preço", "400200109", "encomendas@bompreco.co.mz", "Av. de Moçambique 4100, Maputo", 30, 600000),
    ("Clínica Sorriso", "400200110", "admin@clinicasorriso.co.mz", "Rua de Kassuende 120, Maputo", 30, 80000),
    ("Transportes Ndlovu", "400200111", "frota@ndlovu.co.mz", "Zona Industrial da Beira", 30, 200000),
    ("Cantina Universitária UEM", "400200112", "cantina@uem.mz", "Campus Principal, Maputo", 45, 400000),
]

SUPPLIERS = [
    ("Distribuidora Grossista do Sul, Lda", "400300201", "vendas@grossistasul.co.mz", "Machava, Matola", "Sr. Tembe"),
    ("Moçambique Bebidas, S.A.", "400300202", "comercial@mzbebidas.co.mz", "Av. de Angola, Maputo", "Dra. Cossa"),
    ("Higiene & Lar Importações", "400300203", "pedidos@higienelar.co.mz", "Zona Industrial da Beira", "Sr. Mussa"),
    ("Panificadora Central", "400300204", "geral@panificadora.co.mz", "Bairro Malhangalene, Maputo", "Sra. Nhaca"),
]

# (número, nome, departamento, perfil no sistema, salário, admissão)
EMPLOYEES = [
    ("MZ-101", "Celeste Mabunda", "Loja", "SELLER", 12500, "2023-03-01"),
    ("MZ-102", "Hélder Sitoe", "Loja", "SELLER", 12500, "2024-01-15"),
    ("MZ-103", "Joana Macuácua", "Loja", "EMPLOYEE", 10200, "2022-07-11"),
    ("MZ-104", "Armando Cumbe", "Armazém", "EMPLOYEE", 16800, "2021-09-01"),
    ("MZ-105", "Rosa Nhantumbo", "Armazém", "EMPLOYEE", 9800, "2024-06-03"),
    ("MZ-106", "Edson Matsinhe", "Comercial", "SELLER", 18500, "2022-02-14"),
    ("MZ-107", "Lurdes Chongo", "Financeiro", "EMPLOYEE", 26500, "2020-11-02"),
    ("MZ-108", "Benedito Langa", "Administração", "MANAGER", 48000, "2019-05-20"),
    ("MZ-109", "Fátima Bila", "Comercial", "SELLER", 15200, "2025-02-03"),
    ("MZ-110", "Orlando Massingue", "Logística", "EMPLOYEE", 13900, "2023-10-09"),
]


WALK_IN = ["Consumidor Final", "Sr. Abílio Mucavele", "Consumidor Final", "Dona Teresa Mondlane",
           "Consumidor Final", "Carlos Muianga"]


def call(path, token=None, method="GET", body=None):
    request = urllib.request.Request(BASE + path, method=method)
    request.add_header("Content-Type", "application/json")
    if token:
        request.add_header("Authorization", "Bearer " + token)
        request.add_header("X-Company-Id", str(COMPANY))
        request.add_header("X-Client-Version", CLIENT_VERSION)
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(request, data, timeout=60) as response:
            raw = response.read().decode("utf-8", "replace")
            return response.status, (json.loads(raw) if raw.strip() else None)
    except urllib.error.HTTPError as error:
        raw = error.read().decode("utf-8", "replace")
        try:
            return error.code, json.loads(raw)
        except ValueError:
            return error.code, raw


def must(result, what):
    code, body = result
    if code not in (200, 201):
        raise SystemExit(f"PAROU em {what}: {code} {str(body)[:400]}")
    return body


def attempt(result, what):
    """Gallery data is best effort: a refused step is reported, the rest carries on."""
    code, body = result
    if code not in (200, 201):
        FAILED.append(f"{what}: {code} {str(body)[:200]}")
        return None
    return body


def seed_products(token, warehouse, categories, rates):
    existing = {p["sku"]: p for p in must(call(f"/api/comercial/products?companyId={COMPANY}", token), "artigos")}
    products = []
    for sku, name, category, rate, price, cost, quantity, minimum in PRODUCTS:
        product = existing.get(sku)
        if product is None:
            product = attempt(call("/api/comercial/products", token, "POST", {
                "sku": sku, "reference": sku.replace("LJ", "LJR"), "barcode": "560" + sku[-4:].rjust(10, "0"),
                "name": name, "unitPrice": price, "purchasePrice": cost, "minStock": minimum, "unitsPerBox": 1,
                "categoryId": categories[category], "saleType": "UNIT", "stockTracked": True,
                "taxRateId": rates[rate]}), f"artigo {sku}")
            if product is None:
                continue
            if quantity > 0:
                attempt(call("/api/inventory/adjustments", token, "POST", {
                    "companyId": COMPANY, "productId": product["id"], "warehouseId": warehouse,
                    "countedQuantity": quantity, "reason": "Inventário de abertura da loja",
                    "idempotencyKey": f"galeria-{sku}"}), f"stock {sku}")
        products.append((product, rate))
    return products


def seed_clients(token):
    existing = {c.get("taxId"): c for c in must(call(f"/api/comercial/clients?companyId={COMPANY}", token), "clientes")}
    clients = []
    for name, tax_id, email, address, terms, limit in CLIENTS:
        client = existing.get(tax_id) or attempt(call("/api/comercial/clients", token, "POST", {
            "name": name, "taxId": tax_id, "email": email, "address": address,
            "paymentTermsDays": terms, "creditLimit": limit}), f"cliente {name}")
        if client:
            clients.append(client)
    return clients


def seed_suppliers(token):
    existing = {s.get("taxId"): s for s in must(call(f"/api/purchases/suppliers?companyId={COMPANY}", token), "fornecedores")}
    suppliers = []
    for name, tax_id, email, address, contact in SUPPLIERS:
        supplier = existing.get(tax_id) or attempt(call("/api/purchases/suppliers", token, "POST", {
            "name": name, "taxId": tax_id, "email": email, "address": address, "contactPerson": contact,
            "companyId": COMPANY}), f"fornecedor {name}")
        if supplier:
            suppliers.append(supplier)
    return suppliers


def seed_employees(token):
    existing = {e.get("employeeNumber") for e in must(call("/api/hr/employees", token), "colaboradores")}
    for number, name, department, role, salary, hired in EMPLOYEES:
        if number in existing:
            continue
        first, last = name.lower().split()[0], name.lower().split()[-1]
        plain = unicodedata.normalize("NFKD", f"{first}.{last}").encode("ascii", "ignore").decode()
        email = f"{plain}@multicore.co.mz"
        attempt(call("/api/hr/employees", token, "POST", {
            "employeeNumber": number, "name": name, "email": email, "dependentsCount": 1,
            "department": department, "role": role, "baseSalary": salary, "hireDate": hired}),
            f"colaborador {number}")


def tax_fraction(code):
    return {"IVA16": 0.16, "IVA5": 0.05, "IVAEXMT": 0.0}[code]


def purchase_orders(token, suppliers, products, warehouse):
    for index, supplier in enumerate(suppliers):
        lines = [{"productId": products[(index * 5 + k) % len(products)][0]["id"], "quantity": 24 + 12 * k,
                  "unitPrice": products[(index * 5 + k) % len(products)][0]["purchasePrice"],
                  "taxRate": tax_fraction(products[(index * 5 + k) % len(products)][1])} for k in range(3)]
        attempt(call("/api/purchases/orders", token, "POST", {
            "supplierId": supplier["id"], "warehouseId": warehouse, "companyId": COMPANY,
            "expectedDate": "2026-12-10", "notes": "Reposição semanal", "lines": lines}), f"encomenda {supplier['name']}")


def commercial(token, clients, products, warehouse, account):
    for index, client in enumerate(clients):
        lines = [{"productId": products[(index * 3 + k) % len(products)][0]["id"], "quantity": 2 + k * 3,
                  "taxRate": tax_fraction(products[(index * 3 + k) % len(products)][1]),
                  "discountPercentage": 5 if index % 4 == 0 else 0} for k in range(2 + index % 3)]
        invoice = attempt(call("/api/comercial/invoices", token, "POST", {
            "clientId": client["id"], "companyId": COMPANY, "warehouseId": warehouse, "lines": lines}),
            f"fatura {client['name']}")
        if invoice and index % 3 == 0:
            attempt(call("/api/comercial/receipts", token, "POST", {
                "invoiceId": invoice["id"], "treasuryAccountId": account, "paymentMethod": "TRANSFER",
                "amountPaid": invoice["totalAmount"]}), "recibo")
        if index % 2 == 1:
            quotation = attempt(call("/api/comercial/quotations", token, "POST", {
                "clientId": client["id"], "companyId": COMPANY, "warehouseId": warehouse, "validityDays": 15,
                "paymentTerms": "30 dias", "deliveryDays": 3,
                "lines": [{"productId": products[(index + k) % len(products)][0]["id"], "quantity": 10,
                           "discountPercentage": 0} for k in range(3)]}), "cotação")
            if quotation and index % 4 == 1:
                attempt(call(f"/api/comercial/quotations/{quotation['id']}/send", token, "POST", {}), "enviar cotação")


def pos_sales(token, products, warehouse, account, clients):
    operator = "ana"
    active = call(f"/api/pos/sessions/active?operator={operator}&companyId={COMPANY}", token)[1]
    if not active:
        attempt(call("/api/pos/sessions/open", token, "POST", {
            "operator": operator, "openingBalance": 3000, "companyId": COMPANY}), "abrir caixa")
    methods = ["CASH", "CASH", "CARD", "MPESA", "CASH", "EMOLA"]
    for index in range(45):
        picked = [products[(index * 7 + k) % len(products)] for k in range(1 + index % 4)]
        picked = [p for p in picked if p[0].get("id")]
        payload = {
            "operator": operator, "companyId": COMPANY, "warehouseId": warehouse, "treasuryAccountId": account,
            "lines": [{"productId": p[0]["id"], "quantity": 1 + (index + k) % 3, "discountPercentage": 0}
                      for k, p in enumerate(picked)]}
        if index % 9 == 0 and clients:
            payload["clientId"] = clients[index % len(clients)]["id"]
        else:
            payload["walkInName"] = WALK_IN[index % len(WALK_IN)]
        method = methods[index % len(methods)]
        if method != "CASH":
            due = sum((Decimal(str(p[0]["unitPrice"])) * line["quantity"]
                       * (1 + Decimal(str(tax_fraction(p[1]))))).quantize(CENT, ROUND_HALF_UP)
                      for p, line in zip(picked, payload["lines"]))
            payload["payments"] = [{"method": method, "amount": float(due), "treasuryAccountId": account,
                                    "reference": f"GAL{index:05d}", "idempotencyKey": f"galeria-pos-{index}"}]
        attempt(call("/api/pos/checkout", token, "POST", payload), f"venda POS {index} ({method})")


def main():
    token = must(call("/api/auth/login", None, "POST", {"username": "ana", "password": "password"}), "login")["token"]
    warehouse = must(call(f"/api/inventory/warehouses?companyId={COMPANY}", token), "armazéns")[0]["id"]
    account = must(call(f"/api/finance/accounts?companyId={COMPANY}", token), "contas")[0]["id"]
    rates = {r["code"]: r["id"] for r in must(call("/api/fiscal/tax-rates", token), "taxas")}
    categories = {c["code"]: c["id"] for c in must(call(f"/api/product-categories?companyId={COMPANY}", token), "categorias")}

    products = seed_products(token, warehouse, categories, rates)
    clients = seed_clients(token)
    suppliers = seed_suppliers(token)
    seed_employees(token)
    purchase_orders(token, suppliers, products, warehouse)
    commercial(token, clients, products, warehouse, account)
    pos_sales(token, products, warehouse, account, clients)

    print(f"{len(products)} artigos, {len(clients)} clientes, {len(suppliers)} fornecedores")
    print(f"{len(FAILED)} passo(s) recusado(s)")
    for failure in FAILED:
        print("  RECUSADO", failure)


if __name__ == "__main__":
    main()
