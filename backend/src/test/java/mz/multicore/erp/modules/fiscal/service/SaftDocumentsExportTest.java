package mz.multicore.erp.modules.fiscal.service;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.comercial.model.CreditNote;
import mz.multicore.erp.modules.comercial.model.CreditNoteLine;
import mz.multicore.erp.modules.comercial.model.CreditNoteReason;
import mz.multicore.erp.modules.comercial.model.DebitNote;
import mz.multicore.erp.modules.comercial.model.DebitNoteLine;
import mz.multicore.erp.modules.comercial.model.DebitNoteReason;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.InvoiceLine;
import mz.multicore.erp.modules.comercial.model.InvoiceStatus;
import mz.multicore.erp.modules.comercial.model.NoteStatus;
import mz.multicore.erp.modules.comercial.model.Product;
import mz.multicore.erp.modules.comercial.model.Receipt;
import mz.multicore.erp.modules.comercial.repository.CreditNoteRepository;
import mz.multicore.erp.modules.comercial.repository.DebitNoteRepository;
import mz.multicore.erp.modules.comercial.repository.InvoiceRepository;
import mz.multicore.erp.modules.comercial.repository.ReceiptRepository;
import mz.multicore.erp.modules.comercial.service.InvoiceLookup;
import mz.multicore.erp.modules.comercial.service.InvoiceNoteLookup;
import mz.multicore.erp.modules.comercial.service.ReceiptLookup;
import mz.multicore.erp.modules.comercial.service.WalkInClientProvider;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.company.repository.CompanyRepository;
import mz.multicore.erp.modules.company.service.CompanyLookup;
import mz.multicore.erp.modules.fiscal.dto.FiscalSalesExportDTO;
import mz.multicore.erp.modules.fiscal.model.TaxRate;
import mz.multicore.erp.modules.fiscal.model.TaxType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Covers SF-18..SF-26: notes, receipts, net line amounts, VAT classes, order, products and Consumidor Final. */
class SaftDocumentsExportTest {

    private static final Long COMPANY = 7L;
    private static final LocalDateTime JUNE = LocalDateTime.of(2026, 6, 10, 9, 0);
    private static final LocalDate FROM = LocalDate.of(2026, 6, 1);
    private static final LocalDate TO = LocalDate.of(2026, 6, 30);

    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final CreditNoteRepository creditNotes = mock(CreditNoteRepository.class);
    private final DebitNoteRepository debitNotes = mock(DebitNoteRepository.class);
    private final ReceiptRepository receipts = mock(ReceiptRepository.class);
    private final Client client = client(42L, "Cliente Teste", "100200300");
    private FiscalSalesExportService service;

    @BeforeEach
    void setUp() {
        CompanyRepository companies = mock(CompanyRepository.class);
        Company company = new Company();
        company.setId(COMPANY);
        company.setName("Loja Central");
        company.setTaxId("400123456");
        when(companies.findById(COMPANY)).thenReturn(Optional.of(company));
        service = new FiscalSalesExportService(new InvoiceLookup(invoices), new InvoiceNoteLookup(creditNotes, debitNotes),
                new ReceiptLookup(receipts), new CompanyLookup(companies));
        CurrentUserContext.setCurrentUser("admin", "ADMIN");
        CurrentUserContext.setCurrentCompanyId(COMPANY);
    }

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    // SF-18: line amounts are without VAT and add up to the document's NetTotal.
    @Test
    void sf18_lineAmountIsNetOfVat() throws Exception {
        Invoice inv = invoice("FT-1", product("P1", "Arroz", standard()), "3", "100.00", "10", "0.16");
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(inv));

        Element line = first(entries(export()).get(0), "Line");

