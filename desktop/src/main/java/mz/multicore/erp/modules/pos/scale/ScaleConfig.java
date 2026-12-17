package mz.multicore.erp.modules.pos.scale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Builds the {@link ScaleBarcodeParser} from {@code retail.scale.*} (see
 * {@code application.properties}). Keeps the configuration out of the code and the parser pure/testable.
 */
@Configuration
public class ScaleConfig {

    @Bean
    public ScaleBarcodeParser scaleBarcodeParser(
            @Value("${retail.scale.enabled:true}") boolean enabled,
            @Value("${retail.scale.prefix:2}") String prefix,
            @Value("${retail.scale.item-digits:5}") int itemDigits,
            @Value("${retail.scale.measure-digits:6}") int measureDigits,
            @Value("${retail.scale.embedded:WEIGHT}") EmbeddedMeasure embedded,
            @Value("${retail.scale.weight-divisor:1000}") int weightDivisor,
            @Value("${retail.scale.price-divisor:100}") int priceDivisor) {
        return new ScaleBarcodeParser(new ScaleBarcodeFormat(
                enabled, prefix, itemDigits, measureDigits, embedded, weightDivisor, priceDivisor));
    }
}
