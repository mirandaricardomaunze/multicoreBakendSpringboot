package mz.multicore.erp.modules.printing;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import mz.multicore.erp.modules.comercial.model.Client;
import mz.multicore.erp.modules.inventory.model.Warehouse;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The handwritten name must reach the paper.
 *
 * <p>Reported by the user: "the optional name is not accepted on the quotation document". It was accepted: it was
 * validated, saved and returned by the API. What it did not do was <b>appear</b>: the three A4
 * documents (invoice, order, quotation) passed {@link ClientBlockRenderer} only the registered
 * customer, so a sale to "Consumidor Final" came out with the generic customer's name instead of the
 * buyer the operator wrote.
 *
 * <p>One defect, three documents, because the component is shared. These cases read the PDF text, not
 * the code that generates it.
 */
class BuyerNameOnDocumentsTest {

    @Test
    void oNomeEscritoAMaoEOQueApareceNoDocumento() throws Exception {
        String text = render(walkInClient(), "Sr. Chirindza");

        assertTrue(text.contains("Sr. Chirindza"),
                "o comprador escrito à mão tem de aparecer: " + text);
        assertFalse(text.contains("Consumidor Final"),
                "não pode sair o cliente genérico no lugar do comprador real: " + text);
    }

    @Test
    void semNomeEscritoOoDocumentoIdentificaOClienteRegistado() throws Exception {
        String text = render(registeredClient(), null);

        assertTrue(text.contains("Mercearia Bom Preco"), text);
        assertTrue(text.contains("400123456"), "o NUIT do cliente registado mantém-se: " + text);
    }

    @Test
    void nomeEmBrancoNaoApagaOClienteRegistado() throws Exception {
        // Spaces are not a name. A field left with a space must not erase who is buying.
        String text = render(registeredClient(), "   ");

        assertTrue(text.contains("Mercearia Bom Preco"), text);
    }

    @Test
    void oNomeEscritoNaoApagaOsDadosFiscaisDoCliente() throws Exception {
        // The name changes; NUIT and address still come from the record, which is what the tax authority reads.
        String text = render(registeredClient(), "Recebido por: D. Amélia");

        assertTrue(text.contains("D. Amélia"), text);
        assertTrue(text.contains("400123456"), text);
        assertTrue(text.contains("Av. 25 de Setembro"), text);
    }

    private static String render(Client client, String buyerLabel) throws Exception {
        Warehouse warehouse = new Warehouse();
        warehouse.setId(1L);
        warehouse.setName("Armazem Central");

        byte[] pdf = PdfDocumentBuilder.buildA4(doc ->
                doc.add(ClientBlockRenderer.build(client, buyerLabel,
                        LocalDateTime.of(2026, 8, 21, 9, 0), warehouse)));

        PdfReader reader = new PdfReader(pdf);
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1);
        } finally {
            reader.close();
        }
    }

    /** The generic customer the system uses when the sale is not to a registered customer. */
    private static Client walkInClient() {
        Client client = new Client();
        client.setName("Consumidor Final");
        return client;
    }

    private static Client registeredClient() {
        Client client = new Client();
        client.setName("Mercearia Bom Preco");
        client.setTaxId("400123456");
        client.setAddress("Av. 25 de Setembro, Maputo");
        return client;
    }
}