        assertThat(text(line, "CreditAmount")).isEqualTo("270.00"); // 3 x 100 - 10%
        assertThat(text(line, "TaxCode")).isEqualTo("NOR");
        assertThat(text(line, "TaxPercentage")).isEqualTo("16.00");
        assertThat(text(first(entries(export()).get(0), "DocumentTotals"), "NetTotal")).isEqualTo("270.00");
    }

    // SF-19 / SF-20: an approved credit note is a debit, a debit note a credit; both refer to their invoice.
    @Test
    void sf19_20_notesAreInTheFileAndInTheTotals() throws Exception {
        Invoice inv = invoice("FT-1", product("P1", "Arroz", standard()), "1", "1000.00", "0", "0.16");
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(inv));
        when(creditNotes.findByCompanyId(COMPANY)).thenReturn(List.of(creditNote("NC-1", NoteStatus.APPROVED, inv, "200.00")));
        when(debitNotes.findByCompanyId(COMPANY)).thenReturn(List.of(debitNote("ND-1", NoteStatus.APPROVED, inv, "50.00")));

        FiscalSalesExportDTO dto = service.exportSales(COMPANY, FROM, TO);
        Document xml = parse(dto.xml());
        Element sales = (Element) xml.getElementsByTagName("SalesInvoices").item(0);

        assertThat(text(sales, "NumberOfEntries")).isEqualTo("3");
        assertThat(text(sales, "TotalCredit")).isEqualTo("1050.00");
        assertThat(text(sales, "TotalDebit")).isEqualTo("200.00");
        Element nc = byNumber(xml, "NC-1");
        assertThat(text(nc, "InvoiceType")).isEqualTo("NC");
        assertThat(text(first(nc, "Line"), "DebitAmount")).isEqualTo("200.00");
        assertThat(text(nc, "Reference")).isEqualTo("FT-1");
        assertThat(text(nc, "Reason")).isEqualTo("Devolução de mercadoria");
        Element nd = byNumber(xml, "ND-1");
        assertThat(text(nd, "InvoiceType")).isEqualTo("ND");
        assertThat(text(first(nd, "Line"), "CreditAmount")).isEqualTo("50.00");
        assertThat(dto.totalNet()).isEqualByComparingTo("850.00");
        assertThat(dto.totalGross()).isEqualByComparingTo("986.00");
        assertThat(dto.numberOfCreditNotes()).isEqualTo(1);
        assertThat(dto.numberOfDebitNotes()).isEqualTo(1);
    }

    // SF-21: notes awaiting approval are not issued; a rejected one keeps its number as voided and counts for nothing.
    @Test
    void sf21_pendingNotesOutRejectedVoided() throws Exception {
        Invoice inv = invoice("FT-1", product("P1", "Arroz", standard()), "1", "1000.00", "0", "0.16");
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(inv));
        when(creditNotes.findByCompanyId(COMPANY)).thenReturn(List.of(
                creditNote("NC-1", NoteStatus.PENDING_APPROVAL, inv, "200.00"),
                creditNote("NC-2", NoteStatus.REJECTED, inv, "300.00")));

        Document xml = parse(service.exportSales(COMPANY, FROM, TO).xml());

        assertThat(byNumber(xml, "NC-1")).isNull();
        assertThat(text(byNumber(xml, "NC-2"), "InvoiceStatus")).isEqualTo("A");
        assertThat(text((Element) xml.getElementsByTagName("SalesInvoices").item(0), "TotalDebit")).isEqualTo("0.00");
    }

    // SF-22: receipts go to Payments; a cancelled one is voided and left out of the total.
    @Test
    void sf22_receiptsInPayments() throws Exception {
        Invoice inv = invoice("FT-1", product("P1", "Arroz", standard()), "1", "1000.00", "0", "0.16");
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(inv));
        when(receipts.findByCompanyId(COMPANY)).thenReturn(List.of(
                receipt("RC-1", inv, "1160.00", "CASH", "COMPLETED"), receipt("RC-2", inv, "500.00", "BANK_TRANSFER", "CANCELLED")));

        FiscalSalesExportDTO dto = service.exportSales(COMPANY, FROM, TO);
        Element payments = (Element) parse(dto.xml()).getElementsByTagName("Payments").item(0);

        assertThat(text(payments, "NumberOfEntries")).isEqualTo("2");
        assertThat(text(payments, "TotalCredit")).isEqualTo("1160.00");
        NodeList list = payments.getElementsByTagName("Payment");
        assertThat(text((Element) list.item(0), "PaymentMechanism")).isEqualTo("NU");
        assertThat(text((Element) list.item(0), "OriginatingON")).isEqualTo("FT-1");
        assertThat(text((Element) list.item(1), "PaymentStatus")).isEqualTo("A");
        assertThat(dto.numberOfReceipts()).isEqualTo(2);
    }

    // SF-23: a 0% line carries its legal reason; exempt and zero-rated are separate entries of the tax table.
    @Test
    void sf23_exemptAndZeroRatedLines() throws Exception {
        TaxRate exempt = rate(TaxType.IVA_EXEMPT, "Isento", "CIVA, art. 9");
        TaxRate zero = rate(TaxType.IVA_ZERO, "Taxa zero", "CIVA, art. 13");
        Invoice a = invoice("FT-1", product("P1", "Consulta", exempt), "1", "500.00", "0", "0");
        Invoice b = invoice("FT-2", product("P2", "Exportação", zero), "1", "800.00", "0", "0");
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(a, b));

        Document xml = parse(service.exportSales(COMPANY, FROM, TO).xml());

        Element exemptLine = first(byNumber(xml, "FT-1"), "Line");
        assertThat(text(exemptLine, "TaxCode")).isEqualTo("ISE");
        assertThat(text(exemptLine, "TaxExemptionReason")).isEqualTo("CIVA, art. 9");
        assertThat(text(first(byNumber(xml, "FT-2"), "Line"), "TaxCode")).isEqualTo("ZER");
        NodeList table = xml.getElementsByTagName("TaxTableEntry");
        assertThat(table.getLength()).isEqualTo(2);
        assertThat(text((Element) table.item(0), "Description")).isEqualTo("Taxa zero");
        assertThat(text((Element) table.item(1), "Description")).isEqualTo("Isento");
    }

    // SF-24: documents in natural number order.
    @Test
    void sf24_naturalNumberOrder() throws Exception {
        Product p = product("P1", "Arroz", standard());
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(
                invoice("FT-2026/10", p, "1", "10.00", "0", "0.16"), invoice("FT-2026/2", p, "1", "10.00", "0", "0.16")));

        List<Element> entries = entries(export());

        assertThat(text(entries.get(0), "InvoiceNo")).isEqualTo("FT-2026/2");
        assertThat(text(entries.get(1), "InvoiceNo")).isEqualTo("FT-2026/10");
    }

    // SF-25: the products used go to the master files; a service (no stock) is type S.
    @Test
    void sf25_productMasterFile() throws Exception {
        Product service = product("SERV-1", "Instalação", standard());
        service.setStockTracked(false);
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(invoice("FT-1", service, "1", "10.00", "0", "0.16")));

        Element product = (Element) export().getElementsByTagName("Product").item(0);

        assertThat(text(product, "ProductCode")).isEqualTo("SERV-1");
        assertThat(text(product, "ProductDescription")).isEqualTo("Instalação");
        assertThat(text(product, "ProductType")).isEqualTo("S");
    }

    // SF-26: Consumidor Final goes out without the placeholder NUIT.
    @Test
    void sf26_walkInCustomerWithoutPlaceholderNuit() throws Exception {
        Invoice inv = invoice("FT-1", product("P1", "Arroz", standard()), "1", "10.00", "0", "0.16");
        inv.setClient(client(1L, WalkInClientProvider.WALK_IN_NAME, WalkInClientProvider.WALK_IN_TAX_ID));
        when(invoices.findByCompanyId(COMPANY)).thenReturn(List.of(inv));

        Element customer = (Element) export().getElementsByTagName("Customer").item(0);

        assertThat(text(customer, "CompanyName")).isEqualTo("Consumidor Final");
        assertThat(text(customer, "TaxRegistrationNumber")).isEmpty();
    }

    // ── Helpers ──

    private Document export() throws Exception {
        return parse(service.exportSales(COMPANY, FROM, TO).xml());
    }

    private Invoice invoice(String number, Product product, String qty, String price, String discount, String rate) {
        InvoiceLine line = new InvoiceLine();
        line.setProduct(product);
        line.setQuantity(new BigDecimal(qty));
        line.setUnitPrice(new BigDecimal(price));
        line.setDiscountPercentage(new BigDecimal(discount));
        line.setTaxRate(new BigDecimal(rate));
        var amounts = mz.multicore.erp.architecture.pricing.LineCalculator.compute(
                line.getUnitPrice(), line.getQuantity(), line.getDiscountPercentage(), line.getTaxRate());
        line.setLineTotal(amounts.total());
        Invoice inv = new Invoice();
        inv.setInvoiceNumber(number);
        inv.setStatus(InvoiceStatus.APPROVED);
        inv.setCreatedAt(JUNE);
        inv.setClient(client);
        inv.setTotalBeforeTax(amounts.net().setScale(2));
        inv.setTaxAmount(amounts.tax().setScale(2, java.math.RoundingMode.HALF_UP));
        inv.setTotalAmount(amounts.total());
        inv.setLines(new ArrayList<>(List.of(line)));
        line.setInvoice(inv);
        return inv;
    }

    private CreditNote creditNote(String number, NoteStatus status, Invoice inv, String net) {
        InvoiceLine sold = inv.getLines().get(0);
        CreditNoteLine line = new CreditNoteLine();
        line.setProduct(sold.getProduct());
        line.setInvoiceLine(sold);
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal(net));
        line.setTaxRate(sold.getTaxRate());
        line.setLineTotal(new BigDecimal(net).multiply(new BigDecimal("1.16")));
        CreditNote note = new CreditNote();
        note.setNoteNumber(number);
        note.setStatus(status);
        note.setIssueDate(JUNE.plusDays(1));
        note.setClient(client);
        note.setInvoice(inv);
        note.setReason(CreditNoteReason.RETURN);
        note.setTotalBeforeTax(new BigDecimal(net));
        note.setTaxAmount(new BigDecimal(net).multiply(new BigDecimal("0.16")).setScale(2));
        note.setTotalAmount(note.getTotalBeforeTax().add(note.getTaxAmount()));
        note.setLines(new ArrayList<>(List.of(line)));
        return note;
    }

    private DebitNote debitNote(String number, NoteStatus status, Invoice inv, String net) {
        DebitNoteLine line = new DebitNoteLine();
        line.setDescription("Portes");
        line.setAmount(new BigDecimal(net));
        line.setTaxRate(new BigDecimal("0.16"));
        line.setLineTotal(new BigDecimal(net).multiply(new BigDecimal("1.16")));
        DebitNote note = new DebitNote();
        note.setNoteNumber(number);
        note.setStatus(status);
        note.setIssueDate(JUNE.plusDays(2));
        note.setClient(client);
        note.setInvoice(inv);
        note.setReason(DebitNoteReason.FREIGHT);
        note.setTotalBeforeTax(new BigDecimal(net));
        note.setTaxAmount(new BigDecimal(net).multiply(new BigDecimal("0.16")).setScale(2));
        note.setTotalAmount(note.getTotalBeforeTax().add(note.getTaxAmount()));
        note.setLines(new ArrayList<>(List.of(line)));
        return note;
    }

    private Receipt receipt(String number, Invoice inv, String amount, String method, String status) {
        Receipt r = new Receipt();
        r.setReceiptNumber(number);
        r.setInvoice(inv);
        r.setAmountPaid(new BigDecimal(amount));
        r.setPaymentMethod(method);
        r.setStatus(status);
        r.setReceiptDate(JUNE.plusDays(3));
        return r;
    }

    private static Product product(String sku, String name, TaxRate rate) {
        Product p = new Product();
        p.setSku(sku);
        p.setName(name);
        p.setTaxRate(rate);
        return p;
    }

    private static TaxRate standard() {
        return rate(TaxType.IVA_STANDARD, "IVA Normal (16%)", null);
    }

    private static TaxRate rate(TaxType type, String name, String legalBasis) {
        TaxRate r = new TaxRate();
        r.setType(type);
        r.setName(name);
        r.setLegalBasis(legalBasis);
        return r;
    }

    private static Client client(Long id, String name, String taxId) {
        Client c = new Client();
        c.setId(id);
        c.setName(name);
        c.setTaxId(taxId);
        return c;
    }

    private static Document parse(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private static List<Element> entries(Document xml) {
        NodeList list = xml.getElementsByTagName("Invoice");
        List<Element> out = new ArrayList<>();
        for (int i = 0; i < list.getLength(); i++) out.add((Element) list.item(i));
        return out;
    }

    private static Element byNumber(Document xml, String number) {
        return entries(xml).stream().filter(e -> number.equals(text(e, "InvoiceNo"))).findFirst().orElse(null);
    }

    private static Element first(Element parent, String tag) {
        return (Element) parent.getElementsByTagName(tag).item(0);
    }

    private static String text(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        return list.getLength() == 0 ? null : list.item(0).getTextContent();
    }
}
