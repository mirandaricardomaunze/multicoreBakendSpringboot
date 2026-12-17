package mz.multicore.erp.modules.comercial.service;

import mz.multicore.erp.architecture.exception.BusinessRuleException;
import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.modules.audit.service.AuditLogService;
import mz.multicore.erp.modules.comercial.dto.ConfirmDeliveryRequest;
import mz.multicore.erp.modules.comercial.dto.DeliveryProofDTO;
import mz.multicore.erp.modules.comercial.model.DeliveryGuide;
import mz.multicore.erp.modules.comercial.model.DeliveryGuideStatus;
import mz.multicore.erp.modules.comercial.model.DeliveryProof;
import mz.multicore.erp.modules.comercial.model.DeliveryStatus;
import mz.multicore.erp.modules.comercial.repository.DeliveryGuideRepository;
import mz.multicore.erp.modules.comercial.repository.DeliveryProofRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import com.lowagie.text.pdf.PdfDictionary;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.company.model.Company;
import mz.multicore.erp.modules.documents.dto.DocumentColumnsDTO;
import mz.multicore.erp.modules.documents.model.DocumentType;
import mz.multicore.erp.modules.documents.service.DocumentConfigService;
import mz.multicore.erp.modules.inventory.repository.ProductBatchRepository;
import mz.multicore.erp.modules.inventory.service.ProductBatchLookup;
import mz.multicore.erp.modules.printing.DeliveryGuideDocumentRenderer;
import mz.multicore.erp.modules.printing.LineRowMapper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Prova de entrega das guias de remessa (docs/ENTREGAS_AGENDA_PROVA_SPEC.md §3.2). */
class DeliveryProofTest {

