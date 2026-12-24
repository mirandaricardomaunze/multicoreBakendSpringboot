package mz.multicore.erp.architecture.config;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer;
import com.fasterxml.jackson.databind.deser.std.StringDeserializer;
import mz.multicore.erp.architecture.validation.InputSanitizer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Limits of the JSON the API reads, on top of the @Size of each field:
 * <ul>
 *   <li>no text longer than 8 million characters (a 5 MB attachment is about 6.7 million in base64);</li>
 *   <li>no object nested more than 64 levels and no number longer than 100 digits;</li>
 *   <li>control characters (the null byte and others; tabs and line breaks stay) are removed from every text, so
 *       they never reach the database, the logs or the printed documents.</li>
 * </ul>
 */
@Configuration
public class JsonInputHardeningConfig {

    static final int MAX_STRING_LENGTH = 8_000_000;
    static final int MAX_NESTING_DEPTH = 64;
    static final int MAX_NUMBER_LENGTH = 100;

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jsonInputHardening() {
        return builder -> builder
                .deserializerByType(String.class, new ControlCharacterFreeStringDeserializer())
                .postConfigurer(mapper -> mapper.getFactory().setStreamReadConstraints(StreamReadConstraints.builder()
                        .maxStringLength(MAX_STRING_LENGTH)
                        .maxNestingDepth(MAX_NESTING_DEPTH)
                        .maxNumberLength(MAX_NUMBER_LENGTH)
                        .build()));
    }

    /** The standard String deserializer, with control characters removed from the value. */
    static final class ControlCharacterFreeStringDeserializer extends StdScalarDeserializer<String> {

        ControlCharacterFreeStringDeserializer() {
            super(String.class);
        }

        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            return InputSanitizer.stripControlCharacters(StringDeserializer.instance.deserialize(parser, context));
        }
    }
}
