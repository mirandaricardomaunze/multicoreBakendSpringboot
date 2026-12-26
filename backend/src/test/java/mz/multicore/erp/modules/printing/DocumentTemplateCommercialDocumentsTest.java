package mz.multicore.erp.modules.printing;

import com.lowagie.text.Element;
import com.lowagie.text.Image;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfReader;
import mz.multicore.erp.modules.comercial.dto.CustomerStatementDTO;
import mz.multicore.erp.modules.comercial.dto.CustomerStatementLineDTO;
import mz.multicore.erp.modules.comercial.dto.DebtCollectionNoticeDTO;
import mz.multicore.erp.modules.comercial.dto.OverdueInvoiceItemDTO;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideLine;
import mz.multicore.erp.modules.comercial.model.Invoice;
import mz.multicore.erp.modules.comercial.model.Order;
import mz.multicore.erp.modules.comercial.model.OrderLine;
import mz.multicore.erp.modules.comercial.model.Quotation;
import mz.multicore.erp.modules.comercial.model.QuotationLine;
import mz.multicore.erp.modules.comercial.model.QuotationStatus;
import mz.multicore.erp.modules.comercial.service.CreditRiskService;
import mz.multicore.erp.modules.comercial.service.CustomerStatementService;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.customorders.dto.CustomOrderDTO;
import mz.multicore.erp.modules.customorders.dto.CustomOrderLineDTO;
import mz.multicore.erp.modules.customorders.model.DeliveryMode;
import mz.multicore.erp.modules.customorders.service.CustomOrderService;
import mz.multicore.erp.modules.company.service.CompanyService;
import mz.multicore.erp.modules.documents.dto.DocumentBankAccountDTO;
import mz.multicore.erp.modules.documents.dto.DocumentColumnsDTO;
import mz.multicore.erp.modules.documents.dto.DocumentTemplateDTO;
import mz.multicore.erp.modules.documents.model.DocumentLogoPosition;
import mz.multicore.erp.modules.documents.model.DocumentType;
import mz.multicore.erp.modules.documents.service.DocumentConfigService;
import mz.multicore.erp.modules.inventory.repository.ProductBatchRepository;
import mz.multicore.erp.modules.inventory.service.ProductBatchLookup;
import mz.multicore.erp.modules.pickup.dto.PickupAccountDTO;
import mz.multicore.erp.modules.pickup.dto.PickupAccountSummaryDTO;
import mz.multicore.erp.modules.pickup.model.MaterialPickup;
import mz.multicore.erp.modules.pickup.service.PickupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static mz.multicore.erp.modules.printing.FiscalDocumentFixtures.company;
import static mz.multicore.erp.modules.printing.FiscalDocumentFixtures.client;
import static mz.multicore.erp.modules.printing.FiscalDocumentFixtures.extract;
import static mz.multicore.erp.modules.printing.FiscalDocumentFixtures.invoice;
import static mz.multicore.erp.modules.printing.FiscalDocumentFixtures.product;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MODELOS_DOCUMENTO_SPEC §3.5: the non-fiscal commercial documents the customer receives use the company
 * template ({@code DocumentConfigService.getTemplate(empresa, COMMERCIAL)}).
 *
 * <p>DT-07: A4 order and A4 quotation: colour and logo in the issuer block, notes and bank accounts in the closing.
 * <p>DT-08: customer statement and collection letter: template header and closing.
 * <p>DT-09: delivery notes, LV receipt and order sheet: template header only.
 * <p>DT-10: with no saved template they come out as before; the text does not change between templates.
 */
class DocumentTemplateCommercialDocumentsTest {

