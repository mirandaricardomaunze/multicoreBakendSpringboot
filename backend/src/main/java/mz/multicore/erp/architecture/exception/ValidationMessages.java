package mz.multicore.erp.architecture.exception;

import jakarta.validation.ConstraintViolation;
import org.springframework.validation.FieldError;

import java.util.Map;

/**
 * Turns a field validation error into a sentence for the person. A message written in the DTO ("Indique o nome.")
 * is shown as it is. A validator default ("não deve estar em branco") says nothing on its own, so it gets the
 * field's Portuguese name in front; the Java name ("taxId") never reaches the screen.
 */
final class ValidationMessages {

    /** Field names that appear in many requests; any other is called "Um dos campos", never by its Java name. */
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("code", "Código"), Map.entry("name", "Nome"), Map.entry("taxId", "NUIT"),
            Map.entry("nuit", "NUIT"), Map.entry("email", "Email"), Map.entry("phone", "Telefone"),
            Map.entry("address", "Morada"), Map.entry("sku", "SKU"), Map.entry("barcode", "Código de barras"),
            Map.entry("quantity", "Quantidade"), Map.entry("unitPrice", "Preço"), Map.entry("price", "Preço"),
            Map.entry("purchasePrice", "Preço de compra"), Map.entry("amount", "Valor"),
            Map.entry("description", "Descrição"), Map.entry("categoryId", "Categoria"),
            Map.entry("warehouseId", "Armazém"), Map.entry("clientId", "Cliente"), Map.entry("supplierId", "Fornecedor"),
            Map.entry("productId", "Artigo"), Map.entry("username", "Utilizador"), Map.entry("password", "Senha"),
            Map.entry("date", "Data"), Map.entry("dueDate", "Vencimento"), Map.entry("notes", "Observações"));

    private ValidationMessages() {
    }

    static String readable(FieldError error) {
        String message = error.getDefaultMessage() == null ? "" : error.getDefaultMessage().trim();
        if (message.isEmpty()) {
            return label(error.getField()) + ": valor inválido.";
        }
        return isValidatorDefault(error) ? label(error.getField()) + ": " + message + "." : message;
    }

    /** Built-in constraint messages come from templates such as {jakarta.validation.constraints.NotBlank.message}. */
    private static boolean isValidatorDefault(FieldError error) {
        if (!error.contains(ConstraintViolation.class)) return false;
        String template = error.unwrap(ConstraintViolation.class).getMessageTemplate();
        return template != null && (template.startsWith("{jakarta.validation") || template.startsWith("{org.hibernate.validator"));
    }

    static String label(String field) {
        String leaf = field.substring(field.lastIndexOf('.') + 1).replaceAll("\\[\\d+]", "");
        return LABELS.getOrDefault(leaf, "Um dos campos");
    }
}
