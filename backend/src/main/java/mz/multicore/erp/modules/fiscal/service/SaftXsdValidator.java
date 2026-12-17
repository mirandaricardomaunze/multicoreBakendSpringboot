package mz.multicore.erp.modules.fiscal.service;

import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import java.io.File;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates an XML (SAF-T) against a W3C XML Schema XSD. Pure logic (IO only on the XSD) — testable with
 * a sample XSD. Collects all errors in a single pass (does not stop at the first). Hardened against
 * XXE (no access to external DTDs/schemas referenced by the XML).
 */
public final class SaftXsdValidator {

    private SaftXsdValidator() {}

    /** Returns the list of errors (empty = valid). Throws on XSD configuration/read failure. */
    public static List<String> validate(String xml, File xsdFile) throws Exception {
        SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        Schema schema = factory.newSchema(xsdFile);
        Validator validator = schema.newValidator();
        try {
            validator.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            validator.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        } catch (Exception ignored) {
            // properties not supported in some implementations — not fatal.
        }

        List<String> errors = new ArrayList<>();
        validator.setErrorHandler(new ErrorHandler() {
            @Override public void warning(SAXParseException e) { /* avisos não invalidam */ }
            @Override public void error(SAXParseException e) { errors.add(format(e)); }
            @Override public void fatalError(SAXParseException e) { errors.add(format(e)); }
        });
        try {
            validator.validate(new StreamSource(new StringReader(xml)));
        } catch (SAXException e) {
            if (errors.isEmpty()) errors.add(e.getMessage());
        }
        return errors;
    }

    private static String format(SAXParseException e) {
        return "Linha " + e.getLineNumber() + ", coluna " + e.getColumnNumber() + ": " + e.getMessage();
    }
}