    /** #CC0000 = (0.8, 0, 0): contrast 5.9:1 against white, accepted by DT-01. */
    private static final String ACCENT_FILL = "0.8 0 0 rg";
    private static final String NOTES = "Mercadoria viaja por conta e risco do comprador.";
    private static final String BANK_LINE =
            "BCI · Titular: Empresa Moçambique Lda · NIB/IBAN: MZ59 0008 0000 1234 5678 9012 3";
    private static final DocumentTemplateDTO TEMPLATE = new DocumentTemplateDTO("#CC0000", DocumentLogoPosition.LEFT,
            NOTES, List.of(new DocumentBankAccountDTO("BCI", "Empresa Moçambique Lda",
                    "MZ59 0008 0000 1234 5678 9012 3")), true);

    private final LineRowMapper lineRowMapper = new LineRowMapper(new ProductBatchLookup(mock(ProductBatchRepository.class)));
    private final DocumentConfigService config = mock(DocumentConfigService.class);

    @BeforeEach
    void setUp() {
        when(config.getTemplate(1L, DocumentType.COMMERCIAL)).thenReturn(TEMPLATE);
        when(config.getColumns(eq(1L), eq(DocumentType.COMMERCIAL))).thenReturn(DocumentColumnsDTO.all());
    }

    @Test
    void dt07_encomendaA4_usaCorLogotipoNotasEContasDoModelo() throws Exception {
        byte[] pdf = new OrderA4Renderer(lineRowMapper, config).render(order(withLogo(company())));

        assertTemplatedWithClosing(pdf);
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt07_cotacaoA4_usaCorLogotipoNotasEContasDoModelo() throws Exception {
        byte[] pdf = new QuotationA4Renderer(lineRowMapper, config).render(quotation(withLogo(company())));

        assertTemplatedWithClosing(pdf);
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt07_cabecalhoComercial_colocaLogotipoNaPosicaoDoModelo() {
        Company company = withLogo(company());

        PdfPTable right = CommercialA4Header.build(company, templateAt(DocumentLogoPosition.RIGHT),
                "ENCOMENDA", "N.º EC 1", "Estado: Pendente");
        assertEquals(1, right.getRows().size());
        assertFalse(firstElement(right.getRow(0).getCells()[0]) instanceof Image);
        assertInstanceOf(Image.class, firstElement(right.getRow(0).getCells()[1]));

        PdfPTable center = CommercialA4Header.build(company, templateAt(DocumentLogoPosition.CENTER),
                "COTAÇÃO", "N.º CT 1", "Estado: Enviada");
        assertEquals(2, center.getRows().size(), "Logótipo centrado numa linha própria");
        assertEquals(2, center.getRow(0).getCells()[0].getColspan());
        assertInstanceOf(Image.class, firstElement(center.getRow(0).getCells()[0]));
    }

    @Test
    void dt08_extractoDoCliente_usaCabecalhoEFechoDoModelo() throws Exception {
        CustomerStatementService statements = mock(CustomerStatementService.class);
        CompanyService companies = mock(CompanyService.class);
        when(companies.getCompanyById(1L)).thenReturn(withLogo(company()));
        when(statements.getStatement(7L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)))
                .thenReturn(statement());

        byte[] pdf = new CustomerStatementPrintService(statements, companies, config)
                .render(1L, 7L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        assertTemplatedWithClosing(pdf);
        assertTrue(text(pdf).contains("TERMO DE CIRCULARIZAÇÃO"), "Conteúdo do extracto alterado");
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt08_cartaDeCobranca_usaCabecalhoEFechoDoModelo() throws Exception {
        CreditRiskService creditRisk = mock(CreditRiskService.class);
        CompanyService companies = mock(CompanyService.class);
        when(companies.getCompanyById(1L)).thenReturn(withLogo(company()));
        when(creditRisk.getDebtCollectionNotice(7L, LocalDate.of(2026, 11, 1))).thenReturn(notice());

        byte[] pdf = new DebtCollectionNoticePrintService(creditRisk, companies, config)
                .render(1L, 7L, LocalDate.of(2026, 11, 1));

        assertTemplatedWithClosing(pdf);
        String text = text(pdf);
        assertFalse(text.contains(LEGACY_BANK), "Com contas no modelo, a carta não repete as contas de origem:\n" + text);
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt09_guiaDeRemessaDaEncomenda_usaCabecalhoDoModeloSemFecho() throws Exception {
        byte[] pdf = DeliveryGuideDocumentRenderer.withoutDeliveryProof(lineRowMapper, config)
                .renderDocument(deliveryGuide(withLogo(company())), List.of("1.ª VIA"));

        assertTemplatedHeaderOnly(pdf);
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt09_guiaDeRemessaDaFatura_usaCabecalhoDoModeloSemFecho() throws Exception {
        Invoice invoice = invoice(client());
        withLogo(invoice.getCompany());

        byte[] pdf = new GuideRemittanceDocumentRenderer(lineRowMapper, config).render(invoice);

        assertTemplatedHeaderOnly(pdf);
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt09_talaoDeLevantamento_usaCabecalhoDoModeloSemFecho() throws Exception {
        PickupService pickups = mock(PickupService.class);
        when(pickups.slip(1L, 5L)).thenReturn(pickupSlip(withLogo(company())));

        byte[] pdf = new MaterialPickupPrintService(pickups, config).render(1L, 5L);

        assertTemplatedHeaderOnly(pdf);
        assertTrue(text(pdf).contains("LV 2026/5"), "Conteúdo do talão alterado");
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt09_fichaDeEncomenda_usaCabecalhoDoModeloSemFecho() throws Exception {
        CustomOrderService customOrders = mock(CustomOrderService.class);
        when(customOrders.sheet(100L, 1L)).thenReturn(customOrderSheet(withLogo(company())));

        byte[] pdf = new CustomOrderSheetPrintService(customOrders, config).render(1L, 100L);

        assertTemplatedHeaderOnly(pdf);
        assertTrue(text(pdf).contains("Bolo de aniversário"), "Conteúdo da ficha alterado");
        verify(config).getTemplate(1L, DocumentType.COMMERCIAL);
    }

    @Test
    void dt10_semModeloGravado_documentosSaemComoAntes() throws Exception {
        when(config.getTemplate(1L, DocumentType.COMMERCIAL)).thenReturn(DocumentTemplateDTO.defaults());

        for (CommercialDocument document : CommercialDocument.values()) {
            byte[] pdf = render(document);
            String text = text(pdf);
            String content = content(pdf);
            assertFalse(content.contains(ACCENT_FILL), document + ": sem modelo não pode usar a cor de destaque");
            assertTrue(content.contains(" Do"), document + ": sem modelo o logótipo continua impresso");
            assertFalse(text.contains(NOTES), document + ": sem modelo não há notas:\n" + text);
            assertFalse(text.contains(BANK_LINE), document + ": sem modelo não há contas do modelo:\n" + text);
            assertFalse(text.replace("DADOS BANCÁRIOS PARA LIQUIDAÇÃO", "").contains("DADOS BANCÁRIOS"),
                    document + ": sem modelo não há bloco bancário do modelo:\n" + text);
        }
    }

    @Test
    void dt10_cartaDeCobrancaSemModelo_mantemAsContasDeOrigem() throws Exception {
        when(config.getTemplate(1L, DocumentType.COMMERCIAL)).thenReturn(DocumentTemplateDTO.defaults());

        String text = text(render(CommercialDocument.DEBT_COLLECTION_NOTICE));

        assertTrue(text.contains(LEGACY_BANK), "Sem contas no modelo, a carta mantém as contas de origem:\n" + text);
    }

    @Test
    void dt10_textoDosDocumentosNaoMudaEntreModelos() throws Exception {
        for (CommercialDocument document : CommercialDocument.values()) {
            when(config.getTemplate(1L, DocumentType.COMMERCIAL)).thenReturn(DocumentTemplateDTO.defaults());
            String withoutTemplate = contentText(render(document));
            when(config.getTemplate(1L, DocumentType.COMMERCIAL)).thenReturn(TEMPLATE);
            String withTemplate = contentText(render(document));

            assertEquals(withoutTemplate, withTemplate, document + ": o modelo mudou o texto do documento");
        }
    }

    /** The eight documents of §3.5, generated through the production path with the template that {@code config} returns. */
    private enum CommercialDocument {
        ORDER_A4, QUOTATION_A4, CUSTOMER_STATEMENT, DEBT_COLLECTION_NOTICE,
        ORDER_DELIVERY_GUIDE, INVOICE_DELIVERY_GUIDE, PICKUP_SLIP, CUSTOM_ORDER_SHEET
    }

    private byte[] render(CommercialDocument document) throws Exception {
        return switch (document) {
            case ORDER_A4 -> new OrderA4Renderer(lineRowMapper, config).render(order(withLogo(company())));
            case QUOTATION_A4 -> new QuotationA4Renderer(lineRowMapper, config).render(quotation(withLogo(company())));
            case CUSTOMER_STATEMENT -> {
                CustomerStatementService statements = mock(CustomerStatementService.class);
                when(statements.getStatement(7L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)))
                        .thenReturn(statement());
                yield new CustomerStatementPrintService(statements, companies(), config)
                        .render(1L, 7L, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));
            }
            case DEBT_COLLECTION_NOTICE -> {
                CreditRiskService creditRisk = mock(CreditRiskService.class);
                when(creditRisk.getDebtCollectionNotice(7L, LocalDate.of(2026, 11, 1))).thenReturn(notice());
                yield new DebtCollectionNoticePrintService(creditRisk, companies(), config)
                        .render(1L, 7L, LocalDate.of(2026, 11, 1));
            }
            case ORDER_DELIVERY_GUIDE -> DeliveryGuideDocumentRenderer.withoutDeliveryProof(lineRowMapper, config)
                    .renderDocument(deliveryGuide(withLogo(company())), List.of("1.ª VIA"));
            case INVOICE_DELIVERY_GUIDE -> {
                Invoice invoice = invoice(client());
                withLogo(invoice.getCompany());
                yield new GuideRemittanceDocumentRenderer(lineRowMapper, config).render(invoice);
            }
            case PICKUP_SLIP -> {
                PickupService pickups = mock(PickupService.class);
                when(pickups.slip(1L, 5L)).thenReturn(pickupSlip(withLogo(company())));
                yield new MaterialPickupPrintService(pickups, config).render(1L, 5L);
            }
            case CUSTOM_ORDER_SHEET -> {
                CustomOrderService customOrders = mock(CustomOrderService.class);
                when(customOrders.sheet(100L, 1L)).thenReturn(customOrderSheet(withLogo(company())));
                yield new CustomOrderSheetPrintService(customOrders, config).render(1L, 100L);
            }
        };
    }

    private static CompanyService companies() {
        CompanyService companies = mock(CompanyService.class);
        when(companies.getCompanyById(1L)).thenReturn(withLogo(company()));
        return companies;
    }

    /**
     * Document text without what belongs to the template (notes, bank block and accounts). In the collection letter,
     * the template accounts replace the original ones (§3.5), so the two account lines are left out of the comparison.
     */
    private static String contentText(byte[] pdf) throws Exception {
        return text(pdf).replace(NOTES, "").replace(BANK_LINE, "").replace(LEGACY_BANK, "")
                .replace("DADOS BANCÁRIOS PARA LIQUIDAÇÃO:", "").replace("DADOS BANCÁRIOS", "")
                // The footer stamps the current minute: two renders across a minute change differ only there.
                .replaceAll("Gerado em \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}", "Gerado em")
                .replaceAll("\\s+", " ").trim();
    }

    // ---------------------------------------------------------------- fixtures

    private static final String LEGACY_BANK = "Banco de origem: 0001 - NIB: 000100000000000000001";

    static CustomerStatementDTO statement() {
        return new CustomerStatementDTO(7L, "Cliente Teste Lda", "400987654", "Maputo", "c@cliente.mz", null,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), BigDecimal.ZERO,
                new BigDecimal("1160.00"), BigDecimal.ZERO, new BigDecimal("1160.00"), BigDecimal.ZERO,
                List.of(new CustomerStatementLineDTO(LocalDate.of(2026, 10, 8), "FT", "FT 2026/1",
                        "Fatura a crédito", null, new BigDecimal("1160.00"), BigDecimal.ZERO,
                        new BigDecimal("1160.00"))));
    }

    static DebtCollectionNoticeDTO notice() {
        return new DebtCollectionNoticeDTO(7L, "Cliente Teste Lda", "400987654", "Maputo", "c@cliente.mz",
                LocalDate.of(2026, 11, 1), "NOT-COB-202611-0007", new BigDecimal("1160.00"), 40,
                List.of(new OverdueInvoiceItemDTO(1L, "FT 2026/1", LocalDate.of(2026, 9, 1),
                        LocalDate.of(2026, 9, 22), 40, new BigDecimal("1160.00"), BigDecimal.ZERO,
                        new BigDecimal("1160.00"))),
                List.of(LEGACY_BANK), "Empresa", "400123456", "Maputo", null, null,
                "Solicitamos a regularização no prazo de 5 dias úteis.");
    }

    static DeliveryGuide deliveryGuide(Company company) {
        DeliveryGuide guide = new DeliveryGuide();
        guide.setId(500L);
        guide.setGuideNumber("GD 2026/050");
        guide.setCompany(company);
        guide.setClient(client());
        guide.setOrderNumber("EC 2026/1");
        guide.setGuideDate(LocalDateTime.of(2026, 10, 8, 9, 0));
        DeliveryGuideLine line = new DeliveryGuideLine();
        line.setGuide(guide);
        line.setProduct(product("Cimento 50kg"));
        line.setQuantity(BigDecimal.TEN);
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setTaxRate(new BigDecimal("0.16"));
        line.setLineTotal(new BigDecimal("1000.00"));
        guide.setLines(List.of(line));
        return guide;
    }

    static PickupService.PickupSlip pickupSlip(Company company) {
        MaterialPickup pickup = new MaterialPickup();
        pickup.setId(5L);
        pickup.setCompany(company);
        pickup.setNumber("LV 2026/5");
        pickup.setCollectorName("João Mucavele");
        pickup.setPickedAt(LocalDateTime.of(2026, 11, 2, 10, 0));
        PickupAccountSummaryDTO summary = new PickupAccountSummaryDTO(3L, 10L, "FT 2026/001",
                LocalDate.of(2026, 10, 4), 10L, "Cliente Alfa Lda", "Armazém Matola", null, false,
                "OPEN", "Aberta", 1, 1, null);
        return new PickupService.PickupSlip(pickup,
                new PickupAccountDTO(summary, null, true, List.of(), List.of()));
    }

    static CustomOrderService.Sheet customOrderSheet(Company company) {
        Order order = order(company);
        CustomOrderDTO view = new CustomOrderDTO(100L, "EC 2026/1", "PENDING", 10L, "Cliente Alfa Lda",
                "840000000", LocalDate.of(2026, 12, 5), null, DeliveryMode.PICKUP, null,
                "Parabéns Ana", false, null, new BigDecimal("1160.00"), BigDecimal.ZERO, false,
                List.of(new CustomOrderLineDTO(1L, "Bolo de aniversário", BigDecimal.ONE)));
        return new CustomOrderService.Sheet(order, null, view);
    }

    static Order order(Company company) {
        Order order = new Order();
        order.setId(100L);
        order.setOrderNumber("EC 2026/1");
        order.setCompany(company);
        order.setClient(client());
        order.setStatus("PENDING");
        order.setCreatedAt(LocalDateTime.of(2026, 10, 8, 9, 0));
        order.setTotalBeforeTax(new BigDecimal("1000.00"));
        order.setTaxAmount(new BigDecimal("160.00"));
        order.setTotalAmount(new BigDecimal("1160.00"));
        OrderLine line = new OrderLine();
        line.setOrder(order);
        line.setProduct(product("Cimento 50kg"));
        line.setQuantity(BigDecimal.TEN);
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setTaxRate(new BigDecimal("16.00"));
        line.setDiscountPercentage(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal("1000.00"));
        order.setLines(List.of(line));
        return order;
    }

    static Quotation quotation(Company company) {
        Quotation quotation = new Quotation();
        quotation.setId(200L);
        quotation.setQuotationNumber("CT 2026/1");
        quotation.setCompany(company);
        quotation.setClient(client());
        quotation.setStatus(QuotationStatus.SENT);
        quotation.setQuotationDate(LocalDateTime.of(2026, 10, 8, 9, 0));
        quotation.setValidUntil(LocalDate.now().plusDays(15));
        quotation.setTotalBeforeTax(new BigDecimal("1000.00"));
        quotation.setTaxAmount(new BigDecimal("160.00"));
        quotation.setTotalAmount(new BigDecimal("1160.00"));
        QuotationLine line = new QuotationLine();
        line.setQuotation(quotation);
        line.setProduct(product("Cimento 50kg"));
        line.setQuantity(BigDecimal.TEN);
        line.setUnitPrice(new BigDecimal("100.00"));
        line.setTaxRate(new BigDecimal("16.00"));
        line.setDiscountPercentage(BigDecimal.ZERO);
        line.setLineTotal(new BigDecimal("1000.00"));
        quotation.setLines(List.of(line));
        return quotation;
    }

    static Company withLogo(Company company) {
        try {
            BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            company.setLogo(out.toByteArray());
            return company;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- asserts

    private static void assertTemplatedWithClosing(byte[] pdf) throws Exception {
        String text = text(pdf);
        assertTrue(text.contains(NOTES), "Notas do modelo em falta:\n" + text);
        assertTrue(text.contains("DADOS BANCÁRIOS"), "Bloco bancário do modelo em falta:\n" + text);
        assertTrue(text.contains(BANK_LINE), "Conta bancária do modelo em falta:\n" + text);
        String content = content(pdf);
        assertTrue(content.contains(ACCENT_FILL), "Cor de destaque do modelo não aplicada");
        assertTrue(content.contains(" Do"), "Logótipo da empresa não impresso");
    }

    /** §3.5: delivery notes, LV receipt and order sheet carry the template header but not the closing. */
    private static void assertTemplatedHeaderOnly(byte[] pdf) throws Exception {
        String content = content(pdf);
        assertTrue(content.contains(ACCENT_FILL), "Cor de destaque do modelo não aplicada");
        assertTrue(content.contains(" Do"), "Logótipo da empresa não impresso");
        String text = text(pdf);
        assertFalse(text.contains(NOTES), "Estes documentos não levam as notas do modelo: " + text);
        assertFalse(text.contains(BANK_LINE), "Estes documentos não levam as contas do modelo: " + text);
    }

    private static DocumentTemplateDTO templateAt(DocumentLogoPosition position) {
        return new DocumentTemplateDTO(null, position, null, List.of(), true);
    }

    /** First element of the cell; OpenPDF wraps images in a single-cell table. */
    private static Element firstElement(PdfPCell cell) {
        if (cell.getCompositeElements() == null || cell.getCompositeElements().isEmpty()) return null;
        Element first = (Element) cell.getCompositeElements().get(0);
        if (first instanceof PdfPTable wrapper && wrapper.getRows().size() == 1) {
            PdfPCell inner = wrapper.getRow(0).getCells()[0];
            if (inner != null && inner.getImage() != null) return inner.getImage();
        }
        return first;
    }

    private static String text(byte[] pdf) throws Exception {
        return extract(pdf).replaceAll("\\s+", " ");
    }

    private static String content(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            StringBuilder content = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                content.append(new String(reader.getPageContent(page), StandardCharsets.ISO_8859_1)).append('\n');
            }
            return content.toString();
        } finally {
            reader.close();
        }
    }
}