    private static final long COMPANY = 1L;
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 1};

    private DeliveryGuideRepository guides;
    private DeliveryGuideQueryService queries;
    private DeliveryProofRepository proofs;
    private AuditLogService audit;
    private DeliveryProofService service;
    private DeliveryGuide guide;

    @BeforeEach
    void setUp() {
        CurrentUserContext.setCurrentCompanyId(COMPANY);
        CurrentUserContext.setCurrentUser("motorista", "SELLER");
        guides = mock(DeliveryGuideRepository.class);
        queries = mock(DeliveryGuideQueryService.class);
        proofs = mock(DeliveryProofRepository.class);
        audit = mock(AuditLogService.class);
        service = new DeliveryProofService(guides, queries, proofs, audit);

        guide = new DeliveryGuide();
        guide.setId(7L);
        guide.setGuideNumber("GR-2026/7");
        guide.setStatus(DeliveryGuideStatus.APPROVED);
        guide.setDeliveryStatus(DeliveryStatus.SCHEDULED);

        when(guides.findForUpdate(7L, COMPANY)).thenReturn(Optional.of(guide));
        when(queries.load(7L)).thenReturn(guide);
        when(guides.save(any(DeliveryGuide.class))).thenAnswer(inv -> inv.getArgument(0));
        when(proofs.save(any(DeliveryProof.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        CurrentUserContext.clear();
    }

    private static ConfirmDeliveryRequest request(String name) {
        return new ConfirmDeliveryRequest(name, null, null, null);
    }

    @Test
    void en04_registarEntregaComNome_ficaEntregueComQuemEQuando() {
        LocalDateTime before = LocalDateTime.now();

        DeliveryProofDTO dto = service.confirm(7L, request("  Joaquim Mabunda  "));

        assertEquals(DeliveryStatus.DELIVERED, guide.getDeliveryStatus());
        ArgumentCaptor<DeliveryProof> saved = ArgumentCaptor.forClass(DeliveryProof.class);
        verify(proofs).save(saved.capture());
        DeliveryProof proof = saved.getValue();
        assertSame(guide, proof.getGuide());
        assertEquals("Joaquim Mabunda", proof.getReceiverName());
        assertEquals("motorista", proof.getDeliveredBy());
        assertNotNull(proof.getDeliveredAt());
        assertFalse(proof.getDeliveredAt().isBefore(before));
        assertNull(proof.getSignature());
        assertNull(proof.getPhoto());

        assertEquals("DELIVERED", dto.deliveryStatus());
        assertEquals("Entregue", dto.deliveryStatusLabel());
        assertEquals("Joaquim Mabunda", dto.receiverName());
        assertEquals("motorista", dto.deliveredBy());
        assertFalse(dto.hasSignature());
        assertFalse(dto.hasPhoto());
        verify(guides).findForUpdate(7L, COMPANY);
    }

    @Test
    void en04_documentoAssinaturaEFoto_opcionaisGuardadosComAEntrega() {
        DeliveryProofDTO dto = service.confirm(7L,
                new ConfirmDeliveryRequest("Ana Sitoe", " 110100123456B ", PNG, JPEG));

        ArgumentCaptor<DeliveryProof> saved = ArgumentCaptor.forClass(DeliveryProof.class);
        verify(proofs).save(saved.capture());
        assertEquals("110100123456B", saved.getValue().getReceiverDocument());
        assertArrayEquals(PNG, saved.getValue().getSignature());
        assertArrayEquals(JPEG, saved.getValue().getPhoto());
        assertTrue(dto.hasSignature());
        assertTrue(dto.hasPhoto());
        assertEquals("110100123456B", dto.receiverDocument());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "A"})
    void en04_nomeEmFaltaOuCurto_recusado(String name) {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, request(name)));
        assertTrue(ex.getMessage().contains("quem recebeu"), ex.getMessage());
        assertEquals(DeliveryStatus.SCHEDULED, guide.getDeliveryStatus());
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_nomeNulo_recusado() {
        assertThrows(BusinessRuleException.class, () -> service.confirm(7L, request(null)));
        assertThrows(BusinessRuleException.class, () -> service.confirm(7L, null));
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_nomeComMaisDe120_recusado() {
        assertThrows(BusinessRuleException.class, () -> service.confirm(7L, request("a".repeat(121))));
        service.confirm(7L, request("a".repeat(120)));
        verify(proofs).save(any());
    }

    @Test
    void en04_documentoComMaisDe40_recusado() {
        assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, new ConfirmDeliveryRequest("Ana Sitoe", "1".repeat(41), null, null)));
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_assinaturaOuFotoQueNaoEImagem_recusada() {
        byte[] pdf = "%PDF-1.4".getBytes();
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, new ConfirmDeliveryRequest("Ana Sitoe", null, pdf, null)));
        assertTrue(ex.getMessage().contains("PNG ou JPEG"), ex.getMessage());
        assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, new ConfirmDeliveryRequest("Ana Sitoe", null, null, pdf)));
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_imagemAcimaDoTamanhoMaximo_recusada() {
        byte[] huge = new byte[DeliveryProofService.MAX_IMAGE_BYTES + 1];
        System.arraycopy(PNG, 0, huge, 0, PNG.length);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, new ConfirmDeliveryRequest("Ana Sitoe", null, null, huge)));
        assertTrue(ex.getMessage().contains("tamanho máximo"), ex.getMessage());
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_imagemEDocumentoVazios_tratadosComoAusentes() {
        DeliveryProofDTO dto = service.confirm(7L,
                new ConfirmDeliveryRequest("Ana Sitoe", "  ", new byte[0], new byte[0]));
        assertFalse(dto.hasSignature());
        assertFalse(dto.hasPhoto());
        assertNull(dto.receiverDocument());
    }

    @ParameterizedTest
    @EnumSource(value = DeliveryStatus.class, names = {"UNSCHEDULED", "NOT_DELIVERED"})
    void en04_soEntregasAgendadasSeRegistam(DeliveryStatus status) {
        guide.setDeliveryStatus(status);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, request("Ana Sitoe")));
        assertTrue(ex.getMessage().contains(status.getLabel()), ex.getMessage());
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_provaImutavel_entregaJaRegistadaRecusada() {
        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);
        BusinessRuleException ex = assertThrows(BusinessRuleException.class,
                () -> service.confirm(7L, request("Outro Nome")));
        assertTrue(ex.getMessage().contains("já foi registada"), ex.getMessage());
        verify(proofs, never()).save(any());
        verify(guides, never()).save(any());
    }

    @Test
    void en04_provaJaExistente_recusadaMesmoQueOEstadoDiscorde() {
        when(proofs.existsByGuideId(7L)).thenReturn(true);
        assertThrows(BusinessRuleException.class, () -> service.confirm(7L, request("Ana Sitoe")));
        verify(proofs, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = DeliveryGuideStatus.class, names = {"PENDING_APPROVAL", "REJECTED", "CANCELLED"})
    void en04_guiaNaoAprovada_recusada(DeliveryGuideStatus status) {
        guide.setStatus(status);
        assertThrows(BusinessRuleException.class, () -> service.confirm(7L, request("Ana Sitoe")));
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_guiaDeOutraEmpresa_recusada() {
        when(guides.findForUpdate(8L, COMPANY)).thenReturn(Optional.empty());
        when(queries.load(8L)).thenThrow(new BusinessRuleException("Guia de remessa não encontrada."));
        assertThrows(BusinessRuleException.class, () -> service.confirm(8L, request("Ana Sitoe")));
        verify(proofs, never()).save(any());
    }

    @Test
    void en04_auditoriaDeliveryConfirm() {
        service.confirm(7L, request("Joaquim Mabunda"));
        verify(audit).logCurrent(eq("DELIVERY_CONFIRM"), contains("GR-2026/7"));
        verify(audit).logCurrent(eq("DELIVERY_CONFIRM"), contains("Joaquim Mabunda"));
    }

    @Test
    void en04_consultarProva_devolveOsDadosSemAsImagens() {
        DeliveryProof proof = new DeliveryProof();
        proof.setGuide(guide);
        proof.setReceiverName("Ana Sitoe");
        proof.setDeliveredAt(LocalDateTime.now());
        proof.setDeliveredBy("motorista");
        proof.setSignature(PNG);
        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);
        when(proofs.findByGuideId(7L)).thenReturn(Optional.of(proof));

        Optional<DeliveryProofDTO> dto = service.find(7L);

        assertTrue(dto.isPresent());
        assertEquals("Ana Sitoe", dto.get().receiverName());
        assertTrue(dto.get().hasSignature());
        assertFalse(dto.get().hasPhoto());
        verify(queries).load(7L);
    }

    // ---- EN-05: proof on the guide PDF ----

    private static final LocalDateTime DELIVERED_AT = LocalDateTime.of(2026, 11, 28, 10, 15);

    private DeliveryProof deliveredProof(byte[] signature) {
        Company company = new Company();
        company.setId(COMPANY);
        company.setName("Estaleiro Teste Lda");
        Client client = new Client();
        client.setId(3L);
        client.setName("Obra Matola");
        guide.setCompany(company);
        guide.setClient(client);
        guide.setLines(List.of());
        guide.setDeliveryStatus(DeliveryStatus.DELIVERED);
        DeliveryProof proof = new DeliveryProof();
        proof.setGuide(guide);
        proof.setReceiverName("Ana Sitoe");
        proof.setReceiverDocument("110100123456B");
        proof.setDeliveredAt(DELIVERED_AT);
        proof.setDeliveredBy("motorista");
        proof.setSignature(signature);
        when(proofs.findByGuideId(7L)).thenReturn(Optional.of(proof));
        return proof;
    }

    private byte[] renderGuidePdf() {
        DocumentConfigService config = mock(DocumentConfigService.class);
        when(config.getColumns(eq(COMPANY), any(DocumentType.class))).thenReturn(DocumentColumnsDTO.all());
        LineRowMapper mapper = new LineRowMapper(new ProductBatchLookup(mock(ProductBatchRepository.class)));
        return new DeliveryGuideDocumentRenderer(mapper, config, service).renderDocument(guide, List.of("1.ª VIA"));
    }

    private static byte[] realPng() throws Exception {
        BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_INT_RGB);
        image.setRGB(5, 5, 0xFFFFFF);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static String pdfText(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1).replaceAll("\s+", " ");
        } finally {
            reader.close();
        }
    }

    private static int imageCount(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            PdfDictionary resources = reader.getPageN(1).getAsDict(PdfName.RESOURCES);
            PdfDictionary xObjects = resources == null ? null : resources.getAsDict(PdfName.XOBJECT);
            return xObjects == null ? 0 : xObjects.size();
        } finally {
            reader.close();
        }
    }

    @Test
    void en05_pdfDaGuiaMostraNomeDataHoraEAssinatura() throws Exception {
        deliveredProof(realPng());

        byte[] pdf = renderGuidePdf();

        String text = pdfText(pdf);
        assertTrue(text.contains("Prova de entrega"), text);
        assertTrue(text.contains("Recebido por: Ana Sitoe (110100123456B)"), text);
        assertTrue(text.contains("Entregue em: 28/11/2026 10:15"), text);
        assertTrue(text.contains("Assinatura de quem recebeu"), text);
        assertEquals(1, imageCount(pdf), "A assinatura deve estar desenhada no PDF");
    }

    @Test
    void en05_semAssinatura_mostraNomeEDataSemImagem() throws Exception {
        deliveredProof(null);

        byte[] pdf = renderGuidePdf();

        String text = pdfText(pdf);
        assertTrue(text.contains("Recebido por: Ana Sitoe"), text);
        assertTrue(text.contains("Entregue em: 28/11/2026 10:15"), text);
        assertFalse(text.contains("Assinatura de quem recebeu"), text);
        assertEquals(0, imageCount(pdf));
    }

    @Test
    void en05_semProva_pdfNaoMostraOBloco() throws Exception {
        deliveredProof(null);
        when(proofs.findByGuideId(7L)).thenReturn(Optional.empty());

        String text = pdfText(renderGuidePdf());

        assertFalse(text.contains("Prova de entrega"), text);
        assertFalse(text.contains("Recebido por"), text);
    }

    @Test
    void en05_assinaturaIlegivel_naoImpedeOPdf() throws Exception {
        deliveredProof(PNG);

        byte[] pdf = renderGuidePdf();

        assertTrue(pdfText(pdf).contains("Recebido por: Ana Sitoe"));
        assertEquals(0, imageCount(pdf));
    }

    @Test
    void en05_provaParaImpressao_soDaEmpresaActiva() throws Exception {
        byte[] png = realPng();
        deliveredProof(png);

        Optional<DeliveryProofPrint> print = service.findForPrint(7L);
        assertTrue(print.isPresent());
        assertEquals("Ana Sitoe", print.get().receiverName());
        assertEquals(DELIVERED_AT, print.get().deliveredAt());
        assertArrayEquals(png, print.get().signature());

        CurrentUserContext.setCurrentCompanyId(2L);
        assertTrue(service.findForPrint(7L).isEmpty());
    }
}
